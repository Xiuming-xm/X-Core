package com.xiuming.xcore.path;

public final class PreciseGoalStandingNear implements PreciseGoal
{
    private final double x;
    private final double y;
    private final double z;
    private final double range;
    private final double rangeSqr;

    public PreciseGoalStandingNear(double x, double y, double z, double range)
    {
        this.x = x;
        this.y = y;
        this.z = z;
        this.range = Math.max(0.0D, range);
        this.rangeSqr = this.range * this.range;
    }

    public double x() { return this.x; }
    public double y() { return this.y; }
    public double z() { return this.z; }
    public double range() { return this.range; }

    @Override
    public boolean reached(MoveState state)
    {
        if (!state.onGround())
        {
            return false;
        }

        final double dx = state.x() - this.x;
        final double dy = state.y() - this.y;
        final double dz = state.z() - this.z;
        return dx * dx + dy * dy + dz * dz <= this.rangeSqr;
    }

    @Override
    public double heuristic(MoveState state)
    {
        final double dx = state.x() - this.x;
        final double dy = state.y() - this.y;
        final double dz = state.z() - this.z;
        final double d = Math.sqrt(dx * dx + dy * dy + dz * dz) - this.range;
        return Math.max(0.0D, d);
    }

    @Override
    public double[] aimPoint(MoveState state)
    {
        return new double[] {this.x, this.y, this.z};
    }
}
