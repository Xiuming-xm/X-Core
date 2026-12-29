package com.xiuming.xcore.client.sdf;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

final class SdfRectRenderState implements GuiElementRenderState
{
    private final RenderPipeline pipeline;
    private final Matrix3x2f pose = new Matrix3x2f();
    private float x0;
    private float y0;
    private float x1;
    private float y1;
    private float radius;
    private float thickness;
    private int color;
    private int color2;
    private boolean gradient;
    private boolean horizontal;
    private int primitive;
    private ScreenRectangle scissor;
    private ScreenRectangle bounds;

    SdfRectRenderState(RenderPipeline pipeline)
    {
        this.pipeline = pipeline;
    }

    void set(Matrix3x2f pose, float x0, float y0, float x1, float y1, float radius, float thickness,
             int color, int color2, boolean gradient, boolean horizontal, int primitive, ScreenRectangle scissor)
    {
        this.pose.set(pose);
        this.x0 = x0;
        this.y0 = y0;
        this.x1 = x1;
        this.y1 = y1;
        this.radius = Math.max(0.0F, radius);
        this.thickness = Math.max(0.0F, Math.min(1023.9F, thickness));
        this.color = color;
        this.color2 = color2;
        this.gradient = gradient;
        this.horizontal = horizontal;
        this.primitive = primitive;
        this.scissor = scissor;
        this.bounds = boundsOf(pose, x0, y0, x1, y1, scissor);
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

    private void vertex(VertexConsumer consumer, float x, float y, float u, float v, int argb)
    {
        final float w = this.x1 - this.x0;
        final float h = this.y1 - this.y0;
        final int packed = (this.primitive << 14) | (Math.round(this.thickness * 16.0F) & 16383);

        consumer.addVertexWith2DPose(this.pose, x, y)
                .setColor(argb)
                .setUv(u, v)
                .setUv1(Math.round(w), Math.round(h))
                .setUv2(Math.round(this.radius * 16.0F), packed);
    }

    @Override
    public void buildVertices(VertexConsumer consumer)
    {
        final int tl;
        final int bl;
        final int br;
        final int tr;

        if (this.gradient)
        {
            if (this.horizontal)
            {
                tl = this.color;
                bl = this.color;
                br = this.color2;
                tr = this.color2;
            }
            else
            {
                tl = this.color;
                bl = this.color2;
                br = this.color2;
                tr = this.color;
            }
        }
        else
        {
            tl = this.color;
            bl = this.color;
            br = this.color;
            tr = this.color;
        }

        this.vertex(consumer, this.x0, this.y0, 0.0F, 0.0F, tl);
        this.vertex(consumer, this.x0, this.y1, 0.0F, 1.0F, bl);
        this.vertex(consumer, this.x1, this.y1, 1.0F, 1.0F, br);
        this.vertex(consumer, this.x1, this.y0, 1.0F, 0.0F, tr);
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
