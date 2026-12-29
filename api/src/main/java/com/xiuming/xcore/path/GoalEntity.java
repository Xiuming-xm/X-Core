package com.xiuming.xcore.path;

public final class GoalEntity implements PathGoal
{
    private final PathTarget target;
    private final double range;
    private final double rangeSq;

    public GoalEntity(PathTarget target, double range)
    {
        if (target == null)
        {
            throw new IllegalArgumentException("target 不能为 null");
        }

        this.target = target;
        this.range = Math.max(0.0D, range);
        this.rangeSq = this.range * this.range;
    }

    @Override
    public boolean isInGoal(PathPos pos)
    {
        final PathPos current = this.target.current();

        if (current == null)
        {
            return false;
        }

        final double dx = (double) pos.x() - current.x();
        final double dy = (double) pos.y() - current.y();
        final double dz = (double) pos.z() - current.z();
        return dx * dx + dy * dy + dz * dz <= this.rangeSq;
    }

    @Override
    public double heuristic(PathPos pos)
    {
        final PathPos current = this.target.current();

        if (current == null)
        {
            return Double.POSITIVE_INFINITY;
        }

        final double dx = (double) pos.x() - current.x();
        final double dy = (double) pos.y() - current.y();
        final double dz = (double) pos.z() - current.z();
        return Math.max(0.0D, Math.sqrt(dx * dx + dy * dy + dz * dz) - this.range);
    }
}
