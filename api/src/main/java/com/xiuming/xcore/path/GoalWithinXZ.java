package com.xiuming.xcore.path;

public final class GoalWithinXZ implements PathGoal
{
    private final int x;
    private final int z;
    private final double range;

    public GoalWithinXZ(int x, int z, double range)
    {
        if (!Double.isFinite(range) || range < 0.0D)
        {
            throw new IllegalArgumentException("range 必须是有限非负数");
        }
        this.x = x;
        this.z = z;
        this.range = range;
    }

    @Override
    public boolean isInGoal(PathPos pos)
    {
        return this.distance(pos) <= this.range;
    }

    @Override
    public double heuristic(PathPos pos)
    {
        return Math.max(0.0D, this.distance(pos) - this.range);
    }

    private double distance(PathPos pos)
    {
        final double dx = (double) pos.x() - this.x;
        final double dz = (double) pos.z() - this.z;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
