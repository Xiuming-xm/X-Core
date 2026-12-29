package com.xiuming.xcore.client.script;

import java.util.ArrayList;
import java.util.List;

import com.xiuming.xcore.script.Expr;
import com.xiuming.xcore.script.ScriptDef;
import com.xiuming.xcore.script.ScriptPos;
import com.xiuming.xcore.script.ScriptValues;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ScriptEval implements Expr.Host
{
    private final ScriptSession session;
    private final java.util.Map<String, ScriptRecipes.Result> recipeCache = new java.util.HashMap<String, ScriptRecipes.Result>();

    public ScriptEval(ScriptSession session)
    {
        this.session = session;
    }

    public Object eval(String text)
    {
        return Expr.parse(text == null ? "" : text).eval(this);
    }

    public boolean condition(String text)
    {
        return ScriptValues.truthy(this.eval(text));
    }

    public double number(String text)
    {
        return ScriptValues.number(this.eval(text));
    }

    public int integer(String text)
    {
        return ScriptValues.integer(this.eval(text));
    }

    public String text(String text)
    {
        return ScriptValues.text(this.eval(text));
    }

    public ScriptPos position(String text)
    {
        final String raw = text == null ? "" : text.trim();

        if (raw.isEmpty())
        {
            return null;
        }

        if (raw.startsWith("machine:"))
        {
            return this.machinePos(raw.substring(8));
        }

        final ScriptPos literal = ScriptPos.parse(raw);

        if (literal != null)
        {
            return literal;
        }

        try
        {
            final Object value = this.eval(raw);

            if (value instanceof ScriptPos)
            {
                return (ScriptPos) value;
            }

            final ScriptPos parsed = ScriptPos.parse(ScriptValues.text(value));

            if (parsed != null)
            {
                return parsed;
            }
        }
        catch (RuntimeException error)
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.08fc271f2b") + raw + ScriptUi.tr("xcore.script.text.5170672444") + error.getMessage() + ScriptUi.tr("xcore.script.text.fa354ca634"));
        }

        return null;
    }

    public ScriptPos machinePos(String spec)
    {
        String machineName = spec;
        final int slash = spec.indexOf('/');

        if (slash >= 0)
        {
            machineName = spec.substring(0, slash);
        }

        final ScriptDef.Machine machine = this.session.def.machine(machineName.trim());

        if (machine == null)
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.ca20900845") + machineName);
        }

        return this.resolveMachineTarget(machine);
    }

    public ScriptPos resolveMachineTarget(ScriptDef.Machine machine)
    {
        final String target = machine.target == null ? "" : machine.target.trim();

        if (target.startsWith("find:"))
        {
            final Minecraft mc = this.session.mc;
            final List<BlockPos> found = ScriptOps.findBlocks(mc, mc.player.blockPosition(), 16, target.substring(5), 1, true);

            if (found.isEmpty())
            {
                throw new ScriptFailure(ScriptUi.tr("xcore.script.text.f72d9d34bc") + machine.name + ScriptUi.tr("xcore.script.text.fc937ae382") + target.substring(5));
            }

            return ScriptPos.block(found.get(0).getX(), found.get(0).getY(), found.get(0).getZ());
        }

        if (target.isEmpty())
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.f72d9d34bc") + machine.name + ScriptUi.tr("xcore.script.text.42720de080"));
        }

        final ScriptPos literal = ScriptPos.parse(target);

        if (literal != null)
        {
            return literal;
        }

        final Object value = this.eval(target);

        if (value instanceof ScriptPos)
        {
            return (ScriptPos) value;
        }

        final ScriptPos parsed = ScriptPos.parse(ScriptValues.text(value));

        if (parsed == null)
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.f72d9d34bc") + machine.name + ScriptUi.tr("xcore.script.text.81dbcfa3b2") + target);
        }

        return parsed;
    }

    @Override
    public Object variable(String name)
    {
        return this.session.vars.get(name);
    }

    @Override
    public Object call(String name, List<Object> args)
    {
        final Minecraft mc = this.session.mc;
        final LocalPlayer player = mc == null ? null : mc.player;
        final Level level = mc == null ? null : mc.level;

        if (player == null || level == null)
        {
            throw new Expr.ExprError(ScriptUi.tr("xcore.script.text.2a08173a84"));
        }

        switch (name)
        {
            case "pos":
                return ScriptPos.of(argNum(args, 0), argNum(args, 1), argNum(args, 2));
            case "dist":
            case "distance":
            {
                final ScriptPos p = argPos(args.get(0));
                return Double.valueOf(Math.sqrt(player.distanceToSqr(p.x, p.y, p.z)));
            }
            case "block":
                return ScriptFilters.blockId(level.getBlockState(argBlock(args.get(0))));
            case "block_prop":
            {
                final BlockState state = level.getBlockState(argBlock(args.get(0)));
                return ScriptOps.blockProperty(state, argStr(args, 1));
            }
            case "block_nbt":
                return ScriptOps.nbtPathText(ScriptOps.blockEntityTag(level, argBlock(args.get(0))), argStr(args, 1));
            case "block_matches":
                return Boolean.valueOf(ScriptFilters.blockMatches(level.getBlockState(argBlock(args.get(0))), argStr(args, 1)));
            case "player_x":
                return Double.valueOf(player.getX());
            case "player_y":
                return Double.valueOf(player.getY());
            case "player_z":
                return Double.valueOf(player.getZ());
            case "player_yaw":
                return Double.valueOf(player.getYRot());
            case "player_pitch":
                return Double.valueOf(player.getXRot());
            case "player_health":
                return Double.valueOf(player.getHealth());
            case "player_max_health":
                return Double.valueOf(player.getMaxHealth());
            case "player_food":
                return Double.valueOf(player.getFoodData().getFoodLevel());
            case "player_saturation":
                return Double.valueOf(player.getFoodData().getSaturationLevel());
            case "player_air":
                return Double.valueOf(player.getAirSupply());
            case "player_dimension":
                return level.dimension().identifier().toString();
            case "player_gamemode":
                return player.isCreative() ? "creative" : player.isSpectator() ? "spectator" : "survival";
            case "player_on_ground":
                return Boolean.valueOf(player.onGround());
            case "player_in_water":
                return Boolean.valueOf(player.isInWater());
            case "player_sneaking":
                return Boolean.valueOf(player.isShiftKeyDown());
            case "player_sprinting":
                return Boolean.valueOf(player.isSprinting());
            case "screen_open":
                return Boolean.valueOf(mc.screen != null);
            case "player_held":
                return ScriptFilters.itemId(player.getMainHandItem());
            case "player_offhand":
                return ScriptFilters.itemId(player.getOffhandItem());
            case "player_vel_x":
                return Double.valueOf(player.getDeltaMovement().x);
            case "player_vel_y":
                return Double.valueOf(player.getDeltaMovement().y);
            case "player_vel_z":
                return Double.valueOf(player.getDeltaMovement().z);
            case "player_xp":
                return Double.valueOf(player.experienceLevel);
            case "selected_slot":
                return Double.valueOf(ScriptOps.selectedSlot(player));
            case "held":
                return ScriptFilters.itemId(player.getMainHandItem());
            case "offhand":
                return ScriptFilters.itemId(player.getOffhandItem());
            case "inv_count":
                return Double.valueOf(ScriptOps.inventoryCount(player, argStr(args, 0)));
            case "inv_has":
                return Boolean.valueOf(ScriptOps.inventoryCount(player, argStr(args, 0)) > 0);
            case "inv_slot":
            {
                final int i = (int) argNum(args, 0);
                return i < 0 || i > 35 ? "" : ScriptFilters.itemId(player.getInventory().getItem(i));
            }
            case "inv_slot_count":
            {
                final int i = (int) argNum(args, 0);
                return i < 0 || i > 35 ? Double.valueOf(0.0D) : Double.valueOf(player.getInventory().getItem(i).getCount());
            }
            case "inv_slot_nbt":
            {
                final int i = (int) argNum(args, 0);
                return i < 0 || i > 35 ? "" : ScriptOps.nbtPathText(ScriptFilters.stackTag(player.getInventory().getItem(i)), argStr(args, 1));
            }
            case "offhand_matches":
                return Boolean.valueOf(ScriptFilters.itemMatches(player.getOffhandItem(), argStr(args, 0)));
            case "held_matches":
                return Boolean.valueOf(ScriptFilters.itemMatches(player.getMainHandItem(), argStr(args, 0)));
            case "inv_slot_info":
            {
                final int i = (int) argNum(args, 0);
                return i < 0 || i > 35 ? "" : ScriptOps.itemInfoValue(player.getInventory().getItem(i), argStr(args, 1));
            }
            case "inv_menu_slot":
            {
                final int i = (int) argNum(args, 0);

                if (i < 0 || i > 35)
                {
                    return Double.valueOf(-1.0D);
                }

                final AbstractContainerMenu menu = player.containerMenu;

                for (int s = 0; s < menu.slots.size(); s++)
                {
                    final Slot slot = menu.slots.get(s);

                    if (slot.container == player.getInventory() && slot.getContainerSlot() == i)
                    {
                        return Double.valueOf(s);
                    }
                }

                return Double.valueOf(-1.0D);
            }
            case "recipe_fluid_amount":
            case "recipe_fluid_id":
            {
                final String recipeType = argStr(args, 0);
                final String itemId = argStr(args, 1);
                final String cacheKey = recipeType + "|" + itemId;
                ScriptRecipes.Result result = this.recipeCache.get(cacheKey);

                if (result == null)
                {
                    result = ScriptRecipes.lookup(mc, recipeType, itemId);
                    this.recipeCache.put(cacheKey, result);
                }

                return "recipe_fluid_amount".equals(name) ? Double.valueOf(result.amount) : result.fluidId;
            }
            case "inv_find":
                return Double.valueOf(ScriptOps.inventoryFind(player, argStr(args, 0)));
            case "container_open":
                return Boolean.valueOf(player.containerMenu != player.inventoryMenu);
            case "container_slots":
                return Double.valueOf(ScriptOps.containerSlots(player.containerMenu));
            case "slot":
                return ScriptFilters.itemId(ScriptOps.menuStack(player.containerMenu, (int) argNum(args, 0)));
            case "slot_count":
                return Double.valueOf(ScriptOps.menuStack(player.containerMenu, (int) argNum(args, 0)).getCount());
            case "slot_nbt":
                return ScriptOps.nbtPathText(ScriptFilters.stackTag(ScriptOps.menuStack(player.containerMenu, (int) argNum(args, 0))), argStr(args, 1));
            case "container_count":
                return Double.valueOf(ScriptOps.containerCount(player.containerMenu, argStr(args, 0)));
            case "container_has":
                return Boolean.valueOf(ScriptOps.containerCount(player.containerMenu, argStr(args, 0)) > 0);
            case "container_empty":
                return Boolean.valueOf(ScriptOps.containerIsEmpty(player.containerMenu));
            case "container_full":
                return Boolean.valueOf(ScriptOps.containerIsFull(player.containerMenu));
            case "stock_count":
                return Double.valueOf(this.session.stockCount(argStr(args, 0), argStr(args, 1)));
            case "stock_has":
                return Boolean.valueOf(this.session.stockCount(argStr(args, 0), argStr(args, 1)) > 0);
            case "stock_empty":
                return Boolean.valueOf(this.session.stockIsEmpty(argStr(args, 0)));
            case "stock_full":
                return Boolean.valueOf(this.session.stockIsFull(argStr(args, 0)));
            case "stock_containers":
                return Double.valueOf(this.session.stockContainerCount(argStr(args, 0)));
            case "entity_exists":
                return Boolean.valueOf(ScriptOps.findEntities(mc, argStr(args, 0), argNum(args, 1)).size() > 0);
            case "entity_count":
                return Double.valueOf(ScriptOps.findEntities(mc, argStr(args, 0), argNum(args, 1)).size());
            case "entity_near_dist":
            {
                final List<Entity> found = ScriptOps.findEntities(mc, argStr(args, 0), argNum(args, 1));
                return found.isEmpty() ? Double.valueOf(-1.0D) : Double.valueOf(player.distanceTo(found.get(0)));
            }
            case "can_see":
                return Boolean.valueOf(ScriptOps.hasLineOfSight(mc, ScriptOps.pos(argPos(args.get(0)))));
            case "can_reach":
                return Boolean.valueOf(ScriptOps.withinReach(mc, ScriptOps.pos(argPos(args.get(0)))));
            case "world_time":
                return Double.valueOf(level.getDayTime() % 24000L);
            case "world_day_time":
                return Double.valueOf(level.getDayTime());
            case "world_day":
                return Double.valueOf(level.getDayTime() / 24000L);
            case "world_raining":
                return Boolean.valueOf(level.isRaining());
            case "world_thundering":
                return Boolean.valueOf(level.isThundering());
            case "world_biome":
            {
                final BlockPos pos = player.blockPosition();
                return level.getBiome(pos).unwrapKey().map(key -> key.identifier().toString()).orElse("");
            }
            case "world_dimension":
                return level.dimension().identifier().toString();
            case "list_size":
            {
                final Object value = args.get(0);
                return Double.valueOf(value instanceof List ? ((List<?>) value).size() : 0);
            }
            case "list_get":
            {
                final Object value = args.get(0);
                final int i = (int) argNum(args, 1);
                return value instanceof List && i >= 0 && i < ((List<?>) value).size() ? ((List<?>) value).get(i) : null;
            }
            case "list_contains":
            {
                final Object value = args.get(0);
                final Object wanted = args.size() > 1 ? args.get(1) : null;

                if (value instanceof List)
                {
                    for (final Object item : (List<?>) value)
                    {
                        if (ScriptValues.equal(item, wanted))
                        {
                            return Boolean.TRUE;
                        }
                    }
                }

                return Boolean.FALSE;
            }
            case "machine_pos":
                return this.machinePos(argStr(args, 0));
            default:
                throw new Expr.ExprError(ScriptUi.tr("xcore.script.text.0fbc46910b") + name);
        }
    }

    private static double argNum(List<Object> args, int index)
    {
        return ScriptValues.number(index < args.size() ? args.get(index) : null);
    }

    private static String argStr(List<Object> args, int index)
    {
        return ScriptValues.text(index < args.size() ? args.get(index) : null);
    }

    private static ScriptPos argPos(Object value)
    {
        if (value instanceof ScriptPos)
        {
            return (ScriptPos) value;
        }

        final ScriptPos parsed = ScriptPos.parse(ScriptValues.text(value));

        if (parsed == null)
        {
            throw new Expr.ExprError(ScriptUi.tr("xcore.script.text.d4d2f07f7a") + ScriptValues.text(value));
        }

        return parsed;
    }

    private static BlockPos argBlock(Object value)
    {
        final ScriptPos pos = argPos(value);
        return new BlockPos(pos.blockX(), pos.blockY(), pos.blockZ());
    }
}
