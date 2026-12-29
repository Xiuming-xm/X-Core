package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class PathRoute
{
    public static final PathRoute EMPTY = new PathRoute(Collections.<Point>emptyList());

    private final List<Point> points;

    private PathRoute(List<Point> points)
    {
        this.points = Collections.unmodifiableList(points);
    }

    public List<Point> points()
    {
        return this.points;
    }

    public boolean isEmpty()
    {
        return this.points.isEmpty();
    }

    public int size()
    {
        return this.points.size();
    }

    public static Builder builder()
    {
        return new Builder();
    }

    public static final class Point
    {
        private final double x;
        private final double y;
        private final double z;

        public Point(double x, double y, double z)
        {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public double x() { return this.x; }

        public double y() { return this.y; }

        public double z() { return this.z; }
    }

    public static final class Builder
    {
        private final List<Point> points = new ArrayList<Point>();

        public Builder add(double x, double y, double z)
        {
            this.points.add(new Point(x, y, z));
            return this;
        }

        public PathRoute build()
        {
            if (this.points.isEmpty())
            {
                return EMPTY;
            }
            return new PathRoute(new ArrayList<Point>(this.points));
        }
    }
}
