package com.xiuming.xcore.path;

import java.util.List;

public final class PathFollower
{
    public enum Status
    {
        RUNNING,
        ARRIVED,
        FAILED,
        CANCELLED
    }

    private final MoveSimulation sim;
    private final PreciseGoal goal;
    private final PrecisePathSettings settings;
    private final double maxDeviation;
    private final int maxReplans;
    private final int maxTicks;

    private Status status = Status.RUNNING;
    private List<PreciseStep> steps;
    private MoveState expected;
    private int index;
    private int plans;
    private int replans;
    private int ticks;
    private PrecisePathResult lastResult;
    private PrecisePathSearch search;
    private String failReason = "";

    public PathFollower(MoveSimulation sim, PreciseGoal goal, PrecisePathSettings settings)
    {
        this(sim, goal, settings, 0.35D, 3, 2400);
    }

    public PathFollower(MoveSimulation sim, PreciseGoal goal, PrecisePathSettings settings, double maxDeviation,
            int maxReplans, int maxTicks)
    {
        if (sim == null || goal == null || settings == null)
        {
            throw new IllegalArgumentException("sim/goal/settings 不能为 null");
        }

        this.sim = sim;
        this.goal = goal;
        this.settings = settings;
        this.maxDeviation = Math.max(0.01D, maxDeviation);
        this.maxReplans = Math.max(0, maxReplans);
        this.maxTicks = Math.max(1, maxTicks);
    }

    public PreciseGoal goal() { return this.goal; }

    public Status status() { return this.status; }

    public boolean running() { return this.status == Status.RUNNING; }

    public String failReason() { return this.failReason; }

    public int plans() { return this.plans; }

    public int replans() { return this.replans; }

    public int ticks() { return this.ticks; }

    public PrecisePathResult lastResult() { return this.lastResult; }

    public MoveState expected() { return this.expected; }

    public int remainingSteps() { return this.steps == null ? 0 : Math.max(0, this.steps.size() - this.index); }

    public void cancel()
    {
        if (this.status == Status.RUNNING)
        {
            this.status = Status.CANCELLED;
            this.failReason = "已取消";
            this.search = null;
        }
    }

    public MoveInput next()
    {
        if (this.status != Status.RUNNING)
        {
            return null;
        }

        final MoveState live = this.sim.initialState();
        if (this.goal.reached(live))
        {
            this.finish(Status.ARRIVED, "");
            return null;
        }

        if (this.search != null)
        {
            if (!this.advancePlan())
            {
                return this.status == Status.RUNNING ? MoveInput.standby(live) : null;
            }
        }

        final double currentDeviation = this.expected == null ? 0.0D : deviation(live, this.expected);
        if (this.expected != null && currentDeviation > this.maxDeviation)
        {
            if (this.replans >= this.maxReplans)
            {
                this.finish(Status.FAILED, "多次偏离规划且不允许继续重规划");
                return null;
            }
            this.replans++;
            this.beginPlan();
        }

        if (this.steps == null || this.index >= this.steps.size())
        {
            if (this.steps != null)
            {

                if (this.replans >= this.maxReplans)
                {
                    this.finish(Status.FAILED, "计划走完仍未到达目标");
                    return null;
                }
                this.replans++;
            }

            if (this.search == null)
            {
                this.beginPlan();
            }
            if (!this.advancePlan())
            {
                return this.status == Status.RUNNING ? MoveInput.standby(live) : null;
            }
        }

        if (this.ticks >= this.maxTicks)
        {
            this.finish(Status.FAILED, "超过最大 tick 数");
            return null;
        }

        final PreciseStep step = this.steps.get(this.index);
        this.expected = step.stateAfter();
        this.index++;
        this.ticks++;
        return step.input();
    }

    public PathRoute remainingRoute()
    {
        if (this.status != Status.RUNNING || this.steps == null || this.index >= this.steps.size())
        {
            return PathRoute.EMPTY;
        }
        final MoveState live = this.sim.initialState();

        final int from = Math.max(0, this.index - 1);
        final int remaining = this.steps.size() - from;
        final int stride = Math.max(1, remaining / 128);
        final PathRoute.Builder b = PathRoute.builder().add(live.x(), live.y(), live.z());

        MoveState state = live;
        for (int i = from; i < this.steps.size(); i++)
        {
            state = this.sim.step(state, this.steps.get(i).input());
            if ((i - from) % stride == 0)
            {
                b.add(state.x(), state.y(), state.z());
            }
        }
        b.add(state.x(), state.y(), state.z());
        return b.build();
    }

    private void beginPlan()
    {
        this.expected = null;
        this.steps = null;
        this.index = 0;
        this.search = PrecisePathSearch.start(this.sim, this.goal, this.settings);
        this.plans++;
    }

    private boolean advancePlan()
    {
        if (this.search == null)
        {
            return false;
        }
        final long budget = this.settings.planningBudgetNanos();
        final PrecisePathResult result = this.search.step(budget <= 0L ? Long.MAX_VALUE : budget);
        if (result == null)
        {
            return false;
        }
        this.lastResult = result;
        this.search = null;
        final List<PreciseStep> found = result.steps();

        if (!result.success() || found.isEmpty())
        {
            this.finish(Status.FAILED, "无法从当前状态规划到目标: " + result.status());
            return false;
        }

        this.steps = found;
        this.index = 0;
        return true;
    }

    private void finish(Status s, String reason)
    {
        this.status = s;
        this.failReason = reason == null ? "" : reason;
        this.steps = null;
        this.expected = null;
        this.index = 0;
        this.search = null;
    }

    private static double deviation(MoveState a, MoveState b)
    {
        final double dx = a.x() - b.x();
        final double dy = a.y() - b.y();
        final double dz = a.z() - b.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
