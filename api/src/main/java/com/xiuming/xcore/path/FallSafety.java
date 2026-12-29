package com.xiuming.xcore.path;

public final class FallSafety
{

    private static final float EPSILON = 0.01F;

    private FallSafety()
    {
    }

    public static boolean isSafeStep(MoveState next, double maxFall)
    {
        if (next == null)
        {
            return false;
        }
        if (Double.isInfinite(maxFall) || maxFall >= 1000.0D || next.inWater())
        {
            return true;
        }
        final float fd = next.fallDistance();
        final float limit = (float) maxFall + EPSILON;
        if (next.onGround())
        {

            return Math.max(fd, next.landingFallDistance()) <= limit;
        }
        if (next.onClimbable())
        {
            return fd <= limit;
        }

        return fd <= limit + 4.0F;
    }

    public static boolean isSafeLanding(MoveState state, double maxFall)
    {
        if (state == null)
        {
            return false;
        }
        if (state.inWater())
        {
            return true;
        }
        if (state.inLava() || Double.isNaN(state.fallDistance()))
        {
            return false;
        }
        if (Double.isInfinite(maxFall) || maxFall >= 1000.0D)
        {
            return true;
        }
        return Math.max(state.fallDistance(), state.landingFallDistance()) <= (float) maxFall + EPSILON;
    }

    public static double normalizeMaxFall(double value)
    {
        if (Double.isInfinite(value) && value > 0.0D)
        {
            return value;
        }
        return value > 0.0D && Double.isFinite(value) ? value : 3.0D;
    }
}
