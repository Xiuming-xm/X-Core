package com.xiuming.xcore.client.sdf;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

final class SdfLineRenderState implements GuiElementRenderState
{
    private final RenderPipeline pipeline;
    private final Matrix3x2f pose = new Matrix3x2f();
    private float x0;
    private float y0;
    private float x1;
    private float y1;
    private float dirX;
    private float dirY;
    private float angleDeg;
    private float halfLen;
    private float radius;
    private float thickness;
    private int color;
    private ScreenRectangle scissor;
    private ScreenRectangle bounds;

    SdfLineRenderState(RenderPipeline pipeline)
    {
        this.pipeline = pipeline;
    }

    void set(Matrix3x2f pose, float ax, float ay, float bx, float by, float radius, float thickness, int color,
             ScreenRectangle scissor)
    {
        this.pose.set(pose);
        final float dx = bx - ax;
        final float dy = by - ay;
        this.halfLen = (float) Math.sqrt(dx * dx + dy * dy) * 0.5F;

        if (this.halfLen <= 1.0E-4F)
        {
            this.dirX = 1.0F;
            this.dirY = 0.0F;
        }
        else
        {
            this.dirX = dx / (this.halfLen * 2.0F);
            this.dirY = dy / (this.halfLen * 2.0F);
        }

        this.angleDeg = (float) Math.toDegrees(Math.atan2(this.dirY, this.dirX));

        if (this.angleDeg < 0.0F)
        {
            this.angleDeg += 360.0F;
        }

        this.radius = Math.max(0.01F, radius);
        this.thickness = Math.max(0.0F, Math.min(1023.9F, thickness));
        this.color = color;
        this.scissor = scissor;

        final float pad = this.radius + 1.0F;
        this.x0 = Math.min(ax, bx) - pad;
        this.y0 = Math.min(ay, by) - pad;
        this.x1 = Math.max(ax, bx) + pad;
        this.y1 = Math.max(ay, by) + pad;
        this.bounds = boundsOf(pose, this.x0, this.y0, this.x1, this.y1, scissor);
    }

    private static ScreenRectangle boundsOf(Matrix3x2f pose, float x0, float y0, float x1, float y1,
            ScreenRectangle scissor)
    {
        final Vector2f a = new Vector2f(x0, y0);
        final Vector2f b = new Vector2f(x0, y1);
        final Vector2f c = new Vector2f(x1, y1);
        final Vector2f d = new Vector2f(x1, y0);
        pose.transformPosition(a);
        pose.transformPosition(b);
        pose.transformPosition(c);
        pose.transformPosition(d);

        final int minX = (int) Math.floor(Math.min(Math.min(a.x, b.x), Math.min(c.x, d.x)));
        final int minY = (int) Math.floor(Math.min(Math.min(a.y, b.y), Math.min(c.y, d.y)));
        final int maxX = (int) Math.ceil(Math.max(Math.max(a.x, b.x), Math.max(c.x, d.x)));
        final int maxY = (int) Math.ceil(Math.max(Math.max(a.y, b.y), Math.max(c.y, d.y)));

        ScreenRectangle rect = new ScreenRectangle(minX, minY, Math.max(0, maxX - minX), Math.max(0, maxY - minY));
        return scissor == null ? rect : rect.intersection(scissor);
    }

    private void vertex(VertexConsumer consumer, float x, float y, float u, float v)
    {
        consumer.addVertexWith2DPose(this.pose, x, y)
                .setColor(this.color)
                .setUv(u, v)
                .setUv1(Math.round(this.halfLen * 16.0F), Math.round(this.thickness * 16.0F))
                .setUv2(Math.round(this.radius * 16.0F), Math.round(this.angleDeg * 100.0F));
    }

    @Override
    public void buildVertices(VertexConsumer consumer)
    {
        this.vertex(consumer, this.x0, this.y0, 0.0F, 0.0F);
        this.vertex(consumer, this.x0, this.y1, 0.0F, 1.0F);
        this.vertex(consumer, this.x1, this.y1, 1.0F, 1.0F);
        this.vertex(consumer, this.x1, this.y0, 1.0F, 0.0F);
    }

    @Override
    public RenderPipeline pipeline()
    {
        return this.pipeline;
    }

    @Override
    public TextureSetup textureSetup()
    {
        return TextureSetup.noTexture();
    }

    @Override
    public ScreenRectangle scissorArea()
    {
        return this.scissor;
    }

    @Override
    public ScreenRectangle bounds()
    {
        return this.bounds;
    }
}
