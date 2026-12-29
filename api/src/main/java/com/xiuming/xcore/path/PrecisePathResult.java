package com.xiuming.xcore.path;

import java.util.Collections;
import java.util.List;

public final class PrecisePathResult
{
    public enum Status
    {
        SUCCESS,
        NO_PATH,
        MAX_NODES,
        MAX_TICKS,
        TIMEOUT,
        CANCELLED
    }

    private final Status status;
    private final List<PreciseStep> steps;
    private final double cost;
    private final int visitedNodes;
    private final long elapsedMillis;
    private final MoveState finalState;
    private final MoveState startState;

    PrecisePathResult(Status status, List<PreciseStep> steps, double cost, int visitedNodes, long elapsedMillis,
            MoveState startState, MoveState finalState)
    {
        this.status = status;
        this.steps = Collections.unmodifiableList(steps);
        this.cost = cost;
        this.visitedNodes = visitedNodes;
        this.elapsedMillis = elapsedMillis;
        this.startState = startState;
        this.finalState = finalState;
    }

    public Status status() { return this.status; }

    public boolean success() { return this.status == Status.SUCCESS; }

    public boolean partial() { return !this.success() && !this.steps.isEmpty(); }

    public List<PreciseStep> steps() { return this.steps; }

    public int ticks() { return this.steps.size(); }

    public double cost() { return this.cost; }

    public int visitedNodes() { return this.visitedNodes; }

    public long elapsedMillis() { return this.elapsedMillis; }

    public MoveState startState() { return this.startState; }

    public MoveState finalState() { return this.finalState; }
}
