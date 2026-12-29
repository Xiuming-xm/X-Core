package com.xiuming.xcore.client;

import com.xiuming.xcore.highlight.HighlightFace;

public final class HighlightGeometry
{

    public interface Emitter
    {
        void quad(double x0, double y0, double z0, double x1, double y1, double z1,
                double x2, double y2, double z2, double x3, double y3, double z3,
                float r, float g, float b, float a);
    }

    private HighlightGeometry()
    {
    }

    public static void boxFrame(Emitter out, double x0, double y0, double z0, double x1, double y1, double z1,
            double bandWidth, float r, float g, float b, float a)
    {
        final double t = clampBand(bandWidth, x1 - x0, y1 - y0, z1 - z0);

        ringY(out, x0, y0, z0, x1, z1, t, false, r, g, b, a);
        ringY(out, x0, y1, z0, x1, z1, t, true, r, g, b, a);

        ringZ(out, x0, y0, z0, x1, y1, t, false, r, g, b, a);
        ringZ(out, x0, y0, z1, x1, y1, t, true, r, g, b, a);

        ringX(out, x0, y0, z0, y1, z1, t, false, r, g, b, a);
        ringX(out, x1, y0, z0, y1, z1, t, true, r, g, b, a);
    }

    public static void faceFrame(Emitter out, HighlightFace face,
            double x0, double y0, double z0, double x1, double y1, double z1,
            double bandWidth, float r, float g, float b, float a)
    {
        final double t = clampBand(bandWidth, x1 - x0, y1 - y0, z1 - z0);
        switch (face)
        {
            case DOWN:
                ringY(out, x0, y0, z0, x1, z1, t, false, r, g, b, a);
                break;
            case UP:
                ringY(out, x0, y1, z0, x1, z1, t, true, r, g, b, a);
                break;
            case NORTH:
                ringZ(out, x0, y0, z0, x1, y1, t, false, r, g, b, a);
                break;
            case SOUTH:
                ringZ(out, x0, y0, z1, x1, y1, t, true, r, g, b, a);
                break;
            case WEST:
                ringX(out, x0, y0, z0, y1, z1, t, false, r, g, b, a);
                break;
            case EAST:
                ringX(out, x1, y0, z0, y1, z1, t, true, r, g, b, a);
                break;
            default:
                break;
        }
    }

    private static double clampBand(double bandWidth, double sx, double sy, double sz)
    {
        final double minDim = Math.max(0.001D, Math.min(sx, Math.min(sy, sz)));
        return Math.max(0.0008D, Math.min(bandWidth, minDim * 0.45D));
    }

    private static void ringY(Emitter out, double x0, double y, double z0, double x1, double z1,
            double t, boolean top, float r, float g, float b, float a)
    {
        final double tX = Math.min(t, (x1 - x0) * 0.45D);
        final double tZ = Math.min(t, (z1 - z0) * 0.45D);

        out.quad(x0, y, z0, x1, y, z0, x1 - tX, y, z0 + tZ, x0 + tX, y, z0 + tZ, r, g, b, a);

        out.quad(x1, y, z0, x1, y, z1, x1 - tX, y, z1 - tZ, x1 - tX, y, z0 + tZ, r, g, b, a);

        out.quad(x1, y, z1, x0, y, z1, x0 + tX, y, z1 - tZ, x1 - tX, y, z1 - tZ, r, g, b, a);

        out.quad(x0, y, z1, x0, y, z0, x0 + tX, y, z0 + tZ, x0 + tX, y, z1 - tZ, r, g, b, a);
    }

