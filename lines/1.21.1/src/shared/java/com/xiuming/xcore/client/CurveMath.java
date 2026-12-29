package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class CurveMath
{
    private CurveMath()
    {
    }

    public static final class Point
    {
        public final float x;
        public final float y;

        public Point(float x, float y)
        {
            this.x = clamp01(x);
            this.y = clamp01(y);
        }
    }

    private static float clamp01(float value)
    {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    public static List<Point> parse(String raw)
    {
        final List<Point> out = new ArrayList<Point>();

        if (raw == null)
        {
            return out;
        }

        for (final String pair : raw.split(";"))
        {
            final int comma = pair.indexOf(',');

            if (comma <= 0)
            {
                continue;
            }

            try
            {
                final float x = Float.parseFloat(pair.substring(0, comma).trim());
                final float y = Float.parseFloat(pair.substring(comma + 1).trim());

                if (!Float.isNaN(x) && !Float.isNaN(y))
                {
                    out.add(new Point(x, y));
                }
            }
            catch (NumberFormatException ignored)
            {

            }
        }

        out.sort(Comparator.comparingDouble(point -> point.x));
        return out;
    }

    public static String format(List<Point> points)
    {
        final StringBuilder out = new StringBuilder();

        for (final Point point : points)
        {
            if (out.length() > 0)
            {
                out.append(';');
            }

            out.append(String.format(java.util.Locale.ROOT, "%.3f,%.3f", Float.valueOf(point.x), Float.valueOf(point.y)));
        }

        return out.toString();
    }

    public static List<float[]> sample(String raw, int perSpan)
    {
        final List<float[]> out = new ArrayList<float[]>();
        final List<Point> pts = parse(raw);

        if (pts.isEmpty())
        {
            return out;
        }

        if (pts.size() == 1)
        {
            out.add(new float[] {pts.get(0).x, pts.get(0).y});
            return out;
        }

        final int seg = Math.max(4, perSpan);

        for (int i = 0; i + 1 < pts.size(); i++)
        {
            final Point p0 = pts.get(Math.max(0, i - 1));
            final Point p1 = pts.get(i);
            final Point p2 = pts.get(i + 1);
            final Point p3 = pts.get(Math.min(pts.size() - 1, i + 2));

            for (int s = 0; s < seg; s++)
            {
                final float t = (float) s / (float) seg;
                final float t2 = t * t;
                final float t3 = t2 * t;
                final float x = 0.5F * ((2.0F * p1.x) + (-p0.x + p2.x) * t
                        + (2.0F * p0.x - 5.0F * p1.x + 4.0F * p2.x - p3.x) * t2
                        + (-p0.x + 3.0F * p1.x - 3.0F * p2.x + p3.x) * t3);
                final float y = 0.5F * ((2.0F * p1.y) + (-p0.y + p2.y) * t
                        + (2.0F * p0.y - 5.0F * p1.y + 4.0F * p2.y - p3.y) * t2
                        + (-p0.y + 3.0F * p1.y - 3.0F * p2.y + p3.y) * t3);
                out.add(new float[] {clamp01(x), clamp01(y)});
            }
        }

        final Point last = pts.get(pts.size() - 1);
        out.add(new float[] {last.x, last.y});
        return out;
    }
}
