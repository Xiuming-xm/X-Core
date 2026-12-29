package com.xiuming.xcore.path;

public class GoalBlock implements PathGoal
{
    protected final int x;
    protected final int y;
    protected final int z;

    public GoalBlock(int x, int y, int z)
    {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public boolean isInGoal(PathPos pos)
    {
        return pos.x() == this.x && pos.y() == this.y && pos.z() == this.z;
    }

    @Override
    public double heuristic(PathPos pos)
    {
        final double dx = (double) pos.x() - this.x;
        final double dy = (double) pos.y() - this.y;
        final double dz = (double) pos.z() - this.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
