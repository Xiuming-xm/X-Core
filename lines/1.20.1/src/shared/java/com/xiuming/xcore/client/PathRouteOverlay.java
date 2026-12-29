package com.xiuming.xcore.client;

import java.util.List;

import com.xiuming.xcore.highlight.HighlightSpec;
import com.xiuming.xcore.path.PathRoute;

public final class PathRouteOverlay
{
    private static final String SCOPE = "xcore.path.route";
    private static final double Y_OFFSET = 0.5D;
    private static final int MAX_SEGMENTS = 320;

    private static PathRoute route = PathRoute.EMPTY;
    private static int color = 0xFF4C9AFF;
    private static int lastSegments;

    private PathRouteOverlay()
    {
    }

    public static void show(PathRoute value, int argb)
    {
        route = value == null ? PathRoute.EMPTY : value;
        color = argb;
    }

    public static void clear()
    {
        route = PathRoute.EMPTY;
        lastSegments = 0;
        Highlights.INSTANCE.clearScope(SCOPE);
    }

    public static int pointCount()
    {
        return route == null ? 0 : route.size();
    }

    public static PathRoute currentRoute()
    {
        return route == null ? PathRoute.EMPTY : route;
    }

    public static int lastSegments()
    {
        return lastSegments;
    }

    public static void tick()
    {
        Highlights.INSTANCE.clearScope(SCOPE);
        final PathRoute current = route;
        if (current == null || current.size() < 2)
        {
            lastSegments = 0;
            return;
        }

        final List<PathRoute.Point> points = current.points();
        int segments = 0;
        final int count = points.size() - 1;
        final int stride = Math.max(1, (count + MAX_SEGMENTS - 1) / MAX_SEGMENTS);
        for (int i = stride; i < points.size(); i += stride)
        {
            submit(points.get(i - stride), points.get(i));
            segments++;
        }
        final int last = points.size() - 1;
        if ((last % stride) != 0)
        {
            submit(points.get(last - (last % stride)), points.get(last));
            segments++;
        }
        lastSegments = segments;
    }

    private static void submit(PathRoute.Point from, PathRoute.Point to)
    {
        final double dx = to.x() - from.x();
        final double dy = to.y() - from.y();
        final double dz = to.z() - from.z();
        if (dx * dx + dy * dy + dz * dz < 1.0E-6D)
        {
            return;
        }
        Highlights.INSTANCE.submit(HighlightSpec.segment(from.x(), from.y() + Y_OFFSET, from.z(),
                to.x(), to.y() + Y_OFFSET, to.z())
                .scope(SCOPE).color(color).lineWidth(4.0F).throughWalls(true)
                .lineOpacity(0.9F).depthWrite(false).pulse(0.0F).build());
    }
}
