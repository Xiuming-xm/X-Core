package com.xiuming.xcore.client;

import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.path.MinecraftPathBreakRules;
import com.xiuming.xcore.path.PathSettings;
import com.xiuming.xcore.path.PrecisePathSettings;

import net.minecraft.client.Minecraft;

public final class PathOptions
{
    private PathOptions()
    {
    }

    public static boolean parkour()
    {
        return bool("path.parkour", false);
    }

    public static boolean accelerate()
    {
        return allowJump() && bool("path.accelerate", false);
    }

    public static boolean runJump()
    {
        return allowJump() && bool("path.run_jump", true);
    }

    public static boolean breakBlocks()
    {
        return bool("path.break_blocks", true);
    }

    public static boolean breakAllowed()
    {
        return breakBlocks() && MinecraftPathBreakRules.canBreakNow(Minecraft.getInstance().player);
    }

    public static boolean preferNoBreak()
    {
        return bool("path.prefer_no_break", true);
    }

    public static int maxTicks()
    {
        return Math.max(100, integer("path.max_ticks", 4000));
    }

    public static int mineRadius()
    {
        return Math.max(4, integer("path.mine_radius", 24));
    }

    public static int mineLimit()
    {
        return Math.max(1, integer("path.mine_limit", 64));
    }

    public static boolean routeDisplay()
    {
        return bool("path.route_display", true);
    }

    public static boolean breakHighlight()
    {
        return bool("path.break_highlight", true);
    }

    public static boolean allowSprint() { return bool("path.allow_sprint", true); }
    public static boolean allowJump() { return bool("path.allow_jump", true); }
    public static boolean allowSneak() { return bool("path.allow_sneak", true); }
    public static boolean allowDiagonal() { return bool("path.allow_diagonal", true); }
    public static boolean allowStepUp() { return bool("path.allow_step_up", true); }
    public static boolean allowFall() { return bool("path.allow_fall", true); }
    public static int maxFall() { return Math.max(1, integer("path.max_fall", 3)); }

    public static PrecisePathSettings preciseSettings()
    {
        final boolean accel = accelerate();
        return PrecisePathSettings.builder()
                .accelerate(accel)

                .allowStrafe(false)
                .maxNodes(Math.max(1000, integer("path.precise_max_nodes", 30000)))
                .timeoutMillis(Math.max(100L, integer("path.precise_timeout_ms", 800)))

                .wallTimeoutMillis(400L)
                .planningBudgetNanos(budgetNanos())
                .heuristicWeight(decimal("path.precise_heuristic", 1.8D))
                .maxFall(maxFall())
                .speedPerTick(decimal("path.precise_speed", 0.25D))
                .allowSprint(allowSprint())
                .allowJump(allowJump())
                .allowSneak(allowSneak())
                .runJump(runJump())

                .yawOffsets(0.0F)
                .jumpYawOffsets(0.0F)
                .build();
    }

    public static PrecisePathSettings specialSettings()
    {
        return PrecisePathSettings.builder()
                .maxNodes(Math.max(1000, integer("path.special_max_nodes", 30000)))
                .maxTicks(Math.max(10, integer("path.special_max_ticks", 80)))
                .timeoutMillis(Math.max(200L, integer("path.special_timeout_ms", 5000)))
                .wallTimeoutMillis(800L)
                .planningBudgetNanos(budgetNanos())
                .heuristicWeight(1.8D)
                .speedPerTick(0.45D)
                .allowSprint(allowSprint())
                .allowJump(allowJump())
                .allowSneak(allowSneak())
                .allowStrafe(false)
                .maxFall(maxFall())
                .accelerate(true)
                .yawOffsets(0.0F, 30.0F, -30.0F)
                .jumpYawOffsets(0.0F)
                .build();
    }

    public static PathSettings coarseSettings()
    {
        return coarseSettings(breakAllowed());
    }

    public static PathSettings coarseSettings(boolean allowMining)
    {
        return PathSettings.builder()
                .allowMining(allowMining)
                .allowDiagonal(allowDiagonal())
                .allowStepUp(allowStepUp())
                .allowGapJump(allowJump())

                .allowTechniqueGapJump(allowJump())
                .maxJumpDistance(5)
                .allowFall(allowFall())
                .maxFall(maxFall())
                .heuristicWeight(decimal("path.coarse_heuristic", 1.25D))
                .maxNodes(Math.max(1000, integer("path.coarse_max_nodes", 12000)))
                .timeoutMillis(Math.max(200L, integer("path.coarse_timeout_ms", 2000)))
                .wallTimeoutMillis(300L)

                .planningBudgetNanos(budgetNanos())
                .miningWeight(decimal("path.mining_penalty", 4.0D))
                .build();
    }

    public static long budgetNanos()
    {
        final int ms = Math.max(0, Math.min(20, integer("path.plan_budget_ms", 2)));
        return ms == 0 ? 0L : ms * 1000000L;
    }

    private static boolean bool(String id, boolean fallback)
    {
        final ConfigStore store = DemoConfig.store();
        final OptionValue value = store.get(id);
        return value == null ? fallback : value.asBoolean();
    }

    private static int integer(String id, int fallback)
    {
        final ConfigStore store = DemoConfig.store();
        final OptionValue value = store.get(id);
        return value == null ? fallback : value.asInt();
    }

    private static double decimal(String id, double fallback)
    {
        final ConfigStore store = DemoConfig.store();
        final OptionValue value = store.get(id);
        return value == null ? fallback : value.asDouble();
    }
}
