package com.xiuming.xcore.client.path;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.xiuming.xcore.client.PathBreakOverlay;
import com.xiuming.xcore.client.PathOptions;
import com.xiuming.xcore.client.PathRouteBridge;
import com.xiuming.xcore.log.Log;
import com.xiuming.xcore.path.GoalBlock;
import com.xiuming.xcore.path.GoalNear;
import com.xiuming.xcore.path.GoalWithinXZ;
import com.xiuming.xcore.path.GoalXZ;
import com.xiuming.xcore.path.LayeredPathFollower;
import com.xiuming.xcore.path.MinecraftMoveSimulation;
import com.xiuming.xcore.path.MinecraftPathWorld;
import com.xiuming.xcore.path.MoveInput;
import com.xiuming.xcore.path.MoveProfile;
import com.xiuming.xcore.path.MoveState;
import com.xiuming.xcore.path.PathGoal;
import com.xiuming.xcore.path.PathPos;
import com.xiuming.xcore.path.PathResult;
import com.xiuming.xcore.path.PathRoute;
import com.xiuming.xcore.path.PathStep;
import com.xiuming.xcore.path.PreciseGoal;
import com.xiuming.xcore.path.PreciseGoalStandingNear;
import com.xiuming.xcore.path.PrecisePathResult;
import com.xiuming.xcore.path.PreciseGoalReachXZ;
import com.xiuming.xcore.path.PreciseGoalXZ;
import com.xiuming.xcore.path.MinecraftPathBreakRules;
import com.xiuming.xcore.path.MinecraftPathDriver;
import com.xiuming.xcore.path.MinecraftPathInteraction;
import com.xiuming.xcore.path.MinecraftPathViewControl;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PathCommandService
{
    private static final Log LOG = Log.of("x-core");
    private static final int SCAN_BUDGET = 4096;
    private static final int BREAK_TIMEOUT_TICKS = 1200;
    private static final String[] HELP_KEYS = {
            "xcore.command.path.help.goto",
            "xcore.command.path.help.mine",
            "xcore.command.path.help.stop",
            "xcore.command.path.help.pause",
            "xcore.command.path.help.resume",
            "xcore.command.path.help.status",
            "xcore.command.path.help.help"
    };

    private enum Mode
    {
        NONE,
        GOTO,
        MINE
    }

    private enum Stage
    {
        IDLE,
        GOTO_NO_BREAK,
        GOTO_BREAK,
        MINE_SCAN,
        MINE_APPROACH_NO_BREAK,
        MINE_APPROACH_BREAK,
        MINE_BREAK
    }

    private static Mode mode = Mode.NONE;
    private static Stage stage = Stage.IDLE;
    private static boolean paused;
    private static LocalPlayer player;
    private static Level levelRef;
    private static MinecraftPathDriver driver;
    private static MinecraftPathInteraction interaction;
    private static MinecraftPathWorld pathWorld;
    private static LayeredPathFollower follower;
    private static PathGoal coarseGoal;
    private static PreciseGoal preciseGoal;
    private static BlockPos mineTarget;
    private static BlockPos.MutableBlockPos scanCursor;
    private static final List<BlockPos> mineTargets = new ArrayList<>();
    private static Block targetBlock;
    private static String targetBlockId = "";
    private static int targetX;
    private static int targetY;
    private static int targetZ;
    private static boolean targetHasY;
    private static int segmentFrontierX;
    private static int segmentFrontierZ;
    private static double segmentDistanceSq = Double.POSITIVE_INFINITY;
    private static int segmentCount;
    private static boolean segmentFinal;
    private static boolean segmentRetargeted;
    private static int mineIndex;
    private static int mineDone;
    private static int mineSkipped;
    private static int mineLimit;
    private static int scanMinX;
    private static int scanMaxX;
    private static int scanMinY;
    private static int scanMaxY;
    private static int scanMinZ;
    private static int scanMaxZ;
    private static int scanX;
    private static int scanY;
    private static int scanZ;
    private static boolean scanDone;
    private static boolean breakingStarted;
    private static int breakingTicks;
    private static String lastResult = "";
    private static final boolean PROFILE = Boolean.getBoolean("xcore.path.profile");
    private static long profileMaxNanos;
    private static long profileSumNanos;
    private static int profileTicks;
    private static long lastProfileMaxNanos;
    private static long lastProfileAvgNanos;
    private static int lastProfileTicks;
    private static int hudTicks;

    private PathCommandService()
    {
    }

    public static boolean isTargetUnloaded()
    {
        return mode == Mode.GOTO && !targetChunkLoaded();
    }

    public static boolean isActive()
    {
        return mode != Mode.NONE;
    }

    public static boolean isPaused()
    {
        return paused;
    }

    public static String lastResult()
    {
        return lastResult;
    }

    public static boolean consumeChat(String message)
    {
        final PathCommandParser.Command command = PathCommandParser.parse(message);
        if (!command.consumed())
        {
            return false;
        }

        final Minecraft mc = Minecraft.getInstance();
        try
        {
            if (!command.valid())
            {
                handleParseError(mc, command);
                return true;
            }
            handle(mc, command);
        }
        catch (Throwable throwable)
        {
            LOG.error("path", "command", "command handling failed", throwable);
            lastResult = "error: internal";
            try
            {
                cleanup();
            }
            catch (Throwable ignored)
            {

            }
            sendKey(mc, "xcore.command.path.error.internal");
        }
        return true;
    }

    public static void tick(Minecraft mc)
    {
        if (mode == Mode.NONE)
        {
            return;
        }

        if (mc == null || mc.player == null || mc.level == null || player == null || levelRef == null
                || mc.player != player || mc.level != levelRef || !player.isAlive())
        {
            cleanup();
            return;
        }

        if (paused)
        {
            updateBreakHighlight();
            updateProcessHud(mc);
            return;
        }

        if (mode == Mode.GOTO)
        {
            tickGoto(mc);
        }
        else if (mode == Mode.MINE)
        {
            tickMine(mc);
        }
        updateBreakHighlight();
        updateProcessHud(mc);
    }

    private static void updateProcessHud(Minecraft mc)
    {
        if (mc == null || mc.player == null || mode == Mode.NONE || ++hudTicks < 10)
        {
            return;
        }
        hudTicks = 0;
        final int routePoints = follower != null && follower.running() && follower.route() != null
                ? follower.route().size() : 0;
        final String phase;
        if (paused)
        {
            phase = Component.translatable("xcore.command.path.hud.paused").getString();
        }
        else if (follower == null)
        {
            phase = stageLabel();
        }
        else if (routePoints <= 1)
        {
            phase = Component.translatable("xcore.command.path.hud.planning").getString();
        }
        else
        {
            phase = Component.translatable("xcore.command.path.hud.following").getString();
        }
        final String target = mode == Mode.GOTO ? coordinateText()
                : (targetBlockId.isEmpty() ? "-" : targetBlockId);
        mc.player.displayClientMessage(Component.translatable("xcore.command.path.hud", phase, routePoints, target)
                .withStyle(ChatFormatting.AQUA), true);
    }

    private static void updateBreakHighlight()
    {
        if (mode == Mode.GOTO && follower != null && follower.running())
        {
            final PathPos current = follower.currentBreak();
            final List<PathPos> pending = follower.pendingBreakPositions();
            final List<BlockPos> boxes = new ArrayList<>();
            for (int i = 0; i < pending.size() && boxes.size() < 32; i++)
            {
                final PathPos pos = pending.get(i);
                boxes.add(new BlockPos(pos.x(), pos.y(), pos.z()));
            }
            PathBreakOverlay.show(current == null ? null : new BlockPos(current.x(), current.y(), current.z()), boxes);
        }
        else if (mode == Mode.MINE)
        {
            final List<BlockPos> boxes = new ArrayList<>();
            for (int i = Math.max(0, mineIndex); i < mineTargets.size() && boxes.size() < 32; i++)
            {
                boxes.add(mineTargets.get(i));
            }
            PathBreakOverlay.show(mineTarget, boxes);
        }
        else
        {
            PathBreakOverlay.clear();
        }
    }

    private static void handle(Minecraft mc, PathCommandParser.Command command)
    {
        switch (command.type)
        {
            case GOTO:
                beginGoto(mc, command);
                break;
            case MINE:
                beginMine(mc, command);
                break;
            case STOP:
                handleStop(mc);
                break;
            case PAUSE:
                handlePause(mc);
                break;
            case RESUME:
                handleResume(mc);
                break;
            case STATUS:
                handleStatus(mc);
                break;
            case HELP:
                handleHelp(mc, command.page);
                break;
            default:
                break;
        }
    }

    private static void handleParseError(Minecraft mc, PathCommandParser.Command command)
    {
        if (command.error == PathCommandParser.Error.NUMBER)
        {
            sendKey(mc, "xcore.command.path.error.integer");
            return;
        }

        sendKey(mc, helpKey(command.type));
    }

    private static boolean canStart(Minecraft mc)
    {
        if (mc == null || mc.player == null || mc.level == null)
        {
            sendKey(mc, "xcore.command.path.error.no_world");
            return false;
        }
        return true;
    }

    private static void beginGoto(Minecraft mc, PathCommandParser.Command command)
    {
        if (!canStart(mc))
        {
            return;
        }

        final int[] target = resolveGotoTarget(mc, command);
        if (target == null)
        {
            sendKey(mc, "xcore.command.path.error.integer");
            return;
        }

        final TargetCheck legality = checkTargetStandability(mc, target[0], target[1], target[2], command.hasY);
        if (legality.key != null)
        {
            sendKey(mc, legality.key, legality.args);
            lastResult = "error: " + legality.key;
            LOG.warn("path", "command", "goto rejected target x={} y={} z={} hasY={} reason={}",
                    target[0], target[1], target[2], command.hasY, legality.key);
            return;
        }

        cleanup();
        startControl(mc);
        mode = Mode.GOTO;
        lastResult = "running: goto";
        targetX = target[0];
        targetY = target[1];
        targetZ = target[2];
        targetHasY = command.hasY;
        segmentCount = 0;
        segmentFinal = false;
        segmentDistanceSq = Double.POSITIVE_INFINITY;
        refreshGotoGoals();

        final boolean breakFirst = !PathOptions.preferNoBreak() && PathOptions.breakAllowed();
        stage = breakFirst ? Stage.GOTO_BREAK : Stage.GOTO_NO_BREAK;
        startFollower(mc, breakFirst, coarseGoal, preciseGoal);
        sendKey(mc, "xcore.command.path.started.goto", coordinateText());
        if (!targetChunkLoaded())
        {
            sendKey(mc, "xcore.command.path.target_unloaded", segmentFrontierX, segmentFrontierZ);
        }
        LOG.info("path", "command", "goto x={} y={} z={} hasY={} breakFirst={} targetLoaded={} frontier=({},{})",
                targetX, targetY, targetZ, targetHasY, breakFirst, targetChunkLoaded(),
                segmentFrontierX, segmentFrontierZ);
    }

    private static final class TargetCheck
    {
        final String key;
        final Object[] args;

        TargetCheck(String key, Object... args)
        {
            this.key = key;
            this.args = args;
        }

        static final TargetCheck OK = new TargetCheck(null);
    }

    private static String dangerBlockName(BlockState state)
    {
        if (state.is(Blocks.LAVA) || state.is(Blocks.LAVA_CAULDRON))
        {
            return "岩浆";
        }
        if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE))
        {
            return "火";
        }
        if (state.is(Blocks.MAGMA_BLOCK))
        {
            return "岩浆块";
        }
        if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE))
        {
            return "营火";
        }
        if (state.is(Blocks.CACTUS))
        {
            return "仙人掌";
        }
        if (state.is(Blocks.SWEET_BERRY_BUSH))
        {
            return "甜浆果丛";
        }
        return null;
    }

    private static String firstDanger(BlockState... states)
    {
        for (int i = 0; i < states.length; i++)
        {
            final String danger = dangerBlockName(states[i]);
            if (danger != null)
            {
                return danger;
            }
        }
        return null;
    }

    private static boolean standSurface(BlockState state, Level level, BlockPos.MutableBlockPos pos)
    {
        final VoxelShape shape = state.getCollisionShape(level, pos);
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) <= 1.0D + 1.0E-3D;
    }

    private static TargetCheck checkTargetStandability(Minecraft mc, int tx, int ty, int tz, boolean hasY)
    {
        if (mc == null || mc.level == null || mc.player == null)
        {
            return TargetCheck.OK;
        }
        final Level level = mc.level;
        if (!level.getChunkSource().hasChunk(tx >> 4, tz >> 4))
        {
            return TargetCheck.OK;
        }
        final int minY = level.getMinBuildHeight();
        final int maxY = level.getMaxBuildHeight();
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        if (hasY)
        {
            final int footY = ty;
            if (footY < minY || footY >= maxY)
            {
                return new TargetCheck("xcore.command.path.error.target_air", tx, footY, tz);
            }
            final BlockState foot = level.getBlockState(pos.set(tx, footY, tz));
            final BlockState head = level.getBlockState(pos.set(tx, footY + 1, tz));
            final BlockState support = level.getBlockState(pos.set(tx, footY - 1, tz));
            final String danger = firstDanger(foot, head, support);
            if (danger != null)
            {
                return new TargetCheck("xcore.command.path.error.target_danger", tx, footY, tz, danger);
            }
            if (!foot.getCollisionShape(level, pos.set(tx, footY, tz)).isEmpty()
                    || !head.getCollisionShape(level, pos.set(tx, footY + 1, tz)).isEmpty())
            {
                return new TargetCheck("xcore.command.path.error.target_blocked", tx, footY, tz);
            }
            if (!standSurface(support, level, pos.set(tx, footY - 1, tz)))
            {
                return new TargetCheck("xcore.command.path.error.target_air", tx, footY, tz);
            }
            return TargetCheck.OK;
        }

        final int startY = Math.min(maxY - 2, Math.max(minY + 1, mc.player.getBlockY() + 4));
        for (int y = startY; y >= minY; y--)
        {
            final BlockState ground = level.getBlockState(pos.set(tx, y, tz));
            if (!standSurface(ground, level, pos))
            {
                continue;
            }
            final BlockState foot = level.getBlockState(pos.set(tx, y + 1, tz));
            final BlockState head = level.getBlockState(pos.set(tx, y + 2, tz));
            final String danger = firstDanger(ground, foot, head);
            if (danger != null)
            {
                return new TargetCheck("xcore.command.path.error.target_danger", tx, y + 1, tz, danger);
            }
            return TargetCheck.OK;
        }
        return new TargetCheck("xcore.command.path.error.target_no_ground", tx, tz);
    }

    private static boolean targetChunkLoaded()
    {
        return levelRef != null && levelRef.getChunkSource().hasChunk(targetX >> 4, targetZ >> 4);
    }

    private static int[] loadedFrontier()
    {
        final int pcx = player.getBlockX() >> 4;
        final int pcz = player.getBlockZ() >> 4;
        final int tcx = targetX >> 4;
        final int tcz = targetZ >> 4;
        final int steps = Math.max(Math.abs(tcx - pcx), Math.abs(tcz - pcz));
        if (steps == 0)
        {
            return new int[] { targetX, targetZ };
        }
        for (int i = 0; i <= steps; i++)
        {
            final double t = (double) i / (double) steps;
            final int cx = (int) Math.round(tcx + (pcx - tcx) * t);
            final int cz = (int) Math.round(tcz + (pcz - tcz) * t);
            if (!levelRef.getChunkSource().hasChunk(cx, cz))
            {
                continue;
            }
            final int minX = cx << 4;
            final int minZ = cz << 4;
            final int maxX = minX + 15;
            final int maxZ = minZ + 15;
            final int fx = Math.max(minX, Math.min(maxX, targetX));
            final int fz = Math.max(minZ, Math.min(maxZ, targetZ));
            return new int[] { fx, fz };
        }
        return new int[] { player.getBlockX(), player.getBlockZ() };
    }

    private static void refreshGotoGoals()
    {
        final double tx = targetX + 0.5D;
        final double tz = targetZ + 0.5D;
        final double distance = Math.hypot(tx - player.getX(), tz - player.getZ());
        final boolean loaded = targetChunkLoaded();

        final double lookahead = loaded ? 64.0D : 12.0D;
        segmentRetargeted = false;
        if (loaded && distance <= lookahead)
        {
            setFinalGoals();
            return;
        }

        final double segmentArrivalSlack = 0.5D;
        double threshold = Math.max(0.0D, distance - lookahead + segmentArrivalSlack);
        if (!loaded)
        {
            final int[] frontier = loadedFrontier();
            segmentFrontierX = frontier[0];
            segmentFrontierZ = frontier[1];
            final double frontierDistance = Math.hypot(frontier[0] + 0.5D - tx, frontier[1] + 0.5D - tz);
            threshold = Math.max(threshold, frontierDistance + 4.0D);
        }
        else
        {
            segmentFrontierX = targetX;
            segmentFrontierZ = targetZ;
        }

        threshold = Math.max(0.0D, Math.min(threshold, distance - 1.0D));
        segmentFinal = false;
        coarseGoal = new GoalWithinXZ(targetX, targetZ, threshold);
        preciseGoal = new PreciseGoalReachXZ(tx, tz, threshold);
        segmentDistanceSq = threshold * threshold;
    }

    private static void setFinalGoals()
    {
        segmentFinal = true;
        segmentRetargeted = false;
        if (targetHasY)
        {
            coarseGoal = new GoalBlock(targetX, targetY, targetZ);
            preciseGoal = new PreciseGoalStandingNear(targetX + 0.5D, targetY, targetZ + 0.5D, 0.35D);
        }
        else
        {
            coarseGoal = new GoalXZ(targetX, targetZ);
            preciseGoal = new PreciseGoalXZ(targetX + 0.5D, targetZ + 0.5D, 0.35D);
        }
        segmentFrontierX = targetX;
        segmentFrontierZ = targetZ;
        segmentDistanceSq = 0.0D;
    }

    private static void beginMine(Minecraft mc, PathCommandParser.Command command)
    {
        if (!canStart(mc))
        {
            return;
        }
        if (!PathOptions.breakBlocks())
        {
            sendKey(mc, "xcore.command.path.error.break_disabled");
            return;
        }
        if (!PathOptions.breakAllowed())
        {
            sendKey(mc, "xcore.command.path.error.break_forbidden");
            return;
        }

        final ResourceLocation location = ResourceLocation.tryParse(command.blockId);
        final Block block = location == null ? null : BuiltInRegistries.BLOCK.get(location);
        if (block == null || block == Blocks.AIR)
        {
            sendKey(mc, "xcore.command.path.error.unknown_block", command.blockId);
            return;
        }
        if (MinecraftPathBreakRules.isProtected(block.defaultBlockState()))
        {
            sendKey(mc, "xcore.command.path.error.protected_block", command.blockId);
            return;
        }

        cleanup();
        startControl(mc);
        mode = Mode.MINE;
        lastResult = "running: mine";
        stage = Stage.MINE_SCAN;
        targetBlock = block;
        targetBlockId = command.blockId;
        mineLimit = PathOptions.mineLimit();
        mineDone = 0;
        mineSkipped = 0;
        mineIndex = 0;
        mineTarget = null;
        mineTargets.clear();
        initScan(mc);
        sendKey(mc, "xcore.command.path.started.mine", targetBlockId);
        LOG.info("path", "command", "mine id={} radius={} limit={}", targetBlockId,
                PathOptions.mineRadius(), mineLimit);
    }

    private static void initScan(Minecraft mc)
    {
        final int radius = PathOptions.mineRadius();
        final int px = (int) Math.floor(player.getX());
        final int py = (int) Math.floor(player.getY());
        final int pz = (int) Math.floor(player.getZ());
        scanMinX = px - radius;
        scanMaxX = px + radius;
        scanMinY = Math.max(levelRef.getMinBuildHeight(), py - radius);
        scanMaxY = Math.min(levelRef.getMaxBuildHeight() - 1, py + radius);
        scanMinZ = pz - radius;
        scanMaxZ = pz + radius;
        scanX = scanMinX;
        scanY = scanMinY;
        scanZ = scanMinZ;
        scanDone = false;
        if (scanCursor == null)
        {
            scanCursor = new BlockPos.MutableBlockPos();
        }
    }

    private static int[] resolveGotoTarget(Minecraft mc, PathCommandParser.Command command)
    {
        if (mc == null || mc.player == null)
        {
            return null;
        }
        final double x = command.relativeX ? Math.floor(mc.player.getX() + command.offsetX) : command.x;
        final double y = command.hasY
                ? (command.relativeY ? Math.floor(mc.player.getY() + command.offsetY) : command.y)
                : 0.0D;
        final double z = command.relativeZ ? Math.floor(mc.player.getZ() + command.offsetZ) : command.z;
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || Math.abs(x) > 30000000.0D || Math.abs(y) > 30000000.0D || Math.abs(z) > 30000000.0D)
        {
            return null;
        }
        return new int[] { (int) x, (int) Math.floor(y), (int) z };
    }

    private static void startControl(Minecraft mc)
    {
        player = mc.player;
        levelRef = mc.level;
        driver = new MinecraftPathDriver(player);

        interaction = new MinecraftPathInteraction(mc);
        pathWorld = new MinecraftPathWorld(levelRef, player);
        paused = false;
        PathRouteBridge.clear();
    }

    private static void startFollower(Minecraft mc, boolean allowMining, PathGoal coarse, PreciseGoal precise)
    {
        if (follower != null)
        {
            follower.cancel();
        }
        coarseGoal = coarse;
        preciseGoal = precise;
        final MinecraftMoveSimulation simulation = new MinecraftMoveSimulation(player);
        final MoveState startState = simulation.initialState();
        final MoveProfile startProfile = simulation.profile();
        LOG.info("path", "command",
                "follow start pos=({},{},{}) onGround={} v=({},{},{}) yaw={} flying={} passenger={} gameMode={} profile moveSpeed={} gravity={} step={} jump={} canSprint={} body={}x{}",
                startState.x(), startState.y(), startState.z(), startState.onGround(), startState.vx(),
                startState.vy(), startState.vz(), startState.yaw(), player.getAbilities().flying, player.isPassenger(),
                mc.gameMode.getPlayerMode(), startProfile.moveSpeed(), startProfile.gravity(), startProfile.stepHeight(),
                startProfile.jumpStrength(), startProfile.canSprint(),
                startProfile.width(false, false), startProfile.height(false, false));
        follower = new LayeredPathFollower(pathWorld, simulation, coarse, precise,
                PathOptions.coarseSettings(allowMining), PathOptions.preciseSettings(), PathOptions.specialSettings(),
                interaction, PathOptions.parkour(), PathOptions.maxTicks());
        PathRouteBridge.clear();
    }

    private static void tickGoto(Minecraft mc)
    {
        if (stage == Stage.GOTO_BREAK && !PathOptions.breakAllowed())
        {
            finishError(mc, "xcore.command.path.error.break_forbidden");
            return;
        }
        if (follower == null)
        {
            finishFailure(mc, "follower missing");
            return;
        }

        if (!segmentFinal && !segmentRetargeted && follower.running())
        {
            final double tx = targetX + 0.5D;
            final double tz = targetZ + 0.5D;
            final double distToTarget = Math.hypot(tx - player.getX(), tz - player.getZ());
            final double ringRadius = Math.sqrt(Math.max(0.0D, segmentDistanceSq));
            if (distToTarget - ringRadius <= 4.5D)
            {
                refreshGotoGoals();
                segmentRetargeted = true;
                follower.retarget(coarseGoal, preciseGoal);
                LOG.info("path", "command", "segment early retarget final={} loaded={} ringRadius={}",
                        segmentFinal, targetChunkLoaded(), String.format(java.util.Locale.ROOT, "%.1f", Math.sqrt(Math.max(0.0D, segmentDistanceSq))));
            }
        }

        final MoveInput stepInput = followerNext();
        final LayeredPathFollower.Status status = follower.status();
        if (status == LayeredPathFollower.Status.ARRIVED && !segmentFinal)
        {
            final double previousDistance = segmentDistanceSq;
            segmentCount++;
            if (segmentCount > 512)
            {
                applyFollowerInput(mc, null);
                finishError(mc, "xcore.command.path.error.unloaded_stalled");
                return;
            }
            refreshGotoGoals();
            if (!segmentFinal && segmentDistanceSq > previousDistance + 1.0D)
            {
                applyFollowerInput(mc, null);
                LOG.info("path", "command", "segment stalled previousDistance={} nextDistance={} frontier=({},{})",
                        previousDistance, segmentDistanceSq, segmentFrontierX, segmentFrontierZ);
                finishError(mc, "xcore.command.path.error.unloaded_stalled");
                return;
            }
            startFollower(mc, stage == Stage.GOTO_BREAK, coarseGoal, preciseGoal);

            final MoveInput carry = followerNext();
            applyFollowerInput(mc, carry != null ? carry : MoveInput.idle(player.getYRot()));
            publishRoute();
            return;
        }

        applyFollowerInput(mc, stepInput);
        if (status == LayeredPathFollower.Status.RUNNING)
        {
            publishRoute();

            if (follower.ticks() % 10 == 0)
            {
                logProgress("goto");
            }
            return;
        }
        if (status == LayeredPathFollower.Status.ARRIVED)
        {
            finishGotoSuccess(mc);
            return;
        }
        if (status == LayeredPathFollower.Status.FAILED)
        {
            LOG.info("path", "command", "goto attempt failed stage={} reason={} plans={} coarse={} precise={} preciseInfo={} searchStatus={} coarsePath={}",
                    stage, follower.failReason(), follower.plans(),
                    follower.lastCoarse() == null ? "-" : follower.lastCoarse().status(),
                    follower.lastPrecise() == null ? "-" : follower.lastPrecise().status(),
                    preciseSummary(), follower.lastSearchStatus(), coarsePathSummary());
            if (stage == Stage.GOTO_NO_BREAK && PathOptions.breakAllowed())
            {
                final String reason = follower.failReason();
                stage = Stage.GOTO_BREAK;
                refreshGotoGoals();
                startFollower(mc, true, coarseGoal, preciseGoal);
                sendKey(mc, "xcore.command.path.no_break_retry");
                LOG.info("path", "command", "no-break failed, retry with breaking: {}", reason);
            }
            else
            {
                if (stage == Stage.GOTO_NO_BREAK && !PathOptions.breakBlocks())
                {
                    sendKey(mc, "xcore.command.path.error.break_disabled_no_route");
                }
                finishFailure(mc, follower.failReason());
            }
            return;
        }
        finishFailure(mc, "cancelled");
    }

    private static void tickMine(Minecraft mc)
    {
        if (!PathOptions.breakAllowed())
        {
            finishError(mc, "xcore.command.path.error.break_forbidden");
            return;
        }

        if (stage == Stage.MINE_SCAN)
        {
            tickMineScan(mc);
            return;
        }

        if (mineTarget == null)
        {
            beginNextMineTarget(mc);
            return;
        }

        final BlockState current = levelRef.getBlockState(mineTarget);
        if (current.isAir())
        {
            mineDone++;
            clearMineTarget(mc);
            beginNextMineTarget(mc);
            return;
        }
        if (current.getBlock() != targetBlock)
        {
            mineSkipped++;
            clearMineTarget(mc);
            beginNextMineTarget(mc);
            return;
        }

        if (stage == Stage.MINE_APPROACH_NO_BREAK || stage == Stage.MINE_APPROACH_BREAK)
        {
            tickMineApproach(mc);
        }
        else if (stage == Stage.MINE_BREAK)
        {
            tickMineBreak(mc);
        }
    }

    private static void tickMineScan(Minecraft mc)
    {
        int budget = SCAN_BUDGET;
        while (!scanDone && budget-- > 0)
        {
            final BlockPos pos = scanCursor.set(scanX, scanY, scanZ);
            if (levelRef.getChunkSource().hasChunk(scanX >> 4, scanZ >> 4))
            {
                final BlockState state = levelRef.getBlockState(pos);
                if (state.getBlock() == targetBlock && !MinecraftPathBreakRules.isProtected(state))
                {
                    mineTargets.add(pos.immutable());
                }
            }
            advanceScan();
        }

        if (!scanDone)
        {
            return;
        }

        final double px = player.getX();
        final double py = player.getY();
        final double pz = player.getZ();
        mineTargets.sort(Comparator.comparingDouble((BlockPos pos) -> {
            final double dx = pos.getX() + 0.5D - px;
            final double dy = pos.getY() + 0.5D - py;
            final double dz = pos.getZ() + 0.5D - pz;
            return dx * dx + dy * dy + dz * dz;
        }));
        if (mineTargets.size() > mineLimit)
        {
            mineTargets.subList(mineLimit, mineTargets.size()).clear();
        }
        if (mineTargets.isEmpty())
        {
            final String id = targetBlockId;
            lastResult = "mine: none " + id;
            cleanup();
            sendKey(mc, "xcore.command.path.mine.none", id);
            LOG.info("path", "command", "mine found no reachable candidates id={}", id);
            return;
        }
        beginNextMineTarget(mc);
    }

    private static void advanceScan()
    {
        scanX++;
        if (scanX > scanMaxX)
        {
            scanX = scanMinX;
            scanZ++;
            if (scanZ > scanMaxZ)
            {
                scanZ = scanMinZ;
                scanY++;
                if (scanY > scanMaxY)
                {
                    scanDone = true;
                }
            }
        }
    }

    private static void beginNextMineTarget(Minecraft mc)
    {
        while (mineIndex < mineTargets.size())
        {
            final BlockPos candidate = mineTargets.get(mineIndex++);
            if (!levelRef.getChunkSource().hasChunk(candidate.getX() >> 4, candidate.getZ() >> 4))
            {
                mineSkipped++;
                continue;
            }
            final BlockState state = levelRef.getBlockState(candidate);
            if (state.getBlock() != targetBlock)
            {
                mineSkipped++;
                continue;
            }
            if (MinecraftPathBreakRules.isProtected(state))
            {
                mineSkipped++;
                continue;
            }

            mineTarget = candidate;
            breakingStarted = false;
            breakingTicks = 0;
            PathRouteBridge.clear();
            if (tryStartBreaking(mc))
            {
                return;
            }

            final boolean mineWithBreaking = !PathOptions.preferNoBreak() && PathOptions.breakAllowed();
            startMineApproach(mc, mineWithBreaking, mineWithBreaking);
            return;
        }

        finishMineSuccess(mc);
    }

    private static void startMineApproach(Minecraft mc, boolean allowMining, boolean breakStage)
    {
        final PathGoal coarse = new GoalNear(mineTarget.getX(), mineTarget.getY(), mineTarget.getZ(), 2.5D);
        final PreciseGoal precise = new PreciseGoalStandingNear(mineTarget.getX() + 0.5D, mineTarget.getY(),
                mineTarget.getZ() + 0.5D, 3.0D);
        stage = breakStage ? Stage.MINE_APPROACH_BREAK : Stage.MINE_APPROACH_NO_BREAK;
        startFollower(mc, allowMining, coarse, precise);
    }

    private static void applyFollowerInput(Minecraft mc, MoveInput input)
    {
        if (input == null && follower != null && follower.running())
        {

            input = MoveInput.idle(mc.player == null ? 0.0F : mc.player.getYRot());
        }
        if (input != null)
        {
            if (driver != null)
            {
                if (!driver.attached())
                {
                    driver.attach();
                }
                MinecraftPathViewControl.activate(mc);
                driver.apply(input);
            }
            return;
        }

        releaseControl();
    }

    private static void releaseControl()
    {
        if (driver != null)
        {
            driver.release();
            driver.detach();
        }
        MinecraftPathViewControl.deactivate(Minecraft.getInstance());
    }

    private static void tickMineApproach(Minecraft mc)
    {
        if (follower == null)
        {
            skipMineTarget(mc, "approach missing");
            return;
        }
        applyFollowerInput(mc, followerNext());

        final LayeredPathFollower.Status status = follower.status();
        if (status == LayeredPathFollower.Status.RUNNING)
        {
            publishRoute();
            return;
        }
        if (status == LayeredPathFollower.Status.ARRIVED)
        {
            releaseControl();
            interaction.stopBreak();
            breakingStarted = false;
            breakingTicks = 0;
            stage = Stage.MINE_BREAK;
            PathRouteBridge.clear();
            return;
        }
        if (status == LayeredPathFollower.Status.FAILED)
        {
            LOG.info("path", "command", "mine approach attempt failed stage={} reason={} plans={} coarse={} precise={} preciseInfo={} coarsePath={}",
                    stage, follower.failReason(), follower.plans(),
                    follower.lastCoarse() == null ? "-" : follower.lastCoarse().status(),
                    follower.lastPrecise() == null ? "-" : follower.lastPrecise().status(),
                    preciseSummary(), coarsePathSummary());
            if (stage == Stage.MINE_APPROACH_NO_BREAK && PathOptions.breakAllowed())
            {
                stage = Stage.MINE_APPROACH_BREAK;
                startMineApproach(mc, true, true);
                LOG.info("path", "command", "mine approach no-break failed, retry with breaking: {}",
                        follower.failReason());
            }
            else
            {
                skipMineTarget(mc, follower.failReason());
            }
            return;
        }
        skipMineTarget(mc, "approach cancelled");
    }

    private static boolean tryStartBreaking(Minecraft mc)
    {
        final PathPos pos = pathPos(mineTarget);
        if (driver != null)
        {
            driver.release();
            driver.detach();
        }
        MinecraftPathViewControl.activate(mc);
        if (!interaction.beginBreak(pos))
        {
            MinecraftPathViewControl.deactivate(mc);
            return false;
        }
        stage = Stage.MINE_BREAK;
        breakingStarted = true;
        breakingTicks = 0;
        PathRouteBridge.clear();
        return true;
    }

    private static void tickMineBreak(Minecraft mc)
    {
        final PathPos pos = pathPos(mineTarget);
        if (!breakingStarted)
        {
            if (!tryStartBreaking(mc))
            {
                skipMineTarget(mc, "break unavailable");
                return;
            }
            return;
        }

        breakingTicks++;
        final boolean air = interaction.tickBreak(pos);
        final BlockState now = levelRef.getBlockState(mineTarget);
        if (air || now.isAir())
        {
            mineDone++;
            clearMineTarget(mc);
            beginNextMineTarget(mc);
            return;
        }
        if (now.getBlock() != targetBlock)
        {
            mineSkipped++;
            clearMineTarget(mc);
            beginNextMineTarget(mc);
            return;
        }
        if (breakingTicks > BREAK_TIMEOUT_TICKS)
        {
            LOG.warn("path", "command", "break timed out target={}", mineTarget);
            skipMineTarget(mc, "break timeout");
        }
    }

    private static void skipMineTarget(Minecraft mc, String reason)
    {
        mineSkipped++;
        LOG.info("path", "command", "mine skip target={} reason={}", mineTarget, reason);
        clearMineTarget(mc);
        beginNextMineTarget(mc);
    }

    private static void clearMineTarget(Minecraft mc)
    {
        if (interaction != null)
        {
            interaction.stopBreak();
        }
        if (follower != null)
        {
            follower.cancel();
            follower = null;
        }
        releaseControl();
        breakingStarted = false;
        breakingTicks = 0;
        mineTarget = null;
        stage = Stage.MINE_SCAN;
        PathRouteBridge.clear();
    }

    private static void finishMineSuccess(Minecraft mc)
    {
        final int done = mineDone;
        final int skipped = mineSkipped;
        final String id = targetBlockId;
        lastResult = "mine: done mined=" + done + " skipped=" + skipped;
        cleanup();
        sendKey(mc, "xcore.command.path.mine.done", done, skipped);
        LOG.info("path", "command", "mine done id={} mined={} skipped={}", id, done, skipped);
    }

    private static void finishGotoSuccess(Minecraft mc)
    {
        logProfile("goto");
        final String target = coordinateText();
        lastResult = "arrived: " + target;
        cleanup();
        sendKey(mc, "xcore.command.path.arrived", target);
        LOG.info("path", "command", "goto arrived target={}", target);
    }

    private static void finishFailure(Minecraft mc, String reason)
    {
        logProfile("failure");
        final String detail = reason == null ? "" : reason;
        lastResult = "failed: " + detail;
        LOG.warn("path", "command", "task failed: {}", detail);
        cleanup();
        sendKey(mc, "xcore.command.path.failed", detail);
    }

    private static void finishError(Minecraft mc, String key)
    {
        logProfile("error");
        lastResult = "error: " + key;
        LOG.warn("path", "command", "task error: {}", key);
        cleanup();
        sendKey(mc, key);
    }

    private static void handleStop(Minecraft mc)
    {
        if (mode == Mode.NONE)
        {
            sendKey(mc, "xcore.command.path.idle");
            return;
        }
        lastResult = "stopped";
        cleanup();
        sendKey(mc, "xcore.command.path.stopped");
        LOG.info("path", "command", "stopped");
    }

    private static void handlePause(Minecraft mc)
    {
        if (mode == Mode.NONE)
        {
            sendKey(mc, "xcore.command.path.idle");
            return;
        }
        if (paused)
        {
            sendKey(mc, "xcore.command.path.already_paused");
            return;
        }
        paused = true;
        releaseControl();
        if (interaction != null)
        {
            interaction.stopBreak();
        }
        breakingStarted = false;
        breakingTicks = 0;
        sendKey(mc, "xcore.command.path.paused");
        LOG.info("path", "command", "pause");
    }

    private static void handleResume(Minecraft mc)
    {
        if (mode == Mode.NONE)
        {
            sendKey(mc, "xcore.command.path.idle");
            return;
        }
        if (!paused)
        {
            sendKey(mc, "xcore.command.path.not_paused");
            return;
        }
        paused = false;
        sendKey(mc, "xcore.command.path.resumed");
        LOG.info("path", "command", "resume");
    }

    private static void handleStatus(Minecraft mc)
    {
        if (mode == Mode.NONE)
        {
            sendKey(mc, "xcore.command.path.status.none");
            return;
        }
        final String task;
        if (mode == Mode.GOTO)
        {
            task = "goto " + coordinateText();
        }
        else
        {
            task = "mine " + targetBlockId + " " + (mineIndex - (mineTarget == null ? 0 : 1)) + "/" + mineTargets.size();
        }
        final String progress = mode == Mode.MINE
                ? Component.translatable("xcore.command.path.mine.progress", mineDone, mineSkipped).getString()
                : "-";
        final String pausedText = Component.translatable(paused
                ? "xcore.command.path.paused.yes" : "xcore.command.path.paused.no").getString();
        final int routePoints = follower != null && follower.running() && follower.route() != null
                ? follower.route().size() : 0;
        sendKey(mc, "xcore.command.path.status", task, stageLabel(), pausedText, routePoints, progress);
        sendComponent(mc, Component.translatable("xcore.command.path.status.route_legend",
                Component.literal("蓝色").withStyle(ChatFormatting.BLUE),
                Component.literal("青色").withStyle(ChatFormatting.AQUA),
                Component.literal("橙色").withStyle(ChatFormatting.GOLD)));
    }

    private static void handleHelp(Minecraft mc, int page)
    {
        if (page < 1 || page > PathCommandParser.HELP_PAGES)
        {
            sendKey(mc, "xcore.command.path.error.page", PathCommandParser.HELP_PAGES);
            return;
        }
        sendKey(mc, "xcore.command.path.help.header", page, PathCommandParser.HELP_PAGES);
        final int start = (page - 1) * PathCommandParser.HELP_PAGE_SIZE;
        final int end = Math.min(HELP_KEYS.length, start + PathCommandParser.HELP_PAGE_SIZE);
        for (int i = start; i < end; i++)
        {
            sendHelpLine(mc, HELP_KEYS[i]);
        }
    }

    private static void publishRoute()
    {
        if (!PathOptions.routeDisplay())
        {
            PathRouteBridge.clear();
            return;
        }
        if (follower == null || !follower.running())
        {
            PathRouteBridge.clear();
            return;
        }
        final PathRoute route = follower.route();
        if (route == null || route.size() < 2)
        {
            PathRouteBridge.clear();
            return;
        }
        final int color = follower.usedSpecial() ? 0xFFFFB020
                : (follower.usedDirect() ? 0xFF39E1FF : 0xFF57A8FF);
        PathRouteBridge.show(route, color);
    }

    private static String stageLabel()
    {
        final String key;
        switch (stage)
        {
            case GOTO_NO_BREAK:
                key = "goto_no_break";
                break;
            case GOTO_BREAK:
                key = "goto_break";
                break;
            case MINE_SCAN:
                key = "mine_scan";
                break;
            case MINE_APPROACH_NO_BREAK:
                key = "mine_approach_no_break";
                break;
            case MINE_APPROACH_BREAK:
                key = "mine_approach_break";
                break;
            case MINE_BREAK:
                key = "mine_break";
                break;
            default:
                key = "idle";
                break;
        }
        return Component.translatable("xcore.command.path.stage." + key).getString();
    }

    private static String coordinateText()
    {
        return targetHasY ? targetX + " " + targetY + " " + targetZ : targetX + " " + targetZ;
    }

    private static String preciseSummary()
    {
        final PrecisePathResult result = follower == null ? null : follower.lastPrecise();
        if (result == null)
        {
            return "-";
        }
        final MoveState start = result.startState();
        final MoveState end = result.finalState();
        return "visited=" + result.visitedNodes() + " ms=" + result.elapsedMillis() + " ticks=" + result.ticks()
                + " start=(" + start.x() + "," + start.y() + "," + start.z() + ",ground=" + start.onGround() + ")"
                + " end=(" + end.x() + "," + end.y() + "," + end.z() + ",ground=" + end.onGround() + ")";
    }

    private static String coarsePathSummary()
    {
        final PathResult result = follower == null ? null : follower.lastCoarse();
        if (result == null || result.path() == null || result.path().isEmpty())
        {
            return "-";
        }
        final List<PathStep> path = result.path();
        final StringBuilder out = new StringBuilder();
        out.append(path.size()).append(':');
        final int limit = Math.min(path.size(), 10);
        for (int i = 0; i < limit; i++)
        {
            final PathStep step = path.get(i);
            out.append(' ').append(step.position());
            if (!step.mined().isEmpty())
            {
                out.append(" mine=").append(step.mined());
            }
        }

        out.append(" end=").append(result.end())
                .append(" partial=").append(result.partial())
                .append(" visited=").append(result.visitedNodes())
                .append(" ms=").append(result.elapsedMillis());
        return out.toString();
    }

    private static void logProgress(String label)
    {
        if (follower == null || player == null)
        {
            return;
        }
        final com.xiuming.xcore.path.MoveState live =
                new com.xiuming.xcore.path.MinecraftMoveSimulation(player).initialState();
        final float wrapYaw = com.xiuming.xcore.path.AngleUtil.wrapDegrees(live.yaw());
        LOG.info("path", "command",
                "progress label={} tick={} stage={} target=({},{},{}) hasY={} pos=({},{},{}) yaw={} vh={} ground={} coarse={} wallMs={} precise={} tech={} watchdog={}",
                label, follower.ticks(), follower.stageInfo(), targetX, targetY, targetZ, targetHasY,
                r2(live.x()), r2(live.y()), r2(live.z()), r1(wrapYaw),
                r2(Math.hypot(live.vx(), live.vz())), live.onGround(),
                follower.lastCoarse() == null ? "-" : follower.lastCoarse().status(),
                follower.lastSearchWallMillis(),
                follower.lastPrecise() == null ? "-" : follower.lastPrecise().status(),
                follower.techniqueSolves(), follower.watchdogRecoveries());
    }

    private static String r1(double v) { return String.format(java.util.Locale.ROOT, "%.1f", Double.valueOf(v)); }
    private static String r2(double v) { return String.format(java.util.Locale.ROOT, "%.2f", Double.valueOf(v)); }

    private static String helpKey(PathCommandParser.Type type)
    {
        switch (type)
        {
            case GOTO:
                return HELP_KEYS[0];
            case MINE:
                return HELP_KEYS[1];
            case STOP:
                return HELP_KEYS[2];
            case PAUSE:
                return HELP_KEYS[3];
            case RESUME:
                return HELP_KEYS[4];
            case STATUS:
                return HELP_KEYS[5];
            case HELP:
                return HELP_KEYS[6];
            default:
                return HELP_KEYS[6];
        }
    }

    private static PathPos pathPos(BlockPos pos)
    {
        return new PathPos(pos.getX(), pos.getY(), pos.getZ());
    }

    private static MoveInput followerNext()
    {
        final long start = System.nanoTime();
        final MoveInput input = follower.next();
        final long elapsed = System.nanoTime() - start;
        profileTicks++;
        profileSumNanos += elapsed;
        if (elapsed > profileMaxNanos)
        {
            profileMaxNanos = elapsed;
        }
        return input;
    }

    private static void logProfile(String label)
    {
        if (profileTicks == 0)
        {
            return;
        }
        lastProfileTicks = profileTicks;
        lastProfileMaxNanos = profileMaxNanos;
        lastProfileAvgNanos = profileSumNanos / profileTicks;
        if (PROFILE)
        {
            LOG.info("path", "profile", "{} ticks={} maxMs={} avgMs={}", label, profileTicks,
                    profileMaxNanos / 1000000.0D, profileSumNanos / 1000000.0D / profileTicks);
        }
        profileTicks = 0;
        profileMaxNanos = 0L;
        profileSumNanos = 0L;
    }

    public static double lastFollowerMaxMillis()
    {
        return lastProfileMaxNanos / 1000000.0D;
    }

    public static double lastFollowerAvgMillis()
    {
        return lastProfileAvgNanos / 1000000.0D;
    }

    public static int lastFollowerTicks()
    {
        return lastProfileTicks;
    }

    private static void sendKey(Minecraft mc, String key, Object... args)
    {
        if (mc != null && mc.player != null)
        {
            final ChatFormatting color = severity(key);
            final Component prefix = Component.literal("[X-Core] ").withStyle(color, ChatFormatting.BOLD);
            mc.player.displayClientMessage(prefix.copy().append(Component.translatable(key, args).withStyle(color)), false);
        }
    }

    private static void sendComponent(Minecraft mc, Component body)
    {
        if (mc != null && mc.player != null)
        {
            final Component prefix = Component.literal("[X-Core] ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
            mc.player.displayClientMessage(prefix.copy().append(body.copy().withStyle(ChatFormatting.GRAY)), false);
        }
    }

    private static void sendHelpLine(Minecraft mc, String key)
    {
        if (mc == null || mc.player == null)
        {
            return;
        }
        final String text = Component.translatable(key).getString();
        Component line = Component.empty();
        int index = 0;
        while (index < text.length())
        {
            final int hash = text.indexOf('#', index);
            if (hash < 0)
            {
                line = line.copy().append(Component.literal(text.substring(index)).withStyle(ChatFormatting.GRAY));
                break;
            }
            if (hash > index)
            {
                line = line.copy().append(Component.literal(text.substring(index, hash)).withStyle(ChatFormatting.GRAY));
            }
            int end = hash + 1;
            while (end < text.length())
            {
                final char c = text.charAt(end);
                if (Character.isWhitespace(c) || c == '—' || c == '/')
                {
                    break;
                }
                end++;
            }
            line = line.copy().append(Component.literal(text.substring(hash, end)).withStyle(ChatFormatting.GOLD));
            index = end;
        }
        final Component prefix = Component.literal("[X-Core] ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
        mc.player.displayClientMessage(prefix.copy().append(line), false);
    }

    private static ChatFormatting severity(String key)
    {
        if (key.contains(".error") || key.contains(".failed") || key.endsWith(".none"))
        {
            return ChatFormatting.RED;
        }
        if (key.contains("no_break_retry") || key.contains(".paused") || key.contains("unloaded")
                || key.contains(".busy") || key.contains("forbidden"))
        {
            return ChatFormatting.YELLOW;
        }
        if (key.contains(".arrived") || key.contains(".done") || key.contains(".resumed"))
        {
            return ChatFormatting.GREEN;
        }
        return ChatFormatting.AQUA;
    }

    private static void cleanup()
    {
        if (player != null)
        {
            player.displayClientMessage(Component.empty(), true);
        }
        hudTicks = 0;
        if (follower != null)
        {
            follower.cancel();
            follower = null;
        }
        if (interaction != null)
        {
            interaction.stopBreak();
            interaction = null;
        }
        releaseControl();
        driver = null;
        pathWorld = null;
        segmentFinal = false;
        PathRouteBridge.clear();
        PathBreakOverlay.clear();
        mode = Mode.NONE;
        stage = Stage.IDLE;
        paused = false;
        player = null;
        levelRef = null;
        coarseGoal = null;
        preciseGoal = null;
        mineTarget = null;
        mineTargets.clear();
        targetBlock = null;
        targetBlockId = "";
        targetX = 0;
        targetY = 0;
        targetZ = 0;
        targetHasY = false;
        mineIndex = 0;
        mineDone = 0;
        mineSkipped = 0;
        mineLimit = 0;
        scanDone = false;
        breakingStarted = false;
        breakingTicks = 0;
    }
}
