package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.List;

public final class PathSmoother
{
    private static final double HALF_WIDTH = 0.3D;
    private static final int FOOT_HEAD = 2;

    private PathSmoother()
    {
    }

    public static List<PathPos> simplify(PathWorld world, List<PathPos> nodes)
    {
        if (world == null || nodes == null || nodes.size() <= 2)
        {
            return nodes == null ? new ArrayList<PathPos>() : new ArrayList<PathPos>(nodes);
        }

        final List<PathPos> out = new ArrayList<PathPos>();
        int i = 0;
        out.add(nodes.get(i));
        while (i < nodes.size() - 1)
        {
            int best = i + 1;
            for (int j = nodes.size() - 1; j > i + 1; j--)
            {
                if (canWalkStraight(world, nodes.get(i), nodes.get(j)))
                {
                    best = j;
                    break;
                }
            }
            out.add(nodes.get(best));
            i = best;
        }
        return out;
    }

    public static boolean canWalkStraight(PathWorld world, PathPos from, PathPos to)
    {
        if (from == null || to == null)
        {
            return false;
        }
        if (from.equals(to))
        {
            return true;
        }
        if (from.y() != to.y())
        {
            return false;
        }

        final double x0 = (double) from.x() + 0.5D;
        final double z0 = (double) from.z() + 0.5D;
        final double x1 = (double) to.x() + 0.5D;
        final double z1 = (double) to.z() + 0.5D;
        final double dist = Math.sqrt((x1 - x0) * (x1 - x0) + (z1 - z0) * (z1 - z0));
        final int steps = Math.max(1, (int) Math.ceil(dist * 5.0D));
        final int footY = from.y();

        for (int k = 0; k <= steps; k++)
        {
            final double t = (double) k / (double) steps;
            final double x = x0 + (x1 - x0) * t;
            final double z = z0 + (z1 - z0) * t;
            final int minX = (int) Math.floor(x - HALF_WIDTH);
            final int maxX = (int) Math.floor(x + HALF_WIDTH);
            final int minZ = (int) Math.floor(z - HALF_WIDTH);
            final int maxZ = (int) Math.floor(z + HALF_WIDTH);
            boolean supported = false;
            for (int cx = minX; cx <= maxX; cx++)
            {
                for (int cz = minZ; cz <= maxZ; cz++)
                {
                    if (!world.isLoaded(cx >> 4, cz >> 4))
                    {
                        return false;
                    }
                    for (int dy = 0; dy < FOOT_HEAD; dy++)
                    {
                        if (!world.isPassable(cx, footY + dy, cz))
                        {
                            return false;
                        }
                    }
                    if (world.isStandSurface(cx, footY - 1, cz))
                    {
                        supported = true;
                    }
                }
            }
            if (!supported)
            {
                return false;
            }
        }
        return true;
    }
}
