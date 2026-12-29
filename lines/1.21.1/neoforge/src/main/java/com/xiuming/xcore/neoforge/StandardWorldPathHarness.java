package com.xiuming.xcore.neoforge;

import com.xiuming.xcore.client.DemoConfig;
import com.xiuming.xcore.client.PathRouteOverlay;
import com.xiuming.xcore.client.path.PathCommandService;
import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.path.PathRoute;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

final class StandardWorldPathHarness
{
    private static final String P = "[XCoreStandardWorldTest] ";
    private static boolean installed;
    private static boolean finished;
    private static int phase;
    private static int timer;
    private static int failures;
    private static int targetX;
    private static int targetY;
    private static int targetZ;
    private static String structureId = "unknown";
    private static boolean targetLoadedAtLocate;
    private static boolean locateDone;
    private static String locateError;
    private static boolean pathStarted;
    private static long pathStartMillis;
    private static long pathEndMillis;
    private static long pathStartTick;
    private static long pathEndTick;
    private static double routeMaxDev;
    private static int routeSamples;
    private static boolean routeHasNext;
    private static double routeNextX;
    private static double routeNextY;
    private static double routeNextZ;
    private static OptionValue oldBreakBlocks;
    private static OptionValue oldPreferNoBreak;
    private static OptionValue oldAccelerate;
    private static OptionValue oldParkour;
    private static OptionValue oldAllowJump;
    private static OptionValue oldPlanBudget;
    private static OptionValue oldRouteDisplay;
    private static double targetDistance;

    private StandardWorldPathHarness()
    {
    }

    static void install()
    {
        if (installed || !Boolean.getBoolean("xcore.selftest.standardworld"))
        {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> tick(Minecraft.getInstance()));
        System.out.println(P + "installed");
    }

    private static void tick(Minecraft mc)
    {
        if (!installed || finished)
        {
            return;
        }
        try
        {
            switch (phase)
            {
                case 0:
                    if (mc.player != null && mc.level != null && mc.getSingleplayerServer() != null
                            && mc.screen == null)
                    {
                        final ConfigStore store = DemoConfig.store();
                        oldBreakBlocks = store.get("path.break_blocks");
                        oldPreferNoBreak = store.get("path.prefer_no_break");
                        oldAccelerate = store.get("path.accelerate");
                        oldParkour = store.get("path.parkour");
                        oldAllowJump = store.get("path.allow_jump");
                        oldPlanBudget = store.get("path.plan_budget_ms");
                        oldRouteDisplay = store.get("path.route_display");
                        store.set("path.break_blocks", OptionValue.ofBoolean(false));
                        store.set("path.prefer_no_break", OptionValue.ofBoolean(true));

                        store.set("path.parkour", OptionValue.ofBoolean(true));
                        store.set("path.allow_jump", OptionValue.ofBoolean(true));
                        store.set("path.plan_budget_ms", OptionValue.ofInt(2));
                        store.set("path.route_display", OptionValue.ofBoolean(true));
                        runCommands(mc, "gamemode survival @a", "difficulty peaceful");
                        timer = 0;
                        phase = 1;
                        System.out.println(P + "ready player=" + mc.player.getName().getString()
                                + " pos=" + fmt(mc.player.getX()) + "," + fmt(mc.player.getY())
                                + "," + fmt(mc.player.getZ()));
                    }
                    else if (++timer > 2400)
                    {
                        fail("world did not become ready");
                        finish(mc);
                    }
                    break;
                case 1:
                    if (++timer < 40)
                    {
                        return;
                    }
                    locate(mc);
                    timer = 0;
                    phase = 2;
                    break;
                case 2:
                    if (!locateDone)
                    {
                        if (++timer > 400)
                        {
                            fail("locate did not return");
                            finish(mc);
                        }
                        return;
                    }
                    if (locateError != null)
                    {
                        fail("locate failed: " + locateError);
                        finish(mc);
                        return;
                    }
                    final double px = mc.player.getX();
                    final double pz = mc.player.getZ();
                    targetDistance = Math.hypot(targetX - px, targetZ - pz);
                    final MinecraftServer server = mc.getSingleplayerServer();
                    final BlockPos spawn = server.overworld().getSharedSpawnPos();
                    final double spawnDistance = Math.hypot(px - spawn.getX(), pz - spawn.getZ());
                    System.out.println(P + "locate structure=" + structureId
                            + " target=" + targetX + ",~," + targetZ
                            + " start=" + fmt(px) + "," + fmt(mc.player.getY()) + "," + fmt(pz)
                            + " distance=" + fmt(targetDistance)
                            + " targetChunkInitiallyLoaded=" + targetLoadedAtLocate
                            + " spawn=" + spawn.getX() + "," + spawn.getY() + "," + spawn.getZ()
                            + " spawnDistance=" + fmt(spawnDistance));
                    if (targetLoadedAtLocate)
                    {
                        fail("target chunk was already loaded before path started");
                    }
                    if (targetDistance < 256.0D || targetDistance > 512.0D)
                    {
                        fail("target distance outside 256..512: " + fmt(targetDistance));
                    }
                    if (spawnDistance > 16.0D)
                    {
                        fail("player not near world spawn: " + fmt(spawnDistance));
                    }
                    if (failures != 0)
                    {
                        finish(mc);
                        return;
                    }
                    sendChat(mc, "#goto " + targetX + " " + targetZ);
                    pathStartMillis = System.currentTimeMillis();
                    pathStartTick = mc.player.tickCount;
                    timer = 0;
                    phase = 3;
                    break;
                case 3:
                    tickPath(mc);
                    break;
                default:
                    break;
            }
        }
        catch (Throwable t)
        {
            fail("harness exception: " + t);
            t.printStackTrace();
            finish(mc);
        }
    }

