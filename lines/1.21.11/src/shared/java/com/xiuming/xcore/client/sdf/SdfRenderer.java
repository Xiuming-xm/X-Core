package com.xiuming.xcore.client.sdf;

import java.lang.reflect.Field;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.state.GuiRenderState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SdfRenderer
{
    public static final SdfRenderer INSTANCE = new SdfRenderer();

    public static final int RECT = 0;
    public static final int CIRCLE = 1;

    private static final Logger LOGGER = LoggerFactory.getLogger("X-Core");

    private static boolean fieldTried;
    private static Field stateField;
    private boolean announced;
    private long submitted;

    private SdfRenderer()
    {
    }

    private static boolean resolveStateField()
    {
        if (!fieldTried)
        {
            fieldTried = true;

            try
            {
                final Field field = GuiGraphics.class.getDeclaredField("guiRenderState");
                field.setAccessible(true);
                stateField = field;
            }
            catch (Throwable throwable)
            {
                stateField = null;
                LOGGER.warn("SDF 无法读取 GuiGraphics.guiRenderState，控件回退扫描线: {}", throwable.toString());
            }
        }

        return stateField != null;
    }

    public boolean available()
    {
        return SdfPipelines.rect() != null && resolveStateField();
    }

    public boolean linesAvailable()
    {
        return SdfPipelines.line() != null && resolveStateField();
    }

    public long submittedLastFrame()
    {
        return this.submitted;
    }

    public void rect(GuiGraphics context, float x1, float y1, float x2, float y2, float radius, int argb,
            ScreenRectangle scissor)
    {
        this.submitRect(context, x1, y1, x2, y2, radius, 0.0F, argb, argb, false, false, RECT, scissor);
    }

    public void border(GuiGraphics context, float x1, float y1, float x2, float y2, float radius, int argb,
            float thickness, ScreenRectangle scissor)
    {
        this.submitRect(context, x1, y1, x2, y2, radius, thickness, argb, argb, false, false, RECT, scissor);
    }

    public void circle(GuiGraphics context, float centerX, float centerY, float radius, int argb,
            ScreenRectangle scissor)
    {
        this.submitRect(context, centerX - radius, centerY - radius, centerX + radius, centerY + radius,
                radius, 0.0F, argb, argb, false, false, CIRCLE, scissor);
    }

    public void rectGradientVertical(GuiGraphics context, float x1, float y1, float x2, float y2, float radius,
            int topArgb, int bottomArgb, ScreenRectangle scissor)
    {
        this.submitRect(context, x1, y1, x2, y2, radius, 0.0F, topArgb, bottomArgb, true, false, RECT, scissor);
    }

    public void line(GuiGraphics context, float ax, float ay, float bx, float by, float radius, int argb,
            ScreenRectangle scissor)
    {
        this.submitLine(context, ax, ay, bx, by, radius, 0.0F, argb, scissor);
    }

    public void polyline(GuiGraphics context, float[] points, int count, float radius, int argb,
            ScreenRectangle scissor)
    {
        if (points == null || count < 2)
        {
            return;
        }

        for (int index = 0; index + 1 < count; index++)
        {
            final int a = index * 2;
            this.submitLine(context, points[a], points[a + 1], points[a + 2], points[a + 3], radius, 0.0F,
                    argb, scissor);
        }
    }

    private void submitRect(GuiGraphics context, float x1, float y1, float x2, float y2, float radius,
            float thickness, int color, int color2, boolean gradient, boolean horizontal, int primitive,
            ScreenRectangle scissor)
    {
        final com.mojang.blaze3d.pipeline.RenderPipeline pipeline = SdfPipelines.rect();

        if (pipeline == null || x2 <= x1 || y2 <= y1 || scissor == null && !resolveStateField())
        {
            return;
        }

        final GuiRenderState state = this.state(context);

        if (state == null)
        {
            return;
        }

        this.announce();
        final SdfRectRenderState renderState = new SdfRectRenderState(pipeline);
        renderState.set(context.pose(), x1, y1, x2, y2, radius, thickness, color, color2, gradient, horizontal,
                primitive, scissor);
        state.submitGuiElement(renderState);
        this.submitted++;
    }

    private void submitLine(GuiGraphics context, float ax, float ay, float bx, float by, float radius,
            float thickness, int argb, ScreenRectangle scissor)
    {
        final com.mojang.blaze3d.pipeline.RenderPipeline pipeline = SdfPipelines.line();

        if (pipeline == null || radius <= 0.0F)
        {
            return;
        }

        final GuiRenderState state = this.state(context);

        if (state == null)
        {
            return;
        }

        this.announce();
        final SdfLineRenderState renderState = new SdfLineRenderState(pipeline);
        renderState.set(context.pose(), ax, ay, bx, by, radius, thickness, argb, scissor);
        state.submitGuiElement(renderState);
        this.submitted++;
    }

    private GuiRenderState state(GuiGraphics context)
    {
        if (!resolveStateField())
        {
            return null;
        }

        try
        {
            return (GuiRenderState) stateField.get(context);
        }
        catch (Throwable throwable)
        {
            return null;
        }
    }

    private void announce()
    {
        if (!this.announced)
        {
            this.announced = true;
            LOGGER.info("SDF 矢量控件已就绪（矩形/圆/圆环/胶囊线/渐变，1.21.11 RenderState 提交）");
        }
    }
}
