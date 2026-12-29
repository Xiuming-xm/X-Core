package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class PathResult
{
    public enum Status
    {
        SUCCESS,
        NO_PATH,
        MAX_NODES,
        TIMEOUT,
        CANCELLED
    }

    private final Status status;
    private final List<PathStep> path;
    private final double cost;
    private final int visitedNodes;
    private final long elapsedMillis;

    PathResult(Status status, List<PathStep> path, double cost, int visitedNodes, long elapsedMillis)
    {
        this.status = status;
        this.path = Collections.unmodifiableList(new ArrayList<PathStep>(path));
        this.cost = cost;
        this.visitedNodes = visitedNodes;
        this.elapsedMillis = elapsedMillis;
    }

    public Status status()
    {
        return this.status;
    }

    public boolean success()
    {
        return this.status == Status.SUCCESS;
    }

    public boolean partial()
    {
        return !this.success() && !this.path.isEmpty();
    }

    public List<PathStep> path()
    {
        return this.path;
    }

    public double cost()
    {
        return this.cost;
    }

    public int visitedNodes()
    {
        return this.visitedNodes;
    }

    public long elapsedMillis()
    {
        return this.elapsedMillis;
    }

    public PathPos start()
    {
        return this.path.isEmpty() ? null : this.path.get(0).position();
    }

    public PathPos end()
    {
        return this.path.isEmpty() ? null : this.path.get(this.path.size() - 1).position();
    }
}
