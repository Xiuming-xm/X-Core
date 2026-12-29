package com.xiuming.xcore.client;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Consumer;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.xiuming.xcore.highlight.HighlightFace;
import com.xiuming.xcore.highlight.HighlightKind;
import com.xiuming.xcore.highlight.HighlightSink;
import com.xiuming.xcore.highlight.HighlightSpec;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class Highlights implements HighlightSink
{
    public static final Highlights INSTANCE = new Highlights();
    private static final int MAX_SPECS = 2048;
    private static final int DRAW_BUDGET = 1024;
    private static final float EPS = 0.003F;

    private static volatile RenderPipeline visiblePipeline;
    private static volatile RenderPipeline throughPipeline;

    private static final class DynamicEntry
    {
        final Entity entity;
        final HighlightSpec template;
        double dx;
        double dy;
        double dz;

        DynamicEntry(Entity entity, HighlightSpec template)
        {
            this.entity = entity;
            this.template = template;
        }
    }

    private static final class DrawItem
    {
        HighlightSpec spec;
        double ox;
        double oy;
        double oz;
    }

    private final List<HighlightSpec> pending = new ArrayList<HighlightSpec>();
    private final List<DynamicEntry> dynamicSpecs = new ArrayList<DynamicEntry>();
    private final List<DrawItem> drawItems = new ArrayList<DrawItem>();
    private int drawItemCount;
    private org.joml.Matrix4f currentMatrix;
    private BufferBuilder currentBuilder;

    private volatile int lastFrameSpecs;
    private volatile int lastVisibleSpecs;
    private volatile int lastThroughSpecs;
    private volatile int lastCulledFrustum;
    private volatile int lastBudgetDropped;
    private volatile int geometryRebuilds;
    private volatile int geometryCacheHits;

    private final java.util.HashMap<Long, CachedQuads> quadCache = new java.util.HashMap<Long, CachedQuads>();
    private static float[] captureBuf;
    private static int captureLen;
    private static float pulseOverride = -1.0F;

    private static final class CachedQuads
    {
        final float[] data;
        final int length;

        CachedQuads(float[] data, int length)
        {
            this.data = data;
            this.length = length;
        }
    }

    private Highlights()
    {
    }

    public static boolean pipelinesReady()
    {
        return visiblePipeline != null && throughPipeline != null;
    }

    private static RenderPipeline buildPipeline(String path, DepthTestFunction depthTest)
    {
        return RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("xcore", path))
                .withVertexShader("core/position_color")
                .withFragmentShader("core/position_color")
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withBlend(BlendFunction.TRANSLUCENT)
                .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
                .withCull(false)
                .withDepthWrite(false)
                .withDepthTestFunction(depthTest)
                .build();
    }

    public static synchronized void registerPipelines(Consumer<RenderPipeline> registrar)
    {
        if (pipelinesReady())
        {
            return;
        }
        try
        {
            final RenderPipeline visible = buildPipeline("pipeline/highlight_visible", DepthTestFunction.LEQUAL_DEPTH_TEST);
            final RenderPipeline through = buildPipeline("pipeline/highlight_through", DepthTestFunction.NO_DEPTH_TEST);
            registrar.accept(visible);
            registrar.accept(through);
            visiblePipeline = visible;
            throughPipeline = through;
        }
        catch (Throwable ignored)
        {

        }
    }

    public static void registerPipelinesFabric()
    {
        try
        {
            final Method register = RenderPipelines.class.getDeclaredMethod("register", RenderPipeline.class);
            register.setAccessible(true);
            registerPipelines(pipeline ->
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
        catch (Throwable ignored)
        {
        }
    }

    @Override
    public void beginFrame()
    {
        this.pending.clear();
        this.dynamicSpecs.clear();
    }

    public void submitEntity(String scope, Entity entity, HighlightSpec template)
    {
        if (entity != null && template != null && this.dynamicSpecs.size() < MAX_SPECS)
        {
            this.dynamicSpecs.add(new DynamicEntry(entity, template));
        }
    }

    @Override
    public void submit(HighlightSpec spec)
    {
        if (spec != null && this.pending.size() < MAX_SPECS)
        {
            this.pending.add(spec);
        }
    }

    @Override
    public void endFrame()
    {
    }

    @Override
    public void clearScope(String scope)
    {
        final Iterator<HighlightSpec> it = this.pending.iterator();
        while (it.hasNext())
        {
            if (it.next().scope().equals(scope))
            {
                it.remove();
            }
        }
        final Iterator<DynamicEntry> dyn = this.dynamicSpecs.iterator();
        while (dyn.hasNext())
        {
            if (dyn.next().template.scope().equals(scope))
            {
                dyn.remove();
            }
        }
    }

    public int size()
    {
        return this.pending.size() + this.dynamicSpecs.size();
    }

    public int lastRendered() { return this.lastFrameSpecs; }
    public int lastThroughSpecs() { return this.lastThroughSpecs; }
    public int lastVisibleSpecs() { return this.lastVisibleSpecs; }
    public int lastCulledFrustum() { return this.lastCulledFrustum; }
    public int lastBudgetDropped() { return this.lastBudgetDropped; }
    public int lastGpuBoxes() { return 0; }
    public int geometryRebuilds() { return this.geometryRebuilds; }
    public int geometryCacheHits() { return this.geometryCacheHits; }
    public boolean gpuBufferActive() { return false; }
    public static boolean gpuPipelineSupported() { return false; }
    public boolean depthSamplingActive() { return false; }

    private static float framePartialTick()
    {
        final Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null ? 0.0F : minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    private void resolveDynamic(float partialTick)
    {
        for (int i = 0; i < this.dynamicSpecs.size(); i++)
        {
            final DynamicEntry entry = this.dynamicSpecs.get(i);
            final Entity entity = entry.entity;
            double dx = 0.0D, dy = 0.0D, dz = 0.0D;
            if (entity != null && !entity.isRemoved())
            {
                try
                {
                    final Vec3 pos = entity.getPosition(partialTick);
                    dx = pos.x - entity.getX();
                    dy = pos.y - entity.getY();
                    dz = pos.z - entity.getZ();
                }
                catch (Throwable ignored)
                {
                    dx = 0.0D; dy = 0.0D; dz = 0.0D;
                }
            }
            entry.dx = dx;
            entry.dy = dy;
            entry.dz = dz;
        }
    }

    private static Vec3 cameraPos()
    {
        final Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null || minecraft.gameRenderer == null ? Vec3.ZERO
                : minecraft.gameRenderer.getMainCamera().position();
    }

    private static double distanceSq(Vec3 camera, HighlightSpec spec, double ox, double oy, double oz)
    {
        final double minX = spec.x() + ox - EPS;
        final double minY = spec.y() + oy - EPS;
        final double minZ = spec.z() + oz - EPS;
        final double maxX = spec.x() + ox + spec.sizeX() + EPS;
        final double maxY = spec.y() + oy + spec.sizeY() + EPS;
        final double maxZ = spec.z() + oz + spec.sizeZ() + EPS;
        final double dx = camera.x < minX ? minX - camera.x : (camera.x > maxX ? camera.x - maxX : 0.0D);
        final double dy = camera.y < minY ? minY - camera.y : (camera.y > maxY ? camera.y - maxY : 0.0D);
        final double dz = camera.z < minZ ? minZ - camera.z : (camera.z > maxZ ? camera.z - maxZ : 0.0D);
        return dx * dx + dy * dy + dz * dz;
    }

    private DrawItem itemAt(int index)
    {
        while (this.drawItems.size() <= index)
        {
            this.drawItems.add(new DrawItem());
        }
        return this.drawItems.get(index);
    }

    private void collectDrawItems(boolean through, Vec3 camera)
    {
        this.drawItemCount = 0;
        for (int i = 0; i < this.pending.size(); i++)
        {
            final HighlightSpec spec = this.pending.get(i);
            if (spec.throughWalls() == through)
            {
                final DrawItem item = this.itemAt(this.drawItemCount++);
                item.spec = spec;
                item.ox = 0.0D;
                item.oy = 0.0D;
                item.oz = 0.0D;
            }
        }
        for (int i = 0; i < this.dynamicSpecs.size(); i++)
        {
            final DynamicEntry entry = this.dynamicSpecs.get(i);
            if (entry.template.throughWalls() == through)
            {
                final DrawItem item = this.itemAt(this.drawItemCount++);
                item.spec = entry.template;
                item.ox = entry.dx;
                item.oy = entry.dy;
                item.oz = entry.dz;
            }
        }
        if (this.drawItemCount > DRAW_BUDGET)
        {
            final List<DrawItem> list = this.drawItems.subList(0, this.drawItemCount);
            list.sort(Comparator.comparingDouble(it -> distanceSq(camera, it.spec, it.ox, it.oy, it.oz)));
            this.lastBudgetDropped += this.drawItemCount - DRAW_BUDGET;
            this.drawItemCount = DRAW_BUDGET;
        }
    }

    public void render(PoseStack pose, Object ignored)
    {
        this.renderVisibleAfterEntities(pose, ignored);
        this.renderThrough(pose, ignored);
    }

    public void renderVisibleAfterEntities(PoseStack pose, Object ignored)
    {
        HighlightLabelOverlay.INSTANCE.captureWorldFrame(pose, cameraPos());
        this.renderPass(pose, false);
    }

    public void renderThrough(PoseStack pose, Object ignored)
    {
        this.renderPass(pose, true);
    }

    private void renderPass(PoseStack pose, boolean through)
    {
        final RenderPipeline pipeline = through ? throughPipeline : visiblePipeline;
        if (pose == null || pipeline == null)
        {
            return;
        }
        this.resolveDynamic(framePartialTick());
        final Vec3 camera = cameraPos();
        this.collectDrawItems(through, camera);
        if (through)
        {
            this.lastThroughSpecs = this.drawItemCount;
        }
        else
        {
            this.lastVisibleSpecs = this.drawItemCount;
        }
        this.lastFrameSpecs = this.lastVisibleSpecs + this.lastThroughSpecs;
        if (this.drawItemCount == 0)
        {
            return;
        }

        final org.joml.Matrix4f matrix = pose.last().pose();
        final ByteBufferBuilder byteBuffer = new ByteBufferBuilder(262144);
        MeshData mesh = null;
        try
        {
            final BufferBuilder builder = new BufferBuilder(byteBuffer, VertexFormat.Mode.QUADS,
                    DefaultVertexFormat.POSITION_COLOR);
            this.currentMatrix = matrix;
            this.currentBuilder = builder;
            for (int i = 0; i < this.drawItemCount; i++)
            {
                final DrawItem item = this.drawItems.get(i);

                if (item.ox == 0.0D && item.oy == 0.0D && item.oz == 0.0D)
                {
                    final long signature = specSignature(item.spec, camera);
                    final CachedQuads cached = this.cachedGeometry(item.spec, camera, signature);
                    emitCachedGeometry(cached, item.spec.pulse(), matrix);
                }
                else
                {
                    drawSpec(item.spec, item.ox, item.oy, item.oz, camera);
                }
            }
            this.currentBuilder = null;
            this.currentMatrix = null;
            mesh = builder.build();
            if (mesh == null || mesh.drawState().indexCount() <= 0)
            {
                return;
            }
            submitMesh(pipeline, mesh);
        }
        catch (Throwable ignored)
        {
        }
        finally
        {
            this.currentBuilder = null;
            this.currentMatrix = null;
            if (mesh != null)
            {
                try
                {
                    mesh.close();
                }
                catch (Throwable ignored)
                {
                }
            }
            try
            {
                byteBuffer.close();
            }
            catch (Throwable ignored)
            {
            }
        }
    }

    private static void submitMesh(RenderPipeline pipeline, MeshData mesh)
    {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null)
        {
            return;
        }
        final GpuBuffer vertexBuffer = DefaultVertexFormat.POSITION_COLOR
                .uploadImmediateVertexBuffer(mesh.vertexBuffer());
        final RenderSystem.AutoStorageIndexBuffer sequential = RenderSystem.getSequentialBuffer(mesh.drawState().mode());
        final GpuBuffer indexBuffer = sequential.getBuffer(mesh.drawState().indexCount());
        final VertexFormat.IndexType indexType = sequential.type();
        final com.mojang.blaze3d.pipeline.RenderTarget target = minecraft.getMainRenderTarget();
        final GpuTextureView color = RenderSystem.outputColorTextureOverride != null
                ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
        final GpuTextureView depth = target.useDepth
                ? (RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride
                        : target.getDepthTextureView())
                : null;
        final GpuBufferSlice transform = RenderSystem.getDynamicUniforms().writeTransform(
                RenderSystem.getModelViewMatrix(), new org.joml.Vector4f(1.0F, 1.0F, 1.0F, 1.0F),
                new org.joml.Vector3f(0.0F, 0.0F, 0.0F), new org.joml.Matrix4f());
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "xcore-highlight", color, OptionalInt.empty(), depth, OptionalDouble.empty()))
        {
            pass.setPipeline(pipeline);
            final com.mojang.blaze3d.systems.ScissorState scissor = RenderSystem.getScissorStateForRenderTypeDraws();
            if (scissor.enabled())
            {
                pass.enableScissor(scissor.x(), scissor.y(), scissor.width(), scissor.height());
            }
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transform);
            pass.setVertexBuffer(0, vertexBuffer);
            pass.setIndexBuffer(indexBuffer, indexType);
            pass.drawIndexed(0, 0, mesh.drawState().indexCount(), 1);
        }
    }

    private static long mix(long hash, long value)
    {
        hash ^= value + 0x9E3779B97F4A7C15L + (hash << 6) + (hash >>> 2);
        return hash;
    }

    private static long specSignature(HighlightSpec spec, Vec3 camera)
    {
        long s = 1469598103934665603L;
        s = mix(s, spec.kind().ordinal());
        s = mix(s, Double.doubleToLongBits(spec.x()));
        s = mix(s, Double.doubleToLongBits(spec.y()));
        s = mix(s, Double.doubleToLongBits(spec.z()));
        s = mix(s, Float.floatToIntBits(spec.sizeX()));
        s = mix(s, Float.floatToIntBits(spec.sizeY()));
        s = mix(s, Float.floatToIntBits(spec.sizeZ()));
        s = mix(s, spec.argb());
        s = mix(s, Float.floatToIntBits(spec.lineWidth()));
        s = mix(s, Float.floatToIntBits(spec.fill()));
        s = mix(s, Float.floatToIntBits(spec.lineOpacity()));
        s = mix(s, spec.face() == null ? 0L : (long) spec.face().ordinal() + 1L);
        s = mix(s, spec.boxes().size());

        for (int i = 0; i < spec.boxes().size(); i++)
        {
            final double[] box = spec.boxes().get(i);

            for (int j = 0; j < box.length; j++)
            {
                s = mix(s, Double.doubleToLongBits(box[j]));
            }

            final double bx0 = box[0] - EPS;
            final double by0 = box[1] - EPS;
            final double bz0 = box[2] - EPS;
            final double bx1 = box[0] + box[3] + EPS;
            final double by1 = box[1] + box[4] + EPS;
            final double bz1 = box[2] + box[5] + EPS;
            s = mix(s, camera.x > bx0 && camera.x < bx1 ? 1L : 0L);
            s = mix(s, camera.y > by0 && camera.y < by1 ? 2L : 0L);
            s = mix(s, camera.z > bz0 && camera.z < bz1 ? 4L : 0L);
        }

        return s;
    }

    private CachedQuads cachedGeometry(HighlightSpec spec, Vec3 camera, long signature)
    {
        final CachedQuads hit = this.quadCache.get(signature);

        if (hit != null)
        {
            this.geometryCacheHits++;
            return hit;
        }

        captureBuf = new float[512];
        captureLen = 0;
        pulseOverride = 1.0F;

        try
        {
            drawSpec(spec, 0.0D, 0.0D, 0.0D, camera);
        }
        finally
        {
            pulseOverride = -1.0F;
        }

        final float[] data = java.util.Arrays.copyOf(captureBuf, captureLen);
        captureBuf = null;
        final CachedQuads built = new CachedQuads(data, captureLen);

        if (this.quadCache.size() > 1024)
        {
            this.quadCache.clear();
        }

        this.quadCache.put(signature, built);
        this.geometryRebuilds++;
        return built;
    }

    private static void appendCapturedQuad(double x0, double y0, double z0, double x1, double y1, double z1,
            double x2, double y2, double z2, double x3, double y3, double z3, float r, float g, float b, float a)
    {
        if (captureBuf.length < captureLen + 28)
        {
            captureBuf = java.util.Arrays.copyOf(captureBuf, Math.max(captureBuf.length * 2, captureLen + 28));
        }

        final float[] d = captureBuf;
        int o = captureLen;
        d[o++] = (float) x0; d[o++] = (float) y0; d[o++] = (float) z0; d[o++] = r; d[o++] = g; d[o++] = b; d[o++] = a;
        d[o++] = (float) x1; d[o++] = (float) y1; d[o++] = (float) z1; d[o++] = r; d[o++] = g; d[o++] = b; d[o++] = a;
        d[o++] = (float) x2; d[o++] = (float) y2; d[o++] = (float) z2; d[o++] = r; d[o++] = g; d[o++] = b; d[o++] = a;
        d[o++] = (float) x3; d[o++] = (float) y3; d[o++] = (float) z3; d[o++] = r; d[o++] = g; d[o++] = b; d[o++] = a;
        captureLen = o;
    }

    private void emitCachedGeometry(CachedQuads cached, float pulsePhase, org.joml.Matrix4f matrix)
    {
        final BufferBuilder builder = this.currentBuilder;

        if (builder == null || cached.length <= 0)
        {
            return;
        }

        final float pulse = 0.92F + 0.08F * pulsePhase;
        final float[] d = cached.data;

        for (int i = 0; i + 28 <= cached.length; i += 28)
        {
            for (int v = 0; v < 4; v++)
            {
                final int o = i + v * 7;
                builder.addVertex(matrix, d[o], d[o + 1], d[o + 2])
                        .setColor(d[o + 3], d[o + 4], d[o + 5], Math.min(1.0F, d[o + 6] * pulse));
            }
        }
    }

    private static final HighlightGeometry.Emitter EMITTER = new HighlightGeometry.Emitter()
    {
        @Override
        public void quad(double x0, double y0, double z0, double x1, double y1, double z1,
                double x2, double y2, double z2, double x3, double y3, double z3,
                float r, float g, float b, float a)
        {
            if (Highlights.captureBuf != null)
            {
                Highlights.appendCapturedQuad(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a);
                return;
            }

            final BufferBuilder builder = Highlights.INSTANCE.currentBuilder;
            final org.joml.Matrix4f matrix = Highlights.INSTANCE.currentMatrix;
            if (builder == null)
            {
                return;
            }
            builder.addVertex(matrix, (float) x0, (float) y0, (float) z0).setColor(r, g, b, a);
            builder.addVertex(matrix, (float) x1, (float) y1, (float) z1).setColor(r, g, b, a);
            builder.addVertex(matrix, (float) x2, (float) y2, (float) z2).setColor(r, g, b, a);
            builder.addVertex(matrix, (float) x3, (float) y3, (float) z3).setColor(r, g, b, a);
        }
    };

    private static void drawSpec(HighlightSpec spec, double ox, double oy, double oz, Vec3 camera)
    {
        final int argb = spec.argb();
        final float baseAlpha = ((argb >>> 24) & 0xFF) / 255.0F;
        final float pulse = pulseOverride >= 0.0F ? pulseOverride : 0.92F + 0.08F * spec.pulse();
        final float alpha = Math.min(1.0F, baseAlpha * pulse);
        final float lineAlpha = Math.min(1.0F, alpha * Math.max(0.0F, Math.min(1.0F, spec.lineOpacity())));
        final float red = ((argb >>> 16) & 0xFF) / 255.0F;
        final float green = ((argb >>> 8) & 0xFF) / 255.0F;
        final float blue = (argb & 0xFF) / 255.0F;
        final float width = Math.max(0.02F, spec.lineWidth() * 0.0125F);

        final double x0 = spec.x() + ox;
        final double y0 = spec.y() + oy;
        final double z0 = spec.z() + oz;
        final double x1 = x0 + spec.sizeX();
        final double y1 = y0 + spec.sizeY();
        final double z1 = z0 + spec.sizeZ();

        if (spec.kind() == HighlightKind.LINE)
        {
            HighlightGeometry.prism(EMITTER, x0, y0, z0, x1, y1, z1, width * 1.6F, red, green, blue, lineAlpha);
            return;
        }
        if (spec.kind() == HighlightKind.BEAM)
        {
            HighlightGeometry.prism(EMITTER, x0 + spec.sizeX() * 0.5D, y0, z0 + spec.sizeZ() * 0.5D,
                    x0 + spec.sizeX() * 0.5D, y1, z0 + spec.sizeZ() * 0.5D, width * 2.2F, red, green, blue, lineAlpha);
            return;
        }
        if (spec.kind() == HighlightKind.QUAD)
        {
            EMITTER.quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, red, green, blue, alpha);
            return;
        }

        final float band = Math.max(0.004F, spec.lineWidth() * 0.007F);
        final float fillAlpha = Math.min(1.0F, alpha * spec.fill());

        if (spec.face() != null)
        {
            final double ex0 = x0 - EPS, ey0 = y0 - EPS, ez0 = z0 - EPS;
            final double ex1 = x1 + EPS, ey1 = y1 + EPS, ez1 = z1 + EPS;
            if (fillAlpha > 0.0F)
            {
                faceQuad(spec.face(), ex0, ey0, ez0, ex1, ey1, ez1, red, green, blue, fillAlpha);
            }
            if (lineAlpha > 0.0F)
            {
                HighlightGeometry.faceFrame(EMITTER, spec.face(), ex0, ey0, ez0, ex1, ey1, ez1, band,
                        red, green, blue, lineAlpha);
            }
            return;
        }

        for (int i = 0; i < spec.boxes().size(); i++)
        {
            final double[] b = spec.boxes().get(i);
            final double ex0 = b[0] + ox - EPS;
            final double ey0 = b[1] + oy - EPS;
            final double ez0 = b[2] + oz - EPS;
            final double ex1 = b[0] + ox + b[3] + EPS;
            final double ey1 = b[1] + oy + b[4] + EPS;
            final double ez1 = b[2] + oz + b[5] + EPS;
            if (fillAlpha > 0.0F)
            {
                emitBoxFill(ex0, ey0, ez0, ex1, ey1, ez1, camera, red, green, blue, fillAlpha);
            }
            if (lineAlpha > 0.0F)
            {
                HighlightGeometry.boxFrame(EMITTER, ex0, ey0, ez0, ex1, ey1, ez1, band, red, green, blue, lineAlpha);
            }
        }
    }

    private static void emitBoxFill(double ex0, double ey0, double ez0, double ex1, double ey1, double ez1,
            Vec3 camera, float r, float g, float b, float fa)
    {
        final boolean insideX = camera.x > ex0 && camera.x < ex1;
        final boolean insideY = camera.y > ey0 && camera.y < ey1;
        final boolean insideZ = camera.z > ez0 && camera.z < ez1;
        if (!insideX)
        {
            if (camera.x <= ex0) EMITTER.quad(ex0, ey0, ez1, ex0, ey0, ez0, ex0, ey1, ez0, ex0, ey1, ez1, r, g, b, fa);
            else EMITTER.quad(ex1, ey0, ez0, ex1, ey0, ez1, ex1, ey1, ez1, ex1, ey1, ez0, r, g, b, fa);
        }
        if (!insideY)
        {
            if (camera.y <= ey0) EMITTER.quad(ex0, ey0, ez1, ex1, ey0, ez1, ex1, ey0, ez0, ex0, ey0, ez0, r, g, b, fa);
            else EMITTER.quad(ex0, ey1, ez0, ex1, ey1, ez0, ex1, ey1, ez1, ex0, ey1, ez1, r, g, b, fa);
        }
        if (!insideZ)
        {
            if (camera.z <= ez0) EMITTER.quad(ex0, ey0, ez0, ex1, ey0, ez0, ex1, ey1, ez0, ex0, ey1, ez0, r, g, b, fa);
            else EMITTER.quad(ex1, ey0, ez1, ex0, ey0, ez1, ex0, ey1, ez1, ex1, ey1, ez1, r, g, b, fa);
        }
        if (insideX && insideY && insideZ)
        {
            EMITTER.quad(ex0, ey0, ez1, ex1, ey0, ez1, ex1, ey1, ez1, ex0, ey1, ez1, r, g, b, fa);
            EMITTER.quad(ex0, ey1, ez0, ex1, ey1, ez0, ex1, ey1, ez1, ex1, ey1, ez0, r, g, b, fa);
            EMITTER.quad(ex0, ey0, ez0, ex1, ey0, ez0, ex1, ey1, ez0, ex0, ey1, ez0, r, g, b, fa);
            EMITTER.quad(ex1, ey0, ez1, ex1, ey0, ez0, ex1, ey1, ez1, ex1, ey1, ez1, r, g, b, fa);
            EMITTER.quad(ex0, ey0, ez1, ex0, ey0, ez0, ex0, ey1, ez0, ex0, ey1, ez1, r, g, b, fa);
            EMITTER.quad(ex1, ey0, ez1, ex1, ey0, ez1, ex1, ey1, ez1, ex1, ey1, ez0, r, g, b, fa);
        }
    }

    private static void faceQuad(HighlightFace face, double x0, double y0, double z0,
            double x1, double y1, double z1, float r, float g, float b, float a)
    {
        switch (face)
        {
            case DOWN:
                EMITTER.quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a);
                break;
            case UP:
                EMITTER.quad(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, b, a);
                break;
            case NORTH:
                EMITTER.quad(x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, a);
                break;
            case SOUTH:
                EMITTER.quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a);
                break;
            case WEST:
                EMITTER.quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a);
                break;
            case EAST:
                EMITTER.quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, a);
                break;
            default:
                break;
        }
    }
}
