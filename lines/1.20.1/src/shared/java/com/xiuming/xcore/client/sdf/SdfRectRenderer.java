package com.xiuming.xcore.client.sdf;

import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.systems.RenderSystem;
import com.xiuming.xcore.client.ClientShaders;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SdfRectRenderer
{
    public static final int PRIM_RECT = 0;
    public static final int PRIM_CIRCLE = 1;
    public static final int PRIM_TRIANGLE_DOWN = 2;
    public static final int PRIM_TRIANGLE_RIGHT = 3;

    private static final Logger LOGGER = LoggerFactory.getLogger("X-Core");

    private static final VertexFormat FORMAT = new VertexFormat(ImmutableMap.<String, VertexFormatElement>builder()
            .put("Position", DefaultVertexFormat.ELEMENT_POSITION)
            .put("Color", DefaultVertexFormat.ELEMENT_COLOR)
            .put("UV0", DefaultVertexFormat.ELEMENT_UV0)
            .put("UV1", DefaultVertexFormat.ELEMENT_UV1)
            .put("UV2", DefaultVertexFormat.ELEMENT_UV2)
            .build());

    private static ShaderInstance shader;
    private static ShaderInstance lineShader;
    private static boolean tried;
    private static boolean lineTried;

    private static BufferBuilder batchBuffer;
    private static boolean batchLine;
    private static boolean batchActive;
    private static GuiGraphics batchGraphics;
    private static long batchShapes;
    private static long batchFlushes;
    private static long totalShapes;
    private static long totalFlushes;

    private SdfRectRenderer()
    {
    }

    public static boolean available()
    {
        if (!tried)
        {
            tried = true;
            try
            {
                final Minecraft minecraft = Minecraft.getInstance();

                shader = ClientShaders.create("sdf_xcore_rounded_rect", FORMAT);
                LOGGER.info("SDF 着色器已加载：xcore:sdf_rounded_rect（矢量控件启用）");
            }
            catch (Throwable throwable)
            {
                shader = null;
                LOGGER.warn("SDF 着色器不可用，控件回退到逐扫描线绘制: {}", throwable.toString(), throwable);
            }
        }

        return shader != null;
    }

    public static boolean linesAvailable()
    {
        if (!lineTried)
        {
            lineTried = true;
            try
            {
                final Minecraft minecraft = Minecraft.getInstance();
                lineShader = ClientShaders.create("sdf_xcore_line", FORMAT);
                LOGGER.info("SDF 线段着色器已加载：xcore:sdf_line（胶囊/曲线可用）");
            }
            catch (Throwable throwable)
            {
                lineShader = null;
                LOGGER.warn("SDF 线段着色器不可用，线段回退扫描线: {}", throwable.toString(), throwable);
            }
        }

        return lineShader != null;
    }

    public static void segments(GuiGraphics graphics, float[] pts, int[] colors, float[] widths, int count)
    {
        if (count <= 0 || pts == null || pts.length < count * 4 || colors == null || colors.length < count)
        {
            return;
        }

        if (!linesAvailable())
        {
            return;
        }

        final Matrix4f pose = graphics.pose().last().pose();
        final BufferBuilder batched = acquire(true);

        if (batched != null)
        {
            for (int i = 0; i < count; i++)
            {
                final float w = widths != null && i < widths.length ? widths[i] : 1.0F;
                appendCapsule(batched, pose, pts[i * 4], pts[i * 4 + 1], pts[i * 4 + 2], pts[i * 4 + 3], w, colors[i]);
                batchShapes++;
                totalShapes++;
            }

            return;
        }

        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(() -> lineShader);
        final BufferBuilder buffer = begin1201();

        for (int i = 0; i < count; i++)
        {
            final float w = widths != null && i < widths.length ? widths[i] : 1.0F;
            appendCapsule(buffer, pose, pts[i * 4], pts[i * 4 + 1], pts[i * 4 + 2], pts[i * 4 + 3], w, colors[i]);
        }

        RenderSystem.disableDepthTest();
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        totalShapes += count;
        totalFlushes++;
    }

    public static void beginBatch(GuiGraphics graphics)
    {
        batchGraphics = graphics;
        batchActive = true;
    }

    public static void endBatch(GuiGraphics graphics)
    {
        flush(graphics);
        batchActive = false;
        batchGraphics = null;
    }

    public static void flush(GuiGraphics graphics)
    {
        if (batchBuffer == null)
        {
            return;
        }

        final BufferBuilder buffer = batchBuffer;
        final boolean line = batchLine;
        final GuiGraphics target = graphics != null ? graphics : batchGraphics;
        batchBuffer = null;

        if (target == null)
        {
            return;
        }

        target.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(line ? () -> lineShader : () -> shader);
        RenderSystem.disableDepthTest();
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        batchFlushes++;
        totalFlushes++;
    }

    public static boolean batching()
    {
        return batchActive;
    }

    public static long batchShapeCount()
    {
        return batchShapes;
    }

    public static long batchFlushCount()
    {
        return batchFlushes;
    }

    public static long totalShapeCount()
    {
        return totalShapes;
    }

    public static long totalFlushCount()
    {
        return totalFlushes;
    }

    public static void resetStats()
    {
        batchShapes = 0;
        batchFlushes = 0;
        totalShapes = 0;
        totalFlushes = 0;
    }

    private static BufferBuilder begin1201()
    {
        final BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, FORMAT);
        return buffer;
    }

    private static BufferBuilder acquire(boolean line)
    {
        if (!batchActive)
        {
            return null;
        }

        if (batchBuffer != null && batchLine != line)
        {
            flush(batchGraphics);
        }

        if (batchBuffer == null)
        {
            if (line ? !linesAvailable() : !available())
            {
                return null;
            }

            batchLine = line;
            batchBuffer = begin1201();
        }

        return batchBuffer;
    }

    public static void capsule(GuiGraphics graphics, float x1, float y1, float x2, float y2, float width, int argb)
    {
        final float[] points = {x1, y1, x2, y2};
        polyline(graphics, points, 2, width, argb);
    }

    public static void polyline(GuiGraphics graphics, float[] points, int count, float width, int argb)
    {
        if (count < 2 || points == null || points.length < count * 2)
        {
            return;
        }

        if (!linesAvailable())
        {
            return;
        }

        final Matrix4f pose = graphics.pose().last().pose();
        final BufferBuilder batched = acquire(true);

        if (batched != null)
        {
            for (int i = 0; i + 1 < count; i++)
            {
                appendCapsule(batched, pose, points[i * 2], points[i * 2 + 1], points[i * 2 + 2],
                        points[i * 2 + 3], width, argb);
                batchShapes++;
                totalShapes++;
            }

            return;
        }

        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(() -> lineShader);

        final BufferBuilder buffer = begin1201();

        for (int i = 0; i + 1 < count; i++)
        {
            appendCapsule(buffer, pose, points[i * 2], points[i * 2 + 1], points[i * 2 + 2],
                    points[i * 2 + 3], width, argb);
        }

        RenderSystem.disableDepthTest();
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
    }

    private static void appendCapsule(BufferBuilder buffer, Matrix4f pose, float x1, float y1, float x2, float y2,
                                      float width, int argb)
    {
        final float dx = x2 - x1;
        final float dy = y2 - y1;
        final float len = (float) Math.sqrt(dx * dx + dy * dy);
        final float radius = Math.max(0.5F, width / 2.0F);

        if (len < 0.01F)
        {
            final float outer = radius;
            final float hx = outer;
            final float hy = outer;
            final int radiusPacked = pack(radius, 4095);
            final int halfLenPacked = 0;
            final int anglePacked = 0;
            capsuleQuad(buffer, pose, x1 - hx, y1 - hy, x1 + hx, y1 + hy, 1.0F, 0.0F, 0.0F, 1.0F, argb,
                    halfLenPacked, radiusPacked, anglePacked);
            return;
        }

        final float ux = dx / len;
        final float uy = dy / len;
        final float px = -uy;
        final float py = ux;
        final float halfLen = len / 2.0F;
        final float hx = halfLen + radius;
        final float hy = radius;
        final float cx = (x1 + x2) / 2.0F;
        final float cy = (y1 + y2) / 2.0F;

        float angle = (float) Math.toDegrees(Math.atan2(dy, dx));
        angle = angle % 180.0F;

        if (angle < 0.0F)
        {
            angle += 180.0F;
        }

        final int radiusPacked = pack(radius, 4095);
        final int halfLenPacked = pack(halfLen, 4095);
        final int anglePacked = Math.min(17999, Math.round(angle * 100.0F));

        final float ax = cx - ux * hx - px * hy;
        final float ay = cy - uy * hx - py * hy;
        final float bx = cx - ux * hx + px * hy;
        final float by = cy - uy * hx + py * hy;
        final float cx2 = cx + ux * hx + px * hy;
        final float cy2 = cy + uy * hx + py * hy;
        final float dx2 = cx + ux * hx - px * hy;
        final float dy2 = cy + uy * hx - py * hy;
        lineVertex(buffer, pose, ax, ay, 0.0F, 0.0F, argb, halfLenPacked, radiusPacked, anglePacked);
        lineVertex(buffer, pose, bx, by, 0.0F, 1.0F, argb, halfLenPacked, radiusPacked, anglePacked);
        lineVertex(buffer, pose, cx2, cy2, 1.0F, 1.0F, argb, halfLenPacked, radiusPacked, anglePacked);
        lineVertex(buffer, pose, dx2, dy2, 1.0F, 0.0F, argb, halfLenPacked, radiusPacked, anglePacked);
    }

    private static void capsuleQuad(BufferBuilder buffer, Matrix4f pose, float x0, float y0, float x1, float y1,
                                    float u0, float v0, float u1, float v1, int argb, int halfLenPacked,
                                    int radiusPacked, int anglePacked)
    {
        lineVertex(buffer, pose, x0, y0, u0, v0, argb, halfLenPacked, radiusPacked, anglePacked);
        lineVertex(buffer, pose, x0, y1, u0, v1, argb, halfLenPacked, radiusPacked, anglePacked);
        lineVertex(buffer, pose, x1, y1, u1, v1, argb, halfLenPacked, radiusPacked, anglePacked);
        lineVertex(buffer, pose, x1, y0, u1, v0, argb, halfLenPacked, radiusPacked, anglePacked);
    }

    private static void lineVertex(BufferBuilder buffer, Matrix4f pose, float x, float y, float u, float v, int argb,
                                   int halfLenPacked, int radiusPacked, int anglePacked)
    {
        final float px = pose.m00() * x + pose.m10() * y + pose.m30();
        final float py = pose.m01() * x + pose.m11() * y + pose.m31();
        buffer.vertex(px, py, 0.0)
                .color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF)
                .uv(u, v)
                .overlayCoords(halfLenPacked, 0)
                .uv2(radiusPacked, anglePacked)
                .endVertex();
    }

    public static void invalidate()
    {
        tried = false;
        lineTried = false;
        shader = null;
        lineShader = null;
        batchBuffer = null;
        batchActive = false;
        batchGraphics = null;
    }

    public static void rect(GuiGraphics graphics, float x0, float y0, float x1, float y1, float radius, float thickness,
                            int argb, int primitive)
    {
        if (!available() || x1 <= x0 || y1 <= y0)
        {
            return;
        }

        final float width = x1 - x0;
        final float height = y1 - y0;
        final int radiusPacked = pack(radius, 4095);

        final int thicknessPacked = pack(thickness, 8191);
        final int packed = (primitive << 13) | thicknessPacked;
        final Matrix4f pose = graphics.pose().last().pose();
        final BufferBuilder batched = acquire(false);

        if (batched != null)
        {
            vertex(batched, pose, x0, y0, 0.0F, 0.0F, argb, width, height, radiusPacked, packed);
            vertex(batched, pose, x0, y1, 0.0F, 1.0F, argb, width, height, radiusPacked, packed);
            vertex(batched, pose, x1, y1, 1.0F, 1.0F, argb, width, height, radiusPacked, packed);
            vertex(batched, pose, x1, y0, 1.0F, 0.0F, argb, width, height, radiusPacked, packed);
            batchShapes++;
            totalShapes++;
            return;
        }

        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(() -> shader);

        final BufferBuilder buffer = begin1201();
        vertex(buffer, pose, x0, y0, 0.0F, 0.0F, argb, width, height, radiusPacked, packed);
        vertex(buffer, pose, x0, y1, 0.0F, 1.0F, argb, width, height, radiusPacked, packed);
        vertex(buffer, pose, x1, y1, 1.0F, 1.0F, argb, width, height, radiusPacked, packed);
        vertex(buffer, pose, x1, y0, 1.0F, 0.0F, argb, width, height, radiusPacked, packed);

        RenderSystem.disableDepthTest();
        BufferUploader.drawWithShader(buffer.end());

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
    }

    public static void triangleDown(GuiGraphics graphics, float centerX, float centerY, float width, float height,
                                    int argb)
    {
        rect(graphics, centerX - width / 2.0F, centerY - height / 2.0F, centerX + width / 2.0F,
                centerY + height / 2.0F, 0.0F, 0.0F, argb, PRIM_TRIANGLE_DOWN);
    }

    public static void triangleRight(GuiGraphics graphics, float centerX, float centerY, float width, float height,
                                     int argb)
    {
        rect(graphics, centerX - width / 2.0F, centerY - height / 2.0F, centerX + width / 2.0F,
                centerY + height / 2.0F, 0.0F, 0.0F, argb, PRIM_TRIANGLE_RIGHT);
    }

    public static void circle(GuiGraphics graphics, float centerX, float centerY, float radius, float thickness,
                              int argb)
    {
        final float outer = radius + Math.max(0.0F, thickness);
        rect(graphics, centerX - outer, centerY - outer, centerX + outer, centerY + outer, radius, thickness, argb,
                PRIM_CIRCLE);
    }

    private static int pack(float value, int max)
    {
        return Math.max(0, Math.min(max, Math.round(value * 16.0F)));
    }

    private static void vertex(BufferBuilder buffer, Matrix4f pose, float x, float y, float u, float v, int argb,
                               float width, float height, int radiusPacked, int packed)
    {
        final float px = pose.m00() * x + pose.m10() * y + pose.m30();
        final float py = pose.m01() * x + pose.m11() * y + pose.m31();
        buffer.vertex(px, py, 0.0)
                .color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF)
                .uv(u, v)
                .overlayCoords(Math.round(width), Math.round(height))
                .uv2(radiusPacked, packed)
                .endVertex();
    }
}
