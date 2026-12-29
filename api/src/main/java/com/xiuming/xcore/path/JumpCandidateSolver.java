package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.List;

public final class JumpCandidateSolver
{
    private static final float[] JUMP_YAW_OFFSETS = {
            0.0F, 4.0F, -4.0F, 8.0F, -8.0F, 14.0F, -14.0F,
            20.0F, -20.0F, 28.0F, -28.0F, 45.0F, -45.0F
    };
    private static final int[] RUN_TICKS = {0, 2, 4, 6, 8, 10, 13, 16, 20};

    private static final int AIR_MODES = 4;

    private JumpCandidateSolver()
    {
    }

    public static final class Solution
    {
        private final List<MoveInput> inputs;
        private final MoveState exitState;
        private final int evaluated;
        private final double score;

        Solution(List<MoveInput> inputs, MoveState exitState, int evaluated, double score)
        {
            this.inputs = inputs;
            this.exitState = exitState;
            this.evaluated = evaluated;
            this.score = score;
        }

        public List<MoveInput> inputs() { return this.inputs; }
        public MoveState exitState() { return this.exitState; }
        public int evaluated() { return this.evaluated; }
        public double score() { return this.score; }
    }

    public static Solution solve(MoveSimulation sim, PreciseGoal goal, long wallDeadlineNanos,
            int maxSimTicks, boolean allowSprint)
    {
        if (sim == null || goal == null)
        {
            return null;
        }
        final MoveState entry = sim.initialState();
        if (entry == null || goal.reached(entry))
        {
            return null;
        }

        final double[] aim = goal.aimPoint(entry);
        final float baseYaw = aim == null ? AngleUtil.wrapDegrees(entry.yaw())
                : AngleUtil.wrapDegrees((float) Math.toDegrees(
                        Math.atan2(-(aim[0] - entry.x()), aim[2] - entry.z())));
        return solve(sim, goal, wallDeadlineNanos, maxSimTicks, allowSprint, 3.0D);
    }

    public static Solution solve(MoveSimulation sim, PreciseGoal goal, long wallDeadlineNanos,
            int maxSimTicks, boolean allowSprint, double maxFall)
    {
        if (sim == null || goal == null)
        {
            return null;
        }
        final MoveState entry = sim.initialState();
        if (entry == null || goal.reached(entry))
        {
            return null;
        }
        final double[] aim = goal.aimPoint(entry);
        final float baseYaw = aim == null ? AngleUtil.wrapDegrees(entry.yaw())
                : AngleUtil.wrapDegrees((float) Math.toDegrees(
                        Math.atan2(-(aim[0] - entry.x()), aim[2] - entry.z())));
        final int limit = Math.max(12, Math.min(120, maxSimTicks));
        final long started = System.nanoTime();
        Solution best = null;
        int evaluated = 0;

        for (int pass = 0; pass < 2; pass++)
        {
            final int[] runTicks = pass == 0 ? new int[] {0, 4, 8, 12, 16} : RUN_TICKS;
            final float[] yawOffsets = pass == 0
                    ? new float[] {0.0F, 8.0F, -8.0F, 20.0F, -20.0F, 45.0F, -45.0F}
                    : JUMP_YAW_OFFSETS;
            final int airLimit = pass == 0 ? 2 : AIR_MODES;

            for (int r = 0; r < runTicks.length; r++)
            {
                final int run = runTicks[r];
                for (int y = 0; y < yawOffsets.length; y++)
                {
                    final float jumpYaw = AngleUtil.wrapDegrees(baseYaw + yawOffsets[y]);
                    for (int air = 0; air < airLimit; air++)
                    {
                        if ((evaluated & 3) == 0 && System.nanoTime() >= wallDeadlineNanos)
                        {
                            return best;
                        }
                        evaluated++;
                        final Solution candidate = evaluate(sim, goal, entry, baseYaw, jumpYaw,
                                yawOffsets[y], run, air, limit, allowSprint, maxFall, evaluated);
                        if (candidate != null && (best == null || candidate.score < best.score))
                        {
                            best = candidate;
                        }
                    }
                }
            }
            if (best != null && pass == 0)
            {

                return best;
            }
            if (best != null && System.nanoTime() - started > 12L * 1000000L)
            {

                return best;
            }
        }
        return best;
    }

