package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class LayeredPathFollower
{
    public enum Status
    {
        RUNNING,
        ARRIVED,
        FAILED,
        CANCELLED
    }

    private static final class Waypoint
    {
        final PathPos pos;
        final List<PathPos> mined;

        final boolean simple;

        final boolean jump;

        final boolean drop;

        final boolean gapJump;

        Waypoint(PathPos pos, List<PathPos> mined, boolean simple)
        {
            this(pos, mined, simple, false);
        }

        Waypoint(PathPos pos, List<PathPos> mined, boolean simple, boolean jump)
        {
            this(pos, mined, simple, jump, false);
        }

        Waypoint(PathPos pos, List<PathPos> mined, boolean simple, boolean jump, boolean drop)
        {
            this(pos, mined, simple, jump, drop, false);
        }

        Waypoint(PathPos pos, List<PathPos> mined, boolean simple, boolean jump, boolean drop, boolean gapJump)
        {
            this.pos = pos;
            this.mined = mined == null ? Collections.<PathPos>emptyList() : mined;
            this.simple = simple;
            this.jump = jump;
            this.drop = drop;
            this.gapJump = gapJump;
        }
    }

    private final PathWorld world;

    private final PathWorld coarseWorld;

    private final Set<PathPos> failedWaypoints = new HashSet<PathPos>();
    private final MoveSimulation sim;
    private PathGoal coarseGoal;
    private PreciseGoal preciseGoal;
    private final PathSettings coarseSettings;
    private final PrecisePathSettings preciseSettings;
    private final PrecisePathSettings jumpPreciseSettings;
    private final PrecisePathSettings specialSettings;
    private final PathInteraction interaction;
    private final boolean allowParkour;
    private final int maxTicks;

    private Status status = Status.RUNNING;
    private String failReason = "";
    private List<Waypoint> waypoints;
    private int waypointIndex;
    private PathFollower follower;
    private PathSearch coarseSearch;

    private PathSearch prefetchCoarseSearch;
    private PathResult prefetchedCoarse;
    private PathSearch retargetSearch;

    private boolean retargetAwaitGround;
    private PathGoal retargetPendingCoarseGoal;
    private PreciseGoal retargetPendingPreciseGoal;
    private boolean continuingPartial;
    private int maxFallStops;
    private boolean directMode;
    private boolean specialMode;
    private boolean usedSpecial;
    private boolean usedDirect;
    private PathPos breaking;
    private PathPos breakRetryTarget;
    private int breakRetries;
    private static final int MAX_BREAK_RETRIES = 80;
    private int plans;
    private int ticks;
    private PathResult lastCoarse;
    private PrecisePathResult lastPrecise;

    private boolean partialRoute;

    private int waterSteerIndex = -1;
    private int waterSteerBlockedIndex = -1;
    private int waterSteerStall;
    private double waterSteerBest = Double.MAX_VALUE;
    private static final int WATER_STEER_STALL_TICKS = 20;

    private double coarseReplanBestHeuristic = Double.POSITIVE_INFINITY;

    private List<MoveInput> techInputs;
    private int techIndex;
    private List<MoveState> techStates;
    private int techReplans;
    private int techniqueSolves;
    private int techniqueFailures;

    private PreciseGoal techniqueGoal;

    private boolean techniqueForWaypoint;

    private int techniqueWaypointTried = -1;

    private TechniqueRequest techniqueRequest;

    private int preciseFallbackCount;

    private int followerWaypointIndex = -1;

    private int techniqueSearchTicks;

    private List<MoveState> routeCache;
    private int routeCacheCursor;
    private int routeCacheWaypoint = -1;
    private List<Waypoint> routeCacheWaypoints;
    private static final int ROUTE_PREDICT_TICKS = 48;

    private static final int TECH_FAIL_FINISH_COARSE = 1;
    private static final int TECH_FAIL_WAYPOINT_PRECISE = 2;
    private static final int TECH_FAIL_AFTER_WAYPOINTS = 3;
    private static final int TECH_FAIL_WATCHDOG = 4;
    private static final int TECH_FAIL_REPLAN = 5;
    private static final int TECH_FAIL_WAYPOINT_IDLE = 6;
    private static final int TECH_FAIL_DEVIATION = 7;
    private static final int TECH_FAIL_SPECIAL = 8;

    private static final class BlockedPathWorld implements PathWorld
    {
        private final PathWorld delegate;
        private final Set<PathPos> blocked;

        private BlockedPathWorld(PathWorld delegate, Set<PathPos> blocked)
        {
            this.delegate = delegate;
            this.blocked = blocked;
        }

        @Override
        public int minY()
        {
            return this.delegate.minY();
        }

        @Override
        public int maxY()
        {
            return this.delegate.maxY();
        }

        @Override
        public boolean isLoaded(int x, int z)
        {
            return this.delegate.isLoaded(x, z);
        }

        @Override
        public boolean isPassable(int x, int y, int z)
        {
            return !this.blocked.contains(PathPos.of(x, y, z)) && this.delegate.isPassable(x, y, z);
        }

        @Override
        public boolean isSolid(int x, int y, int z)
        {
            return this.delegate.isSolid(x, y, z);
        }

        @Override
        public boolean isStandSurface(int x, int y, int z)
        {
            return this.delegate.isStandSurface(x, y, z);
        }

        @Override
        public boolean isLiquid(int x, int y, int z)
        {
            return this.delegate.isLiquid(x, y, z);
        }

        @Override
        public boolean playerCanFly()
        {
            return this.delegate.playerCanFly();
        }

        @Override
        public boolean canMine(int x, int y, int z)
        {
            return this.delegate.canMine(x, y, z);
        }

        @Override
        public double miningCost(int x, int y, int z)
        {
            return this.delegate.miningCost(x, y, z);
        }
    }

    private static final class TechniqueRequest
    {
        final PreciseGoal goal;
        final PreciseGoal relaxed;
        final String label;
        final boolean forWaypoint;
        final int failAction;
        final String failMessage;
        final String afterWaypointsReason;
        final long startedNanos;
        final long wallDeadlineNanos;
        final long cpuCapNanos;
        JumpCandidateSolver.Search jumpSearch;
        RotationJumpSolver.Search rotationSearch;
        int phase;
        long cpuNanos;
        long jumpCpuNanos;
        double entryX;
        double entryY;
        double entryZ;
        boolean entryCaptured;

        TechniqueRequest(PreciseGoal goal, String label, boolean forWaypoint, int failAction,
                String failMessage, String afterWaypointsReason, long wallBudgetMillis, long cpuBudgetMillis)
        {
            this.goal = goal;
            this.relaxed = relaxGoalForJump(goal);
            this.label = label == null ? "local" : label;
            this.forWaypoint = forWaypoint;
            this.failAction = failAction;
            this.failMessage = failMessage == null ? "" : failMessage;
            this.afterWaypointsReason = afterWaypointsReason == null ? "" : afterWaypointsReason;
            this.startedNanos = System.nanoTime();
            this.wallDeadlineNanos = this.startedNanos + Math.max(20L, wallBudgetMillis) * 1000000L;
            this.cpuCapNanos = Math.max(10L, cpuBudgetMillis) * 1000000L;
        }
    }

    private double watchdogRefX;
    private double watchdogRefY;
    private double watchdogRefZ;
    private int watchdogTicks;
    private int watchdogRecoveries;
    private static final int WATCHDOG_LIMIT_TICKS = 40;
    private static final int WATCHDOG_MAX_RECOVERIES = 2;

    private int coarseReplans;
    private static final int MAX_COARSE_REPLANS = 4;

    private boolean coarseTechniqueTried;

    private int settleTicks;
    private static final int SETTLE_LIMIT_TICKS = 24;

    private String stageInfo = "coarse";
    private long lastSearchWallNanos;
    private String lastSearchStatus = "-";

    public LayeredPathFollower(PathWorld world, MoveSimulation sim, PathGoal coarseGoal, PreciseGoal preciseGoal,
            PathSettings coarseSettings, PrecisePathSettings preciseSettings, PrecisePathSettings specialSettings,
            PathInteraction interaction, boolean allowParkour)
    {
        this(world, sim, coarseGoal, preciseGoal, coarseSettings, preciseSettings, specialSettings, interaction,
                allowParkour, 4000);
    }

    public LayeredPathFollower(PathWorld world, MoveSimulation sim, PathGoal coarseGoal, PreciseGoal preciseGoal,
            PathSettings coarseSettings, PrecisePathSettings preciseSettings, PrecisePathSettings specialSettings,
            PathInteraction interaction, boolean allowParkour, int maxTicks)
    {
        if (world == null || sim == null || coarseGoal == null || preciseGoal == null || coarseSettings == null
                || preciseSettings == null)
        {
            throw new IllegalArgumentException("world/sim/goal/settings 不能为 null");
        }
        this.world = world;
        this.coarseWorld = new BlockedPathWorld(world, this.failedWaypoints);
        this.sim = sim;
        this.coarseGoal = coarseGoal;
        this.preciseGoal = preciseGoal;
        this.coarseSettings = coarseSettings;
        final double maxFall = FallSafety.normalizeMaxFall(coarseSettings.maxFall());
        final PrecisePathSettings boundedPrecise = preciseSettings.maxFall() == maxFall
                ? preciseSettings : preciseSettings.toBuilder().maxFall(maxFall).build();
        this.preciseSettings = boundedPrecise;
        this.jumpPreciseSettings = boundedPrecise.accelerate() || boundedPrecise.allowStrafe()
                ? boundedPrecise.toBuilder().accelerate(false).allowStrafe(false).build()
                : boundedPrecise;
        this.specialSettings = specialSettings != null && specialSettings.maxFall() != maxFall
                ? specialSettings.toBuilder().maxFall(maxFall).build() : specialSettings;
        this.interaction = interaction;
        this.allowParkour = allowParkour;
        this.maxTicks = Math.max(1, maxTicks);
    }

    public Status status() { return this.status; }

    public boolean running() { return this.status == Status.RUNNING; }

    public String failReason() { return this.failReason; }

    public int plans() { return this.plans; }

    public int ticks() { return this.ticks; }

    public boolean usedSpecial() { return this.usedSpecial; }

    public boolean usedDirect() { return this.usedDirect; }

    public PathResult lastCoarse() { return this.lastCoarse; }

    public PrecisePathResult lastPrecise() { return this.lastPrecise; }

    public String stageInfo() { return this.stageInfo; }

    public long lastSearchWallMillis() { return this.lastSearchWallNanos / 1000000L; }

    public String lastSearchStatus() { return this.lastSearchStatus; }

    public int techniqueSolves() { return this.techniqueSolves; }

    public int techniqueFailures() { return this.techniqueFailures; }

    public int watchdogRecoveries() { return this.watchdogRecoveries; }

    public int preciseFallbackCount() { return this.preciseFallbackCount; }

    public int techniqueSearchTicks() { return this.techniqueSearchTicks; }

    public PathPos currentBreak() { return this.breaking; }

    public List<PathPos> pendingBreakPositions()
    {
        final List<PathPos> out = new ArrayList<PathPos>();
        if (this.breaking != null)
        {
            out.add(this.breaking);
        }
        if (this.waypoints != null)
        {
            for (int w = this.waypointIndex; w < this.waypoints.size(); w++)
            {
                final List<PathPos> mined = this.waypoints.get(w).mined;
                for (int i = 0; i < mined.size(); i++)
                {
                    final PathPos pos = mined.get(i);
                    if (!out.contains(pos))
                    {
                        out.add(pos);
                    }
                }
            }
        }
        return out;
    }

    public PathRoute route()
    {
        if (this.status != Status.RUNNING)
        {
            return PathRoute.EMPTY;
        }
        final MoveState live = this.sim.initialState();
        final PathRoute.Builder b = PathRoute.builder().add(live.x(), live.y(), live.z());
        if (this.directMode || this.specialMode)
        {
            if (this.follower != null)
            {
                appendRoute(b, this.follower.remainingRoute());
            }
            return b.build();
        }
        if (this.techInputs != null && this.techStates != null)
        {

            final int from = this.techIndex;
            for (int i = from; i < this.techStates.size(); i++)
            {
                final MoveState st = this.techStates.get(i);
                b.add(st.x(), st.y(), st.z());
            }
            return b.build();
        }
        if (this.techniqueRequest != null)
        {

            return b.build();
        }
        if (this.waypoints == null)
        {
            return b.build();
        }
        final int added = this.appendPredictedSimpleRoute(b, live);
        if (added == 0 && this.follower != null && this.follower.status() == PathFollower.Status.RUNNING)
        {
            appendRoute(b, this.follower.remainingRoute());
        }
        return b.build();
    }

    private int appendPredictedSimpleRoute(PathRoute.Builder b, MoveState live)
    {
        if (this.waypoints == null || this.waypointIndex >= this.waypoints.size())
        {
            return 0;
        }
        final Waypoint wp = this.waypoints.get(this.waypointIndex);
        if (!this.simpleUsable(live, wp))
        {
            return 0;
        }
        final List<MoveState> states = this.buildSimpleRouteCache(live);
        int added = 0;
        for (int i = 1; i < states.size(); i++)
        {
            final MoveState st = states.get(i);
            b.add(st.x(), st.y(), st.z());
            added++;
        }
        return added;
    }

    private boolean simpleWaypointReached(MoveState state, Waypoint wp)
    {
        if (this.waypointGoal(wp, 0.45D).reached(state))
        {
            return true;
        }
        final double dx = wp.pos.x() + 0.5D - state.x();
        final double dz = wp.pos.z() + 0.5D - state.z();
        return dx * dx + dz * dz <= 0.35D * 0.35D && Math.abs(state.y() - wp.pos.y()) <= 0.8D;
    }

    private List<MoveState> buildSimpleRouteCache(MoveState start)
    {
        final List<MoveState> out = new ArrayList<MoveState>();
        out.add(start);
        MoveState state = start;
        int wpIndex = this.waypointIndex;
        int ticks = 0;
        final double maxFall = FallSafety.normalizeMaxFall(this.coarseSettings.maxFall());
        while (ticks < ROUTE_PREDICT_TICKS && this.waypoints != null && wpIndex < this.waypoints.size())
        {
            final Waypoint wp = this.waypoints.get(wpIndex);
            if (!wp.mined.isEmpty() || this.isWaterWaypoint(wp))
            {
                break;
            }
            if (this.simpleWaypointReached(state, wp))
            {
                wpIndex++;
                continue;
            }
            if (!this.simpleUsable(state, wp))
            {
                break;
            }
            final MoveState next;
            try
            {
                next = this.sim.step(state, this.simpleInput(state, wp));
            }
            catch (RuntimeException ex)
            {
                break;
            }
            if (next == null || !this.sim.isLoaded(next) || !FallSafety.isSafeStep(next, maxFall))
            {
                break;
            }
            out.add(next);
            state = next;
            ticks++;
        }
        return out;
    }

    private static boolean near(MoveState a, MoveState b, double eps)
    {
        final double dx = a.x() - b.x();
        final double dy = a.y() - b.y();
        final double dz = a.z() - b.z();
        return dx * dx + dy * dy + dz * dz <= eps * eps;
    }

    private static float normalizeYaw(float yaw)
    {
        return AngleUtil.wrapDegrees(yaw);
    }

    private static void appendRoute(PathRoute.Builder b, PathRoute route)
    {
        if (route == null || route.isEmpty())
        {
            return;
        }
        final List<PathRoute.Point> points = route.points();
        for (int i = 1; i < points.size(); i++)
        {
            final PathRoute.Point p = points.get(i);
            b.add(p.x(), p.y(), p.z());
        }
    }

    public void retarget(PathGoal newCoarseGoal, PreciseGoal newPreciseGoal)
    {
        if (this.status != Status.RUNNING || newCoarseGoal == null || newPreciseGoal == null)
        {
            return;
        }
        if (this.retargetSearch != null)
        {

            this.retargetPendingCoarseGoal = newCoarseGoal;
            this.retargetPendingPreciseGoal = newPreciseGoal;
            return;
        }
        final MoveState live = this.sim.initialState();
        final int px = (int) Math.floor(live.x());
        final int py = (int) Math.floor(live.y());
        final int pz = (int) Math.floor(live.z());
        this.retargetPendingCoarseGoal = newCoarseGoal;
        this.retargetPendingPreciseGoal = newPreciseGoal;

        if (live.onGround())
        {
            this.retargetSearch = PathSearch.start(this.coarseWorld, PathPos.of(px, py, pz),
                    newCoarseGoal, this.coarseSettings);
        }
        else
        {
            this.retargetAwaitGround = true;
        }
    }

    public boolean retargeting()
    {
        return this.retargetSearch != null;
    }

    private void installRetarget(PathResult rr, MoveState live)
    {
        if (this.retargetPendingCoarseGoal != null)
        {
            this.coarseGoal = this.retargetPendingCoarseGoal;
            this.retargetPendingCoarseGoal = null;
        }
        if (this.retargetPendingPreciseGoal != null)
        {
            this.preciseGoal = this.retargetPendingPreciseGoal;
            this.retargetPendingPreciseGoal = null;
        }
        List<PathStep> steps = rr.path();
        if (steps == null || steps.isEmpty())
        {
            return;
        }
        if (!rr.success())
        {
            if (rr.status() != PathResult.Status.TIMEOUT && rr.status() != PathResult.Status.MAX_NODES)
            {

                return;
            }
            steps = this.safePartialPrefix(steps);
            if (steps.isEmpty())
            {
                return;
            }
        }
        final List<Waypoint> built = this.buildWaypoints(steps);
        if (built.isEmpty())
        {
            return;
        }
        int startIdx = 0;
        for (int i = 0; i < built.size(); i++)
        {
            final PathPos pos = built.get(i).pos;
            final double dx = pos.x() + 0.5D - live.x();
            final double dz = pos.z() + 0.5D - live.z();
            if (dx * dx + dz * dz <= 2.25D && Math.abs(pos.y() - live.y()) <= 1.5D)
            {
                startIdx = i + 1;
            }
        }
        if (startIdx >= built.size())
        {
            startIdx = built.size() - 1;
        }
        this.waypoints = new ArrayList<Waypoint>(built.subList(startIdx, built.size()));
        this.waypointIndex = 0;
        this.partialRoute = !rr.success();
        this.techniqueWaypointTried = -1;
        this.routeCache = null;
        this.resetWaterSteer();
        if (this.follower != null)
        {
            this.follower.cancel();
            this.follower = null;
        this.followerWaypointIndex = -1;
        }
        this.plans++;
        this.lastCoarse = rr;
    }

    public void cancel()
    {
        if (this.status == Status.RUNNING)
        {
            this.finish(Status.CANCELLED, "cancel");
        }
    }

    public MoveInput next()
    {
        final MoveInput out = this.nextInternal();
        if (out == null || this.status != Status.RUNNING)
        {
            return out;
        }
        return this.guardFall(this.sim.initialState(), out);
    }

    private MoveInput guardFall(MoveState live, MoveInput input)
    {
        if (live == null || live.onGround() || live.inWater() || live.inLava())
        {
            return input;
        }
        final double limit = FallSafety.normalizeMaxFall(this.coarseSettings.maxFall());
        if (live.fallDistance() <= limit - 0.15D)
        {
            return input;
        }
        this.maxFallStops++;
        final double vx = live.vx();
        final double vz = live.vz();
        final float yaw = Math.hypot(vx, vz) > 1.0E-4D
                ? (float) Math.toDegrees(Math.atan2(-vx, -vz)) : input.yaw();
        return new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, false);
    }

    public int maxFallStops()
    {
        return this.maxFallStops;
    }

    private MoveInput nextInternal()
    {
        if (this.status != Status.RUNNING)
        {
            return null;
        }

        final MoveState live = this.sim.initialState();
        if (this.retargetSearch == null && this.preciseGoal.reached(live))
        {
            this.finish(Status.ARRIVED, "");
            return null;
        }

        if (this.retargetAwaitGround && this.retargetSearch == null)
        {
            if (live.onGround())
            {
                this.retargetAwaitGround = false;
                final int px = (int) Math.floor(live.x());
                final int py = (int) Math.floor(live.y());
                final int pz = (int) Math.floor(live.z());
                this.retargetSearch = PathSearch.start(this.coarseWorld, PathPos.of(px, py, pz),
                        this.retargetPendingCoarseGoal, this.coarseSettings);
            }
            else
            {
                this.resetWatchdog(live);
            }
        }
        if (this.retargetSearch != null)
        {
            final long rBudget = this.coarseSettings.planningBudgetNanos();
            final PathResult rr = this.retargetSearch.step(rBudget <= 0L ? Long.MAX_VALUE : rBudget);
            if (rr != null)
            {
                this.retargetSearch = null;
                this.installRetarget(rr, live);
            }
        }

        this.ticks++;
        if (this.ticks > this.maxTicks)
        {
            this.finish(Status.FAILED, "tick limit reached");
            return null;
        }

        final MoveInput watchdog = this.tickWatchdog(live);
        if (watchdog != null)
        {
            return watchdog;
        }

        if (this.directMode || this.specialMode)
        {
            return this.tickCurrentFollower(live);
        }

        if (this.techInputs != null)
        {
            return this.tickTechnique(live);
        }

        if (this.techniqueRequest != null)
        {
            return this.advanceTechniqueRequest(live);
        }

        if (this.waypoints == null)
        {
            this.stageInfo = "coarse";
            if (this.coarseSearch == null && this.prefetchedCoarse != null)
            {
                final PathResult ready = this.prefetchedCoarse;
                this.prefetchedCoarse = null;
                this.applyCoarse(ready);
            }
            if (this.waypoints == null && this.coarseSearch == null && this.prefetchCoarseSearch != null)
            {
                this.coarseSearch = this.prefetchCoarseSearch;
                this.prefetchCoarseSearch = null;
            }
            if (this.waypoints == null && this.coarseSearch == null)
            {
                final MoveInput settle = this.settleIfAirborne(live);
                if (settle != null)
                {
                    return settle;
                }
                this.beginCoarse();
            }
        }
        if (this.waypoints == null && this.coarseSearch != null)
        {
            final long budget = this.coarseSettings.planningBudgetNanos();
            final long searchStart = System.nanoTime();
            final PathResult result = this.coarseSearch.step(budget <= 0L ? Long.MAX_VALUE : budget);
            this.lastSearchWallNanos = System.nanoTime() - searchStart;
            this.lastSearchStatus = result == null ? "PENDING" : result.status().toString();
            if (result == null)
            {

                this.resetWatchdog(live);
                return MoveInput.standby(live);
            }
            this.coarseSearch = null;
            this.lastCoarse = result;
            if (!this.applyCoarse(result))
            {

                return this.startDirect(live, "粗路线不可用: " + result.status());
            }
        }

        if (this.waypoints == null)
        {
            return MoveInput.standby(live);
        }

        if (this.partialRoute && this.waypointIndex >= Math.max(0, this.waypoints.size() - 4)
                && this.prefetchedCoarse == null)
        {
            if (this.prefetchCoarseSearch == null)
            {
                final int px = (int) Math.floor(live.x());
                final int py = (int) Math.floor(live.y());
                final int pz = (int) Math.floor(live.z());
                this.prefetchCoarseSearch = PathSearch.start(this.coarseWorld,
                        PathPos.of(px, py, pz), this.coarseGoal, this.coarseSettings);
            }
            final long pfBudget = this.coarseSettings.planningBudgetNanos();
            final PathResult pfResult = this.prefetchCoarseSearch.step(pfBudget <= 0L ? Long.MAX_VALUE : pfBudget);
            if (pfResult != null)
            {
                this.prefetchedCoarse = pfResult;
                this.prefetchCoarseSearch = null;
            }
        }

        while (true)
        {
            if (this.waypointIndex >= this.waypoints.size())
            {
                if (this.retargetSearch != null)
                {
                    this.resetWatchdog(live);
                    return MoveInput.standby(live);
                }
                if (this.partialRoute)
                {
                    return this.continuePartialCoarse(live);
                }
                return this.afterWaypoints(live, "coarse route exhausted");
            }

            final Waypoint wp = this.waypoints.get(this.waypointIndex);

            if (this.follower != null && this.followerWaypointIndex != this.waypointIndex)
            {
                this.follower.cancel();
                this.follower = null;
                this.followerWaypointIndex = -1;
            }

            if (!wp.mined.isEmpty())
            {
                final MoveInput waiting = this.breakBlocking(wp, live);
                if (waiting != null)
                {

                    this.resetWatchdog(live);
                    return waiting;
                }
            }

            if (this.waypointGoal(wp, 0.45D).reached(live))
            {
                this.waypointIndex++;
                continue;
            }

            if (this.isWaterWaypoint(wp) && this.waterSimpleUsable(live, wp))
            {
                final double wdx = wp.pos.x() + 0.5D - live.x();
                final double wdy = wp.pos.y() - live.y();
                final double wdz = wp.pos.z() + 0.5D - live.z();
                if (live.inWater() && wdx * wdx + wdy * wdy + wdz * wdz <= 0.45D * 0.45D)
                {
                    this.waypointIndex++;
                    continue;
                }
                if (this.follower != null)
                {
                    this.follower.cancel();
                    this.follower = null;
                }
                this.stageInfo = "water";
                final float wyaw = (float) Math.toDegrees(Math.atan2(-wdx, wdz));
                return new MoveInput(wyaw, 0.0F, 1.0F, 0.0F, this.preciseSettings.allowJump(), false, false);
            }

            if (this.isWaterWaypoint(wp))
            {
                final int steerMode = this.waterSteerMode(live, wp);
                if (steerMode != 0)
                {
                    this.stageInfo = "water";
                    final double wdx = wp.pos.x() + 0.5D - live.x();
                    final double wdy = wp.pos.y() - live.y();
                    final double wdz = wp.pos.z() + 0.5D - live.z();
                    final double wdist = Math.sqrt(wdx * wdx + wdy * wdy + wdz * wdz);
                    if (wdist <= 0.45D)
                    {
                        this.waypointIndex++;
                        this.resetWaterSteer();
                        continue;
                    }

                    if (this.waterSteerIndex == this.waypointIndex && wdist > this.waterSteerBest - 0.005D)
                    {
                        this.waterSteerStall++;
                    }
                    else
                    {
                        this.waterSteerIndex = this.waypointIndex;
                        this.waterSteerBest = wdist;
                        this.waterSteerStall = 0;
                    }
                    if (this.waterSteerStall >= WATER_STEER_STALL_TICKS)
                    {
                        this.waterSteerBlockedIndex = this.waypointIndex;
                    }
                    else
                    {
                        if (this.follower != null)
                        {
                            this.follower.cancel();
                            this.follower = null;
                        }
                        final double hdist = Math.sqrt(wdx * wdx + wdz * wdz);
                        final boolean verticalOnly = steerMode == 2 || hdist < 0.25D;
                        final float wyaw = verticalOnly ? live.yaw()
                                : (float) Math.toDegrees(Math.atan2(-wdx, wdz));
                        final boolean up = steerMode != 3 && wdy > 0.15D;
                        final boolean down = steerMode != 3 && wdy < -0.15D;
                        return new MoveInput(wyaw, 0.0F, verticalOnly ? 0.0F : 1.0F, 0.0F, up, down, false);
                    }
                }
            }

            if (this.simpleUsable(live, wp))
            {
                this.stageInfo = "walk";
                if (this.simpleWaypointReached(live, wp))
                {
                    this.waypointIndex++;
                    continue;
                }
                if (this.follower != null)
                {
                    this.follower.cancel();
                    this.follower = null;
                    this.followerWaypointIndex = -1;
                }
                if (this.simpleGapHazard(live, wp) && this.techniqueWaypointTried != this.waypointIndex)
                {

                    this.techniqueWaypointTried = this.waypointIndex;
                    final PreciseGoal gapGoal = this.nextGapJumpGoal();
                    this.beginTechnique(live, gapGoal, "gap-runup", true,
                            TECH_FAIL_WAYPOINT_PRECISE, 1500L, 300L, "", "");
                    return this.advanceTechniqueRequest(live);
                }
                return this.simpleInput(live, wp);
            }

            if (!wp.gapJump && !wp.drop && !this.isWaterWaypoint(wp) && wp.mined.isEmpty()
                    && (wp.jump || riseWithinStep(live, wp)))
            {
                final double rise = wp.pos.y() - live.y();
                if (rise >= 0.5D && rise <= 1.05D && this.canStepUpHeadroom(live, wp.pos))
                {
                    this.stageInfo = "step-up";
                    final MoveInput upIn = this.stepUpInput(live, wp);
                    if (upIn != null)
                    {
                        return upIn;
                    }
                }
            }

            if (wp.drop && !wp.gapJump && !this.isWaterWaypoint(wp) && wp.mined.isEmpty() && live.onGround())
            {
                final double dropDepth = live.y() - wp.pos.y();
                final double maxFall = FallSafety.normalizeMaxFall(this.coarseSettings.maxFall());
                if (dropDepth > 0.4D && dropDepth <= maxFall)
                {
                    final double dx = wp.pos.x() + 0.5D - live.x();
                    final double dz = wp.pos.z() + 0.5D - live.z();
                    final double distSq = dx * dx + dz * dz;
                    if (distSq <= 16.0D)
                    {
                        this.stageInfo = "drop-walk";
                        final float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                        final boolean sp = this.preciseSettings.allowSprint() && distSq > 4.0D;
                        return new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, sp);
                    }
                }
            }

            this.stageInfo = wp.jump ? "jump" : "waypoint";
            if (this.follower == null)
            {

                if (wp.jump && wp.gapJump && !wp.drop && !this.isWaterWaypoint(wp)
                        && this.techniqueWaypointTried != this.waypointIndex)
                {
                    this.techniqueWaypointTried = this.waypointIndex;
                    final PreciseGoal wpGoal = this.waypointGoal(wp, 0.65D);
                    this.beginTechnique(live, wpGoal, "jump-pre", true,
                            TECH_FAIL_WAYPOINT_PRECISE, 1500L, 300L, "", "");
                    return this.advanceTechniqueRequest(live);
                }

                this.preciseFallbackCount++;
                this.follower = new PathFollower(this.sim,
                        this.waypointGoal(wp, 0.45D),
                        wp.jump ? this.jumpPreciseSettings : this.preciseSettings, 0.35D, 2, 600);
                this.followerWaypointIndex = this.waypointIndex;
            }

            final MoveInput input = this.follower.next();
            final PathFollower.Status state = this.follower.status();
            this.lastPrecise = this.follower.lastResult();

            if (state == PathFollower.Status.RUNNING)
            {
                return input == null ? MoveInput.idle(live.yaw()) : input;
            }
            if (state == PathFollower.Status.ARRIVED)
            {
                this.follower = null;
                this.waypointIndex++;
                continue;
            }
            if (state == PathFollower.Status.CANCELLED)
            {
                this.finish(Status.CANCELLED, "waypoint follower cancelled");
                return null;
            }

            final String reason = this.follower.failReason();
            this.follower = null;

            final String followFail = "waypoint follow failed: " + reason;
            if (!wp.drop && !this.isWaterWaypoint(wp) && this.techniqueWaypointTried != this.waypointIndex)
            {
                this.techniqueWaypointTried = this.waypointIndex;
                final PreciseGoal wpGoal = this.waypointGoal(wp, 0.65D);
                this.beginTechnique(live, wpGoal, "waypoint-fallback", true,
                        TECH_FAIL_AFTER_WAYPOINTS, 1500L, 300L, "", followFail);
                return this.advanceTechniqueRequest(live);
            }
            this.blockCurrentWaypoint();
            return this.afterWaypoints(live, followFail);
        }
    }

    private void blockCurrentWaypoint()
    {
        if (this.waypoints != null && this.waypointIndex >= 0 && this.waypointIndex < this.waypoints.size())
        {
            this.failedWaypoints.add(this.waypoints.get(this.waypointIndex).pos);
        }
    }

    private boolean isWaterWaypoint(Waypoint wp)
    {
        return this.world.isLiquid(wp.pos.x(), wp.pos.y(), wp.pos.z());
    }

    private PreciseGoal waypointGoal(Waypoint wp, double range)
    {
        if (this.isWaterWaypoint(wp))
        {
            return new PreciseGoalInWaterNear(wp.pos.x() + 0.5D, wp.pos.y(), wp.pos.z() + 0.5D, range);
        }
        return new PreciseGoalStandingNear(wp.pos.x() + 0.5D, wp.pos.y(), wp.pos.z() + 0.5D, range);
    }

    private int waterSteerMode(MoveState live, Waypoint wp)
    {
        if (!live.inWater() || this.waterSteerBlockedIndex == this.waypointIndex)
        {
            return 0;
        }
        final double tx = wp.pos.x() + 0.5D;
        final double ty = wp.pos.y();
        final double tz = wp.pos.z() + 0.5D;
        final double dx = tx - live.x();
        final double dy = ty - live.y();
        final double dz = tz - live.z();
        if (dx * dx + dz * dz > 2.5D * 2.5D || Math.abs(dy) > 1.5D)
        {
            return 0;
        }
        if (this.waterSegmentClear(live, tx, ty, tz))
        {
            return 1;
        }
        if (Math.abs(dy) > 0.25D && this.waterSegmentClear(live, live.x(), ty, live.z()))
        {
            return 2;
        }
        if (this.waterSegmentClear(live, tx, live.y(), tz))
        {
            return 3;
        }
        return 0;
    }

    private boolean waterSegmentClear(MoveState live, double tx, double ty, double tz)
    {
        final double dx = tx - live.x();
        final double dy = ty - live.y();
        final double dz = tz - live.z();
        final double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        final int samples = Math.max(1, (int) Math.ceil(distance / 0.2D));
        for (int i = 0; i <= samples; i++)
        {
            final double t = (double) i / (double) samples;
            final int bx = (int) Math.floor(live.x() + dx * t);
            final double sy = live.y() + dy * t;
            final int bz = (int) Math.floor(live.z() + dz * t);

            final int top = (int) Math.floor(sy + 1.8D - 1.0E-6D);
            for (int cy = (int) Math.floor(sy); cy <= top; cy++)
            {
                if (!this.world.isPassable(bx, cy, bz))
                {
                    return false;
                }
            }
        }
        return true;
    }

    private void resetWaterSteer()
    {
        this.waterSteerIndex = -1;
        this.waterSteerBlockedIndex = -1;
        this.waterSteerStall = 0;
        this.waterSteerBest = Double.MAX_VALUE;
    }

    private boolean waterSimpleUsable(MoveState live, Waypoint wp)
    {
        final double dx = wp.pos.x() + 0.5D - live.x();
        final double dy = wp.pos.y() - live.y();
        final double dz = wp.pos.z() + 0.5D - live.z();
        return dy > 0.15D && dy <= 1.4D && dx * dx + dz * dz <= 4.0D
                && this.world.isStandSurface(wp.pos.x(), wp.pos.y() - 1, wp.pos.z());
    }

    private static boolean riseWithinStep(MoveState live, Waypoint wp)
    {
        final double rise = wp.pos.y() - live.y();
        return rise >= 0.5D && rise <= 1.05D;
    }

    private boolean simpleUsable(MoveState live, Waypoint wp)
    {
        if (!wp.simple || !wp.mined.isEmpty())
        {
            return false;
        }
        final double dy = live.y() - wp.pos.y();
        return dy >= -0.75D && dy <= 1.6D;
    }

    private MoveInput simpleInput(MoveState live, Waypoint wp)
    {
        final double dx = wp.pos.x() + 0.5D - live.x();
        final double dz = wp.pos.z() + 0.5D - live.z();
        final double distSq = dx * dx + dz * dz;
        final float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        final boolean sprint = this.preciseSettings.allowSprint() && distSq > 2.25D;
        final boolean diagonal = this.preciseSettings.accelerate() && sprint;
        final float moveYaw = diagonal ? normalizeYaw(yaw - 45.0F) : yaw;
        final float strafe = diagonal ? -1.0F : 0.0F;

        final boolean hop = this.preciseSettings.runJump() && this.preciseSettings.allowJump()
                && live.onGround() && distSq > 4.0D && this.canHop(live, wp.pos)
                && this.canHopLandingSafe(live, wp.pos);
        return hop ? new MoveInput(yaw, 0.0F, 1.0F, 0.0F, true, false, sprint)
                : new MoveInput(moveYaw, 0.0F, 1.0F, strafe, false, false, sprint);
    }

    private MoveInput stepUpInput(MoveState live, Waypoint wp)
    {
        final double dx = wp.pos.x() + 0.5D - live.x();
        final double dz = wp.pos.z() + 0.5D - live.z();
        final double distSq = dx * dx + dz * dz;
        if (live.onGround() && live.y() >= wp.pos.y() - 0.08D && distSq <= 0.35D * 0.35D)
        {
            return null;
        }
        final float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        final boolean jump = live.onGround() && (distSq > 0.35D || live.y() < wp.pos.y() - 0.08D);
        return new MoveInput(yaw, 0.0F, 1.0F, 0.0F, jump, false, false);
    }

    private static PreciseGoal relaxGoalForJump(PreciseGoal goal)
    {
        if (goal instanceof PreciseGoalStandingNear)
        {
            final PreciseGoalStandingNear g = (PreciseGoalStandingNear) goal;
            return g.range() >= 1.1D ? g : new PreciseGoalStandingNear(g.x(), g.y(), g.z(), 1.1D);
        }
        if (goal instanceof PreciseGoalXZ)
        {
            final PreciseGoalXZ g = (PreciseGoalXZ) goal;
            return g.range() >= 1.1D ? g : new PreciseGoalXZ(g.x(), g.z(), 1.1D);
        }
        return goal;
    }

    private void beginTechnique(MoveState live, PreciseGoal goal, String label, boolean forWaypoint,
            int failAction, long wallBudgetMillis, long cpuBudgetMillis, String failMessage,
            String afterWaypointsReason)
    {
        this.techInputs = null;
        this.techStates = null;
        this.techniqueRequest = new TechniqueRequest(goal, label, forWaypoint, failAction,
                failMessage, afterWaypointsReason, wallBudgetMillis, cpuBudgetMillis);
        this.stageInfo = "technique-search:" + (label == null ? "local" : label);
        this.lastSearchStatus = "TECHNIQUE_SEARCH";
        this.resetWatchdog(live);
    }

    private MoveInput advanceTechniqueRequest(MoveState live)
    {
        final TechniqueRequest req = this.techniqueRequest;
        if (req == null)
        {
            return MoveInput.idle(live.yaw());
        }
        this.techniqueSearchTicks++;
        this.resetWatchdog(live);
        final long nowNanos = System.nanoTime();

        final boolean stalled = req.phase == 1 && req.rotationSearch != null
                && req.rotationSearch.evaluated() == 0
                && nowNanos - req.startedNanos >= 20_000_000_000L;
        if (nowNanos >= req.wallDeadlineNanos || req.cpuNanos >= req.cpuCapNanos || stalled)
        {
            return this.failTechnique(live, "TIMEOUT");
        }
        if (!req.entryCaptured)
        {
            if (!isSettledForTechnique(live))
            {
                this.stageInfo = "technique-settle:" + req.label;
                return MoveInput.idle(live.yaw());
            }
            req.entryX = live.x();
            req.entryY = live.y();
            req.entryZ = live.z();
            req.entryCaptured = true;
            req.phase = 0;
            req.cpuNanos = 0L;
            req.jumpCpuNanos = 0L;
            req.jumpSearch = new JumpCandidateSolver.Search(this.sim, req.relaxed, 80,
                    this.preciseSettings.allowSprint(), this.coarseSettings.maxFall());
            req.rotationSearch = null;
        }
        if (!isSettledForTechnique(live)
                || Math.abs(live.x() - req.entryX) > 0.1D
                || Math.abs(live.y() - req.entryY) > 0.1D
                || Math.abs(live.z() - req.entryZ) > 0.1D)
        {

            req.entryCaptured = false;
            req.jumpSearch = null;
            req.rotationSearch = null;
            req.phase = 0;
            req.cpuNanos = 0L;
            req.jumpCpuNanos = 0L;
            this.stageInfo = "technique-settle:" + req.label;
            return MoveInput.idle(live.yaw());
        }
        final long configuredBudget = this.preciseSettings.planningBudgetNanos();

        final long tickBudget = configuredBudget <= 0L ? Long.MAX_VALUE
                : Math.min(8000000L, configuredBudget * 2L);
        final long budget = tickBudget == Long.MAX_VALUE ? Long.MAX_VALUE
                : Math.max(0L, Math.min(tickBudget, req.cpuCapNanos - req.cpuNanos));
        final long start = System.nanoTime();
        final long limit = budget == Long.MAX_VALUE ? Long.MAX_VALUE : start + budget;
        JumpCandidateSolver.Solution solution = null;
        if (req.phase == 0)
        {
            final long jumpStart = System.nanoTime();
            solution = req.jumpSearch.step(budget == Long.MAX_VALUE ? Long.MAX_VALUE
                    : Math.max(0L, limit - System.nanoTime()));
            req.jumpCpuNanos += System.nanoTime() - jumpStart;

            if (solution == null && (req.jumpSearch.exhausted() || req.jumpCpuNanos >= 300_000_000L))
            {
                req.phase = 1;
                req.rotationSearch = new RotationJumpSolver.Search(this.sim, req.relaxed, 80,
                        this.preciseSettings.allowSprint(), this.coarseSettings.maxFall());
            }
        }
        if (solution == null && req.phase == 1)
        {
            final long remain = budget == Long.MAX_VALUE ? Long.MAX_VALUE
                    : Math.max(0L, limit - System.nanoTime());
            solution = req.rotationSearch.step(remain);
        }
        final long spent = System.nanoTime() - start;
        req.cpuNanos += spent;
        this.lastSearchWallNanos = spent;
        if (solution != null && !solution.inputs().isEmpty())
        {
            this.loadTechniqueSolution(live, solution, req);
            return this.tickTechnique(live);
        }
        final boolean exhausted = (req.phase == 1 && req.rotationSearch != null && req.rotationSearch.exhausted())
                || (req.phase == 0 && req.jumpSearch != null && req.jumpSearch.exhausted());
        if (exhausted || System.nanoTime() >= req.wallDeadlineNanos || req.cpuNanos >= req.cpuCapNanos)
        {
            return this.failTechnique(live, exhausted ? "NO_SOLUTION" : "TIMEOUT");
        }
        this.stageInfo = "technique-search:" + req.label;
        return MoveInput.idle(live.yaw());
    }

    private static boolean isSettledForTechnique(MoveState live)
    {
        return live.onGround() && Math.hypot(live.vx(), live.vz()) < 0.05D;
    }

    private void loadTechniqueSolution(MoveState live, JumpCandidateSolver.Solution solution, TechniqueRequest req)
    {
        this.techniqueRequest = null;
        this.stageInfo = "technique:" + req.label;
        this.lastSearchStatus = "TECHNIQUE_OK";
        this.techniqueGoal = req.relaxed;
        this.techniqueForWaypoint = req.forWaypoint;
        this.techInputs = solution.inputs();
        this.techStates = new ArrayList<MoveState>(solution.inputs().size() + 1);
        this.techStates.add(live);
        MoveState s = live;
        for (int i = 0; i < solution.inputs().size(); i++)
        {
            s = this.sim.step(s, solution.inputs().get(i));
            this.techStates.add(s);
        }
        this.techIndex = 0;
        this.techniqueSolves++;
    }

    private MoveInput failTechnique(MoveState live, String note)
    {
        final TechniqueRequest req = this.techniqueRequest;
        this.techniqueRequest = null;
        if (req == null)
        {
            return MoveInput.idle(live.yaw());
        }
        this.techniqueFailures++;
        this.lastSearchStatus = "TECHNIQUE_" + note + " phase=" + req.phase
                + " jumpEval=" + (req.jumpSearch == null ? -1 : req.jumpSearch.evaluated())
                + " rotEval=" + (req.rotationSearch == null ? -1 : req.rotationSearch.evaluated())
                + " cpuMs=" + (req.cpuNanos / 1000000L)
                + " searchTicks=" + this.techniqueSearchTicks
                + " sprint=" + this.preciseSettings.allowSprint()
                + " goal=" + goalDebug(req.relaxed);
        switch (req.failAction)
        {
            case TECH_FAIL_FINISH_COARSE:
                this.finish(Status.FAILED, req.failMessage);
                return null;
            case TECH_FAIL_WAYPOINT_PRECISE:
                this.runCacheClear();
                return MoveInput.idle(live.yaw());
            case TECH_FAIL_AFTER_WAYPOINTS:
                this.blockCurrentWaypoint();
                return this.afterWaypoints(live, req.afterWaypointsReason);
            case TECH_FAIL_WATCHDOG:
                this.finish(Status.FAILED, req.failMessage);
                return null;
            case TECH_FAIL_REPLAN:
                this.techReplans = 0;
                this.techniqueForWaypoint = false;
                this.techniqueGoal = null;
                this.waypoints = null;
                this.waypointIndex = 0;
                this.follower = null;
                if (this.coarseReplans >= MAX_COARSE_REPLANS)
                {
                    this.coarseReplans = MAX_COARSE_REPLANS - 1;
                }
                this.runCacheClear();
                this.resetWatchdog(live);
                return MoveInput.idle(live.yaw());
            case TECH_FAIL_WAYPOINT_IDLE:
                this.techInputs = null;
                this.techStates = null;
                this.techniqueForWaypoint = false;
                this.techniqueGoal = null;
                this.techReplans = 0;
                this.runCacheClear();
                return MoveInput.idle(live.yaw());
            case TECH_FAIL_DEVIATION:
                this.finish(Status.FAILED, req.failMessage);
                return null;
            case TECH_FAIL_SPECIAL:
                this.techniqueForWaypoint = false;
                this.techniqueGoal = null;
                this.techReplans = 0;
                if (!this.specialMode && this.allowParkour)
                {
                    return this.startSpecial(live);
                }
                this.finish(Status.FAILED, req.failMessage);
                return null;
            default:
                return MoveInput.idle(live.yaw());
        }
    }

    private static String goalDebug(PreciseGoal goal)
    {
        if (goal instanceof PreciseGoalStandingNear)
        {
            final PreciseGoalStandingNear g = (PreciseGoalStandingNear) goal;
            return "standingNear(" + g.x() + "," + g.y() + "," + g.z() + ",range=" + g.range() + ")";
        }
        if (goal instanceof PreciseGoalXZ)
        {
            final PreciseGoalXZ g = (PreciseGoalXZ) goal;
            return "xz(" + g.x() + "," + g.z() + ",range=" + g.range() + ")";
        }
        return goal == null ? "null" : goal.getClass().getSimpleName();
    }

    private void runCacheClear()
    {
        this.routeCache = null;
        this.routeCacheCursor = 0;
        this.routeCacheWaypoint = -1;
        this.routeCacheWaypoints = null;
    }

    private MoveInput tickTechnique(MoveState live)
    {
        if (this.techInputs == null || this.techIndex >= this.techInputs.size())
        {
            this.techInputs = null;
            this.techStates = null;
            if (this.techniqueForWaypoint)
            {

                final boolean atWp = this.techniqueGoal == null || this.techniqueGoal.reached(live);
                this.techniqueForWaypoint = false;
                this.techniqueGoal = null;
                this.techReplans = 0;
                if (atWp)
                {
                    this.waypointIndex++;
                }
                return MoveInput.idle(live.yaw());
            }
            if (this.preciseGoal.reached(live))
            {
                this.finish(Status.ARRIVED, "");
                return null;
            }
            if (this.techReplans < 2)
            {
                this.techReplans++;
                this.beginTechnique(live, this.preciseGoal, "replan", false,
                        TECH_FAIL_REPLAN, 1500L, 300L, "", "");
                return this.advanceTechniqueRequest(live);
            }

            this.techReplans = 0;
            this.techniqueForWaypoint = false;
            this.techniqueGoal = null;
            this.waypoints = null;
            this.waypointIndex = 0;
            this.follower = null;
            if (this.coarseReplans >= MAX_COARSE_REPLANS)
            {
                this.coarseReplans = MAX_COARSE_REPLANS - 1;
            }
            this.resetWatchdog(live);
            return MoveInput.idle(live.yaw());
        }

        if (this.techStates != null && this.techIndex < this.techStates.size())
        {
            final MoveState expected = this.techStates.get(this.techIndex);
            final double dx = live.x() - expected.x();
            final double dy = live.y() - expected.y();
            final double dz = live.z() - expected.z();

            final double tolerance = live.onGround() ? 0.85D : 1.35D;
            if (dx * dx + dy * dy + dz * dz > tolerance * tolerance)
            {
                final boolean forWaypoint = this.techniqueForWaypoint;
                final PreciseGoal replanGoal = forWaypoint && this.techniqueGoal != null
                        ? this.techniqueGoal : this.preciseGoal;
                if (this.techReplans >= 2)
                {
                    if (forWaypoint)
                    {

                        this.techInputs = null;
                        this.techStates = null;
                        this.techniqueForWaypoint = false;
                        this.techniqueGoal = null;
                        this.techReplans = 0;
                        return MoveInput.idle(live.yaw());
                    }
                    this.finish(Status.FAILED, "局部跳跃轨迹偏离过大且重算次数用尽");
                    return null;
                }
                this.techReplans++;
                this.beginTechnique(live, replanGoal, "deviation", forWaypoint,
                        forWaypoint ? TECH_FAIL_WAYPOINT_IDLE : TECH_FAIL_DEVIATION,
                        1500L, 300L, "局部跳跃轨迹偏离后重算无解", "");
                return this.advanceTechniqueRequest(live);
            }
        }
        return this.techInputs.get(this.techIndex++);
    }

    private MoveInput tickWatchdog(MoveState live)
    {
        if (this.ticks == 1)
        {
            this.resetWatchdog(live);
            return null;
        }

        if (this.techniqueRequest != null || this.coarseSearch != null)
        {
            this.resetWatchdog(live);
            return null;
        }
        final double dx = live.x() - this.watchdogRefX;
        final double dy = live.y() - this.watchdogRefY;
        final double dz = live.z() - this.watchdogRefZ;
        final double horiz = Math.hypot(dx, dz);
        if (horiz < 0.05D && Math.abs(dy) < 0.05D)
        {
            this.watchdogTicks++;
        }
        else
        {
            this.watchdogTicks = 0;
            this.watchdogRefX = live.x();
            this.watchdogRefY = live.y();
            this.watchdogRefZ = live.z();
            return null;
        }
        if (this.watchdogTicks < WATCHDOG_LIMIT_TICKS)
        {
            return null;
        }
        this.watchdogTicks = 0;
        this.watchdogRecoveries++;
        this.stageInfo = "watchdog-recovery-" + this.watchdogRecoveries;

        this.coarseSearch = null;
        this.techInputs = null;
        this.techStates = null;
        this.techReplans = 0;
        if (this.follower != null)
        {
            this.follower.cancel();
            this.follower = null;
        }
        final String watchdogMessage = "stalled watchdog: 连续 " + WATCHDOG_LIMIT_TICKS
                + " tick 无位移，恢复 " + (this.watchdogRecoveries - 1) + " 次后仍卡住";
        if (this.watchdogRecoveries <= WATCHDOG_MAX_RECOVERIES)
        {

            this.directMode = false;
            this.specialMode = false;
            this.follower = null;
            this.followerWaypointIndex = -1;
            this.beginTechnique(live, this.preciseGoal, "watchdog", false,
                    TECH_FAIL_WATCHDOG, 6000L, 1200L, watchdogMessage, "");
            return this.advanceTechniqueRequest(live);
        }
        this.finish(Status.FAILED, watchdogMessage);
        return null;
    }

    private void resetWatchdog(MoveState live)
    {
        this.watchdogRefX = live.x();
        this.watchdogRefY = live.y();
        this.watchdogRefZ = live.z();
        this.watchdogTicks = 0;
    }

    private boolean canHop(MoveState live, PathPos target)
    {
        final int x = (int) Math.floor(live.x());
        final int y = (int) Math.floor(live.y());
        final int z = (int) Math.floor(live.z());
        if (!this.world.isPassable(x, y + 2, z) || !this.world.isPassable(x, y + 3, z))
        {
            return false;
        }
        return target.y() == y && this.world.isPassable(target.x(), y + 2, target.z())
                && this.world.isPassable(target.x(), y + 3, target.z());
    }

    private boolean canStepUpHeadroom(MoveState live, PathPos target)
    {
        final int x = (int) Math.floor(live.x());
        final int y = (int) Math.floor(live.y());
        final int z = (int) Math.floor(live.z());
        return this.world.isPassable(x, y + 2, z) && this.world.isPassable(x, y + 3, z)
                && this.world.isPassable(target.x(), target.y(), target.z())
                && this.world.isPassable(target.x(), target.y() + 1, target.z());
    }

    private boolean canHopLandingSafe(MoveState live, PathPos target)
    {
        final double dx = target.x() + 0.5D - live.x();
        final double dz = target.z() + 0.5D - live.z();
        final double dist = Math.hypot(dx, dz);
        if (dist < 1.0E-4D)
        {
            return true;
        }
        return this.corridorSupported(live, dx / dist, dz / dist, 6.0D);
    }

    private boolean corridorSupported(MoveState live, double ux, double uz, double maxDist)
    {
        final int sy = (int) Math.floor(live.y());
        final int maxDrop = (int) Math.ceil(FallSafety.normalizeMaxFall(this.coarseSettings.maxFall()));
        for (double sampleDist = 0.5D; sampleDist <= maxDist; sampleDist += 0.5D)
        {
            final int sx = (int) Math.floor(live.x() + ux * sampleDist);
            final int sz = (int) Math.floor(live.z() + uz * sampleDist);
            boolean supported = false;
            for (int drop = 0; drop <= maxDrop; drop++)
            {
                final int surfaceY = sy - drop;
                if (surfaceY - 1 < this.world.minY())
                {
                    break;
                }
                if (this.world.isStandSurface(sx, surfaceY - 1, sz)
                        && this.world.isPassable(sx, surfaceY, sz)
                        && this.world.isPassable(sx, surfaceY + 1, sz))
                {
                    supported = true;
                    break;
                }
            }
            if (!supported)
            {
                return false;
            }
        }
        return true;
    }

    private boolean simpleGapHazard(MoveState live, Waypoint wp)
    {
        if (!live.onGround() || wp.gapJump || wp.jump || wp.drop)
        {
            return false;
        }
        final double dx = wp.pos.x() + 0.5D - live.x();
        final double dz = wp.pos.z() + 0.5D - live.z();
        final double dist = Math.hypot(dx, dz);
        if (dist < 0.2D)
        {
            return false;
        }
        return !this.corridorSupported(live, dx / dist, dz / dist, Math.min(2.0D, dist + 1.0D));
    }

    private PreciseGoal nextGapJumpGoal()
    {
        if (this.waypoints != null)
        {
            for (int i = this.waypointIndex + 1; i < this.waypoints.size(); i++)
            {
                final Waypoint wp = this.waypoints.get(i);
                if (wp.gapJump || (!wp.simple && wp.jump))
                {
                    return this.waypointGoal(wp, 0.65D);
                }
            }
        }
        return this.preciseGoal;
    }

    private MoveInput breakBlocking(Waypoint wp, MoveState live)
    {
        for (int i = 0; i < wp.mined.size(); i++)
        {
            final PathPos target = wp.mined.get(i);
            if (this.world.isPassable(target.x(), target.y(), target.z()))
            {
                this.breakRetryTarget = null;
                this.breakRetries = 0;
                continue;
            }
            if (this.interaction == null)
            {
                this.finish(Status.FAILED, "需要挖掘方块 " + target + "，但没有方块交互实现");
                return MoveInput.idle(live.yaw());
            }
            if (!target.equals(this.breaking))
            {
                this.safeStopBreak();
                if (!this.interaction.beginBreak(target))
                {

                    if (this.breakRetryTarget == null || !this.breakRetryTarget.equals(target))
                    {
                        this.breakRetryTarget = target;
                        this.breakRetries = 0;
                    }
                    this.breakRetries++;
                    if (this.breakRetries <= MAX_BREAK_RETRIES)
                    {
                        return MoveInput.idle(live.yaw());
                    }
                    this.finish(Status.FAILED, "无法开始破坏方块 " + target + " (重试 " + this.breakRetries + " 次)");
                    return MoveInput.idle(live.yaw());
                }
                this.breakRetryTarget = null;
                this.breakRetries = 0;
                this.breaking = target;
            }
            final boolean done = this.interaction.tickBreak(target);
            if (!done && !this.world.isPassable(target.x(), target.y(), target.z()))
            {
                return MoveInput.idle(live.yaw());
            }
            this.safeStopBreak();
        }
        return null;
    }

    private void beginCoarse()
    {
        final MoveState live = this.sim.initialState();
        final int startX = (int) Math.floor(live.x());
        final int startZ = (int) Math.floor(live.z());
        int startY = (int) Math.floor(live.y());

        if (!live.onGround() && !this.world.isLiquid(startX, startY, startZ)
                && this.world.isLiquid(startX, startY - 1, startZ)
                && this.world.isPassable(startX, startY, startZ)
                && this.world.isPassable(startX, startY + 1, startZ))
        {
            startY--;
        }
        final PathPos start = PathPos.of(startX, startY, startZ);

        for (int dx = -2; dx <= 2; dx++)
        {
            for (int dz = -2; dz <= 2; dz++)
            {
                for (int dy = -1; dy <= 2; dy++)
                {
                    this.failedWaypoints.remove(PathPos.of(start.x() + dx, start.y() + dy, start.z() + dz));
                }
            }
        }
        this.plans++;
        this.coarseTechniqueTried = false;
        this.resetWaterSteer();
        this.coarseSearch = PathSearch.start(this.coarseWorld, start, this.coarseGoal, this.coarseSettings);
    }

    private boolean applyCoarse(PathResult result)
    {
        List<PathStep> steps = result.path();
        if (steps.isEmpty())
        {
            this.waypoints = new ArrayList<Waypoint>();
            this.partialRoute = false;
            return false;
        }
        this.partialRoute = false;
        if (!result.success())
        {

            if (result.status() != PathResult.Status.TIMEOUT
                    && result.status() != PathResult.Status.MAX_NODES)
            {
                this.waypoints = new ArrayList<Waypoint>();
                return false;
            }
            steps = this.safePartialPrefix(steps);
            if (steps.isEmpty())
            {
                this.waypoints = new ArrayList<Waypoint>();
                return false;
            }
            this.partialRoute = true;
        }
        this.waypoints = this.buildWaypoints(steps);
        this.waypointIndex = 0;
        this.techniqueWaypointTried = -1;
        this.resetWaterSteer();
        return !this.waypoints.isEmpty();
    }

    private List<PathStep> safePartialPrefix(List<PathStep> steps)
    {
        if (steps.size() < 2)
        {
            return Collections.emptyList();
        }
        final PathPos start = steps.get(0).position();
        final double startHeuristic = this.coarseGoal.heuristic(start);
        for (int i = steps.size() - 1; i >= 1; i--)
        {
            final PathStep step = steps.get(i);
            final PathPos pos = step.position();
            if (!this.world.isLoaded(pos.x() >> 4, pos.z() >> 4)
                    || !this.world.isStandSurface(pos.x(), pos.y() - 1, pos.z())
                    || !this.world.isPassable(pos.x(), pos.y(), pos.z())
                    || !this.world.isPassable(pos.x(), pos.y() + 1, pos.z()))
            {
                continue;
            }
            final double endHeuristic = this.coarseGoal.heuristic(pos);

            if (!(startHeuristic - endHeuristic >= 0.05D))
            {

                return Collections.emptyList();
            }
            return new ArrayList<PathStep>(steps.subList(0, i + 1));
        }
        return Collections.emptyList();
    }

    private MoveInput continuePartialCoarse(MoveState live)
    {
        final MoveInput settle = this.settleIfAirborne(live);
        if (settle != null)
        {
            return settle;
        }
        this.stageInfo = "coarse-continue";
        this.follower = null;
        this.followerWaypointIndex = -1;
        this.waypointIndex = 0;
        this.techniqueWaypointTried = -1;
        this.directMode = false;
        this.specialMode = false;
        if (this.prefetchedCoarse != null)
        {
            final PathResult ready = this.prefetchedCoarse;
            this.prefetchedCoarse = null;
            this.prefetchCoarseSearch = null;
            this.waypoints = null;
            this.partialRoute = false;
            if (this.applyCoarse(ready) && !this.continuingPartial)
            {

                this.continuingPartial = true;
                try
                {
                    final MoveInput nextInput = this.nextInternal();
                    if (nextInput != null)
                    {
                        return nextInput;
                    }
                }
                finally
                {
                    this.continuingPartial = false;
                }
            }
            return MoveInput.standby(live);
        }
        this.waypoints = null;
        this.partialRoute = false;
        if (this.prefetchCoarseSearch != null)
        {

            this.coarseSearch = this.prefetchCoarseSearch;
            this.prefetchCoarseSearch = null;
            final long budget = this.coarseSettings.planningBudgetNanos();
            final PathResult result = this.coarseSearch.step(budget <= 0L ? Long.MAX_VALUE : budget);
            this.lastCoarse = result;
            if (result != null)
            {
                this.coarseSearch = null;
                if (this.applyCoarse(result))
                {
                    this.continuingPartial = true;
                    try
                    {
                        final MoveInput nextInput = this.nextInternal();
                        if (nextInput != null)
                        {
                            return nextInput;
                        }
                    }
                    finally
                    {
                        this.continuingPartial = false;
                    }
                }
            }
            this.resetWatchdog(live);
            return MoveInput.standby(live);
        }
        this.beginCoarse();
        return MoveInput.standby(live);
    }

    private boolean isFlatWalkStep(PathStep step, PathPos prev)
    {
        final PathAction action = step.action();
        if (action != PathAction.WALK && action != PathAction.START)
        {
            return false;
        }
        if (!step.mined().isEmpty())
        {
            return false;
        }
        if (prev != null && prev.y() != step.position().y())
        {
            return false;
        }
        final PathPos p = step.position();
        return !this.world.isLiquid(p.x(), p.y(), p.z()) && !this.world.isLiquid(p.x(), p.y() + 1, p.z());
    }

    private List<Waypoint> buildWaypoints(List<PathStep> steps)
    {
        final List<Waypoint> out = new ArrayList<Waypoint>();
        int i = 0;
        while (i < steps.size())
        {
            final PathStep step = steps.get(i);
            if (!step.mined().isEmpty())
            {
                this.addWaypoint(out, new Waypoint(step.position(), step.mined(), false));
                i++;
                continue;
            }
            final PathPos prev = i > 0 ? steps.get(i - 1).position() : null;
            if (this.isFlatWalkStep(step, prev))
            {
                final List<PathPos> flatRun = new ArrayList<PathPos>();
                PathPos lastPos = prev;
                int j = i;
                while (j < steps.size() && this.isFlatWalkStep(steps.get(j), lastPos) && j - i < 48)
                {
                    final PathPos p = steps.get(j).position();
                    flatRun.add(p);
                    lastPos = p;
                    j++;
                }
                for (int s = 0; s < flatRun.size(); )
                {
                    final int e = Math.min(flatRun.size(), s + 11);
                    final List<PathPos> simple = PathSmoother.simplify(this.world, flatRun.subList(s, e));
                    for (int k = 0; k < simple.size(); k++)
                    {
                        this.addWaypoint(out, new Waypoint(simple.get(k), Collections.<PathPos>emptyList(), true));
                    }
                    if (e >= flatRun.size())
                    {
                        break;
                    }
                    s = e - 1;
                }
                i = j;
                continue;
            }
            final PathAction action = step.action();
            final boolean gapJump = action == PathAction.JUMP;
            final boolean jump = gapJump || action == PathAction.STEP_UP;
            final boolean drop = action == PathAction.DESCEND || action == PathAction.FALL;
            this.addWaypoint(out, new Waypoint(step.position(), Collections.<PathPos>emptyList(),
                    false, jump, drop, gapJump));
            i++;
        }
        return out;
    }

    private void addWaypoint(List<Waypoint> out, Waypoint wp)
    {
        if (!out.isEmpty() && out.get(out.size() - 1).pos.equals(wp.pos))
        {
            return;
        }
        out.add(wp);
    }

    private MoveInput settleIfAirborne(MoveState live)
    {
        if (live.onGround() || live.inWater() || live.inLava() || live.onClimbable() || live.flying())
        {
            this.settleTicks = 0;
            return null;
        }
        if (this.settleTicks >= SETTLE_LIMIT_TICKS)
        {

            this.settleTicks = 0;
            return null;
        }
        this.settleTicks++;
        this.resetWatchdog(live);
        return MoveInput.idle(live.yaw());
    }

    private MoveInput afterWaypoints(MoveState live, String reason)
    {
        final MoveInput settle = this.settleIfAirborne(live);
        if (settle != null)
        {
            return settle;
        }

        final PathPos here = PathPos.of((int) Math.floor(live.x()), (int) Math.floor(live.y()),
                (int) Math.floor(live.z()));
        final double progress = this.coarseGoal.heuristic(here);
        if (Double.isInfinite(this.coarseReplanBestHeuristic))
        {
            this.coarseReplanBestHeuristic = progress;
        }
        else if (progress < this.coarseReplanBestHeuristic - 1.0D)
        {
            this.coarseReplanBestHeuristic = progress;
            this.coarseReplans = 0;
        }
        if (this.coarseReplans < MAX_COARSE_REPLANS)
        {
            this.coarseReplans++;
            this.stageInfo = "coarse-replan-" + this.coarseReplans;
            this.follower = null;
            this.waypoints = null;
            this.waypointIndex = 0;
            this.directMode = false;
            this.specialMode = false;
            this.beginCoarse();
            return MoveInput.idle(live.yaw());
        }
        return this.startDirect(live, reason);
    }

    private MoveInput startDirect(MoveState live, String reason)
    {
        if (!this.directMode && !this.specialMode)
        {
            this.stageInfo = "direct";
            this.directMode = true;
            this.usedDirect = true;
            this.follower = new PathFollower(this.sim, this.preciseGoal, this.preciseSettings,
                    this.normalDeviation(), this.normalReplans(), 600);

            return MoveInput.idle(live.yaw());
        }
        return this.tickCurrentFollower(live);
    }

    private MoveInput tickCurrentFollower(MoveState live)
    {
        if (this.follower == null)
        {
            if (this.directMode)
            {
                this.follower = new PathFollower(this.sim, this.preciseGoal, this.preciseSettings,
                        this.normalDeviation(), this.normalReplans(), 600);
            }
            else
            {
                this.finish(Status.FAILED, "没有可执行的跟随器");
                return MoveInput.idle(live.yaw());
            }
        }

        final MoveInput input = this.follower.next();
        final PathFollower.Status state = this.follower.status();
        this.lastPrecise = this.follower.lastResult();

        if (state == PathFollower.Status.RUNNING)
        {
            return input == null ? MoveInput.idle(live.yaw()) : input;
        }
        if (state == PathFollower.Status.ARRIVED)
        {
            this.finish(Status.ARRIVED, "");
            return null;
        }
        if (state == PathFollower.Status.CANCELLED)
        {
            this.finish(Status.CANCELLED, "follower cancelled");
            return null;
        }

        final String reason = this.follower.failReason();
        this.follower = null;

        if (!this.specialMode && this.allowParkour && !this.coarseTechniqueTried
                && this.isFinalSegmentGoal())
        {
            this.coarseTechniqueTried = true;
            this.directMode = false;
            this.beginTechnique(live, this.preciseGoal, "coarse-fallback", false,
                    TECH_FAIL_SPECIAL, 60000L, 4000L,
                    "粗路线不可用: " + reason + "，局部跳跃求解亦无解", "");
            return MoveInput.idle(live.yaw());
        }
        if (!this.specialMode && this.allowParkour)
        {
            return this.startSpecial(live);
        }

        this.finish(Status.FAILED, this.specialMode ? "特殊寻路失败: " + reason
                : (this.allowParkour ? "寻路失败: " + reason : "寻路失败(特殊寻路关闭): " + reason));
        return null;
    }

    private boolean isFinalSegmentGoal()
    {
        return this.preciseGoal instanceof PreciseGoalStandingNear
                || this.preciseGoal instanceof PreciseGoalXZ;
    }

    private MoveInput startSpecial(MoveState live)
    {

        this.directMode = false;
        this.stageInfo = "special";
        this.specialMode = true;
        this.usedSpecial = true;
        this.plans++;
        this.follower = new PathFollower(this.sim, this.preciseGoal,
                this.specialSettings == null ? SpecialParkourFinder.defaultSettings() : this.specialSettings,
                0.35D, 1, 600);

        return MoveInput.idle(live.yaw());
    }

    private double normalDeviation()
    {
        return this.preciseSettings.accelerate() ? 0.8D : 0.35D;
    }

    private int normalReplans()
    {
        return this.preciseSettings.accelerate() ? 4 : 2;
    }

    private void safeStopBreak()
    {
        if (this.interaction != null)
        {
            this.interaction.stopBreak();
        }
        this.breaking = null;
    }

    private void finish(Status result, String reason)
    {
        if (this.status != Status.RUNNING)
        {
            return;
        }
        this.status = result;
        this.failReason = reason == null ? "" : reason;
        this.coarseSearch = null;
        this.prefetchCoarseSearch = null;
        this.prefetchedCoarse = null;
        this.retargetSearch = null;
        this.retargetAwaitGround = false;
        this.retargetPendingCoarseGoal = null;
        this.retargetPendingPreciseGoal = null;
        this.techInputs = null;
        this.techStates = null;
        this.breakRetryTarget = null;
        this.breakRetries = 0;
        this.safeStopBreak();
        if (this.follower != null)
        {
            this.follower.cancel();
            this.follower = null;
        }
    }
}
