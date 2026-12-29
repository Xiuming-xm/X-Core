package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.List;

public final class RotationJumpSolver
{

    private static final float[] RUN_YAW_OFFSETS = {
            4.5F, -4.5F, 5.5F, -5.5F, 6.5F, -6.5F, 7.5F, -7.5F,
            8.5F, -8.5F, 9.5F, -9.5F, 10.5F, -10.5F, 11.5F, -11.5F,
            12.5F, -12.5F, 13.5F, -13.5F, 14.5F, -14.5F, 3.0F, -3.0F,
            16.0F, -16.0F, 18.0F, -18.0F, 20.0F, -20.0F, 24.0F, -24.0F
    };

    private static final int MAX_RUN_TICKS = 46;

    private static final float[] JUMP_YAW_OFFSETS = {
            0.0F, 45.0F, -45.0F, 60.0F, -60.0F, 30.0F, -30.0F, 75.0F, -75.0F,
            90.0F, -90.0F, 20.0F, -20.0F, 12.0F, -12.0F, 6.0F, -6.0F
    };

    private static final float[] AIR_OUT_OFFSETS = {0.0F, 90.0F, -90.0F, 45.0F, -45.0F};
    private static final float[] AIR_IN_OFFSETS = {90.0F, -90.0F, 0.0F, 45.0F, -45.0F};
    private static final int[] AIR_SWITCH_TICKS = {4, 5, 6, 3, 7, 2, 8, 1, 9, 0, 10, 11, 12};

    private static final float[] JUMP_STRAFES = {1.0F, -1.0F, 0.0F};
    private static final int JUMP_STRAFE_MODES = JUMP_STRAFES.length;

