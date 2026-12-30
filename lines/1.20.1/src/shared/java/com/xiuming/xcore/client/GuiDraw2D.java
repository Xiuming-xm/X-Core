package com.xiuming.xcore.client;

import java.util.List;

import com.xiuming.xcore.client.sdf.SdfRectRenderer;
import com.xiuming.xcore.gui.Draw2D;
import net.minecraft.client.gui.GuiGraphics;

public final class GuiDraw2D implements Draw2D
{
    private final GuiGraphics graphics;
    private float offsetX;
    private float offsetY;
    private float scale = 1.0F;
    private float savedX;
    private float savedY;
    private float savedScale = 1.0F;
    private int clipDepth;
    private int holeColor;

    public GuiDraw2D(GuiGraphics graphics)
    {
        this.graphics = graphics;
    }

    private float fx(float x)
    {
        return x * this.scale + this.offsetX;
    }

    private float fy(float y)
    {
        return y * this.scale + this.offsetY;
    }

    private static int alpha(int argb, float coverage)
    {
        final int a = (argb >>> 24) & 0xFF;
        final int na = Math.max(0, Math.min(255, Math.round(a * Math.max(0.0F, Math.min(1.0F, coverage)))));
        return (na << 24) | (argb & 0x00FFFFFF);
    }

    private void span(int y, float x0, float x1, int argb)
    {
        if (x1 <= x0 || ((argb >>> 24) & 0xFF) == 0)
        {
            return;
        }

        final int i0 = (int) Math.floor(x0);
        final int i1 = (int) Math.ceil(x1);

        if (i1 - i0 <= 0)
        {
            return;
        }

        if (i1 - i0 == 1)
        {
            this.graphics.fill(i0, y, i0 + 1, y + 1, alpha(argb, x1 - x0));
            return;
        }

        final float lead = (i0 + 1) - x0;
        this.graphics.fill(i0, y, i0 + 1, y + 1, lead >= 0.995F ? argb : alpha(argb, lead));
        this.graphics.fill(i0 + 1, y, i1 - 1, y + 1, argb);
        final float trail = x1 - (i1 - 1);
        this.graphics.fill(i1 - 1, y, i1, y + 1, trail >= 0.995F ? argb : alpha(argb, trail));
    }

    @Override
    public void rect(float x, float y, float width, float height, int argb)
    {
        this.roundedRect(x, y, width, height, 0.0F, argb);
    }

    @Override
    public void roundedRect(float x, float y, float width, float height, float radius, int argb)
    {
        if (width <= 0.0F || height <= 0.0F)
        {
            return;
        }

        final float left = this.fx(x);
        final float right = this.fx(x + width);
        final float top = this.fy(y);
        final float bottom = this.fy(y + height);
        final float r = Math.max(0.0F, Math.min(radius * this.scale, Math.min(right - left, bottom - top) / 2.0F));
        if (SdfRectRenderer.available())
        {
            SdfRectRenderer.rect(this.graphics, left, top, right, bottom, r, 0.0F, argb, SdfRectRenderer.PRIM_RECT);
            return;
        }

        final int rowA = (int) Math.floor(top);
        final int rowB = (int) Math.ceil(bottom);

        for (int row = rowA; row < rowB; row++)
        {
            final float centerY = row + 0.5F;
            float inset = 0.0F;

            if (r > 0.0F)
            {
                final float dy;

                if (centerY < top + r)
                {
                    dy = (top + r) - centerY;
                }
                else if (centerY > bottom - r)
                {
                    dy = centerY - (bottom - r);
                }
                else
                {
                    dy = 0.0F;
                }

                if (dy > 0.0F)
                {
                    if (dy >= r)
                    {
                        continue;
                    }

                    inset = r - (float) Math.sqrt(r * r - dy * dy);
                }
            }

            this.span(row, left + inset, right - inset, argb);
        }
    }

    @Override
    public void circle(float centerX, float centerY, float radius, int argb)
    {
        if (SdfRectRenderer.available())
        {
            SdfRectRenderer.circle(this.graphics, this.fx(centerX), this.fy(centerY), radius * this.scale, 0.0F, argb);
            return;
        }

        this.roundedRect(centerX - radius, centerY - radius, radius * 2.0F, radius * 2.0F, radius, argb);
    }