    private static void locate(Minecraft mc)
    {
        final MinecraftServer server = mc.getSingleplayerServer();
        final BlockPos origin = mc.player.blockPosition();
        locateDone = false;
        locateError = null;
        if (server == null)
        {
            locateError = "no integrated server";
            locateDone = true;
            return;
        }
        server.execute(() -> {
            try
            {
                final ServerLevel level = server.overworld();
                final BlockPos hit =
                        level.findNearestMapStructure(StructureTags.VILLAGE, origin, 100, false);
                if (hit == null)
                {
                    locateError = "no village within 100 chunks";
                }
                else
                {
                    targetX = hit.getX();
                    targetY = hit.getY();
                    targetZ = hit.getZ();
                    structureId = "minecraft:village";
                    targetLoadedAtLocate = level.getChunkSource().hasChunk(targetX >> 4, targetZ >> 4);
                }
            }
            catch (Throwable t)
            {
                locateError = String.valueOf(t);
                t.printStackTrace();
            }
            finally
            {
                locateDone = true;
            }
        });
    }

    private static void tickPath(Minecraft mc)
    {
        timer++;
        final boolean active = PathCommandService.isActive();
        final String result = PathCommandService.lastResult();
        final long hardTimeout = Long.getLong("xcore.selftest.standardworld.timeout_ms", 600000L);
        if (active)
        {
            pathStarted = true;
            sampleRoute(mc);
        }
        final boolean terminal = !active && pathStarted;
        final boolean earlyFail = !pathStarted && timer > 200 && !result.startsWith("idle");
        if (terminal || earlyFail || System.currentTimeMillis() - pathStartMillis > hardTimeout)
        {
            pathEndMillis = System.currentTimeMillis();
            pathEndTick = mc.player.tickCount;
            finishPath(mc, active, result, earlyFail);
        }
    }

    private static void finishPath(Minecraft mc, boolean active, String result, boolean earlyFail)
    {
        final double dx = mc.player.getX() - (targetX + 0.5D);
        final double dz = mc.player.getZ() - (targetZ + 0.5D);
        final double arriveDistance = Math.hypot(dx, dz);
        final double maxFollower = PathCommandService.lastFollowerMaxMillis();
        final double avgFollower = PathCommandService.lastFollowerAvgMillis();
        final boolean arrived = !active && result.startsWith("arrived");
        final long elapsed = pathEndMillis - pathStartMillis;
        System.out.println(P + "path result=" + result
                + " elapsedMs=" + elapsed
                + " elapsedTicks=" + (pathEndTick - pathStartTick)
                + " arrived=" + arrived
                + " arriveDistance=" + fmt(arriveDistance)
                + " onGround=" + mc.player.onGround()
                + " routeSamples=" + routeSamples
                + " routeMaxDev=" + fmt(routeMaxDev)
                + " followerMaxMs=" + fmt(maxFollower)
                + " followerAvgMs=" + fmt(avgFollower)
                + " earlyFail=" + earlyFail);
        if (earlyFail)
        {
            fail("path command did not start");
        }
        if (!arrived)
        {
            dumpTerrain(mc);
            fail("path result is not arrived: " + result);
        }
        if (arriveDistance > 1.5D)
        {
            fail("did not reach located target horizontally: " + fmt(arriveDistance));
        }
        if (!mc.player.onGround())
        {
            fail("player not on ground at end");
        }
        if (routeSamples < 20)
        {
            fail("too few route samples: " + routeSamples);
        }
        if (routeMaxDev > 0.8D)
        {
            fail("route display vs actual deviation > 0.8: " + fmt(routeMaxDev));
        }
        if (maxFollower > 25.0D)
        {
            fail("follower max ms > 25: " + fmt(maxFollower));
        }
        if (avgFollower > 6.0D)
        {
            fail("follower avg ms > 6: " + fmt(avgFollower));
        }
        finish(mc);
    }

