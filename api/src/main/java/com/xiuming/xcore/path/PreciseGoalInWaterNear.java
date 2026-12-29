package com.xiuming.xcore.path;

public final class PreciseGoalInWaterNear implements PreciseGoal
{

    private static final double VERTICAL_DISTANCE_SCALE = 5.0D;

    private final double x;
    private final double y;
    private final double z;
    private final double range;
    private final double rangeSqr;

    public PreciseGoalInWaterNear(double x, double y, double z, double range)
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
        if (!state.inWater())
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

        final double horizontal = Math.max(0.0D, Math.sqrt(dx * dx + dz * dz) - this.range);
        final double vertical = Math.max(0.0D, Math.abs(dy) - this.range);
        return horizontal + VERTICAL_DISTANCE_SCALE * vertical;
    }

    @Override
    public double[] aimPoint(MoveState state)
    {
        return new double[] {this.x, this.y, this.z};
    }
}
