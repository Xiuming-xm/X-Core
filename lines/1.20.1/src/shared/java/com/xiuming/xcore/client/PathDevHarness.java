package com.xiuming.xcore.client;

import java.util.Locale;

import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.log.Log;
import com.xiuming.xcore.path.GoalBlock;
import com.xiuming.xcore.path.LayeredPathFollower;
import com.xiuming.xcore.path.MinecraftMoveSimulation;
import com.xiuming.xcore.path.MinecraftPathDriver;
import com.xiuming.xcore.path.MinecraftPathInteraction;
import com.xiuming.xcore.path.MinecraftPathWorld;
import com.xiuming.xcore.path.MoveInput;
import com.xiuming.xcore.path.PathRoute;
import com.xiuming.xcore.path.PathSettings;
import com.xiuming.xcore.path.PreciseGoalStandingNear;
import com.xiuming.xcore.path.PrecisePathSettings;
import com.xiuming.xcore.path.SpecialParkourFinder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class PathDevHarness
{
    private static final Log LOG = Log.of("xcore-path-selftest");
    private static final boolean ENABLED = Boolean.getBoolean("xcore.selftest.path");
    private static final String SCREENSHOT_NAME = System.getProperty("xcore.selftest.screenshot", "").trim();

    private static final class Case
    {
        final String name;
        final double sx;
        final double sy;
        final double sz;
        final int gx;
        final int gy;
        final int gz;
        final boolean parkour;
        final boolean accelerate;
        final boolean breakBlocks;
        final int maxTicks;
        final boolean expectArrive;
        final boolean expectSpecial;

        Case(String name, double sx, double sy, double sz, int gx, int gy, int gz,
                boolean parkour, boolean accelerate, boolean breakBlocks, int maxTicks,
                boolean expectArrive, boolean expectSpecial)
        {
            this.name = name;
            this.sx = sx;
            this.sy = sy;
            this.sz = sz;
            this.gx = gx;
            this.gy = gy;
            this.gz = gz;
            this.parkour = parkour;
            this.accelerate = accelerate;
            this.breakBlocks = breakBlocks;
            this.maxTicks = maxTicks;
            this.expectArrive = expectArrive;
            this.expectSpecial = expectSpecial;
        }
    }

    private static final Case[] CASES = new Case[] {
        new Case("walk-arbitrary-angle", 202.5D, 201.0D, 201.5D, 206, 201, 202, false, false, false, 220, true, false),
        new Case("step-up", 202.5D, 201.0D, 206.5D, 212, 202, 206, false, false, false, 220, true, false),
        new Case("gap2-direct-fallback", 202.5D, 201.0D, 210.5D, 211, 201, 210, false, false, false, 240, true, false),
        new Case("gap4-parkour-off", 202.5D, 201.0D, 214.5D, 213, 201, 214, false, false, false, 260, false, false),
        new Case("gap4-parkour-on", 202.5D, 201.0D, 214.5D, 213, 201, 214, true, false, false, 300, true, true),
        new Case("accel-off", 202.5D, 201.0D, 218.5D, 224, 201, 218, false, false, false, 300, true, false),
        new Case("accel-on", 202.5D, 201.0D, 218.5D, 224, 201, 218, false, true, false, 300, true, false),
        new Case("mining", 202.5D, 201.0D, 226.5D, 212, 201, 226, false, false, true, 500, true, false),
        new Case("unreachable", 202.5D, 201.0D, 222.5D, 212, 201, 222, false, false, false, 220, false, false)
    };

    private static boolean active;
    private static boolean finished;
    private static int state;
    private static int wait;
    private static int globalTicks;
    private static int pass;
    private static int fail;

    private static volatile boolean setupDone;
    private static volatile boolean teleportDone;
    private static volatile Throwable setupError;
    private static boolean configChecked;

    private static int testIndex;
    private static boolean caseStarted;
    private static int casePhase;
    private static Case current;
    private static LayeredPathFollower follower;
    private static MinecraftPathDriver driver;
    private static MinecraftPathInteraction interaction;
    private static int runTicks;
    private static int caseWait;
    private static int teleports;
    private static boolean sawStrafe;
    private static boolean sawArbitrary;
    private static boolean anyRoute;
    private static boolean anyRouteRendered;
    private static boolean screenshotRequested;
    private static int maxRoutePoints;
    private static int accelOffTicks = -1;
    private static int accelOnTicks = -1;
    private static LayeredPathFollower.Status resultStatus = LayeredPathFollower.Status.CANCELLED;
    private static boolean resultSpecial;
    private static boolean resultDirect;
    private static int resultTicks = -1;
    private static String resultReason = "";
    private static String resultPlans = "";
    private static String resultCoarse = "";
    private static String resultPrecise = "";

    private PathDevHarness()
    {
    }

    public static void tick(Minecraft mc)
    {
        if (!ENABLED || finished)
        {
            return;
        }
        if (mc == null || mc.player == null || mc.level == null || mc.getSingleplayerServer() == null)
        {
            return;
        }
        if (!active)
        {
            active = true;
            LOG.info("selftest", "start", "PATH SELFTEST START");
            System.out.println("[SELFTEST-PATH] START");
            System.out.flush();
        }
        if (++globalTicks > 9000)
        {
            abort(mc, "global timeout state=" + state + " test=" + testIndex);
            return;
        }
        switch (state)
        {
            case 0:
                state0(mc);
                break;
            case 1:
                state1(mc);
                break;
            case 2:
                state2(mc);
                break;
            case 3:
                state3(mc);
                break;
            case 4:
                state4(mc);
                break;
            default:
                break;
        }
    }

    private static void state0(Minecraft mc)
    {
        if (++wait < 30)
        {
            return;
        }
        wait = 0;
        setPathFlags(mc, false, false, false);
        setupDone = false;
        setupError = null;
        if (!setupArena(mc))
        {
            abort(mc, "no integrated server");
            return;
        }
        state = 1;
    }

    private static void state1(Minecraft mc)
    {
        if (!setupDone)
        {
            return;
        }
        if (setupError != null)
        {
            abort(mc, "arena setup failed: " + setupError);
            return;
        }
        requestTeleport(mc, 202.5D, 201.0D, 202.5D, -90.0F);
        wait = 0;
        teleports = 0;
        state = 2;
    }

    private static void state2(Minecraft mc)
    {
        if (!teleportDone)
        {
            return;
        }
        if (++wait < 12)
        {
            return;
        }
        final LocalPlayer player = mc.player;
        if (player.distanceToSqr(202.5D, 201.0D, 202.5D) > 2.25D)
        {
            if (wait < 60)
            {
                return;
            }
            if (teleports++ < 2)
            {
                requestTeleport(mc, 202.5D, 201.0D, 202.5D, -90.0F);
                wait = 0;
                return;
            }
            abort(mc, "teleport not synced at=" + player.getX() + "," + player.getY() + "," + player.getZ());
            return;
        }
        wait = 0;
        state = 3;
    }

    private static void state3(Minecraft mc)
    {

        state = 4;
        wait = 0;
    }

    private static void state4(Minecraft mc)
    {
        if (!configChecked)
        {
            configChecked = true;
            final ConfigStore store = DemoConfig.store();
            final boolean scriptGone = store != null && store.schema() != null
                    && store.schema().find("script.enabled") == null
                    && store.schema().find("script.manage") == null;
            final boolean optionsPresent = store != null && store.get("path.parkour") != null
                    && store.get("path.accelerate") != null && store.get("path.break_blocks") != null
                    && store.get("path.allow_jump") != null && store.get("path.run_jump") != null
                    && store.get("path.measure_motion") == null;
            final boolean flagsOff = !PathOptions.parkour() && !PathOptions.accelerate()
                    && !PathOptions.breakBlocks();
            check("config-script-disabled", scriptGone, "script.enabled/manage absent");
            check("config-path-default-off", optionsPresent && flagsOff,
                    "present=" + optionsPresent + " flagsOff=" + flagsOff);
            return;
        }
        if (testIndex >= CASES.length)
        {
            finishAll(mc);
            return;
        }
        if (!caseStarted)
        {
            startCase(mc);
            return;
        }
        switch (casePhase)
        {
            case 0:
                waitForTeleport(mc);
                break;
            case 1:
                settleThenRun(mc);
                break;
            case 2:
                runCase(mc);
                break;
            case 3:
                evaluateCase(mc);
                break;
            default:
                caseStarted = false;
                break;
        }
    }

    private static void startCase(Minecraft mc)
    {
        current = CASES[testIndex];
        caseStarted = true;
        casePhase = 0;
        caseWait = 0;
        teleports = 0;
        stopRun();
        setPathFlags(mc, current.parkour, current.accelerate, current.breakBlocks);
        requestTeleport(mc, current.sx, current.sy, current.sz, -90.0F);
        caseWait = 0;
    }

    private static void waitForTeleport(Minecraft mc)
    {
        if (!teleportDone)
        {
            return;
        }
        if (++caseWait < 10)
        {
            return;
        }
        final LocalPlayer player = mc.player;
        if (player.distanceToSqr(current.sx, current.sy, current.sz) > 2.25D)
        {
            if (caseWait < 50)
            {
                return;
            }
            if (teleports++ < 2)
            {
                requestTeleport(mc, current.sx, current.sy, current.sz, -90.0F);
                caseWait = 0;
                return;
            }
            check(current.name, false, "teleport not synced at=" + player.getX() + "," + player.getY() + ","
                    + player.getZ());
            finishCase(mc);
            return;
        }
        caseWait = 0;
        casePhase = 1;
    }

    private static void settleThenRun(Minecraft mc)
    {
        if (++caseWait < 6)
        {
            return;
        }
        if (!mc.player.onGround())
        {
            if (caseWait < 60)
            {
                return;
            }
            check(current.name, false, "player not on ground at=" + mc.player.getX() + ","
                    + mc.player.getY() + "," + mc.player.getZ());
            finishCase(mc);
            return;
        }
        final LocalPlayer player = mc.player;
        final MinecraftMoveSimulation sim = new MinecraftMoveSimulation(player);
        driver = new MinecraftPathDriver(player);
        driver.attach();
        interaction = new MinecraftPathInteraction(mc);
        final PathSettings coarse = PathOptions.coarseSettings();
        final PrecisePathSettings precise = PathOptions.preciseSettings();
        follower = new LayeredPathFollower(MinecraftPathWorld.of(player), sim,
                new GoalBlock(current.gx, current.gy, current.gz),
                new PreciseGoalStandingNear(current.gx + 0.5D, current.gy, current.gz + 0.5D, 0.45D),
                coarse, precise, SpecialParkourFinder.defaultSettings(), interaction,
                PathOptions.parkour(), current.maxTicks);
        runTicks = 0;
        sawStrafe = false;
        sawArbitrary = false;
        casePhase = 2;
    }

    private static void runCase(Minecraft mc)
    {
        if (!follower.running())
        {
            captureResult();
            stopRun();
            casePhase = 3;
            caseWait = 0;
            return;
        }

        if (PathRouteOverlay.lastSegments() > 0 && Highlights.INSTANCE.lastThroughSpecs() > 0)
        {
            anyRouteRendered = true;
        }
        final MoveInput input = follower.next();
        if (input != null)
        {
            driver.apply(input);
            if (input.forward() != 0.0F && input.strafe() != 0.0F)
            {
                sawStrafe = true;
            }
            if (input.forward() != 0.0F && !isMultipleOf45(input.yaw()))
            {
                sawArbitrary = true;
            }
        }

        final PathRoute route = follower.route();
        if (!route.isEmpty())
        {
            final int routeColor = follower.usedSpecial() ? 0xFFFFB020
                    : (follower.usedDirect() ? 0xFF39E1FF : 0xFF57A8FF);
            PathRouteOverlay.show(route, routeColor);
            if (route.size() >= 2)
            {
                anyRoute = true;
                maxRoutePoints = Math.max(maxRoutePoints, route.size());
            }
        }
        if (!screenshotRequested && !SCREENSHOT_NAME.isEmpty() && "accel-off".equals(current.name) && runTicks >= 30)
        {
            screenshotRequested = true;
            Screenshot.grab(mc.gameDirectory, SCREENSHOT_NAME, mc.getMainRenderTarget(), component -> { });
            System.out.println("[SELFTEST-PATH] SCREENSHOT " + SCREENSHOT_NAME);
            System.out.flush();
        }
        if (++runTicks > current.maxTicks + 100)
        {
            follower.cancel();
            captureResult();
            stopRun();
            casePhase = 3;
            caseWait = 0;
        }
    }

    private static void evaluateCase(Minecraft mc)
    {
        if (++caseWait < 10)
        {
            return;
        }
        final LayeredPathFollower.Status status = resultStatus;
        final boolean arrived = status == LayeredPathFollower.Status.ARRIVED;
        final boolean usedSpecial = resultSpecial;
        final boolean usedDirect = resultDirect;
        final int ticks = resultTicks;
        String detail = "status=" + status + " ticks=" + ticks + " special=" + usedSpecial
                + " direct=" + usedDirect + " reason=" + resultReason + " plans=" + resultPlans
                + " coarse=" + resultCoarse + " precise=" + resultPrecise
                + " endPos=" + String.format(Locale.ROOT, "%.2f/%.2f/%.2f", mc.player.getX(),
                        mc.player.getY(), mc.player.getZ());
        boolean ok;
        if ("gap2-direct-fallback".equals(current.name))
        {
            ok = arrived && usedDirect;
            detail += " directFallback=" + usedDirect;
        }
        else if ("gap4-parkour-on".equals(current.name))
        {
            ok = arrived && usedSpecial;
        }
        else if ("walk-arbitrary-angle".equals(current.name))
        {
            ok = arrived && sawArbitrary;
            detail += " arbitraryYaw=" + sawArbitrary;
        }
        else if ("accel-on".equals(current.name))
        {
            accelOnTicks = ticks;
            ok = arrived && sawStrafe;
            detail += " strafe45=" + sawStrafe + " baselineTicks=" + accelOffTicks
                    + " deltaTicks=" + (accelOffTicks < 0 ? 0 : ticks - accelOffTicks);
        }
        else if ("accel-off".equals(current.name))
        {
            accelOffTicks = ticks;
            ok = arrived;
        }
        else if ("mining".equals(current.name))
        {
            final boolean air1 = mc.level.getBlockState(new BlockPos(205, 201, 226)).isAir();
            final boolean air2 = mc.level.getBlockState(new BlockPos(205, 202, 226)).isAir();
            ok = arrived && air1 && air2;
            detail += " blocksAir=" + air1 + "/" + air2;
        }
        else if (current.expectArrive)
        {
            ok = arrived && (!current.expectSpecial || usedSpecial);
        }
        else
        {
            ok = !arrived && status == LayeredPathFollower.Status.FAILED && !usedSpecial;
        }
        check(current.name, ok, detail);
        finishCase(mc);
    }

    private static void finishCase(Minecraft mc)
    {
        stopRun();
        caseStarted = false;
        casePhase = 0;
        testIndex++;
        wait = 0;
    }

    private static void captureResult()
    {
        if (follower == null)
        {
            return;
        }
        resultStatus = follower.status();
        resultSpecial = follower.usedSpecial();
        resultDirect = follower.usedDirect();
        resultTicks = follower.ticks();
        resultReason = follower.failReason();
        resultPlans = "coarse=" + follower.plans() + "/ticks=" + follower.ticks();
        resultCoarse = follower.lastCoarse() == null ? "none"
                : follower.lastCoarse().status() + "/steps=" + follower.lastCoarse().path().size()
                        + "/nodes=" + follower.lastCoarse().visitedNodes();
        resultPrecise = follower.lastPrecise() == null ? "none"
                : follower.lastPrecise().status() + "/steps=" + follower.lastPrecise().steps().size()
                        + "/nodes=" + follower.lastPrecise().visitedNodes() + "/ms="
                        + follower.lastPrecise().elapsedMillis();
    }

    private static void stopRun()
    {
        PathRouteOverlay.clear();
        if (follower != null && follower.running())
        {
            follower.cancel();
        }
        if (interaction != null)
        {
            interaction.stopBreak();
            interaction = null;
        }
        if (driver != null)
        {
            driver.detach();
            driver = null;
        }
        follower = null;
    }

    private static void check(String name, boolean ok, String detail)
    {
        if (ok)
        {
            pass++;
        }
        else
        {
            fail++;
        }
        final String line = "[SELFTEST-PATH] " + (ok ? "PASS " : "FAIL ") + name + " " + detail;
        System.out.println(line);
        System.out.flush();
        LOG.info("selftest", name, ok ? "PASS {}" : "FAIL {}", detail);
    }

    private static void finishAll(Minecraft mc)
    {
        stopRun();
        setPathFlags(mc, false, false, false);
        check("route-line", anyRoute && anyRouteRendered,
                "route=" + anyRoute + " renderedInWorld=" + anyRouteRendered + " maxPoints=" + maxRoutePoints);
        final String marker = "[SELFTEST-PATH] DONE PASS=" + pass + " FAIL=" + fail;
        System.out.println(marker);
        System.out.flush();
        LOG.info("selftest", "done", "PATH SELFTEST DONE PASS={} FAIL={}", pass, fail);
        finished = true;
    }

    private static void abort(Minecraft mc, String reason)
    {
        fail++;
        final String line = "[SELFTEST-PATH] FAIL harness " + reason;
        System.out.println(line);
        System.out.flush();
        LOG.error("selftest", "harness", reason);
        finishAll(mc);
    }

    private static void setPathFlags(Minecraft mc, boolean parkour, boolean accelerate, boolean breakBlocks)
    {
        final ConfigStore store = DemoConfig.store();
        if (store == null)
        {
            return;
        }
        store.set("path.allow_jump", OptionValue.ofBoolean(true));
        store.set("path.parkour", OptionValue.ofBoolean(parkour));
        store.set("path.accelerate", OptionValue.ofBoolean(accelerate));
        store.set("path.break_blocks", OptionValue.ofBoolean(breakBlocks));
        store.flush();
    }

    private static boolean isMultipleOf45(float yaw)
    {
        final float mod = yaw % 45.0F;
        return Math.abs(mod) < 0.5F || Math.abs(Math.abs(mod) - 45.0F) < 0.5F;
    }

    private static void requestTeleport(Minecraft mc, double x, double y, double z, float yaw)
    {
        final MinecraftServer server = mc.getSingleplayerServer();
        teleportDone = false;
        if (server == null)
        {
            teleportDone = true;
            return;
        }
        server.executeIfPossible(() -> {
            try
            {
                command(server, String.format(Locale.ROOT, "tp @a %.3f %.3f %.3f %.1f 0", x, y, z, yaw));
            }
            finally
            {
                teleportDone = true;
            }
        });
    }

    private static boolean setupArena(Minecraft mc)
    {
        final MinecraftServer server = mc.getSingleplayerServer();
        if (server == null)
        {
            return false;
        }
        server.executeIfPossible(() -> {
            try
            {
                final ServerLevel level = server.overworld();
                for (int cx = 12; cx <= 14; cx++)
                {
                    for (int cz = 12; cz <= 14; cz++)
                    {
                        level.getChunk(cx, cz);
                    }
                }
                fill(level, 198, 186, 198, 228, 205, 234, Blocks.AIR);
                fill(level, 198, 185, 198, 228, 185, 234, Blocks.STONE);
                fill(level, 200, 200, 200, 226, 200, 232, Blocks.STONE);
                fill(level, 200, 201, 200, 200, 203, 232, Blocks.BARRIER);
                fill(level, 226, 201, 200, 226, 203, 232, Blocks.BARRIER);
                for (int z = 200; z <= 232; z += 4)
                {
                    fill(level, 200, 201, z, 226, 203, z, Blocks.BARRIER);
                }

                fill(level, 205, 201, 205, 214, 201, 207, Blocks.STONE);

                fill(level, 206, 200, 209, 207, 200, 211, Blocks.AIR);

                fill(level, 206, 200, 213, 209, 200, 215, Blocks.AIR);

                fill(level, 205, 201, 221, 205, 203, 223, Blocks.BARRIER);

                fill(level, 205, 201, 225, 205, 202, 227, Blocks.STONE);
                command(server, "gamerule fallDamage false");
                command(server, "gamerule doMobSpawning false");
                command(server, "gamerule doDaylightCycle false");
                command(server, "time set day");
                command(server, "gamemode survival @a");
                command(server, "tp @a 202.5 201.0 202.5 -90 0");
            }
            catch (Throwable t)
            {
                setupError = t;
            }
            finally
            {
                setupDone = true;
            }
        });
        return true;
    }

    private static void command(MinecraftServer server, String text)
    {
        final CommandSourceStack source = server.createCommandSourceStack().withPermission(4);
        server.getCommands().performPrefixedCommand(source, text);
    }

    private static void fill(ServerLevel level, int x1, int y1, int z1, int x2, int y2, int z2, Block block)
    {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
        {
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
            {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                {
                    level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), 3);
                }
            }
        }
    }
}
