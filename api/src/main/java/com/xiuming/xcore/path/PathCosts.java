package com.xiuming.xcore.path;

public final class PathCosts
{
    public static final double WALK = 20.0D / 4.317D;
    public static final double JUMP = 4.0D;
    public static final double FALL_PER_BLOCK = 1.0D;
    public static final double FLY = 20.0D / 10.92D;
    public static final double DIAGONAL_MULTIPLIER = Math.sqrt(2.0D);
    public static final double WATER_EXTRA = 2.0D;

    private PathCosts()
    {
    }
}
