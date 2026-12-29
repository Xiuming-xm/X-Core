package com.xiuming.xcore.client;

import com.xiuming.xcore.path.PathRoute;

public final class PathRouteBridge
{
    private PathRouteBridge()
    {
    }

    public static void show(PathRoute route, int color)
    {
        PathRouteOverlay.show(route, color);
    }

    public static void clear()
    {
        PathRouteOverlay.clear();
    }
}