    public void circle(float centerX, float centerY, float radius, float thickness, int argb)
    {
        if (thickness <= 0.0F)
        {
            this.circle(centerX, centerY, radius, argb);
            return;
        }

        if (SdfRectRenderer.available())
        {
            SdfRectRenderer.circle(this.graphics, this.fx(centerX), this.fy(centerY), radius * this.scale,
                    thickness * this.scale, argb);
            return;
        }

        final int segments = 20;
        float px = centerX + radius + thickness / 2.0F;
        float py = centerY;

        for (int i = 1; i <= segments; i++)
        {
            final double a = Math.PI * 2.0D * i / segments;
            final float nx = centerX + (float) Math.cos(a) * (radius + thickness / 2.0F);
            final float ny = centerY + (float) Math.sin(a) * (radius + thickness / 2.0F);
            this.line(px, py, nx, ny, thickness, argb);
            px = nx;
            py = ny;
        }
    }

    public void triangleDown(float centerX, float centerY, float width, float height, int argb)
    {
        if (SdfRectRenderer.available())
        {
            SdfRectRenderer.triangleDown(this.graphics, this.fx(centerX), this.fy(centerY), width * this.scale,
                    height * this.scale, argb);
            return;
        }

        this.triangle(centerX - width / 2.0F, centerY - height / 2.0F, centerX + width / 2.0F,
                centerY - height / 2.0F, centerX, centerY + height / 2.0F, argb);
    }

    public void triangleUp(float centerX, float centerY, float width, float height, int argb)
    {
        this.triangle(centerX - width / 2.0F, centerY + height / 2.0F, centerX + width / 2.0F,
                centerY + height / 2.0F, centerX, centerY - height / 2.0F, argb);
    }

    public void triangleRight(float centerX, float centerY, float width, float height, int argb)
    {
        if (SdfRectRenderer.available())
        {
            SdfRectRenderer.triangleRight(this.graphics, this.fx(centerX), this.fy(centerY), width * this.scale,
                    height * this.scale, argb);
            return;
        }

        this.triangle(centerX - width / 2.0F, centerY - height / 2.0F, centerX - width / 2.0F,
                centerY + height / 2.0F, centerX + width / 2.0F, centerY, argb);
    }

    @Override
    public void triangle(float x0, float y0, float x1, float y1, float x2, float y2, int argb)
    {
        final float ax = this.fx(x0);
        final float ay = this.fy(y0);
        final float bx = this.fx(x1);
        final float by = this.fy(y1);
        final float cx = this.fx(x2);
        final float cy = this.fy(y2);
        final float[] xs = {ax, bx, cx};
        final float[] ys = {ay, by, cy};
        final int rowA = (int) Math.floor(Math.min(ay, Math.min(by, cy)));
        final int rowB = (int) Math.ceil(Math.max(ay, Math.max(by, cy)));

        for (int row = rowA; row < rowB; row++)
        {
            final float sy = row + 0.5F;
            float lo = Float.MAX_VALUE;
            float hi = -Float.MAX_VALUE;

            for (int i = 0; i < 3; i++)
            {
                final int j = (i + 1) % 3;

                if (ys[i] == ys[j])
                {
                    continue;
                }

                if (sy >= Math.min(ys[i], ys[j]) && sy <= Math.max(ys[i], ys[j]))
                {
                    final float t = (sy - ys[i]) / (ys[j] - ys[i]);
                    final float crossX = xs[i] + t * (xs[j] - xs[i]);
                    lo = Math.min(lo, crossX);
                    hi = Math.max(hi, crossX);
                }
            }

            if (lo <= hi)
            {
                this.span(row, lo, hi, argb);
            }
        }
    }

    @Override
    public void roundedOutline(float x, float y, float width, float height, float radius, float lineWidth, int argb)
    {
        final float w = Math.max(1.0F, lineWidth);
        final float left = this.fx(x);
        final float right = this.fx(x + width);
        final float top = this.fy(y);
        final float bottom = this.fy(y + height);

        if (SdfRectRenderer.available())
        {
            final float r = Math.max(0.0F, Math.min(radius * this.scale, Math.min(right - left, bottom - top) / 2.0F));
            SdfRectRenderer.rect(this.graphics, left, top, right, bottom, r, w, argb, SdfRectRenderer.PRIM_RECT);
            return;
        }

        this.roundedRect(x, y, width, height, radius, argb);
        this.roundedRect(x + w, y + w, width - 2.0F * w, height - 2.0F * w, Math.max(0.0F, radius - w), this.holeColor);
    }

