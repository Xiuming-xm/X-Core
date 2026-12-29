package com.xiuming.xcore.path;

public interface PathGoal
{
    boolean isInGoal(PathPos pos);

    double heuristic(PathPos pos);
}
