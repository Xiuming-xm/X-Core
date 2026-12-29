package com.xiuming.xcore.path;

public final class AngleUtil
{
    private AngleUtil()
    {
    }

    public static float wrapDegrees(float degrees)
    {
        float wrapped = degrees % 360.0F;
        if (wrapped >= 180.0F)
        {
            wrapped -= 360.0F;
        }
        else if (wrapped < -180.0F)
        {
            wrapped += 360.0F;
        }
        return wrapped;
    }

    public static double wrapDegrees(double degrees)
    {
        double wrapped = degrees % 360.0D;
        if (wrapped >= 180.0D)
        {
            wrapped -= 360.0D;
        }
        else if (wrapped < -180.0D)
        {
            wrapped += 360.0D;
        }
        return wrapped;
    }

    public static float angleDelta(float a, float b)
    {
        return Math.abs(wrapDegrees(a - b));
    }

    public static float alignToNearestTurn(float reference, float target)
    {
        return reference + (float) wrapDegrees((double) target - (double) reference);
    }
}
