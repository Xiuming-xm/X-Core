package com.xiuming.xcore.neoforge;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.xiuming.xcore.client.DemoConfig;
import com.xiuming.xcore.client.PathOptions;
import com.xiuming.xcore.client.PathRouteOverlay;
import com.xiuming.xcore.client.path.PathCommandService;
import com.xiuming.xcore.config.ConfigSchema;
import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.path.JumpCandidateSolver;
import com.xiuming.xcore.path.MinecraftMoveSimulation;
import com.xiuming.xcore.path.MoveEngine;
import com.xiuming.xcore.path.MoveInput;
import com.xiuming.xcore.path.MoveProfile;
import com.xiuming.xcore.path.MoveState;
import com.xiuming.xcore.path.PreciseGoal;
import com.xiuming.xcore.path.PreciseGoalStandingNear;
import com.xiuming.xcore.path.RotationJumpSolver;
import com.xiuming.xcore.path.PathRoute;
import com.xiuming.xcore.path.SimBox;
import com.xiuming.xcore.path.SimWorld;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ServerChatEvent;

final class PathCommandDevHarness
{
    private static final String P = "[XCorePathCmdTest] ";
    private static final String UNKNOWN = "#xcore_probe_unknown_2026";
    private static final String[] PATH_OPTIONS = {
            "path.parkour", "path.accelerate", "path.run_jump", "path.break_blocks", "path.prefer_no_break",
            "path.allow_sprint", "path.allow_jump", "path.allow_sneak", "path.allow_diagonal",
            "path.allow_step_up", "path.allow_fall", "path.max_fall",
            "path.mine_radius", "path.mine_limit", "path.mining_penalty",
            "path.coarse_max_nodes", "path.coarse_timeout_ms", "path.precise_max_nodes",
            "path.precise_timeout_ms", "path.precise_heuristic", "path.precise_speed", "path.max_ticks",
            "path.special_max_nodes", "path.special_max_ticks", "path.special_timeout_ms",
            "path.route_display",
            "path.plan_budget_ms", "path.break_highlight"
    };
    private static final String[] PATH_GROUPS = {
            "path", "path_move", "path_mine", "path_plan", "path_special", "path_route"
    };

    private static final Queue<String> serverMessages = new ConcurrentLinkedQueue<>();
    private static boolean installed;
    private static boolean finished;
    private static int phase;
    private static int timer;
    private static int sub;
    private static int failures;
    private static OptionValue oldMineRadius;
    private static OptionValue oldMineLimit;
    private static OptionValue oldBreakBlocks;
    private static OptionValue oldPreferNoBreak;
    private static OptionValue oldAccelerate;
    private static OptionValue oldParkour;
    private static OptionValue oldAllowJump;
    private static OptionValue oldPlanBudget;
    private static double unloadedStartX;
    private static double unloadedStartZ;

    private PathCommandDevHarness()
    {
    }