    private static Solution evaluate(MoveSimulation sim, PreciseGoal goal, MoveState entry,
            float baseYaw, float jumpYaw, float yawOffsetDeg, int run, int air, int limit,
            boolean allowSprint, double maxFall, int evaluated)
    {
        final List<MoveInput> inputs = new ArrayList<MoveInput>(limit);
        MoveState state = entry;

        final double[] aim = goal.aimPoint(entry);
        final double minY = Math.min(entry.y(), aim == null ? entry.y() : aim[1])
                - Math.max(1.5D, Math.min(5.0D, maxFall + 1.25D));
        int stillTicks = 0;

        for (int t = 0; t < limit; t++)
        {
            final MoveInput input;
            if (t < run)
            {

                input = new MoveInput(baseYaw, 0.0F, 1.0F, 0.0F, false, false, allowSprint);
            }
            else if (t == run)
            {
                input = new MoveInput(jumpYaw, 0.0F, 1.0F, 0.0F, true, false, allowSprint);
            }
            else
            {
                final float airYaw = air == 1 ? baseYaw : jumpYaw;
                final float strafe = air == 2 ? 0.65F : (air == 3 ? -0.65F : 0.0F);
                input = new MoveInput(airYaw, 0.0F, 1.0F, strafe, false, false, allowSprint);
            }

            final MoveState next;
            try
            {
                next = sim.step(state, input);
            }
            catch (RuntimeException ex)
            {
                return null;
            }
            if (next == null || !sim.isLoaded(next) || !FallSafety.isSafeStep(next, maxFall))
            {
                return null;
            }
            inputs.add(input);
            state = next;

            if (state.y() < minY)
            {
                return null;
            }
            if (goal.reached(state) && FallSafety.isSafeLanding(state, maxFall))
            {

                final double speed = Math.hypot(state.vx(), state.vz());
                final double score = (double) inputs.size()
                        + speed * 2.0D
                        + Math.abs(yawOffsetDeg) * 0.015D
                        + (air == 0 ? 0.0D : 0.4D);
                return new Solution(inputs, state, evaluated, score);
            }
            final double moved = Math.hypot(state.x() - entry.x(), state.z() - entry.z());
            if (t > 4 && moved < 0.05D)
            {
                if (++stillTicks >= 6)
                {
                    return null;
                }
            }
            else
            {
                stillTicks = 0;
            }
        }
        return null;
    }

    public static final class Search
    {
        private final MoveSimulation sim;
        private final PreciseGoal goal;
        private final MoveState entry;
        private final float baseYaw;
        private final double minY;
        private final double maxFall;
        private final int maxSimTicks;
        private final boolean allowSprint;
        private int pass;
        private int index;
        private int evaluated;
        private JumpCandidateSolver.Solution best;
        private boolean exhausted;

        public Search(MoveSimulation sim, PreciseGoal goal, int maxSimTicks, boolean allowSprint)
        {
            this(sim, goal, maxSimTicks, allowSprint, 3.0D);
        }

        public Search(MoveSimulation sim, PreciseGoal goal, int maxSimTicks, boolean allowSprint, double maxFall)
        {
            this.maxFall = FallSafety.normalizeMaxFall(maxFall);
            this.sim = sim;
            this.goal = goal;
            this.entry = sim == null ? null : sim.initialState();
            this.maxSimTicks = Math.max(12, Math.min(120, maxSimTicks));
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
                    - Math.max(1.5D, Math.min(5.0D, this.maxFall + 1.25D));
        }

        public JumpCandidateSolver.Solution step(long budgetNanos)
        {
            if (this.exhausted)
            {
                return this.best;
            }
            final long begin = System.nanoTime();
            final long budget = Math.max(0L, budgetNanos);
            while (this.pass < 2)
            {
                final int[] runTicks = this.pass == 0 ? new int[] {0, 4, 8, 12, 16} : RUN_TICKS;
                final float[] yawOffsets = this.pass == 0
                        ? new float[] {0.0F, 8.0F, -8.0F, 20.0F, -20.0F, 45.0F, -45.0F}
                        : JUMP_YAW_OFFSETS;
                final int airLimit = this.pass == 0 ? 2 : AIR_MODES;
                final int total = runTicks.length * yawOffsets.length * airLimit;
                int afterFirstBest = 0;
                while (this.index < total)
                {
                    if (this.index > 0 && System.nanoTime() - begin >= budget)
                    {
                        return null;
                    }
                    final int n = this.index++;
                    final int air = n % airLimit;
                    final int y = (n / airLimit) % yawOffsets.length;
                    final int r = n / (airLimit * yawOffsets.length);
                    final int run = runTicks[r];
                    final float jumpYaw = AngleUtil.wrapDegrees(this.baseYaw + yawOffsets[y]);
                    this.evaluated++;
                    final JumpCandidateSolver.Solution sol = evaluate(this.sim, this.goal, this.entry, this.baseYaw,
                            jumpYaw, yawOffsets[y], run, air, this.maxSimTicks, this.allowSprint, this.maxFall, this.evaluated);
                    if (sol != null && (this.best == null || sol.score() < this.best.score()))
                    {
                        this.best = sol;
                    }
                    if (this.best != null && ++afterFirstBest >= 14)
                    {

                        this.exhausted = true;
                        return this.best;
                    }
                }
                if (this.best != null)
                {
                    this.exhausted = true;
                    return this.best;
                }
                this.pass++;
                this.index = 0;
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
    }

}
