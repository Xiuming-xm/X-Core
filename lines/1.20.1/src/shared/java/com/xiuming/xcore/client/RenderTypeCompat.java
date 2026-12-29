package com.xiuming.xcore.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;

public final class RenderTypeCompat
{
    private RenderTypeCompat()
    {
    }

    public static RenderType through(String name)
    {
        return build(name, "always", 519);
    }

    public static RenderType visible(String name)
    {
        return build(name, "lequal", 515);
    }

    public static RenderType depthSampled(String name, java.util.function.Supplier<ShaderInstance> shader)
    {
        return RenderType.create(name,
                DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 262144, false, true,
                RenderType.CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(shader))
                        .setTransparencyState(translucent())
                        .setCullState(new RenderStateShard.CullStateShard(false))
                        .setDepthTestState(new RenderStateShard.DepthTestStateShard("always", 519))
                        .setWriteMaskState(new RenderStateShard.WriteMaskStateShard(true, false))
                        .createCompositeState(false));
    }

    private static RenderType build(String name, String depthName, int depthValue)
    {
        return RenderType.create(name,
                DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 262144, false, true,
                RenderType.CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(RenderTypeCompat::positionColorShader))
                        .setTransparencyState(translucent())
                        .setCullState(new RenderStateShard.CullStateShard(false))
                        .setDepthTestState(new RenderStateShard.DepthTestStateShard(depthName, depthValue))
                        .setWriteMaskState(new RenderStateShard.WriteMaskStateShard(true, false))
                        .createCompositeState(false));
    }

    private static ShaderInstance cachedPositionColorShader;

    private static ShaderInstance positionColorShader()
    {
        if (cachedPositionColorShader == null)
        {
            final Minecraft mc = Minecraft.getInstance();
            try
            {
                cachedPositionColorShader = new ShaderInstance(mc.getResourceManager(), "position_color",
                        DefaultVertexFormat.POSITION_COLOR);
            }
            catch (java.io.IOException e)
            {
                throw new IllegalStateException("X-Core: failed to load position_color shader", e);
            }
        }

        return cachedPositionColorShader;
    }

    private static RenderStateShard.TransparencyStateShard translucent()
    {
        return new RenderStateShard.TransparencyStateShard("translucent",
                () -> {
                    RenderSystem.enableBlend();
                    RenderSystem.blendFuncSeparate(
                            GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                            GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                },
                () -> {
                    RenderSystem.disableBlend();
                    RenderSystem.defaultBlendFunc();
                });
    }
}
