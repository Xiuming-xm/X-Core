package com.xiuming.xcore.path;

public final class GoalXZ implements PathGoal
{
    private final int x;
    private final int z;

    public GoalXZ(int x, int z)
    {
        this.x = x;
        this.z = z;
    }

    @Override
    public boolean isInGoal(PathPos pos)
    {
        return pos.x() == this.x && pos.z() == this.z;
    }

    @Override
    public double heuristic(PathPos pos)
    {
        final double dx = (double) pos.x() - this.x;
        final double dz = (double) pos.z() - this.z;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
