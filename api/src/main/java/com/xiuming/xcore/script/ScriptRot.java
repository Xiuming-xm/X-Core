package com.xiuming.xcore.script;

public final class ScriptRot
{

    public static final String[] HORIZONTAL = {"north", "east", "south", "west"};

    private ScriptRot()
    {
    }

    public static int steps(String facing)
    {
        if (facing == null)
        {
            return 0;
        }

        final String f = facing.trim().toLowerCase(java.util.Locale.ROOT);

        if ("east".equals(f) || "x".equals(f))
        {
            return 1;
        }

        if ("south".equals(f))
        {
            return 2;
        }

        if ("west".equals(f))
        {
            return 3;
        }

        return 0;
    }

    public static boolean isVerticalFace(String face)
    {
        if (face == null)
        {
            return false;
        }

        final String f = face.trim().toLowerCase(java.util.Locale.ROOT);
        return "up".equals(f) || "down".equals(f);
    }

    public static String rotateFace(String face, int steps)
    {
        if (face == null)
        {
            return "north";
        }

        final String f = face.trim().toLowerCase(java.util.Locale.ROOT);

        if (isVerticalFace(f))
        {
            return f;
        }

        final int index = "north".equals(f) ? 0 : "east".equals(f) ? 1 : "south".equals(f) ? 2 : "west".equals(f) ? 3 : -1;

        if (index < 0)
        {
            return f;
        }

        return HORIZONTAL[((index + steps) % 4 + 4) % 4];
    }

    public static double[] rotatePoint(double x, double y, double z, int steps)
    {
        double px = x;
        double pz = z;

        for (int i = 0; i < ((steps % 4) + 4) % 4; i++)
        {
            final double nx = 1.0D - pz;
            final double nz = px;
            px = nx;
            pz = nz;
        }

        return new double[] {px, y, pz};
    }

    public static String toStandardFace(String worldFace, String recordedFacing)
    {
        return rotateFace(worldFace, (4 - steps(recordedFacing)) % 4);
    }

    public static double[] toStandardPoint(double x, double y, double z, String recordedFacing)
    {
        return rotatePoint(x, y, z, (4 - steps(recordedFacing)) % 4);
    }

    public static String toWorldFace(String standardFace, String currentFacing)
    {
        return rotateFace(standardFace, steps(currentFacing));
    }

    public static double[] toWorldPoint(double x, double y, double z, String currentFacing)
    {
        return rotatePoint(x, y, z, steps(currentFacing));
    }
}
