package com.xiuming.xcore.highlight;

import java.util.ArrayList;
import java.util.List;

public final class HighlightShapes
{
    private HighlightShapes()
    {
    }

    public static List<double[]> offset(List<double[]> localBoxes, double x, double y, double z)
    {
        final List<double[]> out = new ArrayList<double[]>();
        if (localBoxes == null)
        {
            return out;
        }
        for (final double[] b : localBoxes)
        {
            if (b != null && b.length >= 6)
            {
                out.add(new double[] {b[0] + x, b[1] + y, b[2] + z, b[3], b[4], b[5]});
            }
        }
        return out;
    }

    public static List<double[]> mergeBoxes(List<double[]> boxes)
    {
        final List<double[]> list = new ArrayList<double[]>();
        if (boxes == null)
        {
            return list;
        }
        for (final double[] b : boxes)
        {
            if (b != null && b.length >= 6 && b[3] > 1.0E-5D && b[4] > 1.0E-5D && b[5] > 1.0E-5D
                    && !containsExact(list, b))
            {
                list.add(new double[] {b[0], b[1], b[2], b[3], b[4], b[5]});
            }
        }
        boolean merged = true;
        while (merged)
        {
            merged = false;
            outer:
            for (int i = 0; i < list.size(); i++)
            {
                for (int j = i + 1; j < list.size(); j++)
                {
                    final double[] m = tryMerge(list.get(i), list.get(j));
                    if (m != null)
                    {
                        list.set(i, m);
                        list.remove(j);
                        merged = true;
                        break outer;
                    }
                }
            }
        }
        return list;
    }

    private static boolean containsExact(List<double[]> list, double[] b)
    {
        for (final double[] o : list)
        {
            if (near(o[0], b[0]) && near(o[1], b[1]) && near(o[2], b[2])
                    && near(o[3], b[3]) && near(o[4], b[4]) && near(o[5], b[5]))
            {
                return true;
            }
        }
        return false;
    }

    private static boolean near(double a, double b)
    {
        return Math.abs(a - b) < 1.0E-5D;
    }

    private static boolean overlapOrTouch(double a0, double aSize, double b0, double bSize)
    {
        return Math.max(a0, b0) <= Math.min(a0 + aSize, b0 + bSize) + 1.0E-5D;
    }

    private static double[] tryMerge(double[] a, double[] b)
    {
        if (near(a[1], b[1]) && near(a[4], b[4]) && near(a[2], b[2]) && near(a[5], b[5])
                && overlapOrTouch(a[0], a[3], b[0], b[3]))
        {
            final double minX = Math.min(a[0], b[0]);
            final double maxX = Math.max(a[0] + a[3], b[0] + b[3]);
            return new double[] {minX, a[1], a[2], maxX - minX, a[4], a[5]};
        }
        if (near(a[0], b[0]) && near(a[3], b[3]) && near(a[2], b[2]) && near(a[5], b[5])
                && overlapOrTouch(a[1], a[4], b[1], b[4]))
        {
            final double minY = Math.min(a[1], b[1]);
            final double maxY = Math.max(a[1] + a[4], b[1] + b[4]);
            return new double[] {a[0], minY, a[2], a[3], maxY - minY, a[5]};
        }
        if (near(a[0], b[0]) && near(a[3], b[3]) && near(a[1], b[1]) && near(a[4], b[4])
                && overlapOrTouch(a[2], a[5], b[2], b[5]))
        {
            final double minZ = Math.min(a[2], b[2]);
            final double maxZ = Math.max(a[2] + a[5], b[2] + b[5]);
            return new double[] {a[0], a[1], minZ, a[3], a[4], maxZ - minZ};
        }
        return null;
    }
}
