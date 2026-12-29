package com.xiuming.xcore.path;

public final class PreciseGoalStandOn implements PreciseGoal
{
    private final int x;
    private final int y;
    private final int z;

    public PreciseGoalStandOn(int x, int y, int z)
    {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public int x() { return this.x; }
    public int y() { return this.y; }
    public int z() { return this.z; }

    @Override
    public boolean reached(MoveState state)
    {
        final double top = (double) this.y + 1.0D;
        return state.onGround()
                && Math.abs(state.y() - top) < 0.02D
                && state.x() >= (double) this.x - 0.05D && state.x() <= (double) this.x + 1.05D
                && state.z() >= (double) this.z - 0.05D && state.z() <= (double) this.z + 1.05D;
    }

    @Override
    public double heuristic(MoveState state)
    {
        final double dx = state.x() - ((double) this.x + 0.5D);
        final double dz = state.z() - ((double) this.z + 0.5D);
        final double top = (double) this.y + 1.0D;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (state.y() < top)
        {
            d += top - state.y();
        }
        else if (state.y() > top + 0.5D)
        {
            d += state.y() - (top + 0.5D);
        }
        return d;
    }

    @Override
    public double[] aimPoint(MoveState state)
    {
        return new double[] {(double) this.x + 0.5D, (double) this.y + 1.0D, (double) this.z + 0.5D};
    }

    @Override
    public String toString()
    {
        return "StandOn[" + this.x + "," + this.y + "," + this.z + "]";
    }
}
