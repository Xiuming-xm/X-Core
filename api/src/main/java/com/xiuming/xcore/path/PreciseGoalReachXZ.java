package com.xiuming.xcore.path;

public final class PreciseGoalReachXZ implements PreciseGoal
{

    private static final double WATER_DISTANCE_SCALE = 2.5D;

    private final double x;
    private final double z;
    private final double range;

    public PreciseGoalReachXZ(double x, double z, double range)
    {
        this.x = x;
        this.z = z;
        this.range = Math.max(0.0D, range);
    }

    public double x() { return this.x; }
    public double z() { return this.z; }
    public double range() { return this.range; }

    @Override
    public boolean reached(MoveState state)
    {
        final double dx = state.x() - this.x;
        final double dz = state.z() - this.z;
        return dx * dx + dz * dz <= this.range * this.range;
    }

    @Override
    public double heuristic(MoveState state)
    {
        final double dx = state.x() - this.x;
        final double dz = state.z() - this.z;
        final double horizontal = Math.max(0.0D, Math.sqrt(dx * dx + dz * dz) - this.range);
        return state.inWater() ? horizontal * WATER_DISTANCE_SCALE : horizontal;
    }

    @Override
    public double[] aimPoint(MoveState state)
    {
        final double dx = this.x - state.x();
        final double dz = this.z - state.z();
        final double distance = Math.hypot(dx, dz);
        if (distance <= 1.0E-6D || distance <= this.range)
        {
            return new double[] {this.x, state.y(), this.z};
        }
        final double toBoundary = Math.max(0.0D, distance - this.range);
        final double scale = toBoundary / distance;
        return new double[] {state.x() + dx * scale, state.y(), state.z() + dz * scale};
    }
}