    static void install()
    {
        if (installed || !Boolean.getBoolean("xcore.selftest.pathcmd"))
        {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener((ServerChatEvent event) -> serverMessages.add(event.getRawText()));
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

                        final ConfigStore baseline = DemoConfig.store();
                        oldBreakBlocks = baseline.get("path.break_blocks");
                        oldPreferNoBreak = baseline.get("path.prefer_no_break");
                        oldAccelerate = baseline.get("path.accelerate");
                        oldParkour = baseline.get("path.parkour");
                        oldAllowJump = baseline.get("path.allow_jump");
                        oldPlanBudget = baseline.get("path.plan_budget_ms");
                        baseline.set("path.break_blocks", OptionValue.ofBoolean(true));
                        baseline.set("path.prefer_no_break", OptionValue.ofBoolean(true));
                        baseline.set("path.accelerate", OptionValue.ofBoolean(true));
                        baseline.set("path.parkour", OptionValue.ofBoolean(false));
                        baseline.set("path.allow_jump", OptionValue.ofBoolean(true));
                        baseline.set("path.plan_budget_ms", OptionValue.ofInt(2));
                        timer = 0;
                        phase = 1;
                        System.out.println(P + "world ready player=" + mc.player.getName().getString()
                                + " pos=" + mc.player.blockPosition());
                    }
                    else
                    {
                        if (++timer % 600 == 0)
                        {
                            System.out.println(P + "waiting ready tick=" + timer
                                    + " player=" + (mc.player != null)
                                    + " level=" + (mc.level != null)
                                    + " server=" + (mc.getSingleplayerServer() != null)
                                    + " screen=" + (mc.screen == null ? "null"
                                            : mc.screen.getClass().getName()));
                        }
                        if (timer > 2400)
                        {
                            fail("world did not become ready");
                            finish(mc);
                        }
                    }
                    break;
                case 1:
                    if (++timer < 40)
                    {
                        return;
                    }

                    runCommands(mc, "forceload add 92 92 134 112");
                    timer = 0;
                    phase = 2;
                    break;
                case 2:
                    if (++timer < 30)
                    {
                        return;
                    }
                    buildDirtRoom(mc);
                    timer = 0;
                    phase = 3;
                    break;
                case 3:
                    if (++timer < 40)
                    {
                        return;
                    }
                    ok(mc.player != null && near(mc, 101.5D, 100.0D, 101.5D, 2.5D),
                            "player teleported into test room: " + (mc.player == null ? "null" : mc.player.position()));
                    serverMessages.clear();
                    sendChat(mc, UNKNOWN);
                    timer = 0;
                    phase = 4;
                    break;
                case 4:
                    if (++timer < 30)
                    {
                        return;
                    }
                    ok(serverMessages.contains(UNKNOWN), "unknown # message still reaches the server");
                    serverMessages.clear();
                    checkSchema();
                    sendChat(mc, "#mine dragon_egg");
                    timer = 0;
                    phase = 5;
                    break;
                case 5:
                    if (++timer < 2)
                    {
                        return;
                    }
                    ok(PathCommandService.isActive(), "valid #mine starts a client task");
                    sendChat(mc, "#goto abc");
                    timer = 0;
                    phase = 6;
                    break;
                case 6:
                    if (++timer < 2)
                    {
                        return;
                    }
                    ok(PathCommandService.isActive(), "invalid #goto abc does not cancel current task");
                    sendChat(mc, "#pause");
                    timer = 0;
                    phase = 7;
                    break;
                case 7:
                    if (++timer < 2)
                    {
                        return;
                    }
                    ok(PathCommandService.isActive() && PathCommandService.isPaused(), "#pause pauses task");
                    sendChat(mc, "#goto 1 2 3 4");
                    timer = 0;
                    phase = 8;
                    break;
                case 8:
                    if (++timer < 2)
                    {
                        return;
                    }
                    ok(PathCommandService.isActive() && PathCommandService.isPaused(),
                            "invalid #goto arity does not cancel paused task");
                    sendChat(mc, "#resume");
                    timer = 0;
                    phase = 9;
                    break;
                case 9:
                    if (++timer < 2)
                    {
                        return;
                    }
                    ok(PathCommandService.isActive() && !PathCommandService.isPaused(), "#resume continues task");
                    timer = 0;
                    phase = 10;
                    break;
                case 10:
                    if (++timer < 500 && PathCommandService.isActive())
                    {
                        return;
                    }
                    ok(!PathCommandService.isActive(), "empty #mine scan eventually completes");
                    ok(PathCommandService.lastResult().startsWith("mine: none"),
                            "empty #mine result=" + PathCommandService.lastResult());
                    sendChat(mc, "#mine dragon_egg");
                    sendChat(mc, "#stop");
                    sendChat(mc, "#mine dragon_egg");
                    sendChat(mc, "#cancel");
                    sendChat(mc, "#help");
                    sendChat(mc, "#help 2");
                    sendChat(mc, "#help 9");
                    sendChat(mc, "#status");
                    timer = 0;
                    phase = 11;
                    break;
                case 11:
                    if (++timer < 10)
                    {
                        return;
                    }
                    ok(!PathCommandService.isActive(), "#stop/#cancel stop the active task");
                    ok("stopped".equals(PathCommandService.lastResult()),
                            "#stop/#cancel result=" + PathCommandService.lastResult());
                    ok(noKnownServerChat(), "known # commands were not sent to server chat");
                    sendChat(mc, "#goto 106 100 101");
                    timer = 0;
                    phase = 12;
                    break;
                case 12:
                    if (++timer < 600 && PathCommandService.isActive())
                    {
                        return;
                    }
                    ok(PathCommandService.lastResult().startsWith("arrived: 106 100 101"),
                            "room #goto arrived with fallback; result=" + PathCommandService.lastResult());
                    ok(mc.player != null && near(mc, 106.5D, 100.0D, 101.5D, 2.5D),
                            "player reached the far side of the room: "
                                    + (mc.player == null ? "null" : mc.player.position()));
                    ok(noKnownServerChat(), "goto/pause/resume/help were not sent to server chat");
                    ok(mc.level != null && mc.level.getBlockState(new BlockPos(103, 100, 101)).isAir()
                            && mc.level.getBlockState(new BlockPos(103, 101, 101)).isAir(),
                            "mining fallback cleared the wall opening");
                    runCommands(mc, "tp @a 110.5 100.0 101.5 -90 0");
                    sub = 0;
                    timer = 0;
                    phase = 13;
                    break;
                case 13:
                    if (sub == 0)
                    {
                        if (++timer < 30)
                        {
                            return;
                        }
                        sendChat(mc, "#goto 108 100 101");
                        sub = 1;
                        timer = 0;
                        return;
                    }
                    if (sub == 1)
                    {
                        if (++timer < 400 && PathCommandService.isActive())
                        {
                            return;
                        }
                        ok(PathCommandService.lastResult().startsWith("arrived: 108 100 101"),
                                "open-area #goto precise arrival; result=" + PathCommandService.lastResult());
                        sendChat(mc, "#goto 110 101");
                        sub = 2;
                        timer = 0;
                        return;
                    }
                    if (sub == 2)
                    {
                        if (++timer < 400 && PathCommandService.isActive())
                        {
                            return;
                        }
                        ok(PathCommandService.lastResult().startsWith("arrived: 110 101"),
                                "two-coordinate #goto x z arrival; result=" + PathCommandService.lastResult());
                        sendChat(mc, "#goto ~2 ~1");
                        sub = 3;
                        timer = 0;
                        return;
                    }
                    if (sub == 3)
                    {
                        if (++timer < 400 && PathCommandService.isActive())
                        {
                            return;
                        }
                        ok(PathCommandService.lastResult().startsWith("arrived: 112 102"),
                                "relative two-coordinate #goto ~2 ~1 arrival; result=" + PathCommandService.lastResult());
                        sendChat(mc, "#goto ~ ~ ~");
                        sub = 4;
                        timer = 0;
                        return;
                    }
                    if (sub == 4)
                    {
                        if (++timer < 400 && PathCommandService.isActive())
                        {
                            return;
                        }
                        ok(PathCommandService.lastResult().startsWith("arrived: 112 100 102"),
                                "relative three-coordinate #goto ~ ~ ~ arrival; result=" + PathCommandService.lastResult());
                        sendChat(mc, "#mine chest");
                        sub = 5;
                        timer = 0;
                        return;
                    }
                    if (++timer < 5)
                    {
                        return;
                    }
                    ok(!PathCommandService.isActive(), "container #mine chest is rejected before starting");
                    buildChestRoom(mc);
                    timer = 0;
                    phase = 14;
                    break;
                case 14:
                    if (++timer < 30)
                    {
                        return;
                    }
                    ok(mc.player != null && near(mc, 123.5D, 100.0D, 101.5D, 2.5D), "player in chest room");
                    sendChat(mc, "#goto 130 100 101");
                    timer = 0;
                    phase = 15;
                    break;
                case 15:
                    if (++timer < 1800 && PathCommandService.isActive())
                    {
                        return;
                    }
                    ok(PathCommandService.lastResult().startsWith("failed"),
                            "container walls are not breakable; result=" + PathCommandService.lastResult());
                    ok(mc.level != null && mc.level.getBlockState(new BlockPos(125, 100, 101)).is(Blocks.CHEST),
                            "chest wall remains intact after #goto attempt");
                    buildDirtRoom(mc);
                    runCommands(mc, "gamemode adventure @a", "tp @a 101.5 100.0 101.5 -90 0");
                    timer = 0;
                    phase = 16;
                    break;
                case 16:
                    if (++timer < 30)
                    {
                        return;
                    }
                    ok(!PathOptions.breakAllowed(), "adventure mode disables path breaking");
                    sendChat(mc, "#mine slime_block");
                    timer = 0;
                    phase = 17;
                    break;
                case 17:
                    if (++timer < 5)
                    {
                        return;
                    }
                    ok(!PathCommandService.isActive(), "adventure #mine is rejected");
                    sendChat(mc, "#goto 106 100 101");
                    timer = 0;
                    phase = 18;
                    break;
                case 18:
                    if (++timer < 500 && PathCommandService.isActive())
                    {
                        return;
                    }
                    ok(PathCommandService.lastResult().startsWith("failed"),
                            "adventure #goto does not fall back to breaking; result="
                                    + PathCommandService.lastResult());
                    ok(mc.level != null && mc.level.getBlockState(new BlockPos(103, 100, 101)).is(Blocks.DIRT),
                            "adventure #goto leaves the wall intact");
                    runCommands(mc, "gamemode survival @a", "tp @a 106.5 100.0 101.5 -90 0",
                            "setblock 107 100 101 minecraft:slime_block");
                    final ConfigStore store = DemoConfig.store();
                    oldMineRadius = store.get("path.mine_radius");
                    oldMineLimit = store.get("path.mine_limit");
                    store.set("path.mine_radius", OptionValue.ofInt(4));
                    store.set("path.mine_limit", OptionValue.ofInt(1));
                    timer = 0;
                    phase = 19;
                    break;
                case 19:
                    if (++timer < 30)
                    {
                        return;
                    }
                    ok(mc.level != null && mc.level.getBlockState(new BlockPos(107, 100, 101)).is(Blocks.SLIME_BLOCK),
                            "slime test block placed");
                    sendChat(mc, "#mine slime_block");
                    timer = 0;
                    phase = 20;
                    break;
                case 20:
                    if (++timer < 500 && PathCommandService.isActive())
                    {
                        return;
                    }
                    ok(PathCommandService.lastResult().startsWith("mine: done"),
                            "survival #mine completes; result=" + PathCommandService.lastResult());
                    ok(mc.level != null && mc.level.getBlockState(new BlockPos(107, 100, 101)).isAir(),
                            "slime target was broken by vanilla attack input");
                    ok(noKnownServerChat(), "all known commands stayed client-side");
                    buildGapPlatform(mc);
                    timer = 0;
                    phase = 21;
                    break;
                case 21:
                    if (++timer < 30)
                    {
                        return;
                    }
                    ok(mc.player != null && near(mc, 141.5D, 100.0D, 101.5D, 2.5D), "player on gap platform");
                    sendChat(mc, "#goto 153 100 101");
                    timer = 0;
                    phase = 22;
                    break;
                case 22:
                    if (++timer < 800 && PathCommandService.isActive())
                    {
                        return;
                    }
                    ok(PathCommandService.lastResult().startsWith("arrived: 153 100 101"),
                            "crosses a four-air-column gap by sprint jump; result=" + PathCommandService.lastResult());
                    ok(mc.player != null && near(mc, 153.5D, 100.0D, 101.5D, 2.5D),
                            "player crossed the four-air-column gap: " + (mc.player == null ? "null" : mc.player.position()));
                    ok(mc.level != null && mc.level.getBlockState(new BlockPos(146, 99, 101)).is(Blocks.DIRT)
                            && mc.level.getBlockState(new BlockPos(151, 99, 101)).is(Blocks.DIRT),
                            "gap platforms were not mined away");
                    unloadedStartX = mc.player.getX();
                    unloadedStartZ = mc.player.getZ();

                    sendChat(mc, "#goto 30000 30000");
                    timer = 0;
                    phase = 23;
                    break;
                case 23:
                    if (++timer < 60)
                    {
                        return;
                    }
                    ok(PathCommandService.isActive() && PathCommandService.isTargetUnloaded(),
                            "unloaded target starts pathing instead of stalling to failure; targetUnloaded="
                                    + PathCommandService.isTargetUnloaded());
                    ok(mc.player != null && Math.hypot(mc.player.getX() - unloadedStartX,
                            mc.player.getZ() - unloadedStartZ) > 1.0D,
                            "unloaded target begins moving toward the frontier; moved="
                                    + (mc.player == null ? 0.0D : Math.hypot(mc.player.getX() - unloadedStartX,
                                    mc.player.getZ() - unloadedStartZ)));
                    sendChat(mc, "#stop");
                    timer = 0;
                    phase = 24;
                    break;
                case 24:
                    if (++timer < 5)
                    {
                        return;
                    }
                    ok("stopped".equals(PathCommandService.lastResult()), "unloaded target task can be stopped");

                    runCommands(mc, "forceload add 0 0 153 101");
                    timer = 0;
                    phase = 25;
                    break;
                case 25:
                    if (++timer < 80)
                    {
                        return;
                    }
                    runCommands(mc, "fill 0 98 0 153 98 101 minecraft:dirt");
                    timer = 0;
                    phase = 26;
                    break;
                case 26:
                    if (++timer < 80)
                    {
                        return;
                    }
                    unloadedStartX = mc.player.getX();
                    unloadedStartZ = mc.player.getZ();
                    sendChat(mc, "#goto 0 0");
                    timer = 0;
                    phase = 27;
                    break;
                case 27:
                    if (++timer < 160)
                    {
                        return;
                    }
                    ok(PathCommandService.isActive(), "#goto 0 0 starts a client task");
                    ok(mc.player != null && Math.hypot(mc.player.getX() - unloadedStartX,
                            mc.player.getZ() - unloadedStartZ) > 1.0D,
                            "#goto 0 0 begins moving instead of staying put; moved="
                                    + (mc.player == null ? 0.0D : Math.hypot(mc.player.getX() - unloadedStartX,
                                    mc.player.getZ() - unloadedStartZ)));
                    sendChat(mc, "#stop");
                    timer = 0;
                    phase = 28;
                    break;
                case 28:
                    if (++timer < 5)
                    {
                        return;
                    }
                    ok("stopped".equals(PathCommandService.lastResult()), "#goto 0 0 task can be stopped");
                    runCommands(mc, "gamemode creative @a", "tp @a 10.5 99.0 50.5 -90 0",
                            "setblock 11 100 50 minecraft:slime_block");
                    timer = 0;
                    phase = 29;
                    break;
                case 29:
                    if (++timer < 30)
                    {
                        return;
                    }
                    ok(mc.level != null && mc.level.getBlockState(new BlockPos(11, 100, 50)).is(Blocks.SLIME_BLOCK),
                            "creative #mine target placed");
                    sendChat(mc, "#mine slime_block");
                    timer = 0;
                    phase = 30;
                    break;
                case 30:
                    if (++timer < 500 && PathCommandService.isActive())
                    {
                        return;
                    }
                    ok(PathCommandService.lastResult().startsWith("mine: done"),
                            "creative #mine completes; result=" + PathCommandService.lastResult());
                    ok(mc.level != null && mc.level.getBlockState(new BlockPos(11, 100, 50)).isAir(),
                            "creative #mine breaks its target");
                    runCommands(mc, "gamemode survival @a");
                    checkSuggestions(mc);
                    beginHeightAngleScenarios(mc);
                    phase = 100;
                    break;
                case 100:
                    tickHeightAngleScenarios(mc);
                    break;
                default:
                    finish(mc);
                    break;
            }
        }
        catch (Throwable error)
        {
            fail("exception " + error);
            error.printStackTrace(System.out);
            finish(mc);
        }
    }

    private static void buildGapPlatform(Minecraft mc)
    {
        runCommands(mc,
                "forceload add 136 95 160 108",
                "gamemode survival @a",
                "difficulty peaceful",
                "fill 136 95 96 175 103 106 minecraft:air",
                "fill 138 98 98 175 98 104 minecraft:dirt",
                "fill 138 99 98 146 99 104 minecraft:dirt",
                "fill 151 99 98 175 99 104 minecraft:dirt",
                "fill 147 95 98 150 99 104 minecraft:air",
                "fill 138 100 98 175 103 104 minecraft:air",
                "tp @a 141.5 100.0 101.5 -90 0");
    }

    private static void checkSuggestions(Minecraft mc)
    {
        final ChatScreen screen = new ChatScreen("");
        mc.setScreen(screen);
        final net.minecraft.client.gui.components.EditBox input =
                com.xiuming.xcore.client.ChatInputAccess.input(screen);
        ok(input != null, "chat input box available for suggestions");
        if (input == null)
        {
            mc.setScreen(null);
            return;
        }
        input.setValue("#go");
        input.setCursorPosition(3);
        com.xiuming.xcore.client.ChatSuggestionController.tick(mc);
        boolean hasGoto = false;
        for (final com.xiuming.xcore.client.path.PathCommandParser.Suggestion s
                : com.xiuming.xcore.client.ChatSuggestionController.currentCandidates())
        {
            if (s.insertable && "#goto".equals(s.text.trim()) && "#goto".equals(s.label))
            {
                hasGoto = true;
            }
        }
        ok(hasGoto, "# chat candidates include #goto");
        final boolean consumed = com.xiuming.xcore.client.ChatSuggestionController.onKey(screen,
                org.lwjgl.glfw.GLFW.GLFW_KEY_TAB, false);
        ok(consumed, "Tab is consumed inside # chat input");

        ok("#goto ".equals(input.getValue()), "Tab completes #go to #goto + space; got=" + input.getValue());
        mc.setScreen(null);
        com.xiuming.xcore.client.ChatSuggestionController.tick(mc);
    }

    private static void buildDirtRoom(Minecraft mc)
    {
        runCommands(mc,
                "gamemode survival @a",
                "difficulty peaceful",
                "fill 92 99 92 114 105 112 minecraft:air",
                "fill 92 99 92 114 99 112 minecraft:dirt",
                "fill 92 100 92 114 105 112 minecraft:air",
                "fill 99 100 99 99 101 103 minecraft:dirt",
                "fill 103 100 99 103 101 103 minecraft:dirt",
                "fill 99 100 99 103 101 99 minecraft:dirt",
                "fill 99 100 103 103 101 103 minecraft:dirt",
                "tp @a 101.5 100.0 101.5 -90 0");
    }

    private static void buildChestRoom(Minecraft mc)
    {
        runCommands(mc,
                "gamemode survival @a",
                "fill 119 99 97 132 105 105 minecraft:air",
                "fill 119 99 97 132 99 105 minecraft:dirt",
                "fill 121 99 99 125 99 103 minecraft:chest",
                "fill 121 100 99 125 104 103 minecraft:air",
                "fill 121 100 99 121 101 103 minecraft:chest",
                "fill 125 100 99 125 101 103 minecraft:chest",
                "fill 121 100 99 125 101 99 minecraft:chest",
                "fill 121 100 103 125 101 103 minecraft:chest",
                "tp @a 123.5 100.0 101.5 -90 0");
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

    private static void runCommandsAck(Minecraft mc, String... commands)
    {
        final MinecraftServer server = mc.getSingleplayerServer();
        if (server == null)
        {
            fail("no integrated server for commands");
            return;
        }
        haaBuildDone = false;
        server.execute(() -> {
            for (final String command : commands)
            {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
            }
            haaBuildDone = true;
        });
    }

    private static boolean near(Minecraft mc, double x, double y, double z, double tolerance)
    {
        if (mc.player == null)
        {
            return false;
        }
        final double dx = mc.player.getX() - x;
        final double dy = mc.player.getY() - y;
        final double dz = mc.player.getZ() - z;
        return dx * dx + dy * dy + dz * dz <= tolerance * tolerance;
    }

    private static boolean noKnownServerChat()
    {
        for (final String message : serverMessages)
        {
            if (message.startsWith("#"))
            {
                System.out.println(P + "server unexpectedly got: " + message);
                return false;
            }
        }
        return true;
    }

    private static void checkSchema()
    {
        final ConfigSchema schema = DemoConfig.store().schema();
        for (final String group : PATH_GROUPS)
        {
            final com.xiuming.xcore.config.ConfigGroup found = schema.findGroup(group);
            ok(found != null && "path".equals(found.categoryId()), "config group " + group + " under category path");
        }
        int missing = 0;
        int badLabel = 0;
        for (final String id : PATH_OPTIONS)
        {
            final OptionSpec spec = schema.find(id);
            if (spec == null)
            {
                missing++;
                System.out.println(P + "missing option " + id);
            }
            else if (spec.labelKey() == null || spec.labelKey().isEmpty())
            {
                badLabel++;
                System.out.println(P + "missing label key for " + id);
            }
        }
        ok(missing == 0, "all " + PATH_OPTIONS.length + " path options registered (missing=" + missing + ")");
        ok(badLabel == 0, "all path options have label keys");
        final OptionSpec breaks = schema.find("path.break_blocks");
        final OptionSpec prefer = schema.find("path.prefer_no_break");
        ok(breaks != null && breaks.defaultValue().asBoolean(), "path.break_blocks defaults true");
        ok(prefer != null && prefer.defaultValue().asBoolean(), "path.prefer_no_break defaults true");
    }

    private static void finish(Minecraft mc)
    {
        if (finished)
        {
            return;
        }
        finished = true;
        final ConfigStore store = DemoConfig.store();
        if (oldMineRadius != null)
        {
            store.set("path.mine_radius", oldMineRadius);
        }
        if (oldMineLimit != null)
        {
            store.set("path.mine_limit", oldMineLimit);
        }
        restore(store, "path.break_blocks", oldBreakBlocks);
        restore(store, "path.prefer_no_break", oldPreferNoBreak);
        restore(store, "path.accelerate", oldAccelerate);
        restore(store, "path.parkour", oldParkour);
        restore(store, "path.allow_jump", oldAllowJump);
        restore(store, "path.plan_budget_ms", oldPlanBudget);
        System.out.println(P + "RESULT " + (failures == 0 ? "PASS" : "FAIL") + " failures=" + failures
                + " lastResult=" + PathCommandService.lastResult());
        System.out.println(P + "FINISHED");
    }

    private static void restore(ConfigStore store, String key, OptionValue value)
    {
        if (value != null)
        {
            store.set(key, value);
        }
    }

    private static void ok(boolean condition, String message)
    {
        if (!condition)
        {
            failures++;
        }
        System.out.println(P + (condition ? "PASS " : "FAIL ") + message);
    }

    private static void fail(String message)
    {
        failures++;
        System.out.println(P + "FAIL " + message);
    }

    private static final int BX = 200;
    private static final int BZ = 30;
    private static final int BY = 99;

    private static final class Scenario
    {
        final String id;
        final String category;
        final String[] build;
        final String command;
        final Boolean accel;
        final double tx, ty, tz, tol;
        final boolean expectFail;

        final String expectedError;
        final long maxWallMs;
        final int timeoutTicks;

        double maxYLimit = Double.NaN;

        boolean requireBounce;

        Scenario(String id, String category, String[] build, String command, Boolean accel,
                double tx, double ty, double tz, double tol, boolean expectFail, long maxWallMs, int timeoutTicks)
        {
            this(id, category, build, command, accel, tx, ty, tz, tol, expectFail, null, maxWallMs, timeoutTicks);
        }

        Scenario(String id, String category, String[] build, String command, Boolean accel,
                double tx, double ty, double tz, double tol, boolean expectFail, String expectedError,
                long maxWallMs, int timeoutTicks)
        {
            this.id = id;
            this.category = category;
            this.build = build;
            this.command = command;
            this.accel = accel;
            this.tx = tx;
            this.ty = ty;
            this.tz = tz;
            this.tol = tol;
            this.expectFail = expectFail;
            this.expectedError = expectedError;
            this.maxWallMs = maxWallMs;
            this.timeoutTicks = timeoutTicks;
        }
    }

    private static final java.util.List<Scenario> haaScenarios = new java.util.ArrayList<Scenario>();
    private static int haaIndex;
    private static int haaPhase;
    private static int haaTimer;
    private static long haaWallStart;
    private static int haaTicks;
    private static Scenario haaCurrent;
    private static int haaRepeat;
    private static int haaPass;
    private static int haaFail;
    private static volatile boolean haaBuildDone;

    private static boolean haaRouteHasNext;
    private static double haaRouteNextX;
    private static double haaRouteNextY;
    private static double haaRouteNextZ;
    private static double haaRouteMaxDev;
    private static int haaRouteSamples;

    private static boolean haaRouteEndSeen;
    private static double haaRouteEndX;
    private static double haaRouteEndY;
    private static double haaRouteEndZ;

    private static boolean haaAirYawSeen;
    private static double haaAirYawMin;
    private static double haaAirYawMax;
    private static double haaRunMaxY;
    private static boolean haaBounceSeen;
    private static int haaBounceCount;
    private static double haaPrevVy;
    private static boolean haaPrevOnGround;

    private static boolean haaSummaryLogged;
    private static boolean slimeProbeStarted;
    private static int slimeProbePhase;
    private static int slimeProbeTimer;
    private static int slimeProbeTicks;
    private static boolean slimeProbeCaptured;
    private static MinecraftMoveSimulation slimeProbeSim;
    private static MoveState slimeProbeState;
    private static double slimeProbeMaxDev;
    private static boolean slimeProbeActualBounce;
    private static boolean slimeProbePredBounce;
    private static boolean slimeProbeActualContact;
    private static boolean slimeProbePredContact;
    private static double slimeProbeActualPrevVy;
    private static double slimeProbePredPrevVy;
    private static double slimeProbeActualApex;
    private static double slimeProbePredApex;
    private static float slimeProbeHealth;

    private static double haaGlobalMaxFollowerMs;
    private static double haaGlobalMaxAvgFollowerMs;
    private static String haaMaxFollowerScenario = "";
    private static final java.util.Map<String, Integer> haaTicksById = new java.util.HashMap<String, Integer>();
    private static final java.util.Map<String, Double> haaRateById = new java.util.HashMap<String, Double>();
    private static double haaStartX;
    private static double haaStartZ;

    private static String[] gapBuild(int airCols, int dy, double startX, double startY, double startZ, float yaw)
    {
        final int lx = BX + airCols + 1;
        final int ly = BY + dy;
        return new String[] {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill " + (BX - 10) + " " + BY + " 24 " + BX + " " + BY + " 36 minecraft:dirt",
                "fill " + lx + " " + ly + " 24 " + (lx + 11) + " " + ly + " 36 minecraft:dirt",
                "tp @a " + startX + " " + startY + " " + startZ + " " + yaw + " 0"
        };
    }

    private static String[] flatBuild(double startX, double startY, double startZ, float yaw)
    {
        return new String[] {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill " + (BX - 10) + " " + BY + " 24 220 " + BY + " 36 minecraft:dirt",
                "tp @a " + startX + " " + startY + " " + startZ + " " + yaw + " 0"
        };
    }

    private static Scenario addHaa(String id, String category, String[] build, String command, Boolean accel,
            double tx, double ty, double tz, double tol, boolean expectFail, long maxWallMs, int timeoutTicks, int repeats)
    {
        return addHaaError(id, category, build, command, accel, tx, ty, tz, tol, expectFail, null,
                maxWallMs, timeoutTicks, repeats);
    }

    private static Scenario addHaaError(String id, String category, String[] build, String command, Boolean accel,
            double tx, double ty, double tz, double tol, boolean expectFail, String expectedError,
            long maxWallMs, int timeoutTicks, int repeats)
    {
        final String only = System.getProperty("xcore.haa.only", "").trim();
        if (!only.isEmpty() && !onlyMatches(only, id))
        {
            return null;
        }
        Scenario last = null;
        for (int r = 0; r < repeats; r++)
        {
            last = new Scenario(id + "#" + r, category, build, command, accel,
                    tx, ty, tz, tol, expectFail, expectedError, maxWallMs, timeoutTicks);
            haaScenarios.add(last);
        }
        return last;
    }

    private static boolean onlyMatches(String only, String id)
    {
        for (final String token : only.split(","))
        {
            final String trimmed = token.trim();
            if (!trimmed.isEmpty() && id.contains(trimmed))
            {
                return true;
            }
        }
        return false;
    }

    private static void beginHeightAngleScenarios(Minecraft mc)
    {
        final ConfigStore store = DemoConfig.store();

        store.set("path.break_blocks", OptionValue.ofBoolean(false));
        store.set("path.parkour", OptionValue.ofBoolean(true));
        store.set("path.accelerate", OptionValue.ofBoolean(true));
        store.set("path.plan_budget_ms", OptionValue.ofInt(2));
        runPhysicsAndConfigAssertions();
        haaRepeat = Math.max(1, Math.min(10, Integer.getInteger("xcore.selftest.repeat", 3).intValue()));
        haaScenarios.clear();
        haaIndex = 0;
        haaPhase = 0;
        haaTimer = 0;
        haaPass = 0;
        haaFail = 0;

        runCommands(mc, "gamemode survival @a", "difficulty peaceful", "forceload add 185 0 295 75",
                "fill 188 94 18 222 94 42 minecraft:dirt");

        for (boolean accel : new boolean[] {true, false})
        {
            final Boolean ac = Boolean.valueOf(accel);
            addHaa("R1-flat10-accel" + accel, "R1",
                    flatBuild(BX - 0.5D, 100.0D, BZ + 0.5D, -90.0F),
                    "#goto 210 100 " + BZ, ac, 210.5D, 100.0D, BZ + 0.5D, 1.5D,
                    false, 0L, 500, 1);
            for (int cols : new int[] {3, 4})
            {
                final int land = BX + cols + 2;

                final double runupX = cols >= 4 ? BX - 5.5D : BX - 0.3D;
                addHaa("R1-gap" + cols + "-accel" + accel, "R1",
                        gapBuild(cols, 0, runupX, 100.0D, BZ + 0.5D, -90.0F),
                        "#goto " + land + " 100 " + BZ, ac, land + 0.5D, 100.0D, BZ + 0.5D, 1.5D,
                        false, 0L, 600, 1);
            }
        }

        for (int cols : new int[] {1, 2, 3})
        {
            final int land = BX + cols + 2;
            addHaa("R2-up1-cols" + cols, "R2",
                    gapBuild(cols, 1, BX - 0.3D, 100.0D, BZ + 0.5D, -90.0F),
                    "#goto " + land + " 101 " + BZ, null, land + 0.5D, 101.0D, BZ + 0.5D, 1.3D,
                    false, 0L, 600, haaRepeat);
        }

        for (int cols : new int[] {1, 2})
        {
            final int lx = BX + cols + 1;
            final String[] build = new String[] {
                    "fill 188 95 18 222 104 42 minecraft:air",
                    "fill " + (BX - 10) + " " + BY + " 24 " + BX + " " + BY + " 36 minecraft:dirt",
                    "fill " + lx + " 100 24 " + (lx + 11) + " 100 36 minecraft:oak_slab[type=top]",
                    "tp @a " + (BX - 0.3D) + " 100.0 " + (BZ + 0.5D) + " -90 0"
            };
            final int land = BX + cols + 2;
            addHaa("R3-half-cols" + cols, "R3", build,
                    "#goto " + land + " " + BZ, null, land + 0.5D, 100.5D, BZ + 0.5D, 1.3D,
                    false, 0L, 600, haaRepeat);
        }

        final int[] r4Cols = {2, 3, 3};
        final int[] r4Dy = {-1, -2, -3};
        for (int k = 0; k < r4Cols.length; k++)
        {
            final int cols = r4Cols[k];
            final int dy = r4Dy[k];
            final int land = BX + cols + 2;
            final boolean unsafeFall = dy <= -2;
            addHaa("R4-down" + dy + "-cols" + cols, "R4",
                    gapBuild(cols, dy, BX - 0.3D, 100.0D, BZ + 0.5D, -90.0F),
                    "#goto " + land + " " + (100 + dy) + " " + BZ, null,
                    land + 0.5D, 100.0D + dy, BZ + 0.5D, 1.4D,
                    unsafeFall, unsafeFall ? 6000L : 0L, 600, haaRepeat);
        }

        final String[] r5Build = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 190 99 24 198 99 36 minecraft:dirt",
                "fill 199 100 24 199 100 36 minecraft:dirt",
                "fill 200 95 24 201 125 36 minecraft:air",
                "fill 202 100 24 214 100 36 minecraft:dirt",
                "tp @a 196.5 100.0 " + (BZ + 0.5D) + " -90 0"
        };
        addHaa("R5-stepup-gap2", "R5", r5Build,
                "#goto 205 101 " + BZ, null, 205.5D, 101.0D, BZ + 0.5D, 1.6D,
                false, 0L, 700, haaRepeat);

        final String[] r6Flat = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 200 99 20 204 99 24 minecraft:dirt",
                "fill 208 99 28 210 99 30 minecraft:dirt",
                "tp @a 203.7 100.0 23.7 135 0"
        };
        addHaa("R6-diag-dy0", "R6", r6Flat,
                "#goto 209 100 29", null, 209.5D, 100.0D, 29.5D, 1.8D,
                false, 0L, 700, haaRepeat);
        final String[] r6Up = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 200 99 20 204 99 24 minecraft:dirt",
                "fill 207 100 27 209 100 29 minecraft:dirt",
                "tp @a 203.7 100.0 23.7 135 0"
        };
        addHaa("R6-diag-dy1", "R6", r6Up,
                "#goto 208 101 28", null, 208.5D, 101.0D, 28.5D, 1.8D,
                false, 0L, 700, haaRepeat);

        final String[] r7Base = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 190 99 24 200 99 36 minecraft:dirt",
                "fill 203 99 24 214 99 40 minecraft:dirt",
                "tp @a 199.7 100.0 " + (BZ + 0.5D) + " 90 0"
        };
        addHaa("R7-angle27-turnback", "R7", r7Base,
                "#goto 205 100 33", null, 205.5D, 100.0D, 33.5D, 1.8D,
                false, 0L, 700, haaRepeat);
        final String[] r7Wrap = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 190 99 24 200 99 36 minecraft:dirt",
                "fill 203 99 24 214 99 40 minecraft:dirt",
                "tp @a 199.7 100.0 " + (BZ + 0.5D) + " 990 0"
        };
        addHaa("R7-angle27-yaw990", "R7", r7Wrap,
                "#goto 205 100 33", null, 205.5D, 100.0D, 33.5D, 1.8D,
                false, 0L, 700, haaRepeat);
        final String[] r7Narrow = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 190 99 24 200 99 36 minecraft:dirt",
                "fill 203 99 32 204 99 35 minecraft:dirt",
                "tp @a 199.7 100.0 30.5 90 0"
        };
        addHaa("R7-narrow-cutin", "R7", r7Narrow,
                "#goto 204 100 34", null, 204.5D, 100.0D, 34.5D, 1.3D,
                false, 0L, 700, haaRepeat);

        final String[] r8NoFloor = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 190 99 24 200 99 36 minecraft:dirt",
                "fill 206 99 24 216 99 36 minecraft:dirt",
                "tp @a 199.7 100.0 " + (BZ + 0.5D) + " -90 0"
        };
        addHaa("R8-unreachable-air", "R8", r8NoFloor,
                "#goto 203 100 " + BZ, null, 0, 0, 0, 0, true, 8000L, 400, 1);
        addHaa("R8-unreachable-gap6", "R8",
                gapBuild(6, 0, BX - 0.3D, 100.0D, BZ + 0.5D, -90.0F),
                "#goto " + (BX + 8) + " 100 " + BZ, null, 0, 0, 0, 0, true, 8000L, 400, 1);

        final String[] r9Build = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 190 99 24 200 99 36 minecraft:dirt",
                "fill 201 100 24 208 100 36 minecraft:dirt",
                "fill 210 100 24 220 100 36 minecraft:dirt",
                "tp @a 190.5 100.0 " + (BZ + 0.5D) + " -90 0"
        };
        addHaa("R9-long28-step-gap", "R9", r9Build,
                "#goto 219 101 " + BZ, null, 219.5D, 101.0D, BZ + 0.5D, 1.8D,
                false, 25000L, 1200, 1);

        final String[] r10Triple = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 191 99 30 213 99 30 minecraft:dirt",
                "fill 202 100 30 204 102 30 minecraft:dirt",
                "tp @a 196.5 100.0 30.5 -90 0"
        };
        addHaa("R10-neo-triple", "R10", r10Triple,
                "#goto 205 100 30", null, 205.5D, 100.0D, 30.5D, 1.2D,
                false, 15000L, 800, haaRepeat);

        final String[] r12Single = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 191 99 30 213 99 30 minecraft:dirt",
                "fill 202 100 30 202 102 30 minecraft:dirt",
                "tp @a 196.5 100.0 30.5 -90 0"
        };
        addHaa("R12-neo-single", "R12", r12Single,
                "#goto 203 100 30", null, 203.5D, 100.0D, 30.5D, 1.2D,
                false, 20000L, 800, 1);

        final String[] r13Head = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 190 99 30 214 99 30 minecraft:dirt",
                "fill 201 99 30 201 99 30 minecraft:air",
                "fill 190 102 30 214 102 30 minecraft:dirt",
                "tp @a 196.5 100.0 30.5 -90 0"
        };
        final Scenario r13 = addHaa("R13-headhitter-2c", "R13", r13Head,
                "#goto 203 100 30", null, 203.5D, 100.0D, 30.5D, 1.2D,
                false, 10000L, 500, 1);
        if (r13 != null)
        {
            r13.maxYLimit = 100.5D;
        }

        final String[] r14Slime = {
                "fill 188 95 18 222 112 42 minecraft:air",
                "fill 190 103 30 196 103 30 minecraft:dirt",
                "fill 197 100 30 199 100 30 minecraft:slime_block",
                "fill 203 99 30 212 99 30 minecraft:dirt",
                "tp @a 194.5 104.0 30.5 -90 0"
        };
        final Scenario r14 = addHaa("R14-slime-bounce", "R14", r14Slime,
                "#goto 203 100 30", null, 203.5D, 100.0D, 30.5D, 1.2D,
                false, 15000L, 800, 1);
        if (r14 != null)
        {
            r14.requireBounce = true;
        }

        final String[] r11Air = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 192 99 24 200 99 36 minecraft:dirt",
                "tp @a 196.5 100.0 " + (BZ + 0.5D) + " -90 0"
        };
        addHaaError("R11-target-air", "R11", r11Air,
                "#goto 203 100 " + BZ, null, 0, 0, 0, 0, true,
                "target_air", 4000L, 200, 1);
        final String[] r11Lava = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 192 99 24 200 99 36 minecraft:dirt",
                "fill 202 99 24 206 99 36 minecraft:dirt",
                "setblock 203 99 " + BZ + " minecraft:lava",
                "tp @a 196.5 100.0 " + (BZ + 0.5D) + " -90 0"
        };
        addHaaError("R11-target-danger-lava", "R11", r11Lava,
                "#goto 203 100 " + BZ, null, 0, 0, 0, 0, true,
                "target_danger", 4000L, 200, 1);
        final String[] r11Fire = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 192 99 24 200 99 36 minecraft:dirt",
                "fill 202 99 24 206 99 36 minecraft:dirt",
                "setblock 203 100 " + BZ + " minecraft:fire",
                "tp @a 196.5 100.0 " + (BZ + 0.5D) + " -90 0"
        };
        addHaaError("R11-target-danger-fire", "R11", r11Fire,
                "#goto 203 100 " + BZ, null, 0, 0, 0, 0, true,
                "target_danger", 4000L, 200, 1);
        final String[] r11Blocked = {
                "fill 188 95 18 222 104 42 minecraft:air",
                "fill 192 99 24 200 99 36 minecraft:dirt",
                "fill 202 99 24 206 99 36 minecraft:dirt",
                "setblock 203 100 " + BZ + " minecraft:stone",
                "tp @a 196.5 100.0 " + (BZ + 0.5D) + " -90 0"
        };
        addHaaError("R11-target-blocked", "R11", r11Blocked,
                "#goto 203 100 " + BZ, null, 0, 0, 0, 0, true,
                "target_blocked", 4000L, 200, 1);

        System.out.println(P + "HAA start scenarios=" + haaScenarios.size() + " repeat=" + haaRepeat
                + " baseline=break_blocks:false,parkour:true,accelerate:true");
        haaPhase = 0;
        haaTimer = 0;
    }

    private static void haaNext(Minecraft mc)
    {
        haaIndex++;
        haaPhase = 0;
        haaTimer = 0;
    }

    private static void logHaaSummary()
    {
        if (haaSummaryLogged)
        {
            return;
        }
        haaSummaryLogged = true;
        ok(haaGlobalMaxFollowerMs <= 25.0D,
                "lag gate follower maxMs=" + r1(haaGlobalMaxFollowerMs) + " (<=25) at " + haaMaxFollowerScenario);

        ok(haaGlobalMaxAvgFollowerMs <= 6.0D,
                "lag gate follower maxAvgMs=" + r1(haaGlobalMaxAvgFollowerMs) + " (<=6)");
        System.out.println(P + "HAA done pass=" + haaPass + " fail=" + haaFail);
    }

    private static void haaJudge(Minecraft mc)
    {
        final Scenario s = haaCurrent;
        final double wallMs = (System.nanoTime() - haaWallStart) / 1000000.0D;
        final String result = PathCommandService.lastResult();
        final boolean active = PathCommandService.isActive();
        final double profMax = PathCommandService.lastFollowerMaxMillis();
        final double profAvg = PathCommandService.lastFollowerAvgMillis();
        if (profMax > haaGlobalMaxFollowerMs)
        {
            haaGlobalMaxFollowerMs = profMax;
            haaMaxFollowerScenario = s.id;
        }
        if (profAvg > haaGlobalMaxAvgFollowerMs)
        {
            haaGlobalMaxAvgFollowerMs = profAvg;
        }
        if (s.expectFail)
        {
            final boolean timely = !active && (result.startsWith("failed") || result.startsWith("error:"))
                    && wallMs <= s.maxWallMs;
            final boolean okFail = timely && (s.expectedError == null || result.contains(s.expectedError));
            if (okFail) haaPass++; else haaFail++;
            ok(okFail, s.id + " expected timely failure" + (s.expectedError == null ? "" : " (" + s.expectedError + ")")
                    + " wallMs=" + r1(wallMs) + " limit=" + s.maxWallMs + " result=" + result);
            haaPhase = 4;
            haaTimer = 0;
            return;
        }
        final boolean arrived = !active && result.startsWith("arrived:")
                && near(mc, s.tx, s.ty, s.tz, s.tol)
                && mc.player != null && mc.player.onGround();
        if (arrived) haaPass++; else haaFail++;
        ok(arrived, s.id + " wallMs=" + r1(wallMs) + " ticks=" + haaTicks + " result=" + result
                + " pos=" + (mc.player == null ? "null" : mc.player.position())
                + " want=(" + s.tx + "," + s.ty + "," + s.tz + ") onGround="
                + (mc.player == null ? "?" : mc.player.onGround()));
        if (arrived)
        {
            haaTicksById.put(s.id, Integer.valueOf(haaTicks));
            final double traveled = Math.hypot(mc.player.getX() - haaStartX, mc.player.getZ() - haaStartZ);
            haaRateById.put(s.id, Double.valueOf(traveled / Math.max(1, haaTicks)));

            ok(haaRouteSamples >= 4 && haaRouteMaxDev <= 0.8D,
                    s.id + " route-display-follows-actual samples=" + haaRouteSamples
                            + " maxDev=" + String.format(java.util.Locale.ROOT, "%.2f", Double.valueOf(haaRouteMaxDev)));
            if ("R10".equals(s.category) || "R12".equals(s.category))
            {

                final double yawRange = haaAirYawMax - haaAirYawMin;
                ok(haaAirYawSeen && yawRange >= 15.0D,
                        s.id + " rotation-jump airborne yaw range=" + r1(yawRange)
                                + " seen=" + haaAirYawSeen);
                final double landDev = Math.sqrt(Math.pow(mc.player.getX() - haaRouteEndX, 2.0D)
                        + Math.pow(mc.player.getY() - haaRouteEndY, 2.0D)
                        + Math.pow(mc.player.getZ() - haaRouteEndZ, 2.0D));
                ok(haaRouteEndSeen && landDev <= 0.8D,
                        s.id + " route landing matches actual deviation=" + r3(landDev));
            }
            if (!Double.isNaN(s.maxYLimit))
            {
                ok(haaRunMaxY <= s.maxYLimit,
                        s.id + " ceiling-limited maxY=" + r3(haaRunMaxY) + " limit=" + r3(s.maxYLimit));
            }
            if (s.requireBounce)
            {
                ok(haaBounceSeen,
                        s.id + " slime bounce seen=" + haaBounceSeen + " count=" + haaBounceCount);
            }
            if (s.id.startsWith("R1-flat10-accelfalse"))
            {
                final String trueId = s.id.replace("accelfalse", "acceltrue");
                final Integer trueTicks = haaTicksById.get(trueId);
                final Integer falseTicks = haaTicksById.get(s.id);
                final Double trueRate = haaRateById.get(trueId);
                final Double falseRate = haaRateById.get(s.id);

                ok(trueTicks != null && falseTicks != null && trueRate != null && falseRate != null
                                && trueTicks.intValue() <= falseTicks.intValue() + 1
                                && trueRate.doubleValue() >= falseRate.doubleValue() * 0.97D,
                        s.id + " 45度斜跑不应更慢（允许1 tick量化抖动） trueTicks=" + trueTicks
                                + " falseTicks=" + falseTicks
                                + " trueRate=" + r3(trueRate == null ? 0.0D : trueRate.doubleValue())
                                + " falseRate=" + r3(falseRate == null ? 0.0D : falseRate.doubleValue()));
                final double zDrift = Math.abs(mc.player.getZ() - (BZ + 0.5D));
                ok(zDrift <= 0.1D, s.id + " 45度斜跑无横向偏移 zDrift=" + r3(zDrift));
            }
        }
        haaNext(mc);
    }

    private static void tickHeightAngleScenarios(Minecraft mc)
    {
        if (haaIndex >= haaScenarios.size())
        {
            beginSlimeProbe(mc);
            tickSlimeProbe(mc);
            return;
        }
        if (haaPhase == 0)
        {
            haaCurrent = haaScenarios.get(haaIndex);
            if (haaCurrent.accel != null)
            {
                DemoConfig.store().set("path.accelerate", OptionValue.ofBoolean(haaCurrent.accel.booleanValue()));
            }
            else
            {
                DemoConfig.store().set("path.accelerate", OptionValue.ofBoolean(true));
            }

            runCommandsAck(mc, haaCurrent.build);
            haaPhase = 1;
            haaTimer = 0;
            return;
        }
        if (haaPhase == 1)
        {

            if (!haaBuildDone || ++haaTimer < 60)
            {
                return;
            }
            if (mc.level != null)
            {
                final net.minecraft.core.BlockPos p = new net.minecraft.core.BlockPos(204, 100, 30);
                final net.minecraft.core.BlockPos t = new net.minecraft.core.BlockPos(203, 99, 30);
                System.out.println(P + "HAA build " + haaCurrent.id
                        + " client(204,99,30)=" + mc.level.getBlockState(p.below()).getBlock()
                        + " client(203,99,30)=" + mc.level.getBlockState(t).getBlock()
                        + " client(203,100,30)=" + mc.level.getBlockState(t.above()).getBlock()
                        + " client(204,100,30)=" + mc.level.getBlockState(p).getBlock()
                        + " client(202,100,30)=" + mc.level.getBlockState(new net.minecraft.core.BlockPos(202, 100, 30)).getBlock());
            }
            haaStartX = mc.player == null ? 0.0D : mc.player.getX();
            haaStartZ = mc.player == null ? 0.0D : mc.player.getZ();
            haaWallStart = System.nanoTime();
            haaTicks = 0;
            haaRouteHasNext = false;
            haaRouteMaxDev = 0.0D;
            haaRouteSamples = 0;
            haaRouteEndSeen = false;
            haaAirYawSeen = false;
            haaAirYawMin = Double.MAX_VALUE;
            haaAirYawMax = -Double.MAX_VALUE;
            haaRunMaxY = mc.player == null ? -Double.MAX_VALUE : mc.player.getY();
            haaBounceSeen = false;
            haaBounceCount = 0;
            haaPrevVy = 0.0D;
            haaPrevOnGround = true;
            sendChat(mc, haaCurrent.command);
            haaPhase = 3;
            haaTimer = 0;
            return;
        }
        if (haaPhase == 3)
        {
            haaTicks++;
            haaTimer++;
            if (haaTimer > haaCurrent.timeoutTicks)
            {
                sendChat(mc, "#stop");

                haaPhase = 5;
                haaTimer = 0;
                return;
            }
            if (PathCommandService.isActive())
            {
                trackRotation(mc);
                sampleRoute(mc);
                trackExtras(mc);
                return;
            }
            haaJudge(mc);
            return;
        }
        if (haaPhase == 5)
        {
            if (++haaTimer < 5)
            {
                return;
            }
            haaJudge(mc);
            return;
        }
        if (haaPhase == 4)
        {
            if (++haaTimer < 15)
            {
                return;
            }
            final boolean cleaned = mc.player != null
                    && Math.hypot(mc.player.getDeltaMovement().x(), mc.player.getDeltaMovement().z()) < 0.2D
                    && !mc.player.isSprinting();
            ok(cleaned, haaCurrent.id + " failure leaves no residual script input/sprint");
            haaNext(mc);
        }
    }

    private static void debugRotationSolve(Minecraft mc)
    {
        final MinecraftMoveSimulation sim = new MinecraftMoveSimulation(mc.player);
        final MoveState entry = sim.initialState();
        final MoveProfile profile = sim.profile();
        System.out.println(P + "DEBUG entry=" + entry + " moveSpeed=" + profile.moveSpeed()
                + " air=" + profile.airAcceleration() + " sprintAir=" + profile.sprintAirAcceleration()
                + " canSprint=" + profile.canSprint() + " onGround=" + entry.onGround()
                + " noJumpDelay=" + entry.noJumpDelay() + " sprinting=" + entry.sprinting()
                + " crouching=" + entry.crouching() + " shiftDown=" + entry.shiftDown()
                + " hcol=" + entry.horizontalCollision() + " fallDistance=" + entry.fallDistance()
                + " pitch=" + entry.pitch() + " inWater=" + entry.inWater() + " flying=" + entry.flying());
        if (mc.level != null)
        {
            final StringBuilder blocks = new StringBuilder();
            for (int x = 201; x <= 205; x++)
            {
                for (int z = 29; z <= 31; z++)
                {
                    blocks.append("(").append(x).append(",100,").append(z).append(")=")
                            .append(mc.level.getBlockState(new net.minecraft.core.BlockPos(x, 100, z)).getBlock())
                            .append(" ");
                }
            }
            System.out.println(P + "DEBUG blocks " + blocks);
        }
        MoveState s = entry;
        final StringBuilder run = new StringBuilder();
        for (int i = 1; i <= 30; i++)
        {
            s = sim.step(s, new MoveInput(-90.0F, 0.0F, 1.0F, 0.0F, false, false, true));
            if (i == 1 || i == 2 || i == 5 || i == 10 || i == 20 || i == 30 || s.horizontalCollision())
            {
                run.append(i).append(":x=").append(String.format(java.util.Locale.ROOT, "%.4f", s.x()))
                        .append(",z=").append(String.format(java.util.Locale.ROOT, "%.4f", s.z()))
                        .append(",g=").append(s.onGround()).append(",h=").append(s.horizontalCollision()).append(" ");
                if (i > 28)
                {
                    break;
                }
            }
        }
        System.out.println(P + "DEBUG run " + run);
        for (boolean sprint : new boolean[] { true, false })
        {
            for (double range : new double[] { 1.1D, 0.5D })
            {
                final PreciseGoal goal = new PreciseGoalStandingNear(205.5D, 100.0D, 30.5D, range);
                final RotationJumpSolver.Search search = new RotationJumpSolver.Search(sim, goal, 80, sprint);
                JumpCandidateSolver.Solution sol = null;
                long t0 = System.nanoTime();
                while (!search.exhausted())
                {
                    sol = search.step(4_000_000L);
                    if (sol != null)
                    {
                        break;
                    }
                }
                System.out.println(P + "DEBUG sprint=" + sprint + " range=" + range
                        + " eval=" + search.evaluated() + " exhausted=" + search.exhausted()
                        + " ms=" + ((System.nanoTime() - t0) / 1000000L)
                        + " sol=" + (sol == null ? "null" : sol.exitState()));
            }
        }
    }

    private static void beginSlimeProbe(Minecraft mc)
    {
        logHaaSummary();
        if (slimeProbeStarted)
        {
            return;
        }
        slimeProbeStarted = true;
        slimeProbePhase = 0;
        slimeProbeTimer = 0;
        slimeProbeTicks = 0;
        slimeProbeCaptured = false;
        slimeProbeSim = null;
        slimeProbeState = null;
        slimeProbeMaxDev = 0.0D;
        slimeProbeActualBounce = false;
        slimeProbePredBounce = false;
        slimeProbeActualContact = false;
        slimeProbePredContact = false;
        slimeProbeActualPrevVy = 0.0D;
        slimeProbePredPrevVy = 0.0D;
        slimeProbeActualApex = 0.0D;
        slimeProbePredApex = 0.0D;
        slimeProbeHealth = 0.0F;

        sendChat(mc, "#stop");
        runCommandsAck(mc,
                "gamemode survival @a", "difficulty peaceful",
                "fill 188 95 18 222 111 42 minecraft:air",
                "fill 200 100 30 204 100 30 minecraft:slime_block");
    }

    private static void tickSlimeProbe(Minecraft mc)
    {
        if (slimeProbePhase == 0)
        {
            if (!haaBuildDone || ++slimeProbeTimer < 30)
            {
                return;
            }
            runCommands(mc, "tp @a 202.5 112.0 30.5 -90 0");
            slimeProbePhase = 2;
            slimeProbeTimer = 0;
            return;
        }
        if (slimeProbePhase == 2)
        {
            if (mc.player == null)
            {
                return;
            }
            slimeProbeTimer++;
            if (slimeProbeTimer >= 3 && !mc.player.onGround() && mc.player.getDeltaMovement().y < -0.1D)
            {
                slimeProbeSim = new MinecraftMoveSimulation(mc.player);
                slimeProbeState = slimeProbeSim.initialState();
                slimeProbeCaptured = true;
                slimeProbeHealth = mc.player.getHealth();
                slimeProbeActualPrevVy = mc.player.getDeltaMovement().y;
                slimeProbePredPrevVy = slimeProbeState.vy();
                slimeProbePhase = 3;
                slimeProbeTimer = 0;
                slimeProbeTicks = 0;
                return;
            }
            if (slimeProbeTimer > 80)
            {
                ok(false, "R14P could not capture an airborne player above the slime pad");
                finish(mc);
            }
            return;
        }
        if (slimeProbePhase == 3)
        {
            if (mc.player == null || slimeProbeSim == null || slimeProbeState == null)
            {
                finish(mc);
                return;
            }
            slimeProbeState = slimeProbeSim.step(slimeProbeState, MoveInput.idle(slimeProbeState.yaw()));
            final double dev = Math.sqrt(Math.pow(slimeProbeState.x() - mc.player.getX(), 2.0D)
                    + Math.pow(slimeProbeState.y() - mc.player.getY(), 2.0D)
                    + Math.pow(slimeProbeState.z() - mc.player.getZ(), 2.0D));
            if (dev > slimeProbeMaxDev)
            {
                slimeProbeMaxDev = dev;
            }
            final double actualVy = mc.player.getDeltaMovement().y;
            if (!slimeProbeActualBounce && slimeProbeActualPrevVy < -0.05D && actualVy > 0.05D)
            {
                slimeProbeActualBounce = true;
                slimeProbeActualContact = true;
            }
            if (!slimeProbePredBounce && slimeProbePredPrevVy < -0.05D && slimeProbeState.vy() > 0.05D)
            {
                slimeProbePredBounce = true;
                slimeProbePredContact = true;
            }
            if (slimeProbeActualContact && mc.player.getY() > slimeProbeActualApex)
            {
                slimeProbeActualApex = mc.player.getY();
            }
            if (slimeProbePredContact && slimeProbeState.y() > slimeProbePredApex)
            {
                slimeProbePredApex = slimeProbeState.y();
            }
            slimeProbeActualPrevVy = actualVy;
            slimeProbePredPrevVy = slimeProbeState.vy();
            slimeProbeTicks++;
            if (slimeProbeTicks >= 80)
            {
                slimeProbePhase = 4;
                slimeProbeTimer = 0;
            }
            return;
        }
        if (slimeProbePhase == 4)
        {
            if (++slimeProbeTimer < 3)
            {
                return;
            }
            final boolean healthOk = mc.player != null && mc.player.getHealth() >= slimeProbeHealth;
            final double apexDiff = Math.abs(slimeProbeActualApex - slimeProbePredApex);
            ok(slimeProbeCaptured && slimeProbeActualBounce && slimeProbePredBounce,
                    "R14P slime bounce actual=" + slimeProbeActualBounce + " predicted=" + slimeProbePredBounce);
            ok(slimeProbeMaxDev <= 0.1D,
                    "R14P actual-vs-predicted max3DDev=" + r3(slimeProbeMaxDev) + " ticks=" + slimeProbeTicks);
            ok(slimeProbeActualBounce && slimeProbePredBounce && apexDiff <= 0.1D,
                    "R14P bounce apex actual=" + r3(slimeProbeActualApex)
                            + " predicted=" + r3(slimeProbePredApex) + " diff=" + r3(apexDiff));
            ok(healthOk, "R14P slime landing health=" + (mc.player == null ? "?" : mc.player.getHealth())
                    + " before=" + slimeProbeHealth);
            finish(mc);
        }
    }

    private static void trackExtras(Minecraft mc)
    {
        if (mc == null || mc.player == null)
        {
            return;
        }
        final double y = mc.player.getY();
        if (y > haaRunMaxY)
        {
            haaRunMaxY = y;
        }
        final double vy = mc.player.getDeltaMovement().y;
        final boolean ground = mc.player.onGround();
        if (!haaPrevOnGround && haaPrevVy < -0.05D && vy > 0.05D && mc.level != null)
        {
            final net.minecraft.core.BlockPos below = net.minecraft.core.BlockPos.containing(
                    mc.player.getX(), mc.player.getY() - 0.2D, mc.player.getZ());
            if (mc.level.getBlockState(below).is(Blocks.SLIME_BLOCK))
            {
                haaBounceSeen = true;
                haaBounceCount++;
            }
        }
        haaPrevVy = vy;
        haaPrevOnGround = ground;
    }

    private static void trackRotation(Minecraft mc)
    {
        if (mc == null || mc.player == null || mc.player.onGround())
        {
            return;
        }
        final float yaw = com.xiuming.xcore.path.MinecraftPathViewControl.active()
                ? com.xiuming.xcore.path.MinecraftPathViewControl.controlYaw() : mc.player.getYRot();
        haaAirYawSeen = true;
        if (yaw < haaAirYawMin)
        {
            haaAirYawMin = yaw;
        }
        if (yaw > haaAirYawMax)
        {
            haaAirYawMax = yaw;
        }
    }

    private static void sampleRoute(Minecraft mc)
    {
        if (mc == null || mc.player == null)
        {
            return;
        }
        final PathRoute rt = PathRouteOverlay.currentRoute();
        if (rt == null || rt.size() < 2)
        {
            haaRouteHasNext = false;
            return;
        }
        final PathRoute.Point p0 = rt.points().get(0);
        final PathRoute.Point p1 = rt.points().get(1);
        final PathRoute.Point last = rt.points().get(rt.points().size() - 1);
        haaRouteEndX = last.x();
        haaRouteEndY = last.y();
        haaRouteEndZ = last.z();
        haaRouteEndSeen = true;

        final double step = Math.sqrt(Math.pow(p1.x() - p0.x(), 2.0D)
                + Math.pow(p1.y() - p0.y(), 2.0D) + Math.pow(p1.z() - p0.z(), 2.0D));
        if (haaRouteHasNext && step <= 0.7D)
        {
            final double d = Math.sqrt(Math.pow(mc.player.getX() - haaRouteNextX, 2.0D)
                    + Math.pow(mc.player.getY() - haaRouteNextY, 2.0D)
                    + Math.pow(mc.player.getZ() - haaRouteNextZ, 2.0D));
            if (d > haaRouteMaxDev)
            {
                haaRouteMaxDev = d;
            }
            haaRouteSamples++;
        }
        haaRouteNextX = p1.x();
        haaRouteNextY = p1.y();
        haaRouteNextZ = p1.z();
        haaRouteHasNext = step <= 0.7D;
    }

    private static final class ProbeWorld implements SimWorld
    {
        private final double x0;
        private final double z0;

        ProbeWorld(double x0, double z0)
        {
            this.x0 = x0;
            this.z0 = z0;
        }

        @Override public int minY() { return 0; }
        @Override public int maxY() { return 255; }
        @Override public boolean isLoaded(int cx, int cz) { return true; }

        @Override
        public void addCollisionBoxes(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                List<SimBox> out)
        {

            if (maxY > 99.0D && minY < 100.0D && maxX > this.x0 - 20.0D && minX < this.x0 + 60.0D
                    && maxZ > this.z0 - 8.0D && minZ < this.z0 + 8.0D)
            {
                out.add(new SimBox(this.x0 - 20.0D, 99.0D, this.z0 - 8.0D, this.x0 + 60.0D, 100.0D, this.z0 + 8.0D));
            }
        }

        @Override public double blockFriction(int x, int y, int z) { return 0.6D; }
        @Override public double blockSpeedFactor(int x, int y, int z) { return 1.0D; }
        @Override public double blockJumpFactor(int x, int y, int z) { return 1.0D; }
        @Override public boolean isClimbable(int x, int y, int z) { return false; }
        @Override public boolean isScaffolding(int x, int y, int z) { return false; }
        @Override public boolean isWater(int x, int y, int z) { return false; }
        @Override public boolean isLava(int x, int y, int z) { return false; }
        @Override public double fluidHeight(int x, int y, int z) { return 0.0D; }
        @Override public boolean isWeb(int x, int y, int z) { return false; }
        @Override public boolean isSweetBerryBush(int x, int y, int z) { return false; }
        @Override public boolean isPowderSnow(int x, int y, int z) { return false; }
        @Override public boolean isHoney(int x, int y, int z) { return false; }
        @Override public boolean isSlime(int x, int y, int z) { return false; }
    }

    private static void runPhysicsAndConfigAssertions()
    {
        final MoveProfile profile = MoveProfile.builder()
                .moveSpeed(0.1D).jumpStrength(0.42D).gravity(0.08D).stepHeight(0.6D)
                .airAcceleration(0.02D).sprintAirAcceleration(0.026D)
                .candidateStepHeights(true).canSprint(true)
                .body(0.6D, 1.8D, 0.6D, 1.5D, 0.6D, 0.6D).build();
        final ProbeWorld world = new ProbeWorld(0.0D, 0.0D);

        MoveState straight = MoveState.builder().x(1.5D).y(100.0D).z(0.5D).yaw(-90.0F).pitch(0.0F)
                .onGround(true).build();
        for (int t = 0; t < 24; t++)
        {
            straight = MoveEngine.step(world, profile, straight, new MoveInput(-90.0F, 0.0F, 1.0F, 0.0F, false, false, true));
        }
        MoveState diag = MoveState.builder().x(1.5D).y(100.0D).z(0.5D).yaw(-90.0F).pitch(0.0F)
                .onGround(true).build();
        for (int t = 0; t < 24; t++)
        {
            diag = MoveEngine.step(world, profile, diag, new MoveInput(-135.0F, 0.0F, 1.0F, -1.0F, false, false, true));
        }
        final double straightDx = straight.x() - 1.5D;
        final double diagDx = diag.x() - 1.5D;
        ok(diagDx >= straightDx * 1.015D && Math.abs(diag.z() - 0.5D) < 0.02D,
                "strafe45-ground faster and no lateral drift straightDx=" + r3(straightDx)
                        + " diagDx=" + r3(diagDx) + " driftZ=" + r3(diag.z() - 0.5D));

        MoveState sj = MoveState.builder().x(1.5D).y(100.0D).z(0.5D).yaw(-90.0F).pitch(0.0F)
                .onGround(true).build();
        for (int t = 0; t < 20; t++)
        {
            sj = MoveEngine.step(world, profile, sj, new MoveInput(-90.0F, 0.0F, 1.0F, 0.0F, false, false, true));
        }
        final double sx0 = sj.x();
        final double sz0 = sj.z();
        sj = MoveEngine.step(world, profile, sj, new MoveInput(-90.0F, 0.0F, 1.0F, 0.0F, true, false, true));
        for (int t = 0; t < 12 && !sj.onGround(); t++)
        {
            sj = MoveEngine.step(world, profile, sj, new MoveInput(-90.0F, 0.0F, 1.0F, 0.0F, false, false, true));
        }
        final double jumpDx = sj.x() - sx0;
        final double jumpDrift = Math.abs(sj.z() - sz0);
        ok(jumpDrift < 0.02D && jumpDx > 3.4D,
                "straight-jump no lateral drift dx=" + r3(jumpDx) + " driftZ=" + r3(jumpDrift));

        final ConfigStore store = DemoConfig.store();
        final ConfigSchema schema = store.schema();
        final OptionSpec runJump = schema == null ? null : schema.find("path.run_jump");
        final OptionSpec accel = schema == null ? null : schema.find("path.accelerate");
        final OptionSpec allowJump = schema == null ? null : schema.find("path.allow_jump");
        ok(runJump != null && Boolean.TRUE.equals(runJump.defaultValue().asBoolean())
                        && PathOptions.runJump(),
                "config path.run_jump default=true and readable");
        ok(accel != null && accel.subItem() && "path_move".equals(accel.groupId())
                        && allowJump != null && "path_move".equals(allowJump.groupId()),
                "config path.accelerate is sub-item of path.allow_jump group");
        ok(Boolean.FALSE.equals(accel == null ? null : accel.defaultValue().asBoolean()),
                "config path.accelerate default=false");
        ok(schema != null && schema.find("path.measure_motion") == null,
                "config path.measure_motion removed");
        final List<OptionSpec> move = schema == null ? java.util.Collections.<OptionSpec>emptyList()
                : schema.optionsOf("path_move");
        int iJump = -1;
        int iRun = -1;
        int iAccel = -1;
        for (int i = 0; i < move.size(); i++)
        {
            if ("path.allow_jump".equals(move.get(i).id()))
            {
                iJump = i;
            }
            if ("path.run_jump".equals(move.get(i).id()))
            {
                iRun = i;
            }
            if ("path.accelerate".equals(move.get(i).id()))
            {
                iAccel = i;
            }
        }
        ok(iJump >= 0 && iRun == iJump + 1 && iAccel == iJump + 2,
                "config allow_jump/run_jump/accelerate order iJump=" + iJump + " iRun=" + iRun + " iAccel=" + iAccel);
        final String allowJumpLabel = net.minecraft.network.chat.Component
                .translatable("xcore.opt.path.allow_jump.label").getString();
        final String accelLabel = net.minecraft.network.chat.Component
                .translatable("xcore.opt.path.accelerate.label").getString();
        final String runJumpLabel = net.minecraft.network.chat.Component
                .translatable("xcore.opt.path.run_jump.label").getString();
        ok(!"xcore.opt.path.allow_jump.label".equals(allowJumpLabel)
                        && !"xcore.opt.path.accelerate.label".equals(accelLabel)
                        && !"xcore.opt.path.run_jump.label".equals(runJumpLabel)
                        && accelLabel.contains("45"),
                "lang labels allow_jump=" + allowJumpLabel + " run_jump=" + runJumpLabel + " accelerate=" + accelLabel);

        final OptionValue savedJump = store.get("path.allow_jump");
        final OptionValue savedRunJump = store.get("path.run_jump");
        final OptionValue savedAccel = store.get("path.accelerate");
        store.set("path.run_jump", OptionValue.ofBoolean(true));
        store.set("path.accelerate", OptionValue.ofBoolean(true));
        store.set("path.allow_jump", OptionValue.ofBoolean(false));
        ok(!PathOptions.runJump() && !PathOptions.accelerate(),
                "config parent allow_jump=false gates run_jump and accelerate");
        store.set("path.allow_jump", savedJump);
        store.set("path.run_jump", savedRunJump);
        store.set("path.accelerate", savedAccel);
    }

    private static String r3(double v)
    {
        return String.format(java.util.Locale.ROOT, "%.3f", Double.valueOf(v));
    }

    private static String r1(double v) { return String.format(java.util.Locale.ROOT, "%.1f", Double.valueOf(v)); }
}