    private static void ringZ(Emitter out, double x0, double y0, double z, double x1, double y1,
            double t, boolean south, float r, float g, float b, float a)
    {
        final double tX = Math.min(t, (x1 - x0) * 0.45D);
        final double tY = Math.min(t, (y1 - y0) * 0.45D);
        out.quad(x0, y0, z, x1, y0, z, x1 - tX, y0 + tY, z, x0 + tX, y0 + tY, z, r, g, b, a);
        out.quad(x1, y0, z, x1, y1, z, x1 - tX, y1 - tY, z, x1 - tX, y0 + tY, z, r, g, b, a);
        out.quad(x1, y1, z, x0, y1, z, x0 + tX, y1 - tY, z, x1 - tX, y1 - tY, z, r, g, b, a);
        out.quad(x0, y1, z, x0, y0, z, x0 + tX, y0 + tY, z, x0 + tX, y1 - tY, z, r, g, b, a);
    }

    private static void ringX(Emitter out, double x, double y0, double z0, double y1, double z1,
            double t, boolean east, float r, float g, float b, float a)
    {
        final double tY = Math.min(t, (y1 - y0) * 0.45D);
        final double tZ = Math.min(t, (z1 - z0) * 0.45D);
        out.quad(x, y0, z0, x, y0, z1, x, y0 + tY, z1 - tZ, x, y0 + tY, z0 + tZ, r, g, b, a);
        out.quad(x, y0, z1, x, y1, z1, x, y1 - tY, z1 - tZ, x, y0 + tY, z1 - tZ, r, g, b, a);
        out.quad(x, y1, z1, x, y1, z0, x, y1 - tY, z0 + tZ, x, y1 - tY, z1 - tZ, r, g, b, a);
        out.quad(x, y1, z0, x, y0, z0, x, y0 + tY, z0 + tZ, x, y1 - tY, z0 + tZ, r, g, b, a);
    }

    public static void prism(Emitter out, double ax, double ay, double az, double bx, double by, double bz,
            double halfSide, float r, float g, float b, float a)
    {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        final double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-5D)
        {
            return;
        }
        dx /= len; dy /= len; dz /= len;
        ax -= dx * halfSide; ay -= dy * halfSide; az -= dz * halfSide;
        bx += dx * halfSide; by += dy * halfSide; bz += dz * halfSide;

        double ux = 0.0D, uy = 1.0D, uz = 0.0D;
        if (Math.abs(dy) > 0.99D)
        {
            ux = 1.0D; uy = 0.0D;
        }
        double sx = dy * uz - dz * uy;
        double sy = dz * ux - dx * uz;
        double sz = dx * uy - dy * ux;
        final double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
        sx /= sl; sy /= sl; sz /= sl;
        double tx = sy * dz - sz * dy;
        double ty = sz * dx - sx * dz;
        double tz = sx * dy - sy * dx;
        final double tl = Math.sqrt(tx * tx + ty * ty + tz * tz);
        tx /= tl; ty /= tl; tz /= tl;

        final double hs = halfSide * 0.5D;

        final double[] cx = {sx * hs + tx * hs, -sx * hs + tx * hs, -sx * hs - tx * hs, sx * hs - tx * hs};
        final double[] cy = {sy * hs + ty * hs, -sy * hs + ty * hs, -sy * hs - ty * hs, sy * hs - ty * hs};
        final double[] cz = {sz * hs + tz * hs, -sz * hs + tz * hs, -sz * hs - tz * hs, sz * hs - tz * hs};
        for (int i = 0; i < 4; i++)
        {
            final int j = (i + 1) & 3;
            out.quad(ax + cx[i], ay + cy[i], az + cz[i],
                    bx + cx[i], by + cy[i], bz + cz[i],
                    bx + cx[j], by + cy[j], bz + cz[j],
                    ax + cx[j], ay + cy[j], az + cz[j], r, g, b, a);
        }
        out.quad(ax + cx[0], ay + cy[0], az + cz[0], ax + cx[3], ay + cy[3], az + cz[3],
                ax + cx[2], ay + cy[2], az + cz[2], ax + cx[1], ay + cy[1], az + cz[1], r, g, b, a);
        out.quad(bx + cx[0], by + cy[0], bz + cz[0], bx + cx[1], by + cy[1], bz + cz[1],
                bx + cx[2], by + cy[2], bz + cz[2], bx + cx[3], by + cy[3], bz + cz[3], r, g, b, a);
    }
}