    public void holeColor(int argb)
    {
        this.holeColor = argb;
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float width, int argb)
    {
        final float w = Math.max(1.0F, width);
        final float px1 = this.fx(x1);
        final float py1 = this.fy(y1);
        final float px2 = this.fx(x2);
        final float py2 = this.fy(y2);

        if (SdfRectRenderer.linesAvailable())
        {
            SdfRectRenderer.capsule(this.graphics, px1, py1, px2, py2, w * this.scale, argb);
            return;
        }

        if (Math.abs(y2 - y1) <= 0.5F || Math.abs(x2 - x1) <= 0.5F)
        {
            if (Math.abs(y2 - y1) <= Math.abs(x2 - x1))
            {
                final float top = Math.min(y1, y2) - w / 2.0F;
                this.roundedRect(Math.min(x1, x2), top, Math.abs(x2 - x1), w, w / 2.0F, argb);
            }
            else
            {
                final float left = Math.min(x1, x2) - w / 2.0F;
                this.roundedRect(left, Math.min(y1, y2), w, Math.abs(y2 - y1), w / 2.0F, argb);
            }

            return;
        }

        final float thick = Math.max(1.0F, w * this.scale);
        final float dx = px2 - px1;
        final float dy = py2 - py1;
        final int steps = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dy * dy) / Math.max(1.0F, thick * 0.5F)));
        final int size = Math.max(1, Math.round(thick));

        for (int i = 0; i <= steps; i++)
        {
            final float t = (float) i / steps;
            final int fx0 = Math.round(px1 + dx * t - thick / 2.0F);
            final int fy0 = Math.round(py1 + dy * t - thick / 2.0F);
            this.graphics.fill(fx0, fy0, fx0 + size, fy0 + size, argb);
        }
    }

    @Override
    public void gradientRect(float x, float y, float width, float height, int topArgb, int bottomArgb)
    {
        if (height <= 0.0F)
        {
            return;
        }

        final int rows = Math.max(1, (int) Math.ceil(height * this.scale));

        for (int i = 0; i < rows; i++)
        {
            final float t = rows == 1 ? 0.0F : (float) i / (float) (rows - 1);
            final int argb = lerp(topArgb, bottomArgb, t);
            final float rowY = y + (height * i) / rows;
            this.roundedRect(x, rowY, width, height / rows + 0.5F, 0.0F, argb);
        }
    }

    private static int lerp(int from, int to, float t)
    {
        final int a = (int) (((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
        final int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        final int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        final int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    @Override
    public void beginClip(float x, float y, float width, float height)
    {
        this.graphics.enableScissor(Math.round(this.fx(x)), Math.round(this.fy(y)),
                Math.round(this.fx(x + width)), Math.round(this.fy(y + height)));
        this.clipDepth++;
    }

    @Override
    public void endClip()
    {
        if (this.clipDepth > 0)
        {
            this.clipDepth--;
            this.graphics.disableScissor();
        }
    }

    @Override
    public void pushTransform()
    {
        this.savedX = this.offsetX;
        this.savedY = this.offsetY;
        this.savedScale = this.scale;
    }

    @Override
    public void translate(float x, float y)
    {
        this.offsetX += x * this.scale;
        this.offsetY += y * this.scale;
    }

    @Override
    public void scale(float factor)
    {
        this.scale = Math.max(0.1F, this.scale * factor);
    }

    @Override
    public void popTransform()
    {
        this.offsetX = this.savedX;
        this.offsetY = this.savedY;
        this.scale = this.savedScale;
    }

    @Override
    public boolean available()
    {
        return true;
    }

    public void polyline(List<float[]> points, float width, int argb)
    {
        if (points == null || points.size() < 2)
        {
            return;
        }

        if (SdfRectRenderer.linesAvailable())
        {
            final float[] flat = new float[points.size() * 2];

            for (int i = 0; i < points.size(); i++)
            {
                flat[i * 2] = this.fx(points.get(i)[0]);
                flat[i * 2 + 1] = this.fy(points.get(i)[1]);
            }

            SdfRectRenderer.polyline(this.graphics, flat, points.size(), Math.max(1.0F, width) * this.scale, argb);
            return;
        }

        for (int i = 0; i + 1 < points.size(); i++)
        {
            this.line(points.get(i)[0], points.get(i)[1], points.get(i + 1)[0], points.get(i + 1)[1], width, argb);
        }
    }

}
