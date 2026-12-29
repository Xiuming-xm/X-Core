package com.xiuming.xcore.path;

import java.util.Collections;
import java.util.List;

public final class LongPathFollower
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
    private final int maxTicks;
    private final int stallTicks;
    private final int retryTicks;

    private final boolean completeOnly;

    private Status status = Status.RUNNING;
    private List<PreciseStep> steps;
    private MoveState expected;
    private int index;
    private int plans;
    private int replans;
    private int ticks;
    private int stalled;
    private int waitTicks;
    private double bestHeuristic = Double.POSITIVE_INFINITY;
    private PrecisePathResult lastResult;
    private String failReason = "";

    public LongPathFollower(MoveSimulation sim, PreciseGoal goal, PrecisePathSettings settings)
    {
        this(sim, goal, settings, 0.35D, 0, 0, 5);
    }

    public LongPathFollower(MoveSimulation sim, PreciseGoal goal, PrecisePathSettings settings, double maxDeviation,
            int maxTicks, int stallTicks, int retryTicks)
    {
        this(sim, goal, settings, maxDeviation, maxTicks, stallTicks, retryTicks, false);
    }

    public LongPathFollower(MoveSimulation sim, PreciseGoal goal, PrecisePathSettings settings, double maxDeviation,
            int maxTicks, int stallTicks, int retryTicks, boolean completeOnly)
    {
        if (sim == null || goal == null || settings == null)
        {
            throw new IllegalArgumentException("sim/goal/settings 不能为 null");
        }

        this.sim = sim;
        this.goal = goal;
        this.settings = settings;
        this.maxDeviation = Math.max(0.01D, maxDeviation);
        this.maxTicks = Math.max(0, maxTicks);
        this.stallTicks = Math.max(0, stallTicks);
        this.retryTicks = Math.max(1, retryTicks);
        this.completeOnly = completeOnly;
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
            this.finish(Status.CANCELLED, "cancelled");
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

        this.ticks++;
        if (this.maxTicks > 0 && this.ticks > this.maxTicks)
        {
            this.finish(Status.FAILED, "tick limit reached");
            return null;
        }

        final double heuristic = this.goal.heuristic(live);
        if (heuristic < this.bestHeuristic - 1.0E-6D)
        {
            this.bestHeuristic = heuristic;
            this.stalled = 0;
        }
        else
        {
            this.stalled++;
            if (this.stallTicks > 0 && this.stalled > this.stallTicks)
            {
                this.finish(Status.FAILED, "no progress towards goal");
                return null;
            }
        }

        if (this.expected != null && deviation(live, this.expected) > this.maxDeviation)
        {
            this.clearPath();
        }

        if (this.steps == null || this.index >= this.steps.size())
        {
            if (this.waitTicks > 0)
            {
                this.waitTicks--;
                return null;
            }

            if (!this.plan())
            {
                return null;
            }
        }

        final PreciseStep step = this.steps.get(this.index);
        this.expected = step.stateAfter();
        this.index++;
        return step.input();
    }

    private boolean plan()
    {
        this.clearPath();
        final PrecisePathResult result = PrecisePathFinder.find(this.sim, this.goal, this.settings);
        this.lastResult = result;
        this.plans++;

        if (result.status() == PrecisePathResult.Status.CANCELLED)
        {
            this.finish(Status.CANCELLED, "cancelled");
            return false;
        }

        final List<PreciseStep> found = result.steps();

        if (this.completeOnly && (result.status() != PrecisePathResult.Status.SUCCESS || found.isEmpty()))
        {
            this.finish(Status.FAILED, "no complete route: " + result.status());
            return false;
        }

        if (found.isEmpty())
        {
            this.waitTicks = this.retryTicks - 1;
            return false;
        }

        if (this.plans > 1)
        {
            this.replans++;
        }

        this.steps = found;
        this.index = 0;
        this.waitTicks = 0;
        return true;
    }

    private void clearPath()
    {
        this.steps = null;
        this.expected = null;
        this.index = 0;
    }

    private void finish(Status s, String reason)
    {
        this.status = s;
        this.failReason = reason == null ? "" : reason;
        this.steps = Collections.emptyList();
        this.expected = null;
        this.index = 0;
        this.waitTicks = 0;
    }

    private static double deviation(MoveState a, MoveState b)
    {
        final double dx = a.x() - b.x();
        final double dy = a.y() - b.y();
        final double dz = a.z() - b.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