    private static final float[] LEGACY_JUMP_YAW = {
            0.0F, 6.0F, -6.0F, 12.0F, -12.0F, 20.0F, -20.0F, 28.0F, -28.0F,
            36.0F, -36.0F, 44.0F, -44.0F, 52.0F, -52.0F, 60.0F, -60.0F
    };
    private static final float[] LEGACY_AIR_START = {0.0F, 8.0F, -8.0F, 16.0F, -16.0F};
    private static final float[] LEGACY_AIR_RATE = {0.0F, 4.0F, -4.0F, 8.0F, -8.0F};
    private static final int[] LEGACY_AIR_DELAY = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12};
    private static final int LEGACY_COMBO_COUNT = LEGACY_JUMP_YAW.length * LEGACY_AIR_START.length
            * LEGACY_AIR_RATE.length * LEGACY_AIR_DELAY.length;
    private static final int ADVANCED_COMBO_COUNT = JUMP_YAW_OFFSETS.length * JUMP_STRAFE_MODES
            * AIR_OUT_OFFSETS.length * AIR_IN_OFFSETS.length * AIR_SWITCH_TICKS.length;
    private static final int AIR_TICKS = 14;
    private static final int MAX_TAKEOFFS = 300;

    private static final double MIN_TAKEOFF_SPEED = 0.13D;

    private static final float[] SETUP_YAW_OFFSETS = {
            6.0F, 9.0F, 12.0F, 15.0F, 18.0F, 21.0F, 24.0F, 30.0F, 36.0F, 45.0F,
            50.0F, 55.0F, 60.0F, 65.0F, 70.0F, 75.0F, 80.0F,
            -6.0F, -9.0F, -12.0F, -15.0F, -18.0F, -21.0F, -24.0F, -30.0F, -36.0F, -45.0F,
            -50.0F, -55.0F, -60.0F, -65.0F, -70.0F, -75.0F, -80.0F
    };
    private static final int[] SETUP_TICKS = {2, 3, 4, 5, 6, 7, 8, 9, 10, 12, 14};

    private static final int[] HOP_DELAYS = {-1, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};

    private RotationJumpSolver()
    {
    }

    public static final class Search
    {
        private final MoveSimulation sim;
        private final PreciseGoal goal;
        private final MoveState entry;

        private final MoveState actualEntry;
        private final float baseYaw;
        private final int maxSimTicks;
        private final boolean allowSprint;
        private final double minY;
        private final double maxFall;

        private int setupYawIdx;
        private int setupTicksIdx;
        private boolean setupDone;
        private int runYawIdx;
        private int hopIdx;
        private final List<Takeoff> takeoffs = new ArrayList<Takeoff>();

        private int takeoffIdx;
        private int comboIdx;
        private int comboTotal;

        private int evaluated;
        private JumpCandidateSolver.Solution best;
        private boolean exhausted;

        private static final class Takeoff
        {
            final MoveState state;
            final float runYawOff;
            final float runStrafe;
            final float setupYawOff;
            final int setupTicks;
            final int straightTicks;
            final int runTicks;
            final boolean hop;
            final int hopDelay;

            Takeoff(MoveState state, float runYawOff, int runTicks, boolean hop, int hopDelay)
            {
                this(state, runYawOff, 0.0F, 0.0F, 0, runTicks, hop, hopDelay);
            }

            Takeoff(MoveState state, float runYawOff, float setupYawOff, int setupTicks,
                    int runTicks, boolean hop, int hopDelay)
            {
                this(state, runYawOff, 0.0F, setupYawOff, setupTicks, runTicks, hop, hopDelay);
            }

            Takeoff(MoveState state, float runYawOff, float runStrafe, float setupYawOff, int setupTicks,
                    int runTicks, boolean hop, int hopDelay)
            {
                this(state, runYawOff, runStrafe, setupYawOff, setupTicks, 0, runTicks, hop, hopDelay);
            }

            Takeoff(MoveState state, float runYawOff, float runStrafe, float setupYawOff, int setupTicks,
                    int straightTicks, int runTicks, boolean hop, int hopDelay)
            {
                this.state = state;
                this.runYawOff = runYawOff;
                this.runStrafe = runStrafe;
                this.setupYawOff = setupYawOff;
                this.setupTicks = setupTicks;
                this.straightTicks = straightTicks;
                this.runTicks = runTicks;
                this.hop = hop;
                this.hopDelay = hopDelay;
            }
        }

        public Search(MoveSimulation sim, PreciseGoal goal, int maxSimTicks, boolean allowSprint)
        {
            this(sim, goal, maxSimTicks, allowSprint, 3.0D);
        }

        public Search(MoveSimulation sim, PreciseGoal goal, int maxSimTicks, boolean allowSprint, double maxFall)
        {
            this.maxFall = FallSafety.normalizeMaxFall(maxFall);
            this.sim = sim;
            this.goal = goal;
            MoveState initial = sim == null ? null : sim.initialState();
            this.actualEntry = initial;

            if (initial != null && initial.onGround() && initial.vy() < 0.0D)
            {
                initial = initial.toBuilder().vy(0.0D).build();
            }
            this.entry = initial;
            this.maxSimTicks = Math.max(24, Math.min(140, maxSimTicks));
            this.allowSprint = allowSprint;
            if (this.entry == null || goal == null || goal.reached(this.entry))
            {
                this.exhausted = true;
                this.baseYaw = 0.0F;
                this.minY = 0.0D;
                return;
            }
            final double[] aim = goal.aimPoint(this.entry);
            this.baseYaw = aim == null ? AngleUtil.wrapDegrees(this.entry.yaw())
                    : AngleUtil.wrapDegrees((float) Math.toDegrees(
                            Math.atan2(-(aim[0] - this.entry.x()), aim[2] - this.entry.z())));
            this.minY = Math.min(this.entry.y(), aim == null ? this.entry.y() : aim[1])
                    - Math.max(1.5D, Math.min(6.0D, this.maxFall + 2.0D));
        }

        private MoveState stepSafe(MoveState state, MoveInput input)
        {
            final MoveState next = this.sim.step(state, input);
            return next != null && FallSafety.isSafeStep(next, this.maxFall) ? next : null;
        }

        private boolean goalReached(MoveState state)
        {
            return state != null && this.goal.reached(state) && FallSafety.isSafeLanding(state, this.maxFall);
        }

        public JumpCandidateSolver.Solution step(long budgetNanos)
        {
            if (this.exhausted)
            {
                return this.best;
            }
            final long begin = System.nanoTime();
            final long budget = Math.max(0L, budgetNanos);

            boolean didWork = false;

            while (!this.setupDone)
            {
                if (didWork && System.nanoTime() - begin >= budget)
                {
                    return null;
                }
                didWork = true;
                if (this.setupYawIdx >= SETUP_YAW_OFFSETS.length)
                {
                    this.setupDone = true;
                    break;
                }
                this.scanSetup(SETUP_YAW_OFFSETS[this.setupYawIdx], SETUP_TICKS[this.setupTicksIdx]);
                this.setupTicksIdx++;
                if (this.setupTicksIdx >= SETUP_TICKS.length)
                {
                    this.setupTicksIdx = 0;
                    this.setupYawIdx++;
                }
            }
            while (this.runYawIdx < RUN_YAW_OFFSETS.length)
            {
                if (didWork && System.nanoTime() - begin >= budget)
                {
                    return null;
                }
                didWork = true;
                final float runYawOff = RUN_YAW_OFFSETS[this.runYawIdx];
                final int hopDelay = HOP_DELAYS[this.hopIdx];
                if (this.runYawIdx == 0)
                {

                    this.scanStrafeApproach(1.0F, hopDelay);
                    this.scanStrafeApproach(-1.0F, hopDelay);
                }
                this.scanApproach(runYawOff, hopDelay);
                this.hopIdx++;
                if (this.hopIdx >= HOP_DELAYS.length)
                {
                    this.hopIdx = 0;
                    this.runYawIdx++;
                }
            }
            if (this.takeoffIdx == 0 && this.comboTotal == 0)
            {
                this.finishTakeoffs();
                this.comboTotal = LEGACY_COMBO_COUNT + ADVANCED_COMBO_COUNT;
                if (this.takeoffs.isEmpty())
                {
                    this.exhausted = true;
                    return null;
                }
            }

            while (this.comboIdx < this.comboTotal)
            {
                if (System.nanoTime() - begin >= budget)
                {
                    return null;
                }
                final int n = this.comboIdx;
                final boolean legacy = n < LEGACY_COMBO_COUNT;
                int q = legacy ? n : n - LEGACY_COMBO_COUNT;
                float jumpYawOff;
                float jumpStrafe = 0.0F;
                float airOut = 0.0F;
                float airIn = 0.0F;
                float airStart = 0.0F;
                float airRate = 0.0F;
                int switchTick = 0;
                int delay = 0;
                if (legacy)
                {

                    airRate = LEGACY_AIR_RATE[q % LEGACY_AIR_RATE.length];
                    q /= LEGACY_AIR_RATE.length;
                    airStart = LEGACY_AIR_START[q % LEGACY_AIR_START.length];
                    q /= LEGACY_AIR_START.length;
                    jumpYawOff = LEGACY_JUMP_YAW[q % LEGACY_JUMP_YAW.length];
                    q /= LEGACY_JUMP_YAW.length;
                    delay = LEGACY_AIR_DELAY[q % LEGACY_AIR_DELAY.length];
                }
                else
                {
                    switchTick = AIR_SWITCH_TICKS[q % AIR_SWITCH_TICKS.length];
                    q /= AIR_SWITCH_TICKS.length;
                    airIn = AIR_IN_OFFSETS[q % AIR_IN_OFFSETS.length];
                    q /= AIR_IN_OFFSETS.length;
                    airOut = AIR_OUT_OFFSETS[q % AIR_OUT_OFFSETS.length];
                    q /= AIR_OUT_OFFSETS.length;
                    final int strafeMode = q % JUMP_STRAFE_MODES;
                    q /= JUMP_STRAFE_MODES;
                    jumpYawOff = JUMP_YAW_OFFSETS[q % JUMP_YAW_OFFSETS.length];
                    jumpStrafe = JUMP_STRAFES[strafeMode];
                }
                while (this.takeoffIdx < this.takeoffs.size())
                {
                    if (System.nanoTime() - begin >= budget)
                    {
                        return null;
                    }
                    final Takeoff tk = this.takeoffs.get(this.takeoffIdx++);
                    this.evaluated++;
                    final JumpCandidateSolver.Solution sol = legacy
                            ? this.evaluateLegacy(tk, jumpYawOff, airStart, airRate, delay)
                            : this.evaluate(tk, jumpYawOff, jumpStrafe, airOut, airIn, switchTick);
                    if (sol != null)
                    {
                        this.best = sol;
                        this.exhausted = true;
                        return sol;
                    }
                }
                this.takeoffIdx = 0;
                this.comboIdx++;
            }
            this.exhausted = true;
            return this.best;
        }

        public boolean exhausted()
        {
            return this.exhausted;
        }

        public int evaluated()
        {
            return this.evaluated;
        }

        private void scanSetup(float setupYawOff, int setupTicks)
        {
            if (setupTicks <= 0)
            {
                return;
            }
            final int maxRun = Math.min(MAX_RUN_TICKS, this.maxSimTicks - AIR_TICKS - 2);
            MoveState state = this.entry;
            for (int t = 1; t <= maxRun; t++)
            {
                final float yaw = AngleUtil.wrapDegrees(this.baseYaw + (t <= setupTicks ? setupYawOff : 0.0F));
                final MoveInput input = new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, this.allowSprint);
                final MoveState next;
                try
                {
                    next = this.stepSafe(state, input);
                }
                catch (RuntimeException ex)
                {
                    return;
                }
                if (next == null || !this.sim.isLoaded(next))
                {
                    return;
                }
                state = next;
                if (state.y() < this.minY || this.goalReached(state))
                {
                    return;
                }
                if (t >= setupTicks + 3 && state.onGround())
                {
                    final double speed = Math.hypot(state.vx(), state.vz());
                    if (speed >= MIN_TAKEOFF_SPEED)
                    {
                        this.takeoffs.add(new Takeoff(state, 0.0F, setupYawOff, setupTicks, t, false, -1));
                    }
                    if (speed < 0.05D)
                    {
                        return;
                    }
                }
            }
        }

        private void scanSetupRun(float setupYawOff, int setupTicks, float strafe, int hopDelay)
        {
            final int maxRun = Math.min(MAX_RUN_TICKS, this.maxSimTicks - AIR_TICKS - 2);
            MoveState state = this.entry;
            for (int t = 1; t <= setupTicks && t <= maxRun; t++)
            {
                final MoveInput input = new MoveInput(AngleUtil.wrapDegrees(this.baseYaw + setupYawOff),
                        0.0F, 1.0F, 0.0F, false, false, this.allowSprint);
                final MoveState next;
                try
                {
                    next = this.stepSafe(state, input);
                }
                catch (RuntimeException ex)
                {
                    return;
                }
                if (next == null || !this.sim.isLoaded(next) || next.y() < this.minY
                        || this.goalReached(next))
                {
                    return;
                }
                state = next;
            }
            final int stabilize = 3;
            for (int t = 1; t <= stabilize && t + setupTicks <= maxRun; t++)
            {
                final MoveInput input = new MoveInput(this.baseYaw, 0.0F, 1.0F, 0.0F, false, false,
                        this.allowSprint);
                final MoveState next;
                try
                {
                    next = this.stepSafe(state, input);
                }
                catch (RuntimeException ex)
                {
                    return;
                }
                if (next == null || !this.sim.isLoaded(next) || next.y() < this.minY
                        || this.goalReached(next))
                {
                    return;
                }
                state = next;
            }
            for (int t = setupTicks + stabilize + 1; t <= maxRun; t++)
            {
                final int local = t - setupTicks - stabilize - 1;
                final boolean jump = local >= hopDelay && state.onGround();
                final float yaw = jump ? this.baseYaw
                        : AngleUtil.wrapDegrees(this.baseYaw + 45.0F * strafe);
                final MoveInput input = new MoveInput(yaw, 0.0F, 1.0F, jump ? 0.0F : strafe,
                        jump, false, this.allowSprint);
                final MoveState next;
                try
                {
                    next = this.stepSafe(state, input);
                }
                catch (RuntimeException ex)
                {
                    return;
                }
                if (next == null || !this.sim.isLoaded(next) || next.y() < this.minY)
                {
                    return;
                }
                state = next;
                if (this.goalReached(state))
                {
                    return;
                }
                if (t >= setupTicks + stabilize + 1 && state.onGround())
                {
                    final double speed = Math.hypot(state.vx(), state.vz());
                    if (speed >= MIN_TAKEOFF_SPEED)
                    {
                        this.takeoffs.add(new Takeoff(state, 45.0F * strafe, strafe, setupYawOff,
                                setupTicks, stabilize, t, true, hopDelay));
                    }
                    if (speed < 0.05D)
                    {
                        return;
                    }
                }
            }
        }

        private void scanStrafeApproach(float strafe, int hopDelay)
        {
            final float lookYaw = AngleUtil.wrapDegrees(this.baseYaw + 45.0F * strafe);
            MoveState state = this.entry;
            final int maxRun = Math.min(MAX_RUN_TICKS, this.maxSimTicks - AIR_TICKS - 2);
            for (int t = 1; t <= maxRun; t++)
            {
                final boolean jump = hopDelay >= 0 && t - 1 >= hopDelay && state.onGround();

                final MoveInput input = jump
                        ? new MoveInput(this.baseYaw, 0.0F, 1.0F, 0.0F, true, false, this.allowSprint)
                        : new MoveInput(lookYaw, 0.0F, 1.0F, strafe, false, false, this.allowSprint);
                final MoveState next;
                try
                {
                    next = this.stepSafe(state, input);
                }
                catch (RuntimeException ex)
                {
                    return;
                }
                if (next == null || !this.sim.isLoaded(next))
                {
                    return;
                }
                state = next;
                if (state.y() < this.minY)
                {
                    return;
                }
                if (this.goalReached(state))
                {
                    return;
                }
                if (t >= 4 && state.onGround())
                {
                    final double speed = Math.hypot(state.vx(), state.vz());
                    if (speed >= MIN_TAKEOFF_SPEED)
                    {
                        this.takeoffs.add(new Takeoff(state, 45.0F * strafe, strafe, 0.0F, 0,
                                t, hopDelay >= 0, hopDelay));
                    }
                    if (speed < 0.05D)
                    {
                        return;
                    }
                }
            }
        }

        private void scanApproach(float runYawOff, int hopDelay)
        {
            final float runYaw = AngleUtil.wrapDegrees(this.baseYaw + runYawOff);
            MoveState state = this.entry;
            final int maxRun = Math.min(MAX_RUN_TICKS, this.maxSimTicks - AIR_TICKS - 2);
            for (int t = 1; t <= maxRun; t++)
            {
                final boolean jump = hopDelay >= 0 && t - 1 >= hopDelay && state.onGround();
                final MoveInput input = new MoveInput(runYaw, 0.0F, 1.0F, 0.0F, jump, false, this.allowSprint);
                final MoveState next;
                try
                {
                    next = this.stepSafe(state, input);
                }
                catch (RuntimeException ex)
                {
                    return;
                }
                if (next == null || !this.sim.isLoaded(next))
                {
                    return;
                }
                state = next;
                if (state.y() < this.minY)
                {
                    return;
                }
                if (this.goalReached(state))
                {
                    return;
                }
                if (t >= 4 && state.onGround())
                {
                    final double speed = Math.hypot(state.vx(), state.vz());
                    if (speed >= MIN_TAKEOFF_SPEED)
                    {
                        this.takeoffs.add(new Takeoff(state, runYawOff, t, hopDelay >= 0, hopDelay));
                    }

                    if (speed < 0.05D)
                    {
                        return;
                    }
                }
            }
        }

        private void finishTakeoffs()
        {
            if (this.takeoffs.isEmpty())
            {
                return;
            }
            final double[] aim = this.goal.aimPoint(this.entry);
            final double gx = aim == null ? this.entry.x() : aim[0];
            final double gy = aim == null ? this.entry.y() : aim[1];
            final double gz = aim == null ? this.entry.z() : aim[2];
            final List<Takeoff> kept = new ArrayList<Takeoff>();
            for (int i = 0; i < this.takeoffs.size(); i++)
            {
                final Takeoff tk = this.takeoffs.get(i);
                final double dx = gx - tk.state.x();
                final double dy = gy - tk.state.y();
                final double dz = gz - tk.state.z();
                final double dist = Math.sqrt(dx * dx + dz * dz);

                if (dist > 4.8D || dist < 1.0D || Math.abs(dy) > 1.5D)
                {
                    continue;
                }
                kept.add(tk);
            }
            java.util.Collections.sort(kept, new java.util.Comparator<Takeoff>()
            {
                @Override
                public int compare(Takeoff a, Takeoff b)
                {

                    final boolean aSetup = a.setupTicks > 0;
                    final boolean bSetup = b.setupTicks > 0;
                    if (aSetup != bSetup)
                    {
                        return aSetup ? -1 : 1;
                    }
                    if (a.hop != b.hop)
                    {
                        return a.hop ? -1 : 1;
                    }
                    final int c = Double.compare(Math.hypot(b.state.vx(), b.state.vz()),
                            Math.hypot(a.state.vx(), a.state.vz()));
                    if (c != 0)
                    {
                        return c;
                    }
                    return Integer.compare(a.runTicks, b.runTicks);
                }
            });
            final List<Takeoff> picked = new ArrayList<Takeoff>();
            final java.util.HashSet<Long> seen = new java.util.HashSet<Long>();
            for (int i = 0; i < kept.size() && picked.size() < MAX_TAKEOFFS; i++)
            {
                final Takeoff tk = kept.get(i);
                final long key = ((long) Math.round(tk.state.x() * 8.0D) << 32)
                        ^ ((long) Math.round(tk.state.z() * 8.0D) << 8)
                        ^ (tk.hop ? 1L : 0L);
                if (seen.add(key))
                {
                    picked.add(tk);
                }
            }
            this.takeoffs.clear();
            this.takeoffs.addAll(picked);
        }

        private JumpCandidateSolver.Solution evaluateLegacy(Takeoff tk, float jumpYawOff, float airStart,
                float airRate, int delay)
        {
            final List<MoveInput> airInputs = new ArrayList<MoveInput>(AIR_TICKS + 1);
            MoveState state = tk.state;
            final float jumpYaw = AngleUtil.wrapDegrees(this.baseYaw + jumpYawOff);
            final int limit = Math.min(AIR_TICKS + 1, this.maxSimTicks - tk.runTicks);
            double prevX = state.x();
            double prevZ = state.z();
            int still = 0;
            for (int k = 0; k <= limit; k++)
            {
                final MoveInput input;
                if (k == 0)
                {
                    input = new MoveInput(jumpYaw, 0.0F, 1.0F, 0.0F, true, false, this.allowSprint);
                }
                else
                {
                    final float yaw = AngleUtil.wrapDegrees(this.baseYaw + airStart
                            + airRate * Math.max(0, k - 1 - delay));
                    input = new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, this.allowSprint);
                }
                final MoveState next;
                try
                {
                    next = this.stepSafe(state, input);
                }
                catch (RuntimeException ex)
                {
                    return null;
                }
                if (next == null || !this.sim.isLoaded(next) || next.y() < this.minY)
                {
                    return null;
                }
                airInputs.add(input);
                state = next;
                if (this.goalReached(state))
                {
                    final List<MoveInput> all = new ArrayList<MoveInput>(tk.runTicks + airInputs.size());
                    if (!this.replayRun(tk, all))
                    {
                        return null;
                    }
                    all.addAll(airInputs);
                    final double speed = Math.hypot(state.vx(), state.vz());
                    final double score = (double) all.size()
                            + speed * 2.0D
                            + Math.abs(jumpYawOff) * 0.01D
                            + Math.abs(airStart) * 0.005D
                            + Math.abs(tk.runYawOff) * 0.004D;
                    return this.acceptSolution(all, state, this.evaluated, score);
                }
                if (state.onGround() && k > 1)
                {
                    return null;
                }
                final double stepDist = Math.hypot(state.x() - prevX, state.z() - prevZ);
                prevX = state.x();
                prevZ = state.z();
                if (stepDist < 0.02D)
                {
                    if (++still >= 3)
                    {
                        return null;
                    }
                }
                else
                {
                    still = 0;
                }
            }
            return null;
        }

        private JumpCandidateSolver.Solution evaluate(Takeoff tk, float jumpYawOff, float jumpStrafe,
                float airOut, float airIn, int switchTick)
        {
            final List<MoveInput> airInputs = new ArrayList<MoveInput>(AIR_TICKS + 1);
            MoveState state = tk.state;
            final float jumpYaw = AngleUtil.wrapDegrees(this.baseYaw + jumpYawOff);
            final int limit = Math.min(AIR_TICKS + 1, this.maxSimTicks - tk.runTicks);
            double prevX = state.x();
            double prevZ = state.z();
            int still = 0;
            for (int k = 0; k <= limit; k++)
            {
                final MoveInput input;
                if (k == 0)
                {

                    input = new MoveInput(jumpYaw, 0.0F, 1.0F, jumpStrafe, true, false,
                            this.allowSprint);
                }
                else
                {
                    final float airOff = k <= switchTick ? airOut : airIn;
                    final float yaw = AngleUtil.wrapDegrees(this.baseYaw + airOff);
                    input = new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, this.allowSprint);
                }
                final MoveState next;
                try
                {
                    next = this.stepSafe(state, input);
                }
                catch (RuntimeException ex)
                {
                    return null;
                }
                if (next == null || !this.sim.isLoaded(next) || next.y() < this.minY)
                {
                    return null;
                }
                airInputs.add(input);
                state = next;
                if (this.goalReached(state))
                {
                    final List<MoveInput> all = new ArrayList<MoveInput>(tk.runTicks + airInputs.size());
                    if (!this.replayRun(tk, all))
                    {
                        return null;
                    }
                    all.addAll(airInputs);
                    final double speed = Math.hypot(state.vx(), state.vz());
                    final double score = (double) all.size()
                            + speed * 2.0D
                            + Math.abs(jumpYawOff) * 0.01D
                            + Math.abs(airOut) * 0.003D
                            + Math.abs(airIn) * 0.003D
                            + Math.abs(jumpStrafe) * 0.01D
                            + Math.abs(tk.runYawOff) * 0.004D;
                    return this.acceptSolution(all, state, this.evaluated, score);
                }
                if (state.onGround() && k > 1)
                {

                    return null;
                }
                final double stepDist = Math.hypot(state.x() - prevX, state.z() - prevZ);
                prevX = state.x();
                prevZ = state.z();
                if (stepDist < 0.02D)
                {
                    if (++still >= 3)
                    {

                        return null;
                    }
                }
                else
                {
                    still = 0;
                }
            }
            return null;
        }

        private JumpCandidateSolver.Solution acceptSolution(List<MoveInput> all, MoveState simulatedExit,
                int evals, double score)
        {
            if (this.actualEntry == null || this.actualEntry == this.entry)
            {
                return new JumpCandidateSolver.Solution(all, simulatedExit, evals, score);
            }
            for (int walk = 0; walk <= 6 && walk <= all.size(); walk++)
            {
                final List<MoveInput> candidate = new ArrayList<MoveInput>(all);
                for (int i = 0; i < walk; i++)
                {
                    final MoveInput in = candidate.get(i);
                    if (in.sprint())
                    {
                        candidate.set(i, new MoveInput(in.yaw(), in.pitch(), in.forward(), in.strafe(),
                                in.jump(), in.sneak(), false));
                    }
                }
                MoveState state = this.actualEntry;
                boolean ok = true;
                for (final MoveInput in : candidate)
                {
                    try
                    {
                        state = this.stepSafe(state, in);
                    }
                    catch (RuntimeException ex)
                    {
                        ok = false;
                        break;
                    }
                    if (state == null || !this.sim.isLoaded(state) || state.y() < this.minY)
                    {
                        ok = false;
                        break;
                    }
                }
                if (ok && this.goalReached(state))
                {

                    MoveState settled = state;
                    for (int extra = 0; extra < 4; extra++)
                    {
                        settled = this.stepSafe(settled, MoveInput.standby(settled));
                        if (settled == null || !this.sim.isLoaded(settled) || settled.y() < this.minY)
                        {
                            ok = false;
                            break;
                        }
                    }
                    if (ok && settled.onGround() && this.goalReached(settled))
                    {
                        return new JumpCandidateSolver.Solution(candidate, state, evals, score);
                    }
                }
            }
            return null;
        }

        private boolean replayRun(Takeoff tk, List<MoveInput> out)
        {
            MoveState state = this.entry;
            for (int t = 0; t < tk.runTicks; t++)
            {
                final int local = t - tk.setupTicks - tk.straightTicks;
                final boolean jump = tk.hopDelay >= 0 && local >= tk.hopDelay && state.onGround();
                final boolean inSetup = t < tk.setupTicks;
                final boolean inStraight = !inSetup && local < 0;
                float yaw = AngleUtil.wrapDegrees(this.baseYaw
                        + (inSetup ? tk.setupYawOff : (inStraight ? 0.0F : tk.runYawOff)));
                float strafe = (inSetup || inStraight) ? 0.0F : tk.runStrafe;
                if (jump && tk.runStrafe != 0.0F)
                {

                    yaw = this.baseYaw;
                    strafe = 0.0F;
                }
                final MoveInput input = new MoveInput(yaw, 0.0F, 1.0F, strafe, jump, false,
                        this.allowSprint);
                MoveState next;
                try
                {
                    next = this.stepSafe(state, input);
                }
                catch (RuntimeException ex)
                {
                    return false;
                }
                if (next == null || !this.sim.isLoaded(next) || next.y() < this.minY)
                {
                    return false;
                }
                out.add(input);
                state = next;
            }
            return true;
        }
    }

    public static JumpCandidateSolver.Solution solve(MoveSimulation sim, PreciseGoal goal,
            long wallDeadlineNanos, int maxSimTicks, boolean allowSprint)
    {
        final Search search = new Search(sim, goal, maxSimTicks, allowSprint);
        JumpCandidateSolver.Solution best = null;
        while (!search.exhausted())
        {
            final long remain = wallDeadlineNanos - System.nanoTime();
            if (remain <= 0L)
            {
                break;
            }
            final JumpCandidateSolver.Solution s = search.step(Math.min(remain, 2000000L));
            if (s != null)
            {
                best = s;
            }
        }
        return best;
    }
}
