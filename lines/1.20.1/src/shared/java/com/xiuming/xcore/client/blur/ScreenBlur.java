package com.xiuming.xcore.client.blur;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.xiuming.xcore.client.ClientShaders;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ScreenBlur
{
    private static final Logger LOGGER = LoggerFactory.getLogger("X-Core");
    private static final int GL_COLOR_BUFFER_BIT = 16384;

    private static ShaderInstance shader;
    private static boolean tried;
    private static TextureTarget bufferA;
    private static TextureTarget bufferB;

    private static boolean captured;
    private static int capturedW;
    private static int capturedH;

    public static void invalidate()
    {
        captured = false;
    }

    private ScreenBlur()
    {
    }

    public static boolean available()
    {
        if (!tried)
        {
            tried = true;
            try
            {

                shader = ClientShaders.create("xcore_blur", DefaultVertexFormat.POSITION_TEX);
            }
            catch (Throwable throwable)
            {
                shader = null;
                LOGGER.warn("背景模糊着色器不可用，回退纯色遮罩: {}", throwable.toString(), throwable);
            }
        }

        return shader != null;
    }

    public static void render(GuiGraphics graphics, int width, int height, float lightMix)
    {
        render(graphics, width, height, lightMix, 1.0F);
    }

    public static void render(GuiGraphics graphics, int width, int height, float lightMix, float visibility)
    {
        final float visible = Math.max(0.0F, Math.min(1.0F, visibility));

        if (visible <= 0.001F)
        {
            return;
        }

        final float t = Math.max(0.0F, Math.min(1.0F, lightMix));
        final int la = Math.round((0x5C + (0x10 - 0x5C) * t) * visible);
        final int lr = Math.round(0x00 + (0xFF - 0x00) * t);
        final int lg = Math.round(0x00 + (0xFF - 0x00) * t);
        final int lb = Math.round(0x00 + (0xFF - 0x00) * t);
        final int overlay = (la << 24) | (lr << 16) | (lg << 8) | lb;

        if (!Boolean.parseBoolean(System.getProperty("xcore.blur", "true")) || !available())
        {
            graphics.fill(0, 0, width, height, overlay);
            return;
        }

        final Minecraft minecraft = Minecraft.getInstance();
        final int fbW = minecraft.getWindow().getWidth();
        final int fbH = minecraft.getWindow().getHeight();
        final int bw = Math.max(8, fbW / 4);
        final int bh = Math.max(8, fbH / 4);

        if (bufferA == null || bufferA.width != bw || bufferA.height != bh)
        {
            captured = false;
            if (bufferA != null)
            {
                bufferA.destroyBuffers();
                bufferB.destroyBuffers();
            }

            bufferA = new TextureTarget(bw, bh, false, Minecraft.ON_OSX);
            bufferB = new TextureTarget(bw, bh, false, Minecraft.ON_OSX);
            bufferA.setFilterMode(9729);
            bufferB.setFilterMode(9729);
        }

        if (captured && (capturedW != width || capturedH != height))
        {
            captured = false;
        }

        graphics.flush();

        if (!captured)
        {
            capture(minecraft, width, height, bw, bh);
            captured = true;
            capturedW = width;
            capturedH = height;
        }

        minecraft.getMainRenderTarget().bindWrite(true);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, bufferA.getColorTextureId());
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, visible);
        quad(0.0F, 0.0F, width, height, 0.0F, 0.0F, 1.0F, 1.0F);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableDepthTest();
        graphics.fill(0, 0, width, height, overlay);
    }

    private static void capture(Minecraft minecraft, int width, int height, int bw, int bh)
    {
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();

        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, minecraft.getMainRenderTarget().getColorTextureId());
        bufferA.bindWrite(true);
        RenderSystem.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
        RenderSystem.clear(GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        quad(0.0F, 0.0F, width, height, 0.0F, 0.0F, 1.0F, 1.0F);
        bufferA.unbindWrite();

        RenderSystem.setShader(() -> shader);
        shader.safeGetUniform("Dir").set(1.0F / bw, 0.0F);
        RenderSystem.setShaderTexture(0, bufferA.getColorTextureId());
        bufferB.bindWrite(true);
        RenderSystem.clear(GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        quad(0.0F, 0.0F, width, height, 0.0F, 0.0F, 1.0F, 1.0F);
        bufferB.unbindWrite();

        shader.safeGetUniform("Dir").set(0.0F, 1.0F / bh);
        RenderSystem.setShaderTexture(0, bufferB.getColorTextureId());
        bufferA.bindWrite(true);
        RenderSystem.clear(GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        quad(0.0F, 0.0F, width, height, 0.0F, 0.0F, 1.0F, 1.0F);
        bufferA.unbindWrite();
        minecraft.getMainRenderTarget().bindWrite(true);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static void quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1)
    {
        final BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(x0, y0, 0.0F).uv(u0, v0).endVertex();
        buffer.vertex(x0, y1, 0.0F).uv(u0, v1).endVertex();
        buffer.vertex(x1, y1, 0.0F).uv(u1, v1).endVertex();
        buffer.vertex(x1, y0, 0.0F).uv(u1, v0).endVertex();
        BufferUploader.drawWithShader(buffer.end());
    }
}