    private static void finish(Minecraft mc)
    {
        if (finished)
        {
            return;
        }
        finished = true;
        final ConfigStore store = DemoConfig.store();
        restore(store, "path.break_blocks", oldBreakBlocks);
        restore(store, "path.prefer_no_break", oldPreferNoBreak);
        restore(store, "path.accelerate", oldAccelerate);
        restore(store, "path.parkour", oldParkour);
        restore(store, "path.allow_jump", oldAllowJump);
        restore(store, "path.plan_budget_ms", oldPlanBudget);
        restore(store, "path.route_display", oldRouteDisplay);
        System.out.println(P + "RESULT " + (failures == 0 ? "PASS" : "FAIL") + " failures=" + failures);
        System.out.println(P + "FINISHED");
    }

    private static void restore(ConfigStore store, String key, OptionValue value)
    {
        if (value != null)
        {
            store.set(key, value);
        }
    }

    private static void sampleRoute(Minecraft mc)
    {
        if (mc.player == null)
        {
            return;
        }
        final PathRoute rt = PathRouteOverlay.currentRoute();
        if (rt == null || rt.size() < 2)
        {
            routeHasNext = false;
            return;
        }
        final PathRoute.Point p0 = rt.points().get(0);
        final PathRoute.Point p1 = rt.points().get(1);
        final double step = Math.sqrt(Math.pow(p1.x() - p0.x(), 2.0D)
                + Math.pow(p1.y() - p0.y(), 2.0D) + Math.pow(p1.z() - p0.z(), 2.0D));
        if (routeHasNext && step <= 0.7D)
        {
            final double d = Math.sqrt(Math.pow(mc.player.getX() - routeNextX, 2.0D)
                    + Math.pow(mc.player.getY() - routeNextY, 2.0D)
                    + Math.pow(mc.player.getZ() - routeNextZ, 2.0D));
            if (d > routeMaxDev)
            {
                routeMaxDev = d;
                if (d > 0.8D)
                {
                    System.out.println(P + "route dev=" + fmt(d) + " tick=" + mc.player.tickCount
                            + " player=" + fmt(mc.player.getX()) + "," + fmt(mc.player.getY()) + "," + fmt(mc.player.getZ())
                            + " predicted=" + fmt(routeNextX) + "," + fmt(routeNextY) + "," + fmt(routeNextZ));
                }
            }
            routeSamples++;
        }
        routeNextX = p1.x();
        routeNextY = p1.y();
        routeNextZ = p1.z();
        routeHasNext = step <= 0.7D;
    }

    private static void sendChat(Minecraft mc, String message)
    {
        final ChatScreen screen = new ChatScreen("");
        mc.setScreen(screen);
        screen.handleChatInput(message, false);
        mc.setScreen(null);
    }

    private static void runCommands(Minecraft mc, String... commands)
    {
        final MinecraftServer server = mc.getSingleplayerServer();
        if (server == null)
        {
            fail("no integrated server for commands");
            return;
        }
        server.execute(() -> {
            for (final String command : commands)
            {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
            }
        });
    }

    private static void dumpTerrain(Minecraft mc)
    {
        final BlockPos center = mc.player.blockPosition();
        System.out.println(P + "terrain center=" + center.getX() + "," + center.getY() + "," + center.getZ()
                + " radius=6 x=" + (center.getX() - 6) + ".." + (center.getX() + 6)
                + " z=" + (center.getZ() - 6) + ".." + (center.getZ() + 6));
        for (int dy = -1; dy <= 1; dy++)
        {
            final int y = center.getY() + dy;
            System.out.println(P + "terrain y=" + y);
            for (int dz = -6; dz <= 6; dz++)
            {
                final StringBuilder row = new StringBuilder();
                for (int dx = -6; dx <= 6; dx++)
                {
                    final BlockPos pos = new BlockPos(center.getX() + dx, y, center.getZ() + dz);
                    final net.minecraft.world.level.block.state.BlockState state = mc.level.getBlockState(pos);
                    if (!state.getFluidState().isEmpty())
                    {
                        row.append('~');
                    }
                    else if (state.getCollisionShape(mc.level, pos).isEmpty())
                    {
                        row.append('.');
                    }
                    else
                    {
                        row.append('#');
                    }
                }
                System.out.println(P + "terrain z=" + (center.getZ() + dz) + " " + row);
            }
        }
    }

    private static void fail(String message)
    {
        failures++;
        System.out.println(P + "FAIL " + message);
    }

    private static String fmt(double value)
    {
        return String.format(java.util.Locale.ROOT, "%.3f", value);
    }
}
