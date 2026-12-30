package com.xiuming.xcore.client;

import com.xiuming.xcore.client.sdf.SdfRenderer;
import com.xiuming.xcore.gui.Draw2D;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;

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

    private ScreenRectangle sdfScissor;
    private final ArrayList<ScreenRectangle> sdfScissorStack = new ArrayList<ScreenRectangle>();

    public static float globalAlpha = 1.0F;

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

    private int fade(int argb)
    {
        final float g = globalAlpha;
        if (g >= 0.999F)
        {
            return argb;
        }
        final int a = (argb >>> 24) & 0xFF;
        final int na = Math.max(0, Math.min(255, Math.round(a * Math.max(0.0F, g))));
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
        argb = this.fade(argb);
        if (width <= 0.0F || height <= 0.0F)
        {
            return;
        }

        final float left = this.fx(x);
        final float right = this.fx(x + width);
        final float top = this.fy(y);
        final float bottom = this.fy(y + height);
        final float r = Math.max(0.0F, Math.min(radius * this.scale, Math.min(right - left, bottom - top) / 2.0F));
        if (SdfRenderer.INSTANCE.available() && !this.sdfClipEmpty())
        {
            SdfRenderer.INSTANCE.rect(this.graphics, left, top, right, bottom, r, argb, this.sdfScissor);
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
        argb = this.fade(argb);
        if (SdfRenderer.INSTANCE.available() && !this.sdfClipEmpty())
        {
            SdfRenderer.INSTANCE.circle(this.graphics, this.fx(centerX), this.fy(centerY), radius * this.scale,
                    argb, this.sdfScissor);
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

    @Override
    public void triangle(float x0, float y0, float x1, float y1, float x2, float y2, int argb)
    {
        argb = this.fade(argb);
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
        argb = this.fade(argb);
        final float w = Math.max(1.0F, lineWidth);
        if (SdfRenderer.INSTANCE.available() && !this.sdfClipEmpty())
        {
            final float left = this.fx(x);
            final float right = this.fx(x + width);
            final float top = this.fy(y);
            final float bottom = this.fy(y + height);
            final float r = Math.max(0.0F, Math.min(radius * this.scale, Math.min(right - left, bottom - top) / 2.0F));
            SdfRenderer.INSTANCE.border(this.graphics, left, top, right, bottom, r, argb, w * this.scale,
                    this.sdfScissor);
            return;
        }

        this.roundedRect(x, y, width, height, radius, argb);
        this.roundedRect(x + w, y + w, width - 2.0F * w, height - 2.0F * w, Math.max(0.0F, radius - w), this.holeColor);
    }

    public void holeColor(int argb)
    {
        argb = this.fade(argb);
        this.holeColor = argb;
    }

    public void triangleDown(float centerX, float centerY, float width, float height, int argb)
    {
        argb = this.fade(argb);
        this.triangle(centerX - width / 2.0F, centerY - height / 2.0F, centerX + width / 2.0F,
                centerY - height / 2.0F, centerX, centerY + height / 2.0F, argb);
    }

    public void triangleUp(float centerX, float centerY, float width, float height, int argb)
    {
        argb = this.fade(argb);
        this.triangle(centerX - width / 2.0F, centerY + height / 2.0F, centerX + width / 2.0F,
                centerY + height / 2.0F, centerX, centerY - height / 2.0F, argb);
    }

    public void triangleRight(float centerX, float centerY, float width, float height, int argb)
    {
        argb = this.fade(argb);
        this.triangle(centerX - width / 2.0F, centerY - height / 2.0F, centerX - width / 2.0F,
                centerY + height / 2.0F, centerX + width / 2.0F, centerY, argb);
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float width, int argb)
    {
        argb = this.fade(argb);
        final float w = Math.max(1.0F, width);

        if (SdfRenderer.INSTANCE.linesAvailable() && !this.sdfClipEmpty())
        {
            SdfRenderer.INSTANCE.line(this.graphics, this.fx(x1), this.fy(y1), this.fx(x2), this.fy(y2),
                    Math.max(0.5F, w * this.scale * 0.5F), argb, this.sdfScissor);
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

        final float px1 = this.fx(x1);
        final float py1 = this.fy(y1);
        final float px2 = this.fx(x2);
        final float py2 = this.fy(y2);
        final float thick = Math.max(1.0F, w * this.scale);
        final float dx = px2 - px1;
        final float dy = py2 - py1;
        final int steps = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dy * dy) / Math.max(1.0F, thick * 0.5F)));
        final int size = Math.max(1, Math.round(thick));

        for (int i = 0; i <= steps; i++)
        {
            final float t = (float) i / steps;
            final int tx = Math.round(px1 + dx * t - thick / 2.0F);
            final int ty = Math.round(py1 + dy * t - thick / 2.0F);
            this.graphics.fill(tx, ty, tx + size, ty + size, argb);
        }
    }

    public void polyline(List<float[]> points, float width, int argb)
    {
        argb = this.fade(argb);
        if (points == null || points.size() < 2)
        {
            return;
        }

        if (SdfRenderer.INSTANCE.linesAvailable() && !this.sdfClipEmpty())
        {
            final float[] flat = new float[points.size() * 2];

            for (int i = 0; i < points.size(); i++)
            {
                flat[i * 2] = this.fx(points.get(i)[0]);
                flat[i * 2 + 1] = this.fy(points.get(i)[1]);
            }

            SdfRenderer.INSTANCE.polyline(this.graphics, flat, points.size(),
                    Math.max(0.5F, width * this.scale * 0.5F), argb, this.sdfScissor);
            return;
        }

        for (int i = 1; i < points.size(); i++)
        {
            final float[] a = points.get(i - 1);
            final float[] b = points.get(i);

            if (a != null && b != null)
            {
                this.line(a[0], a[1], b[0], b[1], width, argb);
            }
        }
    }

    @Override
    public void gradientRect(float x, float y, float width, float height, int topArgb, int bottomArgb)
    {
        topArgb = this.fade(topArgb);
        bottomArgb = this.fade(bottomArgb);
        if (height <= 0.0F)
        {
            return;
        }

        if (SdfRenderer.INSTANCE.available() && !this.sdfClipEmpty())
        {
            SdfRenderer.INSTANCE.rectGradientVertical(this.graphics, this.fx(x), this.fy(y), this.fx(x + width),
                    this.fy(y + height), 0.0F, topArgb, bottomArgb, this.sdfScissor);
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

    private boolean sdfClipEmpty()
    {
        return this.sdfScissor != null
                && (this.sdfScissor.width() <= 0 || this.sdfScissor.height() <= 0);
    }

    private static ScreenRectangle intersectScissor(ScreenRectangle a, ScreenRectangle b)
    {
        final int x1 = Math.max(a.left(), b.left());
        final int y1 = Math.max(a.top(), b.top());
        final int x2 = Math.min(a.right(), b.right());
        final int y2 = Math.min(a.bottom(), b.bottom());
        return x2 <= x1 || y2 <= y1 ? new ScreenRectangle(x1, y1, x1, y1)
                : new ScreenRectangle(x1, y1, x2, y2);
    }

    @Override
    public void beginClip(float x, float y, float width, float height)
    {
        this.graphics.enableScissor(Math.round(this.fx(x)), Math.round(this.fy(y)),
                Math.round(this.fx(x + width)), Math.round(this.fy(y + height)));
        this.sdfScissorStack.add(this.sdfScissor);
        final ScreenRectangle own = new ScreenRectangle(Math.round(this.fx(x)), Math.round(this.fy(y)),
                Math.round(this.fx(x + width)), Math.round(this.fy(y + height)))
                .transformAxisAligned(this.graphics.pose());
        this.sdfScissor = this.sdfScissor == null ? own : intersectScissor(this.sdfScissor, own);
        this.clipDepth++;
    }

    @Override
    public void endClip()
    {
        if (this.clipDepth > 0)
        {
            this.clipDepth--;
            this.graphics.disableScissor();

            if (!this.sdfScissorStack.isEmpty())
            {
                this.sdfScissor = this.sdfScissorStack.remove(this.sdfScissorStack.size() - 1);
            }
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
}
