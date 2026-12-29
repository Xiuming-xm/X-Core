package com.xiuming.xcore.path;

public final class GoalNear implements PathGoal
{
    private final int x;
    private final int y;
    private final int z;
    private final double range;
    private final double rangeSq;

    public GoalNear(int x, int y, int z, double range)
    {
        this.x = x;
        this.y = y;
        this.z = z;
        this.range = Math.max(0.0D, range);
        this.rangeSq = this.range * this.range;
    }

    @Override
    public boolean isInGoal(PathPos pos)
    {
        final double dx = (double) pos.x() - this.x;
        final double dy = (double) pos.y() - this.y;
        final double dz = (double) pos.z() - this.z;
        return dx * dx + dy * dy + dz * dz <= this.rangeSq;
    }

    @Override
    public double heuristic(PathPos pos)
    {
        final double dx = (double) pos.x() - this.x;
        final double dy = (double) pos.y() - this.y;
        final double dz = (double) pos.z() - this.z;
        return Math.max(0.0D, Math.sqrt(dx * dx + dy * dy + dz * dz) - this.range);
    }
}
