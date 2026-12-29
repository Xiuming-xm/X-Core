package com.xiuming.xcore.client.script;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.xiuming.xcore.path.MinecraftMoveSimulation;
import com.xiuming.xcore.path.MinecraftPathDriver;
import com.xiuming.xcore.path.MoveInput;
import com.xiuming.xcore.path.LongPathFollower;
import com.xiuming.xcore.path.PreciseGoal;
import com.xiuming.xcore.path.PreciseGoalInWaterNear;
import com.xiuming.xcore.path.PreciseGoalNear;
import com.xiuming.xcore.path.PreciseGoalStandingNear;
import com.xiuming.xcore.path.PrecisePathSettings;
import com.xiuming.xcore.script.ScriptDef;
import com.xiuming.xcore.script.ScriptPos;
import com.xiuming.xcore.script.ScriptRot;
import com.xiuming.xcore.script.ScriptValues;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class ScriptOps
{
    private ScriptOps()
    {
    }

    public static Vec3 pos(ScriptPos pos)
    {
        return pos == null ? null : new Vec3(pos.x, pos.y, pos.z);
    }

    public static BlockPos blockPos(ScriptPos pos)
    {
        return new BlockPos(pos.blockX(), pos.blockY(), pos.blockZ());
    }

    public static String blockProperty(BlockState state, String name)
    {
        if (state == null || name == null || name.trim().isEmpty())
        {
            return "";
        }

        final Property<?> property = state.getBlock().getStateDefinition().getProperty(name.trim());
        return property == null ? "" : String.valueOf(state.getValue(property));
    }

    public static int facingSteps(BlockState state)
    {
        if (state == null)
        {
            return 0;
        }

        Property<?> property = state.getBlock().getStateDefinition().getProperty("facing");

        if (property == null)
        {
            property = state.getBlock().getStateDefinition().getProperty("axis");
        }

        if (property == null)
        {
            return 0;
        }

        return ScriptRot.steps(String.valueOf(state.getValue(property)));
    }

    public static CompoundTag blockEntityTag(Level level, BlockPos pos)
    {
        if (level == null || pos == null || !level.isLoaded(pos))
        {
            return null;
        }

        final BlockEntity entity = level.getBlockEntity(pos);
        return entity == null ? null : entity.saveWithFullMetadata(level.registryAccess());
    }

    public static String nbtPathText(CompoundTag root, String path)
    {
        if (root == null || path == null || path.trim().isEmpty())
        {
            return "";
        }

        Tag current = root;

        for (final String rawPart : path.trim().split("\\."))
        {
            String part = rawPart;
            int index = -1;
            final int bracket = rawPart.indexOf('[');

            if (bracket >= 0 && rawPart.endsWith("]"))
            {
                part = rawPart.substring(0, bracket);
                try
                {
                    index = Integer.parseInt(rawPart.substring(bracket + 1, rawPart.length() - 1).trim());
                }
                catch (NumberFormatException error)
                {
                    return "";
                }
            }

            if (!part.isEmpty())
            {
                if (!(current instanceof CompoundTag))
                {
                    return "";
                }

                current = ((CompoundTag) current).get(part);
            }

            if (current == null)
            {
                return "";
            }

            if (index >= 0)
            {
                if (!(current instanceof ListTag))
                {
                    return "";
                }

                final ListTag list = (ListTag) current;

                if (index >= list.size())
                {
                    return "";
                }

                current = list.get(index);
            }
        }

        if (current instanceof NumericTag)
        {
            return ((NumericTag) current).getAsNumber().toString();
        }

        if (current instanceof StringTag)
        {
            return ((StringTag) current).getAsString();
        }

        return current.toString();
    }

    public static boolean withinReach(Minecraft mc, Vec3 target)
    {
        if (mc == null || mc.player == null || target == null)
        {
            return false;
        }

        final LocalPlayer player = mc.player;
        final double reach = player.isCreative() ? 5.0D : 4.5D;
        final Vec3 eye = player.getEyePosition();
        return eye.distanceTo(target) <= reach + 0.01D;
    }

    public static boolean hasLineOfSight(Minecraft mc, Vec3 target)
    {
        if (mc == null || mc.player == null || mc.level == null || target == null)
        {
            return false;
        }

        final Vec3 eye = mc.player.getEyePosition();

        if (eye.distanceToSqr(target) < 0.25D)
        {
            return true;
        }

        final BlockHitResult hit = mc.level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mc.player));

        if (hit.getType() == HitResult.Type.MISS)
        {
            return true;
        }

        return hit.getBlockPos().equals(new BlockPos((int) Math.floor(target.x), (int) Math.floor(target.y), (int) Math.floor(target.z)));
    }

    public static float[] lookAngles(Vec3 from, Vec3 to)
    {
        final double dx = to.x - from.x;
        final double dy = to.y - from.y;
        final double dz = to.z - from.z;
        final double horizontal = Math.sqrt(dx * dx + dz * dz);
        final float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
        final float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[] {yaw, pitch};
    }

    public static void applyLook(Minecraft mc, Vec3 target, boolean real)
    {
        if (mc == null || mc.player == null || target == null)
        {
            return;
        }

        final LocalPlayer player = mc.player;
        final float[] angles = lookAngles(player.getEyePosition(), target);

        if (real)
        {
            player.setYRot(angles[0]);
            player.setXRot(angles[1]);
            player.setYHeadRot(angles[0]);
        }
        else if (player.connection != null)
        {
            player.connection.send(new ServerboundMovePlayerPacket.Rot(angles[0], angles[1], player.onGround()));
        }
    }

    public static void suppressContainerScreen(Minecraft mc)
    {
        if (mc == null || mc.player == null)
        {
            return;
        }

        if (mc.screen instanceof AbstractContainerScreen && ((AbstractContainerScreen<?>) mc.screen).getMenu() == mc.player.containerMenu)
        {
            mc.screen = null;
        }
    }

    public static void closeContainer(Minecraft mc)
    {
        if (mc == null || mc.player == null)
        {
            return;
        }

        final LocalPlayer player = mc.player;

        if (player.containerMenu == null || player.containerMenu == player.inventoryMenu)
        {
            return;
        }

        final int id = player.containerMenu.containerId;

        if (player.connection != null)
        {
            player.connection.send(new ServerboundContainerClosePacket(id));
        }

        final boolean ourScreen = mc.screen instanceof AbstractContainerScreen
                && ((AbstractContainerScreen<?>) mc.screen).getMenu() == player.containerMenu;
        player.containerMenu = player.inventoryMenu;

        if (ourScreen)
        {
            mc.screen = null;
        }
    }

    public static int containerSlots(AbstractContainerMenu menu)
    {
        return menu == null ? 0 : Math.max(0, menu.slots.size() - 36);
    }

    public static ItemStack menuStack(AbstractContainerMenu menu, int slot)
    {
        if (menu == null || slot < 0 || slot >= menu.slots.size())
        {
            return ItemStack.EMPTY;
        }

        return menu.slots.get(slot).getItem();
    }

    public static int containerCount(AbstractContainerMenu menu, String filter)
    {
        final int slots = containerSlots(menu);
        int total = 0;

        for (int i = 0; i < slots; i++)
        {
            final ItemStack stack = menu.slots.get(i).getItem();

            if (!stack.isEmpty() && matches(stack, filter))
            {
                total += stack.getCount();
            }
        }

        return total;
    }

    public static boolean containerIsEmpty(AbstractContainerMenu menu)
    {
        final int slots = containerSlots(menu);

        for (int i = 0; i < slots; i++)
        {
            if (!menu.slots.get(i).getItem().isEmpty())
            {
                return false;
            }
        }

        return true;
    }

    public static boolean containerIsFull(AbstractContainerMenu menu)
    {
        final int slots = containerSlots(menu);

        if (slots == 0)
        {
            return false;
        }

        for (int i = 0; i < slots; i++)
        {
            final ItemStack stack = menu.slots.get(i).getItem();

            if (stack.isEmpty() || stack.getCount() < stack.getMaxStackSize())
            {
                return false;
            }
        }

        return true;
    }

    public static boolean matches(ItemStack stack, String filter)
    {
        if (stack == null || stack.isEmpty())
        {
            return false;
        }

        return filter == null || filter.trim().isEmpty() || ScriptFilters.itemMatches(stack, filter);
    }

    public static int inventoryCount(LocalPlayer player, String filter)
    {
        int total = 0;

        for (int i = 0; i < 36; i++)
        {
            final ItemStack stack = player.getInventory().getItem(i);

            if (!stack.isEmpty() && matches(stack, filter))
            {
                total += stack.getCount();
            }
        }

        return total;
    }

    public static int inventoryFind(LocalPlayer player, String filter)
    {
        for (int i = 0; i < 36; i++)
        {
            final ItemStack stack = player.getInventory().getItem(i);

            if (!stack.isEmpty() && matches(stack, filter))
            {
                return i;
            }
        }

        return -1;
    }

    public static int selectedSlot(LocalPlayer player)
    {
        return player.getInventory().selected;
    }

    public static void selectSlot(LocalPlayer player, int slot)
    {
        player.getInventory().selected = Math.max(0, Math.min(8, slot));
    }

    public static int emptyHotbarSlot(LocalPlayer player)
    {
        for (int i = 0; i < 9; i++)
        {
            if (player.getInventory().getItem(i).isEmpty())
            {
                return i;
            }
        }

        return -1;
    }

    public static void prepareEmptyHand(LocalPlayer player)
    {
        if (!player.getMainHandItem().isEmpty())
        {
            final int empty = emptyHotbarSlot(player);

            if (empty >= 0)
            {
                selectSlot(player, empty);
            }
        }
    }

    public static MoveInput moveInput(Minecraft mc, String keys)
    {
        boolean forward = false;
        boolean back = false;
        boolean left = false;
        boolean right = false;
        boolean jump = false;
        boolean sneak = false;
        boolean sprint = false;

        if (keys != null)
        {
            for (final String part : keys.split(";"))
            {
                switch (part.trim().toLowerCase(Locale.ROOT))
                {
                    case "forward":
                    case "w":
                        forward = true;
                        break;
                    case "back":
                    case "s":
                        back = true;
                        break;
                    case "left":
                    case "a":
                        left = true;
                        break;
                    case "right":
                    case "d":
                        right = true;
                        break;
                    case "jump":
                        jump = true;
                        break;
                    case "sneak":
                    case "shift":
                        sneak = true;
                        break;
                    case "sprint":
                        sprint = true;
                        break;
                    default:
                        break;
                }
            }
        }

        final float forwardValue = forward && !back ? 1.0F : back && !forward ? -1.0F : 0.0F;
        final float strafeValue = left && !right ? 1.0F : right && !left ? -1.0F : 0.0F;
        final float yaw = mc != null && mc.player != null ? mc.player.getYRot() : 0.0F;
        return new MoveInput(yaw, 0.0F, forwardValue, strafeValue, jump, sneak, sprint);
    }

    public static String clickBlock(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final LocalPlayer player = mc.player;
        ScriptDef.Point machinePoint = null;
        final String targetText = node.param("target").trim();
        ScriptPos target;

        if (targetText.startsWith("machine:") && targetText.indexOf('/') > 0)
        {
            final String spec = targetText.substring(8);
            final int slash = spec.indexOf('/');
            final ScriptDef.Machine machine = session.def.machine(spec.substring(0, slash).trim());

            if (machine == null)
            {
                throw new ScriptFailure(ScriptUi.tr("xcore.script.text.ca20900845") + spec.substring(0, slash));
            }

            target = session.eval.resolveMachineTarget(machine);
            final String pointName = spec.substring(slash + 1).trim();

            for (final ScriptDef.Point point : machine.points)
            {
                if (point.name.equals(pointName))
                {
                    machinePoint = point;
                    break;
                }
            }

            if (machinePoint == null)
            {
                throw new ScriptFailure(ScriptUi.tr("xcore.script.text.f72d9d34bc") + machine.name + ScriptUi.tr("xcore.script.text.06133696ed") + pointName);
            }
        }
        else
        {
            target = session.eval.position(targetText);
        }

        if (target == null)
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.576ff37b09"));
        }

        final BlockPos pos = blockPos(target);
        String faceName = node.param("face", "AUTO");
        double px = 0.5D;
        double py = 1.0D;
        double pz = 0.5D;
        boolean hasPoint = false;

        if (machinePoint != null)
        {
            faceName = machinePoint.face;
            px = machinePoint.x;
            py = machinePoint.y;
            pz = machinePoint.z;
            hasPoint = true;
        }
        else if (!node.param("point").trim().isEmpty())
        {
            final ScriptPos point = session.eval.position(node.param("point"));

            if (point == null)
            {
                throw new ScriptFailure(ScriptUi.tr("xcore.script.text.7136a967ef") + node.param("point"));
            }

            px = point.x;
            py = point.y;
            pz = point.z;
            hasPoint = true;
        }

        if ("AUTO".equalsIgnoreCase(faceName))
        {
            faceName = hasPoint ? guessFace(px, py, pz) : "UP";
        }

        Direction dir = direction(faceName);

        if (dir == null)
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.f3bc3957c2") + faceName);
        }

        String rot = node.param("rot", "AUTO");

        if (machinePoint != null)
        {
            rot = node.param("rot", "AUTO");
        }

        if (!"NONE".equalsIgnoreCase(rot))
        {
            final int steps = facingSteps(mc.level.getBlockState(pos));

            if (steps != 0)
            {
                faceName = ScriptRot.rotateFace(faceName, steps);
                dir = direction(faceName);
                final double[] rotated = ScriptRot.rotatePoint(px, py, pz, steps);
                px = rotated[0];
                py = rotated[1];
                pz = rotated[2];
            }
        }

        if (!hasPoint || machinePoint == null && node.param("point").trim().isEmpty())
        {

            final double[] center = faceCenter(dir);
            px = center[0];
            py = center[1];
            pz = center[2];
        }

        final Vec3 hit = new Vec3(pos.getX() + px, pos.getY() + py, pos.getZ() + pz);

        if (!withinReach(mc, hit))
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.df2e6eca51") + pos.toShortString());
        }

        if (!hasLineOfSight(mc, hit))
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.4c42e5a143") + pos.toShortString());
        }

        applyLook(mc, hit, "REAL".equalsIgnoreCase(node.param("mode", "FAKE")));
        final boolean sneak = !"false".equalsIgnoreCase(node.param("sneak", "false"));
        final boolean prevShift = player.isShiftKeyDown();

        if (sneak)
        {
            player.setShiftKeyDown(true);
        }

        final String button = node.param("button", "RIGHT").toUpperCase(Locale.ROOT);
        final int hold = Math.max(0, session.eval.integer(node.param("hold", "0")));
        final BlockHitResult hitResult = new BlockHitResult(hit, dir, pos, false);

        if ("MIDDLE".equals(button))
        {
            final BlockState pickedState = mc.level.getBlockState(pos);
            final ItemStack picked = pickedState.getBlock().getCloneItemStack(mc.level, pos, pickedState);

            if (picked.isEmpty())
            {
                if (sneak)
                {
                    player.setShiftKeyDown(prevShift);
                }

                throw new ScriptFailure(ScriptUi.tr("xcore.script.msg.pick_empty"));
            }

            final net.minecraft.world.entity.player.Inventory pickedInventory = player.getInventory();

            if (player.getAbilities().instabuild)
            {
                pickedInventory.setPickedItem(picked);
                mc.gameMode.handleCreativeModeItemAdd(player.getItemInHand(InteractionHand.MAIN_HAND),
                        36 + pickedInventory.selected);
            }
            else
            {
                final int pickedSlot = pickedInventory.findSlotMatchingItem(picked);

                if (pickedSlot >= 0)
                {
                    if (pickedSlot < 9)
                    {
                        pickedInventory.selected = pickedSlot;
                    }
                    else
                    {
                        mc.gameMode.handlePickItem(pickedSlot);
                    }
                }
            }

            if (sneak)
            {
                player.setShiftKeyDown(prevShift);
            }

            return "next";
        }

        final boolean left = "LEFT".equals(button);

        if (left)
        {
            final BlockPos clickPos = pos;
            final Direction clickDir = dir;
            mc.gameMode.startDestroyBlock(clickPos, clickDir);
            session.op = new TickOp(session, Math.max(1, hold), m -> m.gameMode.startDestroyBlock(clickPos, clickDir), m ->
            {
                m.gameMode.stopDestroyBlock();

                if (sneak)
                {
                    m.player.setShiftKeyDown(prevShift);
                }
            }, "next");
            return null;
        }

        if (hold <= 0)
        {
            mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hitResult);

            if (sneak)
            {
                player.setShiftKeyDown(prevShift);
            }

            return "next";
        }

        session.op = new TickOp(session, hold, m -> m.gameMode.useItemOn(m.player, InteractionHand.MAIN_HAND, hitResult), m ->
        {
            if (sneak)
            {
                m.player.setShiftKeyDown(prevShift);
            }
        }, "next");
        return null;
    }

    private static double[] faceCenter(Direction dir)
    {
        switch (dir)
        {
            case UP:
                return new double[] {0.5D, 1.0D, 0.5D};
            case DOWN:
                return new double[] {0.5D, 0.0D, 0.5D};
            case NORTH:
                return new double[] {0.5D, 0.5D, 0.0D};
            case SOUTH:
                return new double[] {0.5D, 0.5D, 1.0D};
            case EAST:
                return new double[] {1.0D, 0.5D, 0.5D};
            case WEST:
            default:
                return new double[] {0.0D, 0.5D, 0.5D};
        }
    }

    private static String guessFace(double x, double y, double z)
    {
        if (y >= 0.999D)
        {
            return "UP";
        }

        if (y <= 0.001D)
        {
            return "DOWN";
        }

        if (z <= 0.001D)
        {
            return "NORTH";
        }

        if (z >= 0.999D)
        {
            return "SOUTH";
        }

        if (x <= 0.001D)
        {
            return "WEST";
        }

        if (x >= 0.999D)
        {
            return "EAST";
        }

        return "UP";
    }

    public static Direction direction(String name)
    {
        if (name == null)
        {
            return null;
        }

        try
        {
            return Direction.valueOf(name.trim().toUpperCase(Locale.ROOT));
        }
        catch (IllegalArgumentException error)
        {
            return null;
        }
    }

    public static String useItem(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final LocalPlayer player = mc.player;
        final String targetText = node.param("target").trim();
        final boolean sneak = !"false".equalsIgnoreCase(node.param("sneak", "false"));
        final boolean prevShift = player.isShiftKeyDown();
        final int hold = Math.max(0, session.eval.integer(node.param("hold", "0")));

        if (sneak)
        {
            player.setShiftKeyDown(true);
        }

        if (targetText.isEmpty())
        {
            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);

            if (hold > 0)
            {
                session.op = new TickOp(session, hold, m ->
                {
                }, m ->
                {
                    m.player.stopUsingItem();

                    if (sneak)
                    {
                        m.player.setShiftKeyDown(prevShift);
                    }
                }, "next");
                return null;
            }

            if (sneak)
            {
                player.setShiftKeyDown(prevShift);
            }

            return "next";
        }

        final ScriptPos target = session.eval.position(targetText);
        final BlockPos pos = blockPos(target);
        final Vec3 hit = new Vec3(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);

        if (!withinReach(mc, hit))
        {
            if (sneak)
            {
                player.setShiftKeyDown(prevShift);
            }

            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.c070419a11") + pos.toShortString());
        }

        applyLook(mc, hit, "REAL".equalsIgnoreCase(node.param("mode", "FAKE")));
        final BlockHitResult hitResult = new BlockHitResult(hit, Direction.UP, pos, false);

        if (hold <= 0)
        {
            mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hitResult);

            if (sneak)
            {
                player.setShiftKeyDown(prevShift);
            }

            return "next";
        }

        session.op = new TickOp(session, hold, m -> m.gameMode.useItemOn(m.player, InteractionHand.MAIN_HAND, hitResult), m ->
        {
            if (sneak)
            {
                m.player.setShiftKeyDown(prevShift);
            }
        }, "next");
        return null;
    }

    public static String entityAction(ScriptSession session, Minecraft mc, ScriptDef.Node node, boolean attack)
    {
        String selector = node.param("selector").trim();

        if (selector.startsWith("$"))
        {
            selector = session.eval.text(selector);
        }

        final List<Entity> found = findEntities(mc, selector, 8.0D);
        final List<Entity> sorted = new ArrayList<Entity>(found);
        final LocalPlayer player = mc.player;
        sorted.sort(Comparator.comparingDouble(e -> player.distanceToSqr(e)));

        if (sorted.isEmpty())
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.35dad63923") + selector);
        }

        final Entity entity = sorted.get(0);
        final Vec3 aim = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);

        if (player.getEyePosition().distanceTo(aim) > (player.isCreative() ? 5.0D : 4.5D) + 0.5D)
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.32df02ce18") + entity.getName().getString());
        }

        applyLook(mc, aim, "REAL".equalsIgnoreCase(node.param("mode", "FAKE")));
        final int hold = Math.max(0, session.eval.integer(node.param("hold", "0")));
        final Runnable action = () ->
        {
            if (attack)
            {
                mc.gameMode.attack(player, entity);
            }
            else
            {
                mc.gameMode.interact(player, entity, InteractionHand.MAIN_HAND);
            }
        };

        if (hold <= 0)
        {
            action.run();
            return "next";
        }

        session.op = new TickOp(session, hold, m -> action.run(), m ->
        {
        }, "next");
        return null;
    }

    public static String equipItem(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final LocalPlayer player = mc.player;

        if (player == null)
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.msg.equip_container"));
        }

        if (player.containerMenu != player.inventoryMenu)
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.msg.equip_container"));
        }

        if (!player.containerMenu.getCarried().isEmpty())
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.msg.cursor_busy"));
        }

        final String filter = node.param("filter", "").trim();

        if (filter.isEmpty())
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.msg.equip_missing") + filter);
        }

        final boolean offhand = "OFFHAND".equalsIgnoreCase(node.param("where", "HOTBAR"));
        final ItemStack current = offhand ? player.getOffhandItem() : player.getInventory().getItem(selectedSlot(player));

        if (matches(current, filter))
        {
            return "next";
        }

        final int source = inventoryFind(player, filter);

        if (source < 0 || source > 35)
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.msg.equip_missing") + filter);
        }

        final int button = offhand ? 40 : selectedSlot(player);
        final int sourceMenuSlot = source < 9 ? 36 + source : source;

        mc.gameMode.handleInventoryMouseClick(player.containerMenu.containerId, sourceMenuSlot, button, ClickType.SWAP, player);

        session.op = new TickOp(session, 4, m ->
        {
        }, m ->
        {
            final LocalPlayer p = m.player;
            final ItemStack now = offhand ? p.getOffhandItem() : p.getInventory().getItem(selectedSlot(p));

            if (!matches(now, filter))
            {
                throw new ScriptFailure(ScriptUi.tr("xcore.script.msg.equip_failed") + filter);
            }
        }, "next");
        return null;
    }

    public static String switchSlot(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final LocalPlayer player = mc.player;
        final String slotText = node.param("slot").trim();
        final String filter = node.param("filter").trim();
        int slot = -1;

        if (!slotText.isEmpty())
        {
            slot = session.eval.integer(slotText);
        }
        else if (!filter.isEmpty())
        {
            for (int i = 0; i < 9; i++)
            {
                if (matches(player.getInventory().getItem(i), filter))
                {
                    slot = i;
                    break;
                }
            }

            if (slot < 0)
            {
                throw new ScriptFailure(ScriptUi.tr("xcore.script.text.ba7afbe8b8") + filter);
            }
        }

        if (slot < 0 || slot > 8)
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.e457b52795") + slot);
        }

        selectSlot(player, slot);
        return "next";
    }

    public static void dropItem(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final LocalPlayer player = mc.player;

        if ("CURSOR".equalsIgnoreCase(node.param("what", "HOTBAR")))
        {
            mc.gameMode.handleInventoryMouseClick(player.containerMenu.containerId, -999, 0, ClickType.PICKUP, player);
            return;
        }

        if (player.connection != null)
        {
            player.connection.send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.DROP_ITEM,
                    BlockPos.ZERO, Direction.DOWN));
        }
    }

    public static void stopAction(ScriptSession session, Minecraft mc, String what)
    {
        final String w = what == null ? "ALL" : what.toUpperCase(Locale.ROOT);

        if ("USE".equals(w) || "ALL".equals(w))
        {
            mc.gameMode.stopDestroyBlock();

            if (mc.player != null)
            {
                mc.player.stopUsingItem();
            }
        }

        if ("PATH".equals(w) || "INPUT".equals(w) || "ALL".equals(w))
        {
            ScriptRuntime.releaseInput(mc);
        }
    }

    public static Object playerField(Minecraft mc, String field)
    {
        final LocalPlayer player = mc.player;

        switch (field == null ? "X" : field.toUpperCase(Locale.ROOT))
        {
            case "Y":
                return Double.valueOf(player.getY());
            case "Z":
                return Double.valueOf(player.getZ());
            case "YAW":
                return Double.valueOf(player.getYRot());
            case "PITCH":
                return Double.valueOf(player.getXRot());
            case "HEALTH":
                return Double.valueOf(player.getHealth());
            case "FOOD":
                return Double.valueOf(player.getFoodData().getFoodLevel());
            case "SATURATION":
                return Double.valueOf(player.getFoodData().getSaturationLevel());
            case "AIR":
                return Double.valueOf(player.getAirSupply());
            case "ON_GROUND":
                return Boolean.valueOf(player.onGround());
            case "IN_WATER":
                return Boolean.valueOf(player.isInWater());
            case "DIMENSION":
                return mc.level.dimension().location().toString();
            case "GAMEMODE":
                return player.isCreative() ? "creative" : player.isSpectator() ? "spectator" : "survival";
            case "HELD":
                return ScriptFilters.itemId(player.getMainHandItem());
            case "OFFHAND":
                return ScriptFilters.itemId(player.getOffhandItem());
            case "EYE_X":
                return Double.valueOf(player.getEyePosition().x);
            case "EYE_Y":
                return Double.valueOf(player.getEyePosition().y);
            case "EYE_Z":
                return Double.valueOf(player.getEyePosition().z);
            case "VELOCITY_X":
                return Double.valueOf(player.getDeltaMovement().x);
            case "VELOCITY_Y":
                return Double.valueOf(player.getDeltaMovement().y);
            case "VELOCITY_Z":
                return Double.valueOf(player.getDeltaMovement().z);
            case "SCREEN_OPEN":
                return Boolean.valueOf(mc.screen != null);
            case "SNEAKING":
                return Boolean.valueOf(player.isShiftKeyDown());
            case "SPRINTING":
                return Boolean.valueOf(player.isSprinting());
            case "X":
            default:
                return Double.valueOf(player.getX());
        }
    }

    public static List<BlockPos> findBlocks(Minecraft mc, BlockPos center, int radius, String filter, int limit, boolean nearestFirst)
    {
        final List<BlockPos> out = new ArrayList<BlockPos>();

        if (mc == null || mc.level == null || filter == null || filter.trim().isEmpty())
        {
            return out;
        }

        final Level level = mc.level;
        final int r = Math.max(1, Math.min(48, radius));
        final int minY = Math.max(level.getMinBuildHeight(), center.getY() - r);
        final int maxY = Math.min(level.getMaxBuildHeight() - 1, center.getY() + r);

        for (int x = center.getX() - r; x <= center.getX() + r && out.size() < limit; x++)
        {
            for (int z = center.getZ() - r; z <= center.getZ() + r && out.size() < limit; z++)
            {
                for (int y = minY; y <= maxY && out.size() < limit; y++)
                {
                    final BlockPos pos = new BlockPos(x, y, z);

                    if (!level.isLoaded(pos))
                    {
                        continue;
                    }

                    if (ScriptFilters.blockMatches(level.getBlockState(pos), filter))
                    {
                        out.add(pos);

                        if (out.size() >= limit)
                        {
                            break;
                        }
                    }
                }
            }
        }

        if (nearestFirst)
        {
            out.sort(Comparator.comparingDouble(pos -> pos.distSqr(center)));
        }

        return out;
    }

    public static List<Entity> findEntities(Minecraft mc, String selector, double radius)
    {
        final List<Entity> out = new ArrayList<Entity>();

        if (mc == null || mc.player == null || mc.level == null || selector == null || selector.trim().isEmpty())
        {
            return out;
        }

        final List<Entity> candidates = mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(Math.max(1.0D, Math.min(64.0D, radius))),
                e -> e != mc.player && ScriptFilters.entityMatches(e, selector));
        out.addAll(candidates);
        return out;
    }

    public static List<BlockPos> scanStock(Minecraft mc, ScriptDef.Stock stock)
    {
        final Set<BlockPos> out = new LinkedHashSet<BlockPos>();

        if (mc == null || mc.level == null || mc.player == null || stock == null || stock.signText.trim().isEmpty())
        {
            return new ArrayList<BlockPos>();
        }

        final Level level = mc.level;
        final BlockPos center = mc.player.blockPosition();
        final int r = Math.max(1, Math.min(64, stock.radius));
        final int minY = Math.max(level.getMinBuildHeight(), center.getY() - r);
        final int maxY = Math.min(level.getMaxBuildHeight() - 1, center.getY() + r);

        for (int x = center.getX() - r; x <= center.getX() + r; x++)
        {
            for (int z = center.getZ() - r; z <= center.getZ() + r; z++)
            {
                for (int y = minY; y <= maxY; y++)
                {
                    final BlockPos pos = new BlockPos(x, y, z);

                    if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof SignBlockEntity))
                    {
                        continue;
                    }

                    final SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(pos);

                    if (!signMatches(sign, stock))
                    {
                        continue;
                    }

                    final BlockPos container = attachedContainer(level, pos);

                    if (container != null)
                    {
                        out.add(container.immutable());
                    }
                }
            }
        }

        final List<BlockPos> list = new ArrayList<BlockPos>(out);
        list.sort(Comparator.comparingDouble(pos -> pos.distSqr(center)));
        return list;
    }

    private static boolean signMatches(SignBlockEntity sign, ScriptDef.Stock stock)
    {
        final String wanted = stock.signText.trim();

        if (textMatches(sign.getFrontText().getMessages(false), wanted, stock.match))
        {
            return true;
        }

        return stock.readBack && textMatches(sign.getBackText().getMessages(false), wanted, stock.match);
    }

    private static boolean textMatches(Component[] messages, String wanted, String match)
    {
        if (messages == null)
        {
            return false;
        }

        for (final Component message : messages)
        {
            final String line = message == null ? "" : message.getString().trim();

            if ("contains".equalsIgnoreCase(match) ? line.contains(wanted) : line.equals(wanted))
            {
                return true;
            }
        }

        return false;
    }

    private static BlockPos attachedContainer(Level level, BlockPos signPos)
    {
        final BlockState state = level.getBlockState(signPos);
        final String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        BlockPos candidate;

        if (id.contains("hanging_sign"))
        {
            candidate = signPos.above();
        }
        else if (id.contains("wall_sign"))
        {
            final Property<?> facing = state.getBlock().getStateDefinition().getProperty("facing");

            if (facing == null)
            {
                return null;
            }

            final Object value = state.getValue(facing);
            final Direction dir = value instanceof Direction ? (Direction) value : null;

            if (dir == null)
            {
                return null;
            }

            candidate = signPos.relative(dir.getOpposite());
        }
        else
        {
            candidate = signPos.below();
        }

        final BlockEntity entity = level.getBlockEntity(candidate);
        return entity instanceof net.minecraft.world.Container ? candidate : null;
    }

    public static void readSlot(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final AbstractContainerMenu menu = mc.player.containerMenu;
        final int slot = session.eval.integer(node.param("slot", "0"));
        final ItemStack stack = slot == -1 ? menu.getCarried() : menuStack(menu, slot);
        final String itemVar = node.param("itemVar", "slot_item").trim();
        final String countVar = node.param("countVar", "slot_count").trim();
        final String nbtVar = node.param("nbtVar").trim();

        if (!itemVar.isEmpty())
        {
            session.vars.put(itemVar, ScriptFilters.itemId(stack));
        }

        if (!countVar.isEmpty())
        {
            session.vars.put(countVar, Double.valueOf(stack.getCount()));
        }

        if (!nbtVar.isEmpty())
        {
            session.vars.put(nbtVar, ScriptFilters.stackTagText(stack));
        }
    }

    public static void readContainer(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final AbstractContainerMenu menu = mc.player.containerMenu;
        final int slots = containerSlots(menu);
        final List<Object> list = new ArrayList<Object>();

        for (int i = 0; i < slots; i++)
        {
            final ItemStack stack = menu.slots.get(i).getItem();
            list.add("slot=" + i + "|item=" + ScriptFilters.itemId(stack) + "|count=" + stack.getCount()
                    + "|nbt=" + ScriptFilters.stackTagText(stack));
        }

        session.vars.put(node.param("listVar", "container").trim(), list);
    }

    public static void readInventory(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final LocalPlayer player = mc.player;
        final String scope = node.param("scope", "ALL").toUpperCase(Locale.ROOT);
        final List<Object> list = new ArrayList<Object>();

        if ("CRAFT".equals(scope))
        {
            final AbstractContainerMenu menu = player.inventoryMenu;

            for (int i = 1; i <= 4 && i < menu.slots.size(); i++)
            {
                final ItemStack stack = menu.slots.get(i).getItem();
                list.add("craft=" + i + "|item=" + ScriptFilters.itemId(stack) + "|count=" + stack.getCount()
                        + "|nbt=" + ScriptFilters.stackTagText(stack));
            }
        }
        else
        {
            final int from = "HOTBAR".equals(scope) ? 0 : "MAIN".equals(scope) ? 9 : 0;
            final int to = "HOTBAR".equals(scope) ? 8 : 35;

            for (int i = from; i <= to; i++)
            {
                final ItemStack stack = player.getInventory().getItem(i);
                list.add("inv=" + i + "|item=" + ScriptFilters.itemId(stack) + "|count=" + stack.getCount()
                        + "|nbt=" + ScriptFilters.stackTagText(stack));
            }
        }

        session.vars.put(node.param("listVar", "inventory").trim(), list);
    }

    public static void itemInfo(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final LocalPlayer player = mc.player;
        final String filter = node.param("filter").trim();
        ItemStack stack = ItemStack.EMPTY;

        if (filter.isEmpty())
        {
            stack = player.getMainHandItem();
        }
        else
        {
            final int index = inventoryFind(player, filter);

            if (index >= 0)
            {
                stack = player.getInventory().getItem(index);
            }
        }

        final Object value = itemInfoValue(stack, node.param("field", "ID"));

        final String var = node.param("var", "item_info").trim();

        if (!var.isEmpty())
        {
            session.vars.put(var, value);
        }
    }

    public static Object itemInfoValue(ItemStack stack, String field)
    {
        if (stack == null)
        {
            stack = ItemStack.EMPTY;
        }

        Object value = "";

        switch (field == null ? "ID" : field.toUpperCase(Locale.ROOT))
        {
            case "COUNT":
                value = Double.valueOf(stack.getCount());
                break;
            case "MAX_STACK":
                value = Double.valueOf(stack.getMaxStackSize());
                break;
            case "MAX_DAMAGE":
                value = Double.valueOf(stack.getMaxDamage());
                break;
            case "DAMAGE":
                value = Double.valueOf(stack.getDamageValue());
                break;
            case "IS_TOOL":
                value = Boolean.valueOf(stack.isDamageableItem());
                break;
            case "IS_FOOD":
                value = Boolean.valueOf(stack.has(net.minecraft.core.component.DataComponents.FOOD));
                break;
            case "IS_BLOCK":
                value = Boolean.valueOf(stack.getItem() instanceof BlockItem);
                break;
            case "TAGS":
            {
                final StringBuilder sb = new StringBuilder();
                stack.getTags().forEach(tag -> sb.append(sb.length() == 0 ? "" : ",").append(tag.location()));
                value = sb.toString();
                break;
            }
            case "ENCHANTS":
            {
                final StringBuilder sb = new StringBuilder();
                for (final java.util.Map.Entry<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>, Integer> e : stack.getEnchantments().entrySet())
                {
                    sb.append(sb.length() == 0 ? "" : ",").append(e.getKey().unwrapKey().map(key -> key.location().toString()).orElse(""));
                }
                value = sb.toString();
                break;
            }
            case "ID":
            default:
                value = ScriptFilters.itemId(stack);
                break;
        }

        return value;
    }

    public static void findBlocksNode(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final int radius = session.eval.integer(node.param("radius", "16"));
        final int limit = Math.max(1, Math.min(256, session.eval.integer(node.param("limit", "16"))));
        final List<BlockPos> found = findBlocks(mc, mc.player.blockPosition(), radius, node.param("filter"),
                limit, !"FIRST".equalsIgnoreCase(node.param("sort", "NEAREST")));
        final List<Object> list = new ArrayList<Object>();

        for (final BlockPos pos : found)
        {
            list.add(pos.getX() + " " + pos.getY() + " " + pos.getZ());
        }

        session.vars.put(node.param("var", "blocks").trim(), list);
        session.lastFindEmpty = found.isEmpty();
    }

    public static void findEntitiesNode(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        String selector = node.param("selector").trim();

        if (selector.startsWith("$"))
        {
            selector = session.eval.text(selector);
        }

        final double radius = Math.min(64.0D, session.eval.number(node.param("radius", "16")));
        final int limit = Math.max(1, Math.min(256, session.eval.integer(node.param("limit", "16"))));
        final List<Entity> found = findEntities(mc, selector, radius);

        if (!"FIRST".equalsIgnoreCase(node.param("sort", "NEAREST")))
        {
            final LocalPlayer player = mc.player;
            found.sort(Comparator.comparingDouble(e -> player.distanceToSqr(e)));
        }

        final List<Object> list = new ArrayList<Object>();

        for (final Entity entity : found)
        {
            if (list.size() >= limit)
            {
                break;
            }

            list.add(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        }

        session.vars.put(node.param("var", "entities").trim(), list);
        session.lastFindEmpty = list.isEmpty();
    }

    public static void readBlock(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final ScriptPos target = session.eval.position(node.param("pos"));

        if (target == null)
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.321e8950a1"));
        }

        final BlockState state = mc.level.getBlockState(blockPos(target));
        final String prop = node.param("prop").trim();
        final Object value = prop.isEmpty() ? ScriptFilters.blockId(state) : blockProperty(state, prop);
        session.vars.put(node.param("var", "block_prop").trim(), value);
    }

    public static void readBlockNbt(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final ScriptPos target = session.eval.position(node.param("pos"));

        if (target == null)
        {
            throw new ScriptFailure(ScriptUi.tr("xcore.script.text.6bc0886280"));
        }

        final String text = nbtPathText(blockEntityTag(mc.level, blockPos(target)), node.param("path"));
        session.vars.put(node.param("var", "block_nbt").trim(), text);
    }

    public static void readWorld(ScriptSession session, Minecraft mc, ScriptDef.Node node)
    {
        final Level level = mc.level;
        Object value;

        switch (node.param("field", "DAY_TIME").toUpperCase(Locale.ROOT))
        {
            case "DIMENSION":
                value = level.dimension().location().toString();
                break;
            case "TIME":
                value = Double.valueOf(level.getDayTime() % 24000L);
                break;
            case "DAY":
                value = Double.valueOf(level.getDayTime() / 24000L);
                break;
            case "RAIN":
                value = Boolean.valueOf(level.isRaining());
                break;
            case "THUNDER":
                value = Boolean.valueOf(level.isThundering());
                break;
            case "BIOME":
                value = level.getBiome(mc.player.blockPosition()).unwrapKey().map(key -> key.location().toString()).orElse("");
                break;
            case "LIGHT":
                value = Double.valueOf(level.getMaxLocalRawBrightness(mc.player.blockPosition()));
                break;
            case "DAY_TIME":
            default:
                value = Double.valueOf(level.getDayTime());
                break;
        }

        session.vars.put(node.param("var", "world").trim(), value);
    }

    public static int button(String name)
    {
        return "RIGHT".equalsIgnoreCase(name) ? 1 : "MIDDLE".equalsIgnoreCase(name) ? 2 : 0;
    }

    public static ClickType clickType(String name)
    {
        if (name == null)
        {
            return ClickType.PICKUP;
        }

        try
        {
            return ClickType.valueOf(name.trim().toUpperCase(Locale.ROOT));
        }
        catch (IllegalArgumentException error)
        {
            return ClickType.PICKUP;
        }
    }

    public static List<Integer> slotList(String text)
    {
        final List<Integer> out = new ArrayList<Integer>();

        if (text == null)
        {
            return out;
        }

        for (final String part : text.split("[,\\s]+"))
        {
            try
            {
                if (!part.trim().isEmpty())
                {
                    out.add(Integer.valueOf(part.trim()));
                }
            }
            catch (NumberFormatException ignored)
            {

            }
        }

        return out;
    }

    public abstract static class Op
    {
        protected final ScriptSession session;

        protected Op(ScriptSession session)
        {
            this.session = session;
        }

        public abstract String tick(Minecraft mc);

        public void cancel(Minecraft mc)
        {
        }
    }

    public static final class DelayOp extends Op
    {
        private final int port_ticks;
        private final String port;
        private int ticks;

        public DelayOp(ScriptSession session, int ticks, String port)
        {
            super(session);
            this.port_ticks = Math.max(1, ticks);
            this.ticks = 0;
            this.port = port;
        }

        @Override
        public String tick(Minecraft mc)
        {
            this.ticks++;
            return this.ticks >= this.port_ticks ? this.port : null;
        }
    }

    public static final class WaitUntilOp extends Op
    {
        private final String condition;
        private final int timeout;
        private int ticks;

        public WaitUntilOp(ScriptSession session, String condition, int timeout)
        {
            super(session);
            this.condition = condition;
            this.timeout = Math.max(1, timeout);
        }

        @Override
        public String tick(Minecraft mc)
        {
            this.ticks++;

            if (this.session.eval.condition(this.condition))
            {
                return "next";
            }

            return this.ticks >= this.timeout ? "timeout" : null;
        }
    }

    public interface TickAction
    {
        void run(Minecraft mc);
    }

    public static final class TickOp extends Op
    {
        private final int total;
        private final TickAction action;
        private final TickAction end;
        private final String port;
        private int ticks;

        public TickOp(ScriptSession session, int ticks, TickAction action, TickAction end, String port)
        {
            super(session);
            this.total = Math.max(1, ticks);
            this.action = action;
            this.end = end;
            this.port = port;
        }

        @Override
        public String tick(Minecraft mc)
        {
            this.ticks++;

            if (this.ticks == 1 && this.action != null)
            {
                this.action.run(mc);
            }
            else if (this.ticks > 1 && this.ticks <= this.total && this.action != null)
            {
                this.action.run(mc);
            }

            if (this.ticks >= this.total)
            {
                if (this.end != null)
                {
                    this.end.run(mc);
                }

                return this.port;
            }

            return null;
        }

        @Override
        public void cancel(Minecraft mc)
        {
            if (this.end != null)
            {
                try
                {
                    this.end.run(mc);
                }
                catch (RuntimeException ignored)
                {

                }
            }
        }
    }

    public static final class MoveInputOp extends Op
    {
        private final com.xiuming.xcore.path.MoveInput input;
        private final int total;
        private int ticks;

        public MoveInputOp(ScriptSession session, com.xiuming.xcore.path.MoveInput input, int ticks)
        {
            super(session);
            this.input = input;
            this.total = Math.max(1, ticks);
        }

        @Override
        public String tick(Minecraft mc)
        {
            final MinecraftPathDriver driver = ScriptRuntime.driver(mc);
            driver.attach();
            driver.apply(this.input);
            this.ticks++;

            if (this.ticks >= this.total)
            {
                driver.detach();
                return "next";
            }

            return null;
        }

        @Override
        public void cancel(Minecraft mc)
        {
            ScriptRuntime.releaseInput(mc);
        }
    }

    public static boolean sameStack(ItemStack a, ItemStack b)
    {
        if (a == null || b == null || a.isEmpty() || b.isEmpty())
        {
            return false;
        }

        return ScriptFilters.itemId(a).equals(ScriptFilters.itemId(b))
                && ScriptFilters.stackTagText(a).equals(ScriptFilters.stackTagText(b));
    }

    public static List<Integer> playerSlots(AbstractContainerMenu menu, LocalPlayer player)
    {
        final List<Integer> out = new ArrayList<Integer>();

        if (menu == null || player == null)
        {
            return out;
        }

        for (int i = 0; i < menu.slots.size(); i++)
        {
            final Slot slot = menu.slots.get(i);

            if (slot.container == player.getInventory() && slot.getContainerSlot() < 36)
            {
                out.add(Integer.valueOf(i));
            }
        }

        return out;
    }

    public static List<Integer> containerSlotList(AbstractContainerMenu menu)
    {
        final List<Integer> out = new ArrayList<Integer>();
        final int slots = containerSlots(menu);

        for (int i = 0; i < slots; i++)
        {
            out.add(Integer.valueOf(i));
        }

        return out;
    }

    public static List<Integer> singleSlot(int slot)
    {
        final List<Integer> out = new ArrayList<Integer>();
        out.add(Integer.valueOf(slot));
        return out;
    }

    public static void returnCarried(Minecraft mc, AbstractContainerMenu menu)
    {
        if (mc == null || mc.player == null || mc.gameMode == null || menu == null
                || mc.player.containerMenu != menu || menu.getCarried().isEmpty())
        {
            return;
        }

        final ItemStack carried = menu.getCarried();
        final LocalPlayer player = mc.player;

        for (int i = 0; i < menu.slots.size(); i++)
        {
            final Slot slot = menu.slots.get(i);

            if (slot.container != player.getInventory() || slot.getContainerSlot() >= 36)
            {
                continue;
            }

            final ItemStack there = slot.getItem();

            if (!there.isEmpty() && !sameStack(carried, there))
            {
                continue;
            }

            if (!slot.mayPlace(carried) || there.getCount() >= carried.getMaxStackSize())
            {
                continue;
            }

            mc.gameMode.handleInventoryMouseClick(menu.containerId, i, 0, ClickType.PICKUP, player);
            return;
        }
    }

    public static final class ExactMover
    {
        private final List<int[]> clicks = new ArrayList<int[]>();
        private int clickIndex;
        private int delay;
        private int wait = 2;
        private int phase;
        private int fromSlot = -1;
        private int beforeCount;
        private String fromItem = "";
        private int planned;

        public boolean active()
        {
            return this.phase != 0;
        }

        public int planned()
        {
            return this.planned;
        }

        public void reset()
        {
            this.clicks.clear();
            this.clickIndex = 0;
            this.delay = 0;
            this.phase = 0;
            this.fromSlot = -1;
            this.beforeCount = 0;
            this.fromItem = "";
            this.planned = 0;
        }

        public int plan(AbstractContainerMenu menu, LocalPlayer player, List<Integer> sources, List<Integer> dests,
                String filter, int want, int waitTicks)
        {
            if (this.phase != 0 || menu == null || player == null || want <= 0 || !menu.getCarried().isEmpty())
            {
                return 0;
            }

            int src = -1;
            int srcCount = 0;

            for (final int candidate : sources)
            {
                if (candidate < 0 || candidate >= menu.slots.size())
                {
                    continue;
                }

                final Slot slot = menu.slots.get(candidate);
                final ItemStack stack = slot.getItem();

                if (stack.isEmpty() || !matches(stack, filter) || !slot.mayPickup(player))
                {
                    continue;
                }

                if (stack.getCount() > srcCount)
                {
                    src = candidate;
                    srcCount = stack.getCount();
                }
            }

            if (src < 0)
            {
                return 0;
            }

            final ItemStack source = menu.slots.get(src).getItem();
            int dst = -1;
            int room = 0;

            for (final int candidate : dests)
            {
                if (candidate < 0 || candidate >= menu.slots.size() || candidate == src)
                {
                    continue;
                }

                final Slot slot = menu.slots.get(candidate);
                final ItemStack target = slot.getItem();

                if (!target.isEmpty() && !sameStack(source, target))
                {
                    continue;
                }

                if (!slot.mayPlace(source))
                {
                    continue;
                }

                final int space = source.getMaxStackSize() - target.getCount();

                if (space > room)
                {
                    room = space;
                    dst = candidate;
                }
            }

            if (dst < 0 || room <= 0)
            {
                return 0;
            }

            final int amount = Math.min(want, Math.min(srcCount, room));
            this.clicks.clear();
            this.clickIndex = 0;
            this.phase = 1;
            this.delay = 0;
            this.wait = Math.max(1, waitTicks);
            this.fromSlot = src;
            this.beforeCount = srcCount;
            this.fromItem = ScriptFilters.itemId(source);
            this.planned = amount;

            if (amount >= srcCount && srcCount <= room)
            {
                this.clicks.add(new int[] {src, 0});
                this.clicks.add(new int[] {dst, 0});
            }
            else if (amount == room)
            {
                this.clicks.add(new int[] {src, 0});
                this.clicks.add(new int[] {dst, 0});
                this.clicks.add(new int[] {src, 0});
            }
            else
            {
                this.clicks.add(new int[] {src, 0});

                for (int i = 0; i < amount; i++)
                {
                    this.clicks.add(new int[] {dst, 1});
                }

                this.clicks.add(new int[] {src, 0});
            }

            return amount;
        }

        public int tick(Minecraft mc, AbstractContainerMenu menu)
        {
            if (this.phase == 0)
            {
                return -1;
            }

            if (this.delay > 0)
            {
                this.delay--;
                return -1;
            }

            if (menu == null)
            {
                this.reset();
                return 0;
            }

            if (this.phase == 1)
            {
                if (this.clickIndex < this.clicks.size())
                {
                    final int[] click = this.clicks.get(this.clickIndex++);
                    mc.gameMode.handleInventoryMouseClick(menu.containerId, click[0], click[1], ClickType.PICKUP, mc.player);
                    this.delay = this.wait;
                    return -1;
                }

                this.phase = 2;
                this.delay = this.wait;
                return -1;
            }

            final ItemStack now = this.fromSlot >= 0 && this.fromSlot < menu.slots.size()
                    ? menu.slots.get(this.fromSlot).getItem() : ItemStack.EMPTY;
            int after = 0;

            if (!now.isEmpty() && this.fromItem.equals(ScriptFilters.itemId(now)))
            {
                after = now.getCount();
            }

            final int moved = Math.max(0, this.beforeCount - after);
            this.reset();
            return moved;
        }
    }

    public static final class PathOp extends Op
    {
        private final ScriptPos target;
        private final double radius;
        private final int timeout;
        private LongPathFollower follower;
        private MinecraftPathDriver driver;
        private boolean started;
        private boolean attached;

        public PathOp(ScriptSession session, ScriptPos target, double radius, int timeout)
        {
            super(session);
            this.target = target;
            this.radius = Math.max(0.5D, radius);
            this.timeout = Math.max(0, timeout);
        }

        @Override
        public String tick(Minecraft mc)
        {
            if (!this.started)
            {
                this.started = true;
                this.driver = ScriptRuntime.driver(mc);
                final boolean block = isIntegral(this.target.x) && isIntegral(this.target.y) && isIntegral(this.target.z);
                final double gx = block ? this.target.blockX() + 0.5D : this.target.x;
                final double gy = block ? this.target.blockY() : this.target.y;
                final double gz = block ? this.target.blockZ() + 0.5D : this.target.z;
                final PrecisePathSettings settings = PrecisePathSettings.builder()
                        .maxNodes(8000).maxTicks(600).timeoutMillis(180L)
                        .cancelWhen(() -> !this.session.running() || this.session.paused())
                        .build();

                final boolean water = block && mc.level != null
                        && mc.level.getBlockState(new BlockPos(this.target.blockX(), this.target.blockY(), this.target.blockZ()))
                                .is(Blocks.WATER);
                final PreciseGoal goal;
                if (water)
                {
                    goal = new PreciseGoalInWaterNear(gx, gy, gz, this.radius);
                }
                else if (block)
                {
                    goal = new PreciseGoalStandingNear(gx, gy, gz, this.radius);
                }
                else
                {
                    goal = new PreciseGoalNear(gx, gy, gz, this.radius);
                }
                this.follower = new LongPathFollower(new MinecraftMoveSimulation(mc.player), goal,
                        settings, 0.35D, this.timeout, 0, 5, true);
            }

            final com.xiuming.xcore.path.MoveInput input = this.follower.next();

            if (input != null)
            {
                if (!this.attached)
                {
                    this.driver.attach();
                    this.attached = true;
                }

                this.driver.apply(input);
                return null;
            }

            final LongPathFollower.Status status = this.follower.status();

            if (status == LongPathFollower.Status.RUNNING)
            {

                if (this.attached)
                {
                    this.driver.release();
                }
                return null;
            }

            if (this.attached)
            {
                this.driver.detach();
                this.attached = false;
            }
            return status == LongPathFollower.Status.ARRIVED ? "next" : "failed";
        }

        @Override
        public void cancel(Minecraft mc)
        {
            if (this.follower != null)
            {
                this.follower.cancel();
            }

            if (this.driver != null)
            {
                this.driver.detach();
            }
            this.attached = false;
        }

        private static boolean isIntegral(double value)
        {
            return Math.abs(value - Math.rint(value)) < 1.0E-6D;
        }
    }

    public abstract static class SlotTransferOp extends Op
    {
        protected final int slot;
        protected final String filter;
        protected final int count;
        protected final String gotVar;
        protected final ExactMover mover = new ExactMover();
        protected int moved;
        protected int failures;
        protected int guard;
        protected boolean validated;

        protected SlotTransferOp(ScriptSession session, int slot, String filter, int count, String gotVar)
        {
            super(session);
            this.slot = slot;
            this.filter = filter == null ? "" : filter;
            this.count = count;
            this.gotVar = gotVar == null ? "" : gotVar.trim();
        }

        @Override
        public String tick(Minecraft mc)
        {
            final LocalPlayer player = mc.player;
            final AbstractContainerMenu menu = player.containerMenu;

            if (!this.validated)
            {
                this.validated = true;

                if (this.slot < 0 || this.slot >= menu.slots.size())
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.msg.slot_missing", this.slot, menu.slots.size()));
                }

                if (!menu.getCarried().isEmpty())
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.msg.cursor_busy"));
                }
            }

            if (this.mover.active())
            {
                final int actual = this.mover.tick(mc, menu);

                if (actual < 0)
                {
                    return null;
                }

                this.moved += actual;
                this.failures = actual > 0 ? 0 : this.failures + 1;
                this.guard = 0;
                return this.failures >= 3 ? this.finish(mc) : null;
            }

            if (this.count > 0 && this.moved >= this.count)
            {
                return this.finish(mc);
            }

            this.guard++;

            if (this.guard > 500)
            {
                return this.finish(mc);
            }

            final int remaining = this.count > 0 ? this.count - this.moved : 8192;
            final int planned = this.mover.plan(menu, player, this.sources(menu, player), this.dests(menu, player),
                    this.filter, remaining, 2);

            if (planned <= 0)
            {
                return this.finish(mc);
            }

            return null;
        }

        protected abstract List<Integer> sources(AbstractContainerMenu menu, LocalPlayer player);

        protected abstract List<Integer> dests(AbstractContainerMenu menu, LocalPlayer player);

        protected String finish(Minecraft mc)
        {
            if (!this.gotVar.isEmpty())
            {
                this.session.vars.put(this.gotVar, Double.valueOf(this.moved));
            }

            return "next";
        }

        @Override
        public void cancel(Minecraft mc)
        {
            if (mc != null && mc.player != null)
            {
                returnCarried(mc, mc.player.containerMenu);
            }
        }
    }

    public static final class SlotPutOp extends SlotTransferOp
    {
        public SlotPutOp(ScriptSession session, int slot, String filter, int count, String gotVar)
        {
            super(session, slot, filter, count, gotVar);
        }

        @Override
        protected List<Integer> sources(AbstractContainerMenu menu, LocalPlayer player)
        {
            return playerSlots(menu, player);
        }

        @Override
        protected List<Integer> dests(AbstractContainerMenu menu, LocalPlayer player)
        {
            return singleSlot(this.slot);
        }
    }

    public static final class SlotTakeOp extends SlotTransferOp
    {
        public SlotTakeOp(ScriptSession session, int slot, String filter, int count, String gotVar)
        {
            super(session, slot, filter, count, gotVar);
        }

        @Override
        protected List<Integer> sources(AbstractContainerMenu menu, LocalPlayer player)
        {
            return singleSlot(this.slot);
        }

        @Override
        protected List<Integer> dests(AbstractContainerMenu menu, LocalPlayer player)
        {
            return playerSlots(menu, player);
        }
    }

    public static final class OpenContainerOp extends Op
    {
        private final BlockPos pos;
        private final boolean invisible;
        private final int timeout;
        private int ticks;
        private boolean opened;

        public OpenContainerOp(ScriptSession session, ScriptPos target, boolean invisible, int timeout)
        {
            super(session);
            this.pos = blockPos(target);
            this.invisible = invisible;
            this.timeout = Math.max(1, timeout);
        }

        @Override
        public String tick(Minecraft mc)
        {
            final LocalPlayer player = mc.player;

            if (!this.opened)
            {
                this.opened = true;
                final Vec3 hit = new Vec3(this.pos.getX() + 0.5D, this.pos.getY() + 1.0D, this.pos.getZ() + 0.5D);

                if (!withinReach(mc, hit))
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.56079fcaf7") + this.pos.toShortString());
                }

                prepareEmptyHand(player);
                applyLook(mc, hit, false);
                mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, Direction.UP, this.pos, false));
            }

            this.ticks++;

            if (this.invisible)
            {
                suppressContainerScreen(mc);
            }

            if (player.containerMenu != player.inventoryMenu && player.containerMenu.containerId != 0)
            {
                if (this.invisible)
                {
                    suppressContainerScreen(mc);
                }

                return "next";
            }

            if (this.ticks > this.timeout)
            {
                throw new ScriptFailure(ScriptUi.tr("xcore.script.text.ee647297e1") + this.pos.toShortString());
            }

            if (mc.screen != null && !(mc.screen instanceof AbstractContainerScreen))
            {
                throw new ScriptFailure(ScriptUi.tr("xcore.script.text.ae611c7c6d"));
            }

            return null;
        }

        @Override
        public void cancel(Minecraft mc)
        {
            if (mc != null && mc.player != null && mc.player.containerMenu != mc.player.inventoryMenu)
            {
                closeContainer(mc);
            }
        }
    }

    public static final class SlotClickOp extends Op
    {
        private final int slot;
        private final int button;
        private final ClickType type;
        private final int wait;
        private int ticks;
        private boolean clicked;

        public SlotClickOp(ScriptSession session, int slot, int button, ClickType type, int wait)
        {
            super(session);
            this.slot = slot;
            this.button = button;
            this.type = type;
            this.wait = wait;
        }

        @Override
        public String tick(Minecraft mc)
        {
            final LocalPlayer player = mc.player;
            final AbstractContainerMenu menu = player.containerMenu;

            if (!this.clicked)
            {
                if (this.slot == -999)
                {
                    mc.gameMode.handleInventoryMouseClick(menu.containerId, -999, this.button, this.type, player);
                }
                else
                {
                    if (this.slot < 0 || this.slot >= menu.slots.size())
                    {
                        throw new ScriptFailure(ScriptUi.tr("xcore.script.text.1e50f2fa45") + this.slot + ScriptUi.tr("xcore.script.text.e9b6bd4772") + menu.slots.size() + ScriptUi.tr("xcore.script.text.fa354ca634"));
                    }

                    mc.gameMode.handleInventoryMouseClick(menu.containerId, this.slot, this.button, this.type, player);
                }

                this.clicked = true;
            }

            this.ticks++;
            return this.ticks > this.wait ? "next" : null;
        }
    }

    public static final class MoveSlotOp extends Op
    {
        private final int from;
        private final int to;
        private final int count;
        private final ExactMover mover = new ExactMover();
        private int moved;
        private int guard;
        private boolean validated;

        public MoveSlotOp(ScriptSession session, int from, int to, int count)
        {
            super(session);
            this.from = from;
            this.to = to;
            this.count = Math.max(1, count);
        }

        @Override
        public String tick(Minecraft mc)
        {
            final LocalPlayer player = mc.player;
            final AbstractContainerMenu menu = player.containerMenu;

            if (!this.validated)
            {
                this.validated = true;

                if (this.from < 0 || this.from >= menu.slots.size() || this.to < 0 || this.to >= menu.slots.size())
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.msg.move_slot_missing", this.from, this.to));
                }

                if (!menu.getCarried().isEmpty())
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.msg.cursor_busy"));
                }
            }

            if (this.mover.active())
            {
                final int actual = this.mover.tick(mc, menu);

                if (actual < 0)
                {
                    return null;
                }

                this.moved += actual;
                this.guard = 0;

                if (actual == 0 || this.moved >= this.count)
                {
                    return "next";
                }

                return null;
            }

            if (this.moved >= this.count)
            {
                return "next";
            }

            this.guard++;

            if (this.guard > 500)
            {
                return "next";
            }

            final int planned = this.mover.plan(menu, player, singleSlot(this.from), singleSlot(this.to), "",
                    this.count - this.moved, 2);

            if (planned <= 0)
            {
                return "next";
            }

            return null;
        }

        @Override
        public void cancel(Minecraft mc)
        {
            if (mc != null && mc.player != null)
            {
                returnCarried(mc, mc.player.containerMenu);
            }
        }
    }

    public static final class DragSplitOp extends Op
    {
        private final List<Integer> from;
        private final List<Integer> to;
        private final boolean rightButton;
        private final int wait;
        private final List<int[]> clicks = new ArrayList<int[]>();
        private int index;
        private int delay;
        private boolean planned;

        public DragSplitOp(ScriptSession session, List<Integer> from, List<Integer> to, String button, int wait)
        {
            super(session);
            this.from = from;
            this.to = to;
            this.rightButton = "RIGHT".equalsIgnoreCase(button);
            this.wait = Math.max(1, wait);
        }

        @Override
        public String tick(Minecraft mc)
        {
            if (!this.planned)
            {
                this.planned = true;
                final AbstractContainerMenu menu = mc.player.containerMenu;

                if (this.from.isEmpty() || this.to.isEmpty())
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.ba27a82ece"));
                }

                for (final int slot : this.from)
                {
                    if (slot < 0 || slot >= menu.slots.size())
                    {
                        throw new ScriptFailure(ScriptUi.tr("xcore.script.text.dff27f2bbb") + slot);
                    }
                }

                for (final int slot : this.to)
                {
                    if (slot < 0 || slot >= menu.slots.size())
                    {
                        throw new ScriptFailure(ScriptUi.tr("xcore.script.text.cfe3385735") + slot);
                    }
                }

                if (!menu.getCarried().isEmpty())
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.86e2d4561a"));
                }

                final int source = this.from.get(0);
                final int type = this.rightButton ? 1 : 0;

                this.clicks.add(new int[] {source, 0, 0});

                this.clicks.add(new int[] {-999, (type << 2) | 0, 1});

                for (final int slot : this.to)
                {
                    this.clicks.add(new int[] {slot, (type << 2) | 1, 1});
                }

                this.clicks.add(new int[] {-999, (type << 2) | 2, 1});

                this.clicks.add(new int[] {source, 0, 0});
            }

            if (this.delay > 0)
            {
                this.delay--;
                return null;
            }

            if (this.index >= this.clicks.size())
            {
                return "next";
            }

            final int[] click = this.clicks.get(this.index++);
            mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, click[0], click[1],
                    click[2] == 1 ? ClickType.QUICK_CRAFT : ClickType.PICKUP, mc.player);
            this.delay = this.wait;
            return null;
        }
    }

    public static final class CraftOp extends Op
    {
        private final String mode;
        private final String grid;
        private final String inputs;
        private final int wait;
        private final String resultVar;
        private final List<int[]> steps = new ArrayList<int[]>();
        private final List<Integer> gridSlots = new ArrayList<Integer>();
        private final List<Integer> sourceSlots = new ArrayList<Integer>();
        private int index;
        private int delay;
        private boolean planned;
        private int containerId;
        private String resultPort = "next";

        public CraftOp(ScriptSession session, String mode, String grid, String inputs, int wait, String resultVar)
        {
            super(session);
            this.mode = mode == null ? "craft" : mode;
            this.grid = grid == null ? "2x2" : grid;
            this.inputs = inputs == null ? "" : inputs;
            this.wait = Math.max(1, wait);
            this.resultVar = resultVar == null ? "" : resultVar.trim();
        }

        @Override
        public String tick(Minecraft mc)
        {
            final LocalPlayer player = mc.player;
            final AbstractContainerMenu menu = player.containerMenu;

            if (!this.planned)
            {
                this.planned = true;
                this.plan(menu, player);
                this.containerId = menu.containerId;
                this.delay = this.wait;
            }

            if (this.delay > 0)
            {
                this.delay--;
                return null;
            }

            if (this.index >= this.steps.size())
            {
                return this.resultPort;
            }

            final int[] step = this.steps.get(this.index++);

            if (step[2] == 2)
            {
                final ItemStack out = menu.slots.get(0).getItem();
                final String item = ScriptFilters.itemId(out);

                if (!this.resultVar.isEmpty())
                {
                    this.session.vars.put(this.resultVar, item);
                }

                this.resultPort = item.isEmpty() ? "none" : "next";
                this.delay = this.wait;
                return null;
            }

            if (step[2] == 3)
            {
                this.delay = this.wait;
                return null;
            }

            if (player.containerMenu == null || player.containerMenu.containerId != this.containerId)
            {
                throw new ScriptFailure(ScriptUi.tr("xcore.script.text.7cb80907e3"));
            }

            mc.gameMode.handleInventoryMouseClick(this.containerId, step[0], step[1],
                    step[2] == 1 ? ClickType.QUICK_MOVE : ClickType.PICKUP, player);
            this.delay = this.wait;
            return null;
        }

        private void plan(AbstractContainerMenu menu, LocalPlayer player)
        {
            final boolean invMenu = menu == player.inventoryMenu;
            final boolean big = "3x3".equalsIgnoreCase(this.grid);

            if (big && invMenu)
            {
                throw new ScriptFailure(ScriptUi.tr("xcore.script.text.5c7187401b"));
            }

            if (!big && !invMenu && containerSlots(menu) < 10)
            {
                throw new ScriptFailure(ScriptUi.tr("xcore.script.text.2a3d78f0c2"));
            }

            final int cols = big ? 3 : (invMenu ? 2 : 3);
            final int max = big ? 9 : 4;

            for (final String part : this.inputs.split("[;\\n]"))
            {
                final String entry = part.trim();

                if (entry.isEmpty())
                {
                    continue;
                }

                final int eq = entry.indexOf('=');

                if (eq <= 0)
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.ab34e8ebef") + entry);
                }

                final int gridSlot;

                try
                {
                    gridSlot = Integer.parseInt(entry.substring(0, eq).trim());
                }
                catch (NumberFormatException error)
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.4000d32b4f") + entry);
                }

                if (gridSlot < 0 || gridSlot >= max)
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.82619e8c41") + gridSlot);
                }

                final String filter = entry.substring(eq + 1).trim();
                final int r = gridSlot / (big ? 3 : 2);
                final int c = gridSlot % (big ? 3 : 2);
                final int menuSlot = 1 + r * cols + c;
                int sourceSlot = -1;

                for (int i = 0; i < menu.slots.size(); i++)
                {
                    final Slot slot = menu.slots.get(i);

                    if (slot.container != player.getInventory() || slot.getContainerSlot() >= 36)
                    {
                        continue;
                    }

                    final ItemStack stack = slot.getItem();

                    if (!stack.isEmpty() && matches(stack, filter))
                    {
                        sourceSlot = i;
                        break;
                    }
                }

                if (sourceSlot < 0)
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.b476001723") + filter);
                }

                this.gridSlots.add(Integer.valueOf(menuSlot));
                this.sourceSlots.add(Integer.valueOf(sourceSlot));
                this.steps.add(new int[] {sourceSlot, 0, 0});
                this.steps.add(new int[] {menuSlot, 1, 0});
                this.steps.add(new int[] {sourceSlot, 0, 0});
            }

            if (this.steps.isEmpty())
            {
                throw new ScriptFailure(ScriptUi.tr("xcore.script.text.897ac7d8c8"));
            }

            this.steps.add(new int[] {-1, 0, 3});
            this.steps.add(new int[] {-1, 0, 3});

            if ("craft".equals(this.mode))
            {
                this.steps.add(new int[] {0, 0, 1});
            }
            else
            {
                this.steps.add(new int[] {-1, 0, 2});

                for (int i = 0; i < this.gridSlots.size(); i++)
                {
                    this.steps.add(new int[] {this.gridSlots.get(i).intValue(), 0, 0});
                    this.steps.add(new int[] {this.sourceSlots.get(i).intValue(), 0, 0});
                }
            }
        }

        @Override
        public void cancel(Minecraft mc)
        {

        }
    }

    public abstract static class StockVisitOp extends Op
    {
        protected final String stockName;
        protected final List<BlockPos> positions;
        protected int index = -1;
        protected int phase;
        protected int ticks;
        protected int delay;
        protected int perContainerTimeout = 80;

        protected StockVisitOp(ScriptSession session, String stockName)
        {
            super(session);
            this.stockName = stockName == null ? "" : stockName.trim();
            this.positions = new ArrayList<BlockPos>(session.stockPositions(this.stockName));
        }

        @Override
        public final String tick(Minecraft mc)
        {
            if (this.phase == 0)
            {
                if (this.delay > 0)
                {
                    this.delay--;
                    return null;
                }

                this.index++;

                if (this.index >= this.positions.size())
                {
                    return this.finishPort(mc);
                }

                final BlockPos pos = this.positions.get(this.index);
                final LocalPlayer player = mc.player;
                prepareEmptyHand(player);
                final Vec3 hit = new Vec3(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
                mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, Direction.UP, pos, false));
                this.phase = 1;
                this.ticks = 0;
                return null;
            }

            if (this.phase == 1)
            {
                this.ticks++;
                suppressContainerScreen(mc);

                if (mc.player.containerMenu != mc.player.inventoryMenu && mc.player.containerMenu.containerId != 0)
                {
                    this.phase = 2;
                    this.delay = 1;
                    return null;
                }

                if (this.ticks > this.perContainerTimeout)
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.52a470f0c2") + this.stockName);
                }

                if (mc.screen != null && !(mc.screen instanceof AbstractContainerScreen))
                {
                    throw new ScriptFailure(ScriptUi.tr("xcore.script.text.8853002c1e") + this.stockName);
                }

                return null;
            }

            suppressContainerScreen(mc);

            if (this.delay > 0)
            {
                this.delay--;
                return null;
            }

            final AbstractContainerMenu menu = mc.player.containerMenu;

            if (menu == mc.player.inventoryMenu)
            {
                this.phase = 0;
                this.delay = 1;
                return null;
            }

            final String result = this.visit(mc, menu, this.index, containerSlots(menu));

            if (result == null)
            {
                return null;
            }

            closeContainer(mc);
            this.phase = 0;
            this.delay = 1;

            if (result.startsWith("#finish:"))
            {
                return result.substring(8);
            }

            return null;
        }

        protected abstract String visit(Minecraft mc, AbstractContainerMenu menu, int containerIndex, int containerSlots);

        protected String finishPort(Minecraft mc)
        {
            return "next";
        }

        @Override
        public void cancel(Minecraft mc)
        {
            if (mc != null && mc.player != null && mc.player.containerMenu != mc.player.inventoryMenu)
            {
                closeContainer(mc);
            }
        }
    }

    public static final class StockScanOp extends StockVisitOp
    {
        private final String countVar;

        public StockScanOp(ScriptSession session, String stock, String countVar)
        {
            super(session, stock);
            this.countVar = countVar == null ? "" : countVar.trim();
        }

        @Override
        protected String visit(Minecraft mc, AbstractContainerMenu menu, int containerIndex, int containerSlots)
        {
            this.session.snapshotContainer(this.stockName, menu, containerIndex, containerSlots);
            return "done";
        }

        @Override
        protected String finishPort(Minecraft mc)
        {
            if (!this.countVar.isEmpty())
            {
                final List<ScriptSession.StockEntry> entries = this.session.stockSnapshot.get(this.stockName);
                int stacks = 0;

                if (entries != null)
                {
                    for (final ScriptSession.StockEntry entry : entries)
                    {
                        if (!entry.stack.isEmpty())
                        {
                            stacks++;
                        }
                    }
                }

                this.session.vars.put(this.countVar, Double.valueOf(stacks));
            }

            return "next";
        }
    }

    public static final class StockCountOp extends StockVisitOp
    {
        private final String filter;
        private final String var;
        private final Double threshold;
        private int total;

        public StockCountOp(ScriptSession session, String stock, String filter, String var, Double threshold)
        {
            super(session, stock);
            this.filter = filter == null ? "" : filter;
            this.var = var == null ? "" : var.trim();
            this.threshold = threshold;
        }

        @Override
        protected String visit(Minecraft mc, AbstractContainerMenu menu, int containerIndex, int containerSlots)
        {
            for (int i = 0; i < containerSlots; i++)
            {
                final ItemStack stack = menu.slots.get(i).getItem();

                if (!stack.isEmpty() && matches(stack, this.filter))
                {
                    this.total += stack.getCount();
                }
            }

            return "done";
        }

        @Override
        protected String finishPort(Minecraft mc)
        {
            if (this.threshold != null)
            {
                return this.total >= this.threshold.doubleValue() ? "true" : "false";
            }

            if (!this.var.isEmpty())
            {
                this.session.vars.put(this.var, Double.valueOf(this.total));
            }

            return "next";
        }
    }

    public abstract static class StockExactOp extends StockVisitOp
    {
        protected final String filter;
        protected final int want;
        protected final String gotVar;
        protected final ExactMover mover = new ExactMover();
        protected int got;
        protected int failures;
        protected int guard;

        protected StockExactOp(ScriptSession session, String stock, String filter, int want, String gotVar)
        {
            super(session, stock);
            this.filter = filter == null ? "" : filter;
            this.want = want;
            this.gotVar = gotVar == null ? "" : gotVar.trim();
        }

        @Override
        protected String visit(Minecraft mc, AbstractContainerMenu menu, int containerIndex, int containerSlots)
        {
            if (this.want > 0 && this.got >= this.want)
            {
                return "#finish:next";
            }

            if (this.mover.active())
            {
                final int actual = this.mover.tick(mc, menu);

                if (actual < 0)
                {
                    return null;
                }

                this.got += actual;
                this.failures = actual > 0 ? 0 : this.failures + 1;
                this.guard = 0;

                if (this.failures >= 3)
                {
                    return "done";
                }

                return null;
            }

            this.guard++;

            if (this.guard > 1000)
            {
                return "done";
            }

            final int remaining = this.want > 0 ? this.want - this.got : 8192;
            final LocalPlayer player = mc.player;
            final int planned = this.mover.plan(menu, player, this.sources(menu, player, containerSlots),
                    this.dests(menu, player, containerSlots), this.filter, remaining, 2);

            if (planned <= 0)
            {
                return "done";
            }

            return null;
        }

        protected abstract List<Integer> sources(AbstractContainerMenu menu, LocalPlayer player, int containerSlots);

        protected abstract List<Integer> dests(AbstractContainerMenu menu, LocalPlayer player, int containerSlots);

        @Override
        protected String finishPort(Minecraft mc)
        {
            if (!this.gotVar.isEmpty())
            {
                this.session.vars.put(this.gotVar, Double.valueOf(this.got));
            }

            return "next";
        }

        @Override
        public void cancel(Minecraft mc)
        {
            if (mc != null && mc.player != null)
            {
                returnCarried(mc, mc.player.containerMenu);
            }

            super.cancel(mc);
        }
    }

    public static final class StockTakeOp extends StockExactOp
    {
        public StockTakeOp(ScriptSession session, String stock, String filter, int want, String gotVar)
        {
            super(session, stock, filter, want, gotVar);
        }

        @Override
        protected List<Integer> sources(AbstractContainerMenu menu, LocalPlayer player, int containerSlots)
        {
            final List<Integer> out = new ArrayList<Integer>();

            for (int i = 0; i < containerSlots; i++)
            {
                out.add(Integer.valueOf(i));
            }

            return out;
        }

        @Override
        protected List<Integer> dests(AbstractContainerMenu menu, LocalPlayer player, int containerSlots)
        {
            return playerSlots(menu, player);
        }
    }

    public static final class StockPutOp extends StockExactOp
    {
        public StockPutOp(ScriptSession session, String stock, String filter, int want, String gotVar)
        {
            super(session, stock, filter, want, gotVar);
        }

        @Override
        protected List<Integer> sources(AbstractContainerMenu menu, LocalPlayer player, int containerSlots)
        {
            return playerSlots(menu, player);
        }

        @Override
        protected List<Integer> dests(AbstractContainerMenu menu, LocalPlayer player, int containerSlots)
        {
            final List<Integer> out = new ArrayList<Integer>();

            for (int i = 0; i < containerSlots; i++)
            {
                out.add(Integer.valueOf(i));
            }

            return out;
        }
    }
}
