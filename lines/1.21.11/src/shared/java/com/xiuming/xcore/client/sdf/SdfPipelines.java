package com.xiuming.xcore.client.sdf;

import java.lang.reflect.Method;
import java.util.function.Consumer;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SdfPipelines
{
    private static final Logger LOGGER = LoggerFactory.getLogger("X-Core");

    private static volatile RenderPipeline rect;
    private static volatile RenderPipeline line;
    private static volatile boolean announced;

    private SdfPipelines()
    {
    }

    public static RenderPipeline rect()
    {
        return rect;
    }

    public static RenderPipeline line()
    {
        return line;
    }

    public static synchronized void register(Consumer<RenderPipeline> registrar)
    {
        if (rect != null && line != null)
        {
            return;
        }

        try
        {
            final RenderPipeline rectPipeline = build("sdf_rounded_rect", "pipeline/sdf_rounded_rect");
            final RenderPipeline linePipeline = build("sdf_line", "pipeline/sdf_line");
            registrar.accept(rectPipeline);
            registrar.accept(linePipeline);
            rect = rectPipeline;
            line = linePipeline;

            if (!announced)
            {
                announced = true;
                LOGGER.info("SDF 管线已注册：xcore:sdf_rounded_rect / xcore:sdf_line（1.21.11 矢量控件启用）");
            }
        }
        catch (Throwable throwable)
        {
            rect = null;
            line = null;
            LOGGER.warn("SDF 管线注册失败，控件回退到逐扫描线绘制: {}", throwable.toString());
        }
    }

    public static void registerFabric()
    {
        try
        {
            final Method register = RenderPipelines.class.getDeclaredMethod("register", RenderPipeline.class);
            register.setAccessible(true);
            register(pipeline ->
            {
                try
                {
                    register.invoke(null, pipeline);
                }
                catch (Exception ex)
                {
                    throw new RuntimeException(ex);
                }
            });
        }
        catch (Throwable throwable)
        {
            LOGGER.warn("SDF 管线注册反射失败: {}", throwable.toString());
        }
    }

    private static RenderPipeline build(String shaderName, String pipelineName)
    {
        final Identifier vertex = Identifier.fromNamespaceAndPath("xcore", "core/" + shaderName);
        final Identifier fragment = Identifier.fromNamespaceAndPath("xcore", "core/" + shaderName);
        final RenderPipeline base = RenderPipelines.GUI;
        final RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("xcore", pipelineName))
                .withVertexShader(vertex)
                .withFragmentShader(fragment)
                .withVertexFormat(SdfFormats.RECT, VertexFormat.Mode.QUADS)
                .withDepthTestFunction(base.getDepthTestFunction())
                .withCull(false)
                .withDepthWrite(base.isWriteDepth())
                .withPolygonMode(base.getPolygonMode())
                .withColorWrite(base.isWriteColor())
                .withColorLogic(base.getColorLogic());

        base.getBlendFunction().ifPresent(builder::withBlend);

        for (final String sampler : base.getSamplers())
        {
            builder.withSampler(sampler);
        }

        for (final RenderPipeline.UniformDescription uniform : base.getUniforms())
        {
            if (uniform.textureFormat() == null)
            {
                builder.withUniform(uniform.name(), uniform.type());
            }
            else
            {
                builder.withUniform(uniform.name(), uniform.type(), uniform.textureFormat());
            }
        }

        return builder.build();
    }
}
