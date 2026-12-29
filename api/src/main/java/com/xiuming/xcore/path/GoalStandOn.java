package com.xiuming.xcore.path;

public final class GoalStandOn implements PathGoal
{
    private final GoalBlock feet;

    public GoalStandOn(int blockX, int blockY, int blockZ)
    {
        this.feet = new GoalBlock(blockX, blockY + 1, blockZ);
    }

    @Override
    public boolean isInGoal(PathPos pos)
    {
        return this.feet.isInGoal(pos);
    }

    @Override
    public double heuristic(PathPos pos)
    {
        return this.feet.heuristic(pos);
    }
}
