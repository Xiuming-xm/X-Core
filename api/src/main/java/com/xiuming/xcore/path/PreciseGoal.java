package com.xiuming.xcore.path;

public interface PreciseGoal
{

    boolean reached(MoveState state);

    double heuristic(MoveState state);

    default double[] aimPoint(MoveState state)
    {
        return null;
    }
}
