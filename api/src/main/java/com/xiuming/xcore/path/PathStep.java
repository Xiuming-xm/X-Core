package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class PathStep
{
    private final PathPos position;
    private final PathAction action;
    private final double stepCost;
    private final double cumulativeCost;
    private final List<PathPos> mined;

    PathStep(PathPos position, PathAction action, double stepCost, double cumulativeCost, List<PathPos> mined)
    {
        this.position = position;
        this.action = action;
        this.stepCost = stepCost;
        this.cumulativeCost = cumulativeCost;
        this.mined = mined == null ? Collections.<PathPos>emptyList()
                : Collections.unmodifiableList(new ArrayList<PathPos>(mined));
    }

    public PathPos position()
    {
        return this.position;
    }

    public PathAction action()
    {
        return this.action;
    }

    public double stepCost()
    {
        return this.stepCost;
    }

    public double cumulativeCost()
    {
        return this.cumulativeCost;
    }

    public List<PathPos> mined()
    {
        return this.mined;
    }
}
