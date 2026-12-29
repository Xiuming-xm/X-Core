package com.xiuming.xcore.client.script;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.xiuming.xcore.script.ScriptDef;
import com.xiuming.xcore.script.ScriptNodes;
import com.xiuming.xcore.script.ScriptPos;
import com.xiuming.xcore.script.ScriptValues;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class ScriptSession
{
    private static final Set<String> BRANCH_FAIL_PORTS = new HashSet<String>(Arrays.asList("failed", "timeout", "empty", "none"));

    public final ScriptDef def;
    public final Map<String, Object> vars = new LinkedHashMap<String, Object>();
    public final ScriptEval eval;

    public Minecraft mc;

    final Map<String, LoopState> loops = new LinkedHashMap<String, LoopState>();
    final Map<String, List<BlockPos>> stockPositions = new LinkedHashMap<String, List<BlockPos>>();
    final Map<String, List<StockEntry>> stockSnapshot = new LinkedHashMap<String, List<StockEntry>>();
    final List<HighlightMark> highlights = new ArrayList<HighlightMark>();

    ScriptOps.Op op;
    String nodeId;
    int retryLeft = -1;
    int retryInTicks;
    String retryNodeId;
    boolean paused;
    boolean finished;
    String finishReason = "";
    String lastNodeId = "";

    public ScriptSession(ScriptDef def)
    {
        this.def = def;
        this.eval = new ScriptEval(this);

        for (final ScriptDef.Var var : def.variables())
        {
            if (var.name != null && !var.name.trim().isEmpty())
            {
                this.vars.put(var.name, var.initial);
            }
        }
    }

    void start(Minecraft mc)
    {
        this.mc = mc;
        this.finished = false;
        this.finishReason = "";
        this.op = null;
        this.loops.clear();
        this.retryLeft = -1;
        this.retryInTicks = 0;
        this.retryNodeId = null;
        this.paused = false;
        this.highlights.clear();
        this.stockSnapshot.clear();
        final ScriptDef.Node start = this.def.startNode();
        this.nodeId = start == null ? null : start.id;
        this.lastNodeId = this.nodeId == null ? "" : this.nodeId;
    }

    public ScriptDef.Node currentNode()
    {
        return this.nodeId == null ? null : this.def.node(this.nodeId);
    }

    public boolean running()
    {
        return !this.finished;
    }

    public boolean paused()
    {
        return this.paused;
    }

    void tick(Minecraft mc)
    {
        this.mc = mc;

        if (this.finished || this.paused)
        {
            return;
        }

        if (mc.player == null || mc.level == null)
        {
            this.finish(ScriptUi.tr("xcore.script.text.0f09625609"));
            return;
        }

        if (this.retryInTicks > 0)
        {
            this.retryInTicks--;

            if (this.retryInTicks > 0)
            {
                return;
            }

            this.nodeId = this.retryNodeId;
            this.retryNodeId = null;
        }

        int budget = 200;

        while (budget-- > 0 && !this.finished)
        {
            if (this.nodeId == null)
            {
                this.finish(ScriptUi.tr("xcore.script.text.57a7a17755"));
                return;
            }

            final ScriptDef.Node node = this.def.node(this.nodeId);

            if (node == null)
            {
                this.finish(ScriptUi.tr("xcore.script.text.20fa7a8bd2") + this.nodeId);
                return;
            }

            this.lastNodeId = node.id;
            String port;

            try
            {
                if (this.op != null)
                {
                    port = this.op.tick(mc);

                    if (port == null)
                    {
                        return;
                    }

                    this.op = null;
                }
                else
                {
                    port = this.executeNode(node, mc);

                    if (port == null)
                    {
                        return;
                    }
                }
            }
            catch (ScriptFailure failure)
            {
                port = this.onFailure(node, failure.getMessage());

                if (port == null)
                {
                    return;
                }
            }
            catch (RuntimeException error)
            {
                port = this.onFailure(node, ScriptUi.tr("xcore.script.text.4687e51de1") + error);

                if (port == null)
                {
                    return;
                }
            }

            if (!this.advance(node, port))
            {
                return;
            }
        }
    }

    private boolean advance(ScriptDef.Node node, String port)
    {
        if ("#stop".equals(port))
        {
            this.finish(ScriptUi.tr("xcore.script.text.27d466cf44"));
            return false;
        }

        if (port.startsWith("#goto:"))
        {
            this.retryLeft = -1;
            this.nodeId = port.substring(6);
            return true;
        }

        final String next = node.output(port);

        if (next != null)
        {
            this.retryLeft = -1;
            this.nodeId = next;
            return true;
        }

        if (BRANCH_FAIL_PORTS.contains(port))
        {
            final String handled = this.onFailure(node, ScriptUi.tr("xcore.script.text.a16720cff3") + port);

            if (handled == null)
            {
                return false;
            }

            return this.advance(node, handled);
        }

        this.finish(ScriptUi.tr("xcore.script.text.57a7a17755"));
        return false;
    }

    private void finish(String reason)
    {
        this.finished = true;
        this.finishReason = reason == null ? "" : reason;

        if (this.op != null)
        {
            try
            {
                this.op.cancel(this.mc);
            }
            catch (RuntimeException ignored)
            {

            }

            this.op = null;
        }
    }

    private String onFailure(ScriptDef.Node node, String reason)
    {
        final ScriptDef.Failure failure = node.failure;

        if (this.retryLeft < 0)
        {
            if ("retry".equals(failure.mode))
            {
                this.retryLeft = Math.max(1, failure.retryCount);
            }
            else if ("wait".equals(failure.mode))
            {
                this.retryLeft = Math.max(1, failure.timeoutTicks / Math.max(1, failure.intervalTicks));
            }
            else
            {
                this.retryLeft = 0;
            }
        }

        if (this.op != null)
        {
            try
            {
                this.op.cancel(this.mc);
            }
            catch (RuntimeException ignored)
            {

            }

            this.op = null;
        }

        if (("retry".equals(failure.mode) || "wait".equals(failure.mode)) && this.retryLeft > 0)
        {
            this.retryLeft--;
            this.retryNodeId = node.id;
            this.nodeId = node.id;
            this.retryInTicks = Math.max(1, failure.intervalTicks);
            ScriptRuntime.notice(this.def.displayName() + ScriptUi.tr("xcore.script.text.570462fe35") + ScriptUi.nodeRef(node) + ScriptUi.tr("xcore.script.text.79bcfbcdb8") + reason);
            return null;
        }

        ScriptRuntime.notice(this.def.displayName() + ScriptUi.tr("xcore.script.text.570462fe35") + ScriptUi.nodeRef(node) + ScriptUi.tr("xcore.script.text.d75c97e405") + reason);

        if ("stop".equals(failure.mode))
        {
            this.finish(ScriptUi.tr("xcore.script.text.3b48e2dab5") + reason);
            return null;
        }

        if ("goto".equals(failure.mode) && this.def.node(failure.gotoId) != null)
        {
            this.retryLeft = -1;
            return "#goto:" + failure.gotoId;
        }

        final String port = skipPort(node);

        if (port == null)
        {
            this.finish(ScriptUi.tr("xcore.script.text.e2ebfdcb19") + reason);
            return null;
        }

        this.retryLeft = -1;
        return port;
    }

    private static String skipPort(ScriptDef.Node node)
    {
        final ScriptNodes.NodeType spec = ScriptNodes.find(node.type);

        if (spec == null)
        {
            return null;
        }

        final String[] order = {"next", "done", "false", "default"};

        for (final String port : order)
        {
            final boolean exists = node.output(port) != null;

            if (exists)
            {
                return port;
            }
        }

        return null;
    }

    private String executeNode(ScriptDef.Node node, Minecraft mc)
    {
        final LocalPlayer player = mc.player;

        switch (node.type)
        {
            case "start":
                return "next";
            case "stop":
            {
                final String message = node.param("message").trim();

                if (!message.isEmpty())
                {
                    ScriptRuntime.notice(this.evalText(message));
                }

                return "#stop";
            }
            case "if":
                return this.eval.condition(node.param("cond")) ? "true" : "false";
            case "switch":
            {
                final Object value = this.eval.eval(node.param("value"));

                for (int i = 0; i < 6; i++)
                {
                    final String raw = node.param("c" + i).trim();

                    if (!raw.isEmpty() && ScriptValues.equal(value, this.eval.eval(raw)))
                    {
                        return "c" + i;
                    }
                }

                return "default";
            }
            case "loop_count":
            {
                LoopState state = this.loops.get(node.id);

                if (state == null)
                {
                    final int count = this.eval.integer(node.param("count", "1"));

                    if (count <= 0)
                    {
                        return "done";
                    }

                    state = new LoopState();
                    state.remaining = count;
                    this.loops.put(node.id, state);
                    return "body";
                }

                state.remaining--;

                if (state.remaining <= 0)
                {
                    this.loops.remove(node.id);
                    return "done";
                }

                return "body";
            }
            case "loop_forever":
                return "body";
            case "loop_while":
                return this.eval.condition(node.param("cond")) ? "body" : "done";
            case "loop_foreach":
            {
                LoopState state = this.loops.get(node.id);

                if (state == null)
                {
                    final Object list = this.eval.eval(node.param("list"));
                    final List<?> items = list instanceof List ? (List<?>) list : new ArrayList<Object>();

                    if (items.isEmpty())
                    {
                        return "done";
                    }

                    state = new LoopState();
                    state.list = items;
                    state.index = 0;
                    this.loops.put(node.id, state);
                }
                else
                {
                    state.index++;

                    if (state.index >= state.list.size())
                    {
                        this.loops.remove(node.id);
                        return "done";
                    }
                }

                this.vars.put(node.param("item", "item"), state.list.get(state.index));
                return "body";
            }
            case "wait_ticks":
            {
                final int ticks = this.eval.integer(node.param("ticks", "1"));

                if (ticks <= 0)
                {
                    return "next";
                }

                this.op = new ScriptOps.DelayOp(this, ticks, "next");
                return null;
            }
            case "wait_until":
            {
                final String cond = node.param("cond");

                if (this.eval.condition(cond))
                {
                    return "next";
                }

                this.op = new ScriptOps.WaitUntilOp(this, cond, this.eval.integer(node.param("timeout", "200")));
                return null;
            }
            case "goto":
            {
                final String target = node.param("target").trim();

                if (this.def.node(target) == null)
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.40ff324157") + target);
                }

                return "#goto:" + target;
            }
            case "set_var":
            {
                this.vars.put(node.param("name", "value"), this.eval.eval(node.param("value")));
                return "next";
            }
            case "change_var":
            {
                final String name = node.param("name", "value");
                final Object current = this.vars.get(name);
                final double left = current == null ? 0.0D : ScriptValues.number(current);
                final double right = this.eval.number(node.param("value", "0"));
                double result;

                switch (node.param("op", "+"))
                {
                    case "-":
                        result = left - right;
                        break;
                    case "*":
                        result = left * right;
                        break;
                    case "/":
                        result = right == 0.0D ? 0.0D : left / right;
                        break;
                    case "%":
                        result = right == 0.0D ? 0.0D : left % right;
                        break;
                    case "min":
                        result = Math.min(left, right);
                        break;
                    case "max":
                        result = Math.max(left, right);
                        break;
                    default:
                        result = left + right;
                        break;
                }

                this.vars.put(name, Double.valueOf(result));
                return "next";
            }
            case "rand_var":
            {
                final double min = this.eval.number(node.param("min", "0"));
                final double max = this.eval.number(node.param("max", "10"));
                final double value = min + Math.random() * Math.max(0.0D, max - min);
                this.vars.put(node.param("name", "value"), Double.valueOf(Math.floor(value)));
                return "next";
            }
            case "debug":
            {
                final String text = this.evalText(node.param("text", ""));
                final String channel = node.param("channel", "ACTIONBAR");

                if ("CHAT".equals(channel))
                {
                    if (player != null)
                    {
                        player.displayClientMessage(net.minecraft.network.chat.Component.literal(text), false);
                    }
                }
                else if ("LOG".equals(channel))
                {
                    ScriptRuntime.log("script", "debug", text);
                }
                else
                {
                    ScriptRuntime.notice(text);
                }

                return "next";
            }
            case "look_at":
                ScriptOps.applyLook(mc, ScriptOps.pos(this.eval.position(node.param("target"))), "REAL".equals(node.param("mode", "FAKE")));
                return "next";
            case "click_block":
                return ScriptOps.clickBlock(this, mc, node);
            case "use_item":
                return ScriptOps.useItem(this, mc, node);
            case "attack_entity":
                return ScriptOps.entityAction(this, mc, node, true);
            case "interact_entity":
                return ScriptOps.entityAction(this, mc, node, false);
            case "switch_slot":
                return ScriptOps.switchSlot(this, mc, node);
            case "equip_item":
                return ScriptOps.equipItem(this, mc, node);
            case "sneak":
            case "sprint":
            {
                final String mode = node.param("mode", "TOGGLE");
                final boolean current = "sneak".equals(node.type) ? player.isShiftKeyDown() : player.isSprinting();
                final boolean next = "ON".equals(mode) || ("TOGGLE".equals(mode) && !current);

                if ("sneak".equals(node.type))
                {
                    player.setShiftKeyDown(next);
                }
                else
                {
                    player.setSprinting(next);
                }

                return "next";
            }
            case "drop_item":
                ScriptOps.dropItem(this, mc, node);
                return "next";
            case "move_input":
            {
                final int ticks = this.eval.integer(node.param("ticks", "1"));
                this.op = new ScriptOps.MoveInputOp(this, ScriptOps.moveInput(mc, node.param("keys", "forward")), Math.max(1, ticks));
                return null;
            }
            case "stop_action":
                ScriptOps.stopAction(this, mc, node.param("what", "ALL"));
                return "next";
            case "path_to":
            {
                final ScriptPos target = this.eval.position(node.param("target"));

                if (target == null)
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.99b35cc60a"));
                }

                this.op = new ScriptOps.PathOp(this, target, this.eval.number(node.param("radius", "1")),
                        this.eval.integer(node.param("timeout", "0")));
                return null;
            }
            case "read_player":
            {
                final String field = node.param("field", "X");
                final String var = node.param("var", "value");
                this.vars.put(var, ScriptOps.playerField(mc, field));
                return "next";
            }
            case "open_container":
            {
                final ScriptPos target = this.eval.position(node.param("target"));

                if (target == null)
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.d8c2a009c0"));
                }

                this.op = new ScriptOps.OpenContainerOp(this, target, !"false".equals(node.param("invisible", "true")),
                        this.eval.integer(node.param("timeout", "100")));
                return null;
            }
            case "close_container":
                ScriptOps.closeContainer(mc);
                return "next";
            case "click_slot":
            {
                this.op = new ScriptOps.SlotClickOp(this, this.eval.integer(node.param("slot", "0")),
                        ScriptOps.button(node.param("button", "LEFT")), ScriptOps.clickType(node.param("type", "PICKUP")),
                        Math.max(0, this.eval.integer(node.param("wait", "2"))));
                return null;
            }
            case "drag_split":
            {
                this.op = new ScriptOps.DragSplitOp(this, ScriptOps.slotList(node.param("from")), ScriptOps.slotList(node.param("to")),
                        node.param("button", "LEFT"), Math.max(1, this.eval.integer(node.param("wait", "2"))));
                return null;
            }
            case "click_outside":
            {
                this.op = new ScriptOps.SlotClickOp(this, -999, ScriptOps.button(node.param("button", "LEFT")),
                        net.minecraft.world.inventory.ClickType.PICKUP, 1);
                return null;
            }
            case "move_slot_to_slot":
            {
                this.op = new ScriptOps.MoveSlotOp(this, this.eval.integer(node.param("from", "0")),
                        this.eval.integer(node.param("to", "0")), Math.max(1, this.eval.integer(node.param("count", "64"))));
                return null;
            }
            case "slot_put":
                this.op = new ScriptOps.SlotPutOp(this, this.eval.integer(node.param("slot", "0")), node.param("filter"),
                        Math.max(0, this.eval.integer(node.param("count", "1"))), node.param("gotVar").trim());
                return null;
            case "slot_take":
                this.op = new ScriptOps.SlotTakeOp(this, this.eval.integer(node.param("slot", "0")), node.param("filter"),
                        Math.max(0, this.eval.integer(node.param("count", "1"))), node.param("gotVar").trim());
                return null;
            case "read_slot":
                ScriptOps.readSlot(this, mc, node);
                return "next";
            case "read_container":
                ScriptOps.readContainer(this, mc, node);
                return "next";
            case "read_inventory":
                ScriptOps.readInventory(this, mc, node);
                return "next";
            case "inv_count":
                this.vars.put(node.param("var", "inv_count"), Double.valueOf(ScriptOps.inventoryCount(player, node.param("filter"))));
                return "next";
            case "inv_find":
                this.vars.put(node.param("var", "inv_slot"), Double.valueOf(ScriptOps.inventoryFind(player, node.param("filter"))));
                return "next";
            case "item_info":
                ScriptOps.itemInfo(this, mc, node);
                return "next";
            case "recipe_match":
            {
                this.op = new ScriptOps.CraftOp(this, "match", inferCraftGrid(node.param("inputs")), node.param("inputs"), 2,
                        node.param("resultVar", "recipe_result").trim());
                return null;
            }
            case "craft":
            {
                final String grid = node.param("grid", "2x2");
                this.op = new ScriptOps.CraftOp(this, "craft", grid, node.param("inputs"),
                        Math.max(1, this.eval.integer(node.param("wait", "2"))), "");
                return null;
            }
            case "stock_scan":
                this.op = new ScriptOps.StockScanOp(this, node.param("stock"), node.param("countVar").trim());
                return null;
            case "stock_count":
                this.op = new ScriptOps.StockCountOp(this, node.param("stock"), node.param("filter"), node.param("var", "stock_count"), null);
                return null;
            case "stock_has":
                this.op = new ScriptOps.StockCountOp(this, node.param("stock"), node.param("filter"), "",
                        Double.valueOf(this.eval.number(node.param("min", "1"))));
                return null;
            case "stock_take":
                this.op = new ScriptOps.StockTakeOp(this, node.param("stock"), node.param("filter"),
                        Math.max(0, this.eval.integer(node.param("count", "1"))), node.param("gotVar").trim());
                return null;
            case "stock_put":
                this.op = new ScriptOps.StockPutOp(this, node.param("stock"), node.param("filter"),
                        Math.max(0, this.eval.integer(node.param("count", "1"))), node.param("gotVar").trim());
                return null;
            case "stock_highlight":
            {
                final String stock = node.param("stock");
                final boolean on = !"false".equals(node.param("on", "true"));

                if (!on)
                {
                    ScriptRuntime.removeHighlights("stock:" + stock);
                    return "next";
                }

                final List<BlockPos> positions = this.stockPositions(stock);

                for (final BlockPos pos : positions)
                {
                    this.addHighlight(pos, 600, "stock:" + stock);
                }

                return "next";
            }
            case "find_blocks":
                ScriptOps.findBlocksNode(this, mc, node);
                return this.lastFindEmpty ? "empty" : "next";
            case "find_entities":
                ScriptOps.findEntitiesNode(this, mc, node);
                return this.lastFindEmpty ? "empty" : "next";
            case "read_block":
                ScriptOps.readBlock(this, mc, node);
                return "next";
            case "read_block_nbt":
                ScriptOps.readBlockNbt(this, mc, node);
                return "next";
            case "distance":
            {
                final ScriptPos pos = this.eval.position(node.param("pos"));

                if (pos == null || player == null)
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.50d09f235d"));
                }

                this.vars.put(node.param("var", "distance"), Double.valueOf(Math.sqrt(player.distanceToSqr(pos.x, pos.y, pos.z))));
                return "next";
            }
            case "can_see":
            {
                final ScriptPos pos = this.eval.position(node.param("pos"));

                if (pos == null)
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.ecc53a91eb"));
                }

                this.vars.put(node.param("var", "can_see"), Boolean.valueOf(ScriptOps.hasLineOfSight(mc, ScriptOps.pos(pos))));
                return "next";
            }
            case "read_world":
                ScriptOps.readWorld(this, mc, node);
                return "next";
            case "actionbar":
                ScriptRuntime.notice(this.evalText(node.param("text", "")));
                return "next";
            case "highlight_block":
            {
                final ScriptPos pos = this.eval.position(node.param("pos"));

                if (pos == null)
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.af6990beb4"));
                }

                this.addHighlight(new BlockPos(pos.blockX(), pos.blockY(), pos.blockZ()),
                        Math.max(1, this.eval.integer(node.param("ticks", "100"))), "script");
                return "next";
            }
            default:
                throw new ScriptFailure(ScriptUi.tr("xcore.script.text.23d5012621") + node.type);
        }
    }

    boolean lastFindEmpty;

    private static String inferCraftGrid(String inputs)
    {
        if (inputs == null)
        {
            return "2x2";
        }

        for (final String part : inputs.split("[;\\n]"))
        {
            final int eq = part.indexOf('=');

            if (eq > 0)
            {
                try
                {
                    final int slot = Integer.parseInt(part.substring(0, eq).trim());

                    if (slot >= 4)
                    {
                        return "3x3";
                    }
                }
                catch (NumberFormatException ignored)
                {

                }
            }
        }

        return "2x2";
    }

    private String evalText(String text)
    {
        try
        {
            return ScriptValues.text(this.eval.eval(text));
        }
        catch (RuntimeException error)
        {
            return text;
        }
    }

    List<BlockPos> stockPositions(String stockName)
    {
        List<BlockPos> positions = this.stockPositions.get(stockName);

        if (positions != null)
        {
            return positions;
        }

        final ScriptDef.Stock stock = this.def.stock(stockName);
        positions = stock == null || this.mc == null || this.mc.level == null || this.mc.player == null
                ? new ArrayList<BlockPos>() : ScriptOps.scanStock(this.mc, stock);
        this.stockPositions.put(stockName, positions);
        return positions;
    }

    double stockCount(String stockName, String filter)
    {
        final List<StockEntry> entries = this.stockSnapshot.get(stockName);

        if (entries == null)
        {
            return 0.0D;
        }

        int total = 0;

        for (final StockEntry entry : entries)
        {
            if (!entry.stack.isEmpty() && ScriptFilters.itemMatches(entry.stack, filter))
            {
                total += entry.stack.getCount();
            }
        }

        return total;
    }

    boolean stockIsEmpty(String stockName)
    {
        final List<StockEntry> entries = this.stockSnapshot.get(stockName);

        if (entries == null)
        {
            return true;
        }

        for (final StockEntry entry : entries)
        {
            if (!entry.stack.isEmpty())
            {
                return false;
            }
        }

        return true;
    }

    boolean stockIsFull(String stockName)
    {
        final List<StockEntry> entries = this.stockSnapshot.get(stockName);

        if (entries == null || entries.isEmpty())
        {
            return false;
        }

        for (final StockEntry entry : entries)
        {
            if (entry.stack.isEmpty() || entry.stack.getCount() < entry.stack.getMaxStackSize())
            {
                return false;
            }
        }

        return true;
    }

    int stockContainerCount(String stockName)
    {
        return this.stockPositions(stockName).size();
    }

    static final class LoopState
    {
        int remaining;
        List<?> list;
        int index;
    }

    static final class StockEntry
    {
        final ItemStack stack;
        final int containerIndex;
        final int slot;

        StockEntry(ItemStack stack, int containerIndex, int slot)
        {
            this.stack = stack;
            this.containerIndex = containerIndex;
            this.slot = slot;
        }
    }

    static final class HighlightMark
    {
        final BlockPos pos;
        int ticks;
        final String tag;

        HighlightMark(BlockPos pos, int ticks, String tag)
        {
            this.pos = pos;
            this.ticks = ticks;
            this.tag = tag == null ? "script" : tag;
        }
    }

    void addHighlight(BlockPos pos, int ticks, String tag)
    {
        if (pos == null)
        {
            return;
        }

        for (final HighlightMark mark : this.highlights)
        {
            if (mark.pos.equals(pos) && mark.tag.equals(tag))
            {
                mark.ticks = Math.max(mark.ticks, ticks);
                return;
            }
        }

        this.highlights.add(new HighlightMark(pos, ticks, tag));
    }

    void snapshotContainer(String stockName, AbstractContainerMenu menu, int containerIndex, int containerSlots)
    {
        List<StockEntry> entries = this.stockSnapshot.get(stockName);

        if (entries == null)
        {
            entries = new ArrayList<StockEntry>();
            this.stockSnapshot.put(stockName, entries);
        }

        entries.removeIf(e -> e.containerIndex == containerIndex);

        for (int i = 0; i < containerSlots && i < menu.slots.size(); i++)
        {
            final Slot slot = menu.slots.get(i);
            entries.add(new StockEntry(slot.getItem().copy(), containerIndex, i));
        }
    }
}
