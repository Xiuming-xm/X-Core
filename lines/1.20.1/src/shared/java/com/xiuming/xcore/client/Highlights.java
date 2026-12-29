package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

import com.mojang.blaze3d.pipeline.MainTarget;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.xiuming.xcore.highlight.HighlightKind;
import com.xiuming.xcore.highlight.HighlightFace;
import com.xiuming.xcore.highlight.HighlightSink;
import com.xiuming.xcore.highlight.HighlightSpec;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Highlights implements HighlightSink
{
    public static final Highlights INSTANCE = new Highlights();
    private static final int MAX_SPECS = 2048;

    static final int DRAW_BUDGET = 1024;

    static final double MAX_DRAW_DISTANCE = 160.0D;
    private static final double MAX_DRAW_DISTANCE_SQ = MAX_DRAW_DISTANCE * MAX_DRAW_DISTANCE;

    private static final float EPS = 0.003F;

    private static ShaderInstance depthShader;

    private static final RenderType TYPE_THROUGH = RenderTypeCompat.through("xcore_highlight_through");
    private static final RenderType TYPE_VISIBLE = RenderTypeCompat.visible("xcore_highlight_visible");
    private static final RenderType TYPE_DEPTH_SAMPLED = RenderTypeCompat.depthSampled(
            "xcore_highlight_depth_sampled", () -> depthShader);

    private static final Logger LOGGER = LoggerFactory.getLogger("X-Core");
    private static boolean depthShaderTried;
    private MainTarget depthSnapshot;
    private boolean depthReady;

    private static ShaderInstance gpuShader;
    private static boolean gpuShaderTried;

    private final List<HighlightSpec> pending = new ArrayList<HighlightSpec>();
    private final List<HighlightSpec> activeVisible = new ArrayList<HighlightSpec>();
    private final List<HighlightSpec> activeThrough = new ArrayList<HighlightSpec>();
    private final List<HighlightSpec> nonBox = new ArrayList<HighlightSpec>();

    private final List<DynamicEntry> dynamicSpecs = new ArrayList<DynamicEntry>();
    private final List<HighlightSpec> resolvedDynamic = new ArrayList<HighlightSpec>();
    private final List<DynamicEntry> activeDynVisible = new ArrayList<DynamicEntry>();
    private final List<DynamicEntry> activeDynThrough = new ArrayList<DynamicEntry>();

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
    private final GpuBuffers visibleGpu = new GpuBuffers();
    private final GpuBuffers throughGpu = new GpuBuffers();

    private Matrix4f frameProjection;
    private volatile int lastFrameSpecs;
    private volatile int lastThroughSpecs;
    private volatile int lastVisibleSpecs;
    private volatile int lastCulledFrustum;
    private volatile int lastCulledDistance;
    private volatile int lastBudgetDropped;
    private volatile int lastGpuBoxes;
    private volatile int geometryRebuilds;
    private volatile int geometryCacheHits;
    private volatile boolean gpuActive;
    private long lastBudgetLogMillis;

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

    public int lastRendered()
    {
        return this.lastFrameSpecs;
    }

    public int lastThroughSpecs()
    {
        return this.lastThroughSpecs;
    }

    public int lastVisibleSpecs()
    {
        return this.lastVisibleSpecs;
    }

    public int lastCulledFrustum()
    {
        return this.lastCulledFrustum;
    }

    public int lastCulledDistance()
    {
        return this.lastCulledDistance;
    }

    public int lastBudgetDropped()
    {
        return this.lastBudgetDropped;
    }

    public int lastGpuBoxes()
    {
        return this.lastGpuBoxes;
    }

    public int geometryRebuilds()
    {
        return this.geometryRebuilds;
    }

    public int geometryCacheHits()
    {
        return this.geometryCacheHits;
    }

    public boolean gpuBufferActive()
    {
        return false;
    }

    public static boolean gpuPipelineSupported()
    {
        return false;
    }

    public boolean depthSamplingActive()
    {
        return false;
    }

    @Override
    public void beginFrame()
    {
        this.pending.clear();
        this.dynamicSpecs.clear();
        this.resolvedDynamic.clear();
    }

    public void submitEntity(String scope, Entity entity, HighlightSpec template)
    {
        if (entity != null && template != null && this.dynamicSpecs.size() < MAX_SPECS)
        {
            this.dynamicSpecs.add(new DynamicEntry(entity, template));
        }
    }

    private static float framePartialTick()
    {
        final Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null ? 0.0F : minecraft.getFrameTime();
    }

        private void resolveDynamic(float partialTick)
    {

        this.resolvedDynamic.clear();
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

    public void render(PoseStack pose, MultiBufferSource consumers)
    {
        if (!(consumers instanceof MultiBufferSource.BufferSource))
        {
            return;
        }

        this.resolveDynamic(framePartialTick());
        final Vec3 camera = cameraPos();
        final FrustumIntersection frustum = this.buildFrustum(pose);
        this.select(this.activeVisible, false, camera, frustum);
        this.select(this.activeThrough, true, camera, frustum);
        this.selectDynamicEntries(this.activeDynVisible, false, camera, frustum);
        this.selectDynamicEntries(this.activeDynThrough, true, camera, frustum);
        this.lastVisibleSpecs = this.activeVisible.size() + this.activeDynVisible.size();
        this.lastThroughSpecs = this.activeThrough.size() + this.activeDynThrough.size();
        this.lastFrameSpecs = this.lastVisibleSpecs + this.lastThroughSpecs;
        this.drawLegacyBatch(this.activeVisible, TYPE_VISIBLE, pose, consumers, true, this.activeDynVisible);
        this.drawLegacyBatch(this.activeThrough, TYPE_THROUGH, pose, consumers, false, this.activeDynThrough);
    }

    public void renderVisible(PoseStack pose, MultiBufferSource consumers)
    {
        if (!(consumers instanceof MultiBufferSource.BufferSource))
        {
            return;
        }

        this.resolveDynamic(framePartialTick());
        final Vec3 camera = cameraPos();
        final FrustumIntersection frustum = this.buildFrustum(pose);
        this.select(this.activeVisible, false, camera, frustum);
        this.selectDynamicEntries(this.activeDynVisible, false, camera, frustum);
        this.lastVisibleSpecs = this.activeVisible.size() + this.activeDynVisible.size();
        this.lastFrameSpecs = this.lastVisibleSpecs + this.lastThroughSpecs;
        this.drawLegacyBatch(this.activeVisible, TYPE_VISIBLE, pose, consumers, true, this.activeDynVisible);
    }

    public void renderThrough(PoseStack pose, MultiBufferSource consumers)
    {
        if (!(consumers instanceof MultiBufferSource.BufferSource))
        {
            return;
        }
        this.resolveDynamic(framePartialTick());
        final Vec3 camera = cameraPos();
        final FrustumIntersection frustum = this.buildFrustum(pose);
        this.select(this.activeThrough, true, camera, frustum);
        this.selectDynamicEntries(this.activeDynThrough, true, camera, frustum);
        this.lastThroughSpecs = this.activeThrough.size() + this.activeDynThrough.size();
        this.lastFrameSpecs = this.lastVisibleSpecs + this.lastThroughSpecs;
        this.drawLegacyBatch(this.activeThrough, TYPE_THROUGH, pose, consumers, false, this.activeDynThrough);
    }

    public void captureDepth()
    {
        this.depthReady = false;
        this.lastCulledFrustum = 0;
        this.lastCulledDistance = 0;
        this.lastBudgetDropped = 0;
        this.lastGpuBoxes = 0;
        this.lastFrameSpecs = 0;
        this.lastThroughSpecs = 0;
        this.lastVisibleSpecs = 0;
        try
        {
            this.frameProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        }
        catch (Throwable ignored)
        {
            this.frameProjection = null;
        }

        int rawVisible = 0;

        for (final HighlightSpec spec : this.pending)
        {
            if (!spec.throughWalls())
            {
                rawVisible++;
            }
        }

        for (final DynamicEntry entry : this.dynamicSpecs)
        {
            if (!entry.template.throughWalls())
            {
                rawVisible++;
            }
        }

        if (rawVisible <= 0 || !ensureDepthShader())
        {
            return;
        }

        try
        {
            final Minecraft minecraft = Minecraft.getInstance();
            final RenderTarget main = minecraft == null ? null : minecraft.getMainRenderTarget();

            if (main == null || main.width <= 0 || main.height <= 0)
            {
                return;
            }

            if (this.depthSnapshot == null)
            {
                this.depthSnapshot = new MainTarget(main.width, main.height);
            }
            else if (this.depthSnapshot.width != main.width || this.depthSnapshot.height != main.height)
            {
                this.depthSnapshot.resize(main.width, main.height, false);
            }

            this.depthSnapshot.copyDepthFrom(main);

            main.bindWrite(true);
            this.depthReady = true;
        }
        catch (Throwable throwable)
        {
            this.depthReady = false;
            LOGGER.warn("高亮深度快照不可用，回退到普通深度测试: {}", throwable.toString());
        }
    }

        public void renderVisibleAfterEntities(PoseStack pose, MultiBufferSource consumers)
    {
        HighlightLabelOverlay.INSTANCE.captureWorldFrame(pose, cameraPos());

        if (!(consumers instanceof MultiBufferSource.BufferSource))
        {
            return;
        }
        this.resolveDynamic(framePartialTick());
        this.lastCulledFrustum = 0;
        this.lastBudgetDropped = 0;
        final Vec3 camera = cameraPos();
        final FrustumIntersection frustum = this.buildFrustum(pose);
        this.select(this.activeVisible, false, camera, frustum);
        this.selectDynamicEntries(this.activeDynVisible, false, camera, frustum);
        this.lastVisibleSpecs = this.activeVisible.size() + this.activeDynVisible.size();
        this.lastFrameSpecs = this.lastVisibleSpecs + this.lastThroughSpecs;

        this.drawLegacyBatch(this.activeVisible, TYPE_VISIBLE, pose, consumers, false, this.activeDynVisible);
    }

    private static double distanceSq(Vec3 camera, HighlightSpec spec)
    {
        final double minX = spec.x() - EPS;
        final double minY = spec.y() - EPS;
        final double minZ = spec.z() - EPS;
        final double maxX = spec.x() + spec.sizeX() + EPS;
        final double maxY = spec.y() + spec.sizeY() + EPS;
        final double maxZ = spec.z() + spec.sizeZ() + EPS;
        final double dx = camera.x < minX ? minX - camera.x : (camera.x > maxX ? camera.x - maxX : 0.0D);
        final double dy = camera.y < minY ? minY - camera.y : (camera.y > maxY ? camera.y - maxY : 0.0D);
        final double dz = camera.z < minZ ? minZ - camera.z : (camera.z > maxZ ? camera.z - maxZ : 0.0D);
        return dx * dx + dy * dy + dz * dz;
    }

    private void select(List<HighlightSpec> out, boolean through, Vec3 camera, FrustumIntersection frustum)
    {
        out.clear();
        this.collect(this.pending, out, through, frustum);

        if (out.size() > DRAW_BUDGET)
        {
            out.sort(Comparator.comparingDouble(spec -> distanceSq(camera, spec)));
            final int dropped = out.size() - DRAW_BUDGET;
            out.subList(DRAW_BUDGET, out.size()).clear();
            this.lastBudgetDropped += dropped;
            final long now = System.currentTimeMillis();

            if (now - this.lastBudgetLogMillis > 1000L)
            {
                this.lastBudgetLogMillis = now;
                LOGGER.info("高亮绘制预算：剔除后 {} 条，保留最近 {} 条，丢弃 {} 条",
                        Integer.valueOf(out.size() + dropped), Integer.valueOf(DRAW_BUDGET), Integer.valueOf(dropped));
            }
        }
    }

    private void selectDynamicEntries(List<DynamicEntry> out, boolean through, Vec3 camera, FrustumIntersection frustum)
    {
        out.clear();
        for (int i = 0; i < this.dynamicSpecs.size() && i < DRAW_BUDGET; i++)
        {
            final DynamicEntry entry = this.dynamicSpecs.get(i);
            final HighlightSpec t = entry.template;
            if (t.throughWalls() != through)
            {
                continue;
            }
            if (frustum != null && !frustum.testAab((float) (t.x() + entry.dx - EPS),
                    (float) (t.y() + entry.dy - EPS), (float) (t.z() + entry.dz - EPS),
                    (float) (t.x() + entry.dx + t.sizeX() + EPS),
                    (float) (t.y() + entry.dy + t.sizeY() + EPS),
                    (float) (t.z() + entry.dz + t.sizeZ() + EPS)))
            {
                this.lastCulledFrustum++;
                continue;
            }
            out.add(entry);
        }
    }

    private void collect(List<HighlightSpec> source, List<HighlightSpec> out, boolean through, FrustumIntersection frustum)
    {
        for (final HighlightSpec spec : source)
        {
            if (spec.throughWalls() != through)
            {
                continue;
            }

            if (frustum != null)
            {
                final float x0 = (float) (spec.x() - EPS);
                final float y0 = (float) (spec.y() - EPS);
                final float z0 = (float) (spec.z() - EPS);
                final float x1 = (float) (spec.x() + spec.sizeX() + EPS);
                final float y1 = (float) (spec.y() + spec.sizeY() + EPS);
                final float z1 = (float) (spec.z() + spec.sizeZ() + EPS);

                if (!frustum.testAab(x0, y0, z0, x1, y1, z1))
                {
                    this.lastCulledFrustum++;
                    continue;
                }
            }

            out.add(spec);
        }
    }

    static int[] cullForTest(List<HighlightSpec> specs, Matrix4f viewProjection, Vec3 camera, int budget, double maxDist)
    {
        final FrustumIntersection frustum = new FrustumIntersection(new Matrix4f(viewProjection));
        final List<HighlightSpec> kept = new ArrayList<HighlightSpec>();
        int culledFrustum = 0;
        int culledDistance = 0;
        final double maxSq = maxDist * maxDist;

        for (final HighlightSpec spec : specs)
        {
            final float x0 = (float) (spec.x() - EPS);
            final float y0 = (float) (spec.y() - EPS);
            final float z0 = (float) (spec.z() - EPS);
            final float x1 = (float) (spec.x() + spec.sizeX() + EPS);
            final float y1 = (float) (spec.y() + spec.sizeY() + EPS);
            final float z1 = (float) (spec.z() + spec.sizeZ() + EPS);

            if (!frustum.testAab(x0, y0, z0, x1, y1, z1))
            {
                culledFrustum++;
                continue;
            }

            if (distanceSq(camera, spec) > maxSq)
            {
                culledDistance++;
                continue;
            }

            kept.add(spec);
        }

        int dropped = 0;

        if (kept.size() > budget)
        {
            kept.sort(Comparator.comparingDouble(spec -> distanceSq(camera, spec)));
            dropped = kept.size() - budget;
            kept.subList(budget, kept.size()).clear();
        }

        return new int[] {kept.size(), culledFrustum, culledDistance, dropped};
    }

    private FrustumIntersection buildFrustum(PoseStack pose)
    {
        try
        {
            final Matrix4f projection = this.frameProjection != null ? this.frameProjection
                    : RenderSystem.getProjectionMatrix();
            final Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.last().pose());
            final Matrix4f vp = new Matrix4f(projection).mul(view);

            if (!isFinite(vp))
            {
                return null;
            }

            return new FrustumIntersection(vp);
        }
        catch (Throwable ignored)
        {
            return null;
        }
    }

    private static boolean isFinite(Matrix4f matrix)
    {
        for (int i = 0; i < 16; i++)
        {
            final float value = matrix.get(i % 4, i / 4);

            if (Float.isNaN(value) || Float.isInfinite(value))
            {
                return false;
            }
        }

        return true;
    }

    private static final class GpuBuffers
    {
        VertexBuffer faces;
        VertexBuffer lines;
        boolean hasFaces;
        boolean hasLines;
        boolean initialized;
        int boxCount = -1;
        long signature;

        void ensure()
        {
            if (this.faces == null)
            {
                this.faces = new VertexBuffer(VertexBuffer.Usage.STATIC);
                this.lines = new VertexBuffer(VertexBuffer.Usage.STATIC);
            }
        }
    }

    private static boolean ensureGpuPipeline()
    {
        if (!gpuShaderTried)
        {
            gpuShaderTried = true;

            try
            {
                final Minecraft minecraft = Minecraft.getInstance();

                if (minecraft != null)
                {

                    gpuShader = ClientShaders.create("xcore_highlight", DefaultVertexFormat.POSITION_COLOR);
                    LOGGER.info("高亮常驻 GPU 着色器已加载：xcore_highlight");
                }
            }
            catch (Throwable throwable)
            {
                gpuShader = null;
                LOGGER.warn("高亮常驻 GPU 着色器不可用，回退到立即提交路径: {}", throwable.toString());
            }
        }

        return gpuShader != null;
    }

    private static float uniformPulse(List<HighlightSpec> specs)
    {
        float pulse = -1.0F;

        for (final HighlightSpec spec : specs)
        {
            if (spec.kind() != HighlightKind.BOX)
            {
                continue;
            }

            if (pulse < 0.0F)
            {
                pulse = spec.pulse();
            }
            else if (Math.abs(pulse - spec.pulse()) > 1.0E-4F)
            {
                return -1.0F;
            }
        }

        return pulse < 0.0F ? 0.0F : pulse;
    }

    private void updateGpuGroup(GpuBuffers gpu, List<HighlightSpec> specs)
    {
        long signature = 1469598103934665603L;
        int boxes = 0;

        for (final HighlightSpec spec : specs)
        {
            if (spec.kind() != HighlightKind.BOX)
            {
                continue;
            }

            boxes++;
            signature = mix(signature, Double.doubleToLongBits(spec.x()));
            signature = mix(signature, Double.doubleToLongBits(spec.y()));
            signature = mix(signature, Double.doubleToLongBits(spec.z()));
            signature = mix(signature, Float.floatToIntBits(spec.sizeX()));
            signature = mix(signature, Float.floatToIntBits(spec.sizeY()));
            signature = mix(signature, Float.floatToIntBits(spec.sizeZ()));
            signature = mix(signature, spec.argb());
            signature = mix(signature, Float.floatToIntBits(spec.lineWidth()));
            signature = mix(signature, Float.floatToIntBits(spec.fill()));
            signature = mix(signature, Float.floatToIntBits(spec.lineOpacity()));
            signature = mix(signature, spec.face() == null ? 0L : (long) spec.face().ordinal() + 1L);
        }

        if (gpu.initialized && gpu.boxCount == boxes && gpu.signature == signature)
        {
            this.geometryCacheHits++;
            this.lastGpuBoxes += boxes;
            return;
        }

        gpu.ensure();
        this.rebuildGpuBuffers(gpu, specs, boxes);
        gpu.initialized = true;
        gpu.boxCount = boxes;
        gpu.signature = signature;
        this.geometryRebuilds++;
        this.lastGpuBoxes += boxes;
        this.gpuActive = true;
    }

    private static long mix(long hash, long value)
    {
        hash ^= value + 0x9E3779B97F4A7C15L + (hash << 6) + (hash >>> 2);
        return hash;
    }

    private void rebuildGpuBuffers(GpuBuffers gpu, List<HighlightSpec> specs, int boxes)
    {
        if (boxes <= 0)
        {
            gpu.hasFaces = false;
            gpu.hasLines = false;
            return;
        }

        int faceVertices = 0;
        int lineVertices = 0;

        for (final HighlightSpec spec : specs)
        {
            if (spec.kind() != HighlightKind.BOX)
            {
                continue;
            }

            if (boxAlpha(spec, true) > 0.0F)
            {
                faceVertices += spec.face() == null ? 24 : 8;
            }

            if (boxAlpha(spec, false) > 0.0F)
            {
                lineVertices += spec.face() == null ? 96 : 32;
            }
        }

        if (faceVertices > 0)
        {
            final BufferBuilder builder = new BufferBuilder(Math.max(256, faceVertices * 16));
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            for (final HighlightSpec spec : specs)
            {
                if (spec.kind() != HighlightKind.BOX)
                {
                    continue;
                }

                final float alpha = boxAlpha(spec, true);

                if (alpha > 0.0F)
                {
                    boxFaces(builder, null, spec, alpha);
                }
            }

            final BufferBuilder.RenderedBuffer rendered = builder.endOrDiscardIfEmpty();

            if (rendered != null)
            {
                gpu.faces.bind();
                gpu.faces.upload(rendered);
                VertexBuffer.unbind();
                gpu.hasFaces = true;
            }
            else
            {
                gpu.hasFaces = false;
            }
        }
        else
        {
            gpu.hasFaces = false;
        }

        if (lineVertices > 0)
        {
            final BufferBuilder builder = new BufferBuilder(Math.max(512, lineVertices * 16));
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            for (final HighlightSpec spec : specs)
            {
                if (spec.kind() != HighlightKind.BOX)
                {
                    continue;
                }

                final float alpha = boxAlpha(spec, false);

                if (alpha > 0.0F)
                {
                    boxLines(builder, null, spec, alpha);
                }
            }

            final BufferBuilder.RenderedBuffer rendered = builder.endOrDiscardIfEmpty();

            if (rendered != null)
            {
                gpu.lines.bind();
                gpu.lines.upload(rendered);
                VertexBuffer.unbind();
                gpu.hasLines = true;
            }
            else
            {
                gpu.hasLines = false;
            }
        }
        else
        {
            gpu.hasLines = false;
        }
    }

    private void drawGpu(GpuBuffers gpu, PoseStack pose, boolean through, boolean depthSample, float pulse)
    {
        if (!gpu.hasFaces && !gpu.hasLines)
        {
            return;
        }

        final Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.last().pose());
        final Matrix4f projection = this.frameProjection != null ? this.frameProjection
                : RenderSystem.getProjectionMatrix();
        final int depthTexture = this.depthSnapshot != null ? this.depthSnapshot.getDepthTextureId() : 0;
        gpuShader.setSampler("WallDepth", Integer.valueOf(depthTexture));

        gpuShader.safeGetUniform("Pulse").set(0.92F + 0.08F * Math.max(0.0F, Math.min(1.0F, pulse)));
        gpuShader.safeGetUniform("DepthSample").set(depthSample ? 1 : 0);
        gpuShader.markDirty();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.colorMask(true, true, true, true);

        if (through || depthSample)
        {

            RenderSystem.disableDepthTest();
        }
        else
        {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(515);
        }

        try
        {
            if (gpu.hasFaces)
            {

                RenderSystem.enableCull();
                gpu.faces.bind();
                gpu.faces.drawWithShader(modelView, projection, gpuShader);
                VertexBuffer.unbind();
            }

            if (gpu.hasLines)
            {
                RenderSystem.disableCull();
                gpu.lines.bind();
                gpu.lines.drawWithShader(modelView, projection, gpuShader);
                VertexBuffer.unbind();
            }
        }
        finally
        {
            VertexBuffer.unbind();
            RenderSystem.disableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(515);
            RenderSystem.depthMask(true);
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.disableBlend();
        }
    }

    private static float boxAlpha(HighlightSpec spec, boolean fill)
    {
        final int argb = spec.argb();
        final float baseAlpha = ((argb >>> 24) & 0xFF) / 255.0F;
        final float opacity = fill ? spec.fill() : spec.lineOpacity();
        return Math.min(1.0F, baseAlpha * Math.max(0.0F, Math.min(1.0F, opacity)));
    }

    private static void boxFaces(VertexConsumer vc, Matrix4f matrix, HighlightSpec spec, float alpha)
    {
        final int argb = spec.argb();
        final float red = ((argb >>> 16) & 0xFF) / 255.0F;
        final float green = ((argb >>> 8) & 0xFF) / 255.0F;
        final float blue = (argb & 0xFF) / 255.0F;
        final double ex0 = spec.x() - EPS;
        final double ey0 = spec.y() - EPS;
        final double ez0 = spec.z() - EPS;
        final double ex1 = spec.x() + spec.sizeX() + EPS;
        final double ey1 = spec.y() + spec.sizeY() + EPS;
        final double ez1 = spec.z() + spec.sizeZ() + EPS;

        if (spec.face() != null)
        {

            faceQuad(matrix, vc, spec.face(), ex0, ey0, ez0, ex1, ey1, ez1, red, green, blue, alpha, true);
            return;
        }

        quad(matrix, vc, ex1, ey0, ez1, ex1, ey0, ez0, ex1, ey1, ez0, ex1, ey1, ez1, red, green, blue, alpha);
        quad(matrix, vc, ex0, ey0, ez0, ex0, ey0, ez1, ex0, ey1, ez1, ex0, ey1, ez0, red, green, blue, alpha);
        quad(matrix, vc, ex0, ey1, ez0, ex0, ey1, ez1, ex1, ey1, ez1, ex1, ey1, ez0, red, green, blue, alpha);
        quad(matrix, vc, ex0, ey0, ez0, ex1, ey0, ez0, ex1, ey0, ez1, ex0, ey0, ez1, red, green, blue, alpha);
        quad(matrix, vc, ex0, ey0, ez1, ex1, ey0, ez1, ex1, ey1, ez1, ex0, ey1, ez1, red, green, blue, alpha);
        quad(matrix, vc, ex0, ey0, ez0, ex0, ey1, ez0, ex1, ey1, ez0, ex1, ey0, ez0, red, green, blue, alpha);
    }

    private static void boxLines(VertexConsumer vc, Matrix4f matrix, HighlightSpec spec, float alpha)
    {
        final int argb = spec.argb();
        final float red = ((argb >>> 16) & 0xFF) / 255.0F;
        final float green = ((argb >>> 8) & 0xFF) / 255.0F;
        final float blue = (argb & 0xFF) / 255.0F;
        final float band = Math.max(0.004F, spec.lineWidth() * 0.007F);
        for (int i = 0; i < spec.boxes().size(); i++)
        {
            final double[] b = spec.boxes().get(i);
            emitBoxFrame(matrix, vc, b[0] - EPS, b[1] - EPS, b[2] - EPS,
                    b[0] + b[3] + EPS, b[1] + b[4] + EPS, b[2] + b[5] + EPS,
                    band, spec.face(), red, green, blue, alpha);
        }
    }

    private void drawLegacyVisibleSampled(List<HighlightSpec> specs, PoseStack pose, MultiBufferSource consumers)
    {
        if (!(consumers instanceof MultiBufferSource.BufferSource))
        {
            return;
        }

        final MultiBufferSource.BufferSource buffer = (MultiBufferSource.BufferSource) consumers;
        depthShader.setSampler("WallDepth", Integer.valueOf(this.depthSnapshot.getDepthTextureId()));
        final Matrix4f matrix = pose.last().pose();
        final Vec3 camera = cameraPos();
        final VertexConsumer vc = buffer.getBuffer(TYPE_DEPTH_SAMPLED);

        for (final HighlightSpec spec : specs)
        {
            drawSpec(matrix, vc, spec, camera);
        }

        RenderSystem.disableDepthTest();

        try
        {
            buffer.endBatch(TYPE_DEPTH_SAMPLED);
        }
        finally
        {
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.colorMask(true, true, true, true);
        }
    }

    private void drawLegacyNonBoxSampled(List<HighlightSpec> specs, PoseStack pose, MultiBufferSource consumers)
    {
        this.nonBox.clear();

        for (final HighlightSpec spec : specs)
        {
            if (spec.kind() != HighlightKind.BOX)
            {
                this.nonBox.add(spec);
            }
        }

        if (!this.nonBox.isEmpty())
        {
            this.drawLegacyVisibleSampled(this.nonBox, pose, consumers);
        }
    }

    private void drawLegacyNonBox(List<HighlightSpec> specs, RenderType type, PoseStack pose,
            MultiBufferSource consumers)
    {
        this.nonBox.clear();

        for (final HighlightSpec spec : specs)
        {
            if (spec.kind() != HighlightKind.BOX)
            {
                this.nonBox.add(spec);
            }
        }

        if (!this.nonBox.isEmpty())
        {
            this.drawLegacyBatch(this.nonBox, type, pose, consumers, false);
        }
    }

    private void drawLegacyBatch(List<HighlightSpec> specs, RenderType type, PoseStack pose,
            MultiBufferSource consumers, boolean deferVisible)
    {
        this.drawLegacyBatch(specs, type, pose, consumers, deferVisible, null);
    }

    private void drawLegacyBatch(List<HighlightSpec> specs, RenderType type, PoseStack pose,
            MultiBufferSource consumers, boolean deferVisible, List<DynamicEntry> dyn)
    {
        final int dynCount = dyn == null ? 0 : dyn.size();
        if ((specs.isEmpty() && dynCount == 0) || !(consumers instanceof MultiBufferSource.BufferSource))
        {
            return;
        }
        final MultiBufferSource.BufferSource buffer = (MultiBufferSource.BufferSource) consumers;
        final Matrix4f matrix = pose.last().pose();
        final Vec3 camera = cameraPos();
        final VertexConsumer vc = buffer.getBuffer(type);
        for (int i = 0; i < specs.size(); i++)
        {
            final HighlightSpec spec = specs.get(i);
            final long signature = specSignature(spec, camera);
            final CachedQuads cached = this.cachedGeometry(matrix, vc, spec, camera, signature);
            emitCachedGeometry(matrix, vc, cached, spec.pulse());
        }
        for (int i = 0; i < dynCount; i++)
        {
            final DynamicEntry entry = dyn.get(i);
            drawSpec(matrix, vc, entry.template, entry.dx, entry.dy, entry.dz, camera);
        }
        if (type == TYPE_THROUGH)
        {
            RenderSystem.disableDepthTest();
            buffer.endBatch(TYPE_THROUGH);
            RenderSystem.enableDepthTest();
        }
        else if (!deferVisible)
        {
            buffer.endBatch(type);
            RenderSystem.enableDepthTest();
        }
    }

    private static Vec3 cameraPos()
    {
        final Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null || minecraft.gameRenderer == null ? Vec3.ZERO
                : minecraft.gameRenderer.getMainCamera().getPosition();
    }

    private static boolean ensureDepthShader()
    {
        if (!depthShaderTried)
        {
            depthShaderTried = true;

            try
            {
                final Minecraft minecraft = Minecraft.getInstance();

                if (minecraft != null)
                {
                    depthShader = ClientShaders.create("xcore_highlight_depth", DefaultVertexFormat.POSITION_COLOR);
                    LOGGER.info("高亮深度采样着色器已加载：xcore_highlight_depth");
                }
            }
            catch (Throwable throwable)
            {
                depthShader = null;
                LOGGER.warn("高亮深度采样着色器不可用，回退到普通深度测试: {}", throwable.toString(), throwable);
            }
        }

        return depthShader != null;
    }

    private static Matrix4f geomMatrix;
    private static VertexConsumer geomVc;
    private static final HighlightGeometry.Emitter GEOM_EMITTER = new HighlightGeometry.Emitter()
    {
        @Override
        public void quad(double x0, double y0, double z0, double x1, double y1, double z1,
                double x2, double y2, double z2, double x3, double y3, double z3,
                float r, float g, float b, float a)
        {
            Highlights.quad(geomMatrix, geomVc, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a);
        }
    };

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

    private CachedQuads cachedGeometry(Matrix4f matrix, VertexConsumer vc, HighlightSpec spec, Vec3 camera,
            long signature)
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
            drawSpec(matrix, vc, spec, camera);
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

    private static void emitCachedGeometry(Matrix4f matrix, VertexConsumer vc, CachedQuads cached,
            float pulsePhase)
    {
        if (cached.length <= 0 || vc == null)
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
                addVertex(matrix, vc, d[o], d[o + 1], d[o + 2], d[o + 3], d[o + 4], d[o + 5],
                        Math.min(1.0F, d[o + 6] * pulse));
            }
        }
    }

    private static void emitBoxFrame(Matrix4f matrix, VertexConsumer vc,
            double x0, double y0, double z0, double x1, double y1, double z1,
            double band, HighlightFace face, float r, float g, float b, float a)
    {
        geomMatrix = matrix;
        geomVc = vc;
        if (face != null)
        {
            HighlightGeometry.faceFrame(GEOM_EMITTER, face, x0, y0, z0, x1, y1, z1, band, r, g, b, a);
        }
        else
        {
            HighlightGeometry.boxFrame(GEOM_EMITTER, x0, y0, z0, x1, y1, z1, band, r, g, b, a);
        }
    }

    private static void drawSpec(Matrix4f matrix, VertexConsumer vc, HighlightSpec spec, Vec3 camera)
    {
        drawSpec(matrix, vc, spec, 0.0D, 0.0D, 0.0D, camera);
    }

    private static void drawSpec(Matrix4f matrix, VertexConsumer vc, HighlightSpec spec,
            double ox, double oy, double oz, Vec3 camera)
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
            ribbon(matrix, vc, x0, y0, z0, x1, y1, z1, width * 1.6F, red, green, blue, lineAlpha);
            return;
        }
        if (spec.kind() == HighlightKind.BEAM)
        {
            ribbon(matrix, vc, x0 + spec.sizeX() * 0.5D, y0, z0 + spec.sizeZ() * 0.5D,
                    x0 + spec.sizeX() * 0.5D, y1, z0 + spec.sizeZ() * 0.5D, width * 2.2F, red, green, blue, lineAlpha);
            return;
        }
        if (spec.kind() == HighlightKind.QUAD)
        {
            quad(matrix, vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, red, green, blue, alpha);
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
                faceQuad(matrix, vc, spec.face(), ex0, ey0, ez0, ex1, ey1, ez1,
                        red, green, blue, fillAlpha, false);
            }
            if (lineAlpha > 0.0F)
            {
                emitBoxFrame(matrix, vc, ex0, ey0, ez0, ex1, ey1, ez1, band, spec.face(), red, green, blue, lineAlpha);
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
                emitBoxFill(matrix, vc, ex0, ey0, ez0, ex1, ey1, ez1, camera, red, green, blue, fillAlpha);
            }
            if (lineAlpha > 0.0F)
            {
                emitBoxFrame(matrix, vc, ex0, ey0, ez0, ex1, ey1, ez1, band, null, red, green, blue, lineAlpha);
            }
        }
    }

    private static void emitBoxFill(Matrix4f matrix, VertexConsumer vc,
            double ex0, double ey0, double ez0, double ex1, double ey1, double ez1,
            Vec3 camera, float r, float g, float b, float fa)
    {
        final boolean insideX = camera.x > ex0 && camera.x < ex1;
        final boolean insideY = camera.y > ey0 && camera.y < ey1;
        final boolean insideZ = camera.z > ez0 && camera.z < ez1;
        if (!insideX)
        {
            if (camera.x <= ex0) quad(matrix, vc, ex0, ey0, ez1, ex0, ey0, ez0, ex0, ey1, ez0, ex0, ey1, ez1, r, g, b, fa);
            else quad(matrix, vc, ex1, ey0, ez0, ex1, ey0, ez1, ex1, ey1, ez1, ex1, ey1, ez0, r, g, b, fa);
        }
        if (!insideY)
        {
            if (camera.y <= ey0) quad(matrix, vc, ex0, ey0, ez1, ex1, ey0, ez1, ex1, ey0, ez0, ex0, ey0, ez0, r, g, b, fa);
            else quad(matrix, vc, ex0, ey1, ez0, ex1, ey1, ez0, ex1, ey1, ez1, ex0, ey1, ez1, r, g, b, fa);
        }
        if (!insideZ)
        {
            if (camera.z <= ez0) quad(matrix, vc, ex0, ey0, ez0, ex1, ey0, ez0, ex1, ey1, ez0, ex0, ey1, ez0, r, g, b, fa);
            else quad(matrix, vc, ex1, ey0, ez1, ex0, ey0, ez1, ex0, ey1, ez1, ex1, ey1, ez1, r, g, b, fa);
        }
        if (insideX && insideY && insideZ)
        {
            quad(matrix, vc, ex0, ey0, ez1, ex1, ey0, ez1, ex1, ey1, ez1, ex0, ey1, ez1, r, g, b, fa);
            quad(matrix, vc, ex0, ey1, ez0, ex1, ey1, ez0, ex1, ey1, ez1, ex1, ey1, ez0, r, g, b, fa);
            quad(matrix, vc, ex0, ey0, ez0, ex1, ey0, ez0, ex1, ey1, ez0, ex0, ey1, ez0, r, g, b, fa);
            quad(matrix, vc, ex1, ey0, ez1, ex1, ey0, ez0, ex1, ey1, ez1, ex1, ey1, ez1, r, g, b, fa);
            quad(matrix, vc, ex0, ey0, ez1, ex0, ey0, ez0, ex0, ey1, ez0, ex0, ey1, ez1, r, g, b, fa);
            quad(matrix, vc, ex1, ey0, ez1, ex1, ey0, ez1, ex1, ey1, ez1, ex1, ey1, ez0, r, g, b, fa);
        }
    }

    private static void faceQuad(Matrix4f matrix, VertexConsumer vc, HighlightFace face,
            double x0, double y0, double z0, double x1, double y1, double z1,
            float r, float g, float b, float a, boolean bothSides)
    {
        switch (face)
        {
            case DOWN:
                quad(matrix, vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a);

                if (bothSides)
                {
                    quad(matrix, vc, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, r, g, b, a);
                }

                break;
            case UP:
                quad(matrix, vc, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, b, a);

                if (bothSides)
                {
                    quad(matrix, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, a);
                }

                break;
            case NORTH:
                quad(matrix, vc, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, a);

                if (bothSides)
                {
                    quad(matrix, vc, x1, y0, z0, x1, y1, z0, x0, y1, z0, x0, y0, z0, r, g, b, a);
                }

                break;
            case SOUTH:
                quad(matrix, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a);

                if (bothSides)
                {
                    quad(matrix, vc, x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1, r, g, b, a);
                }

                break;
            case WEST:
                quad(matrix, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a);

                if (bothSides)
                {
                    quad(matrix, vc, x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0, r, g, b, a);
                }

                break;
            case EAST:
                quad(matrix, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, a);

                if (bothSides)
                {
                    quad(matrix, vc, x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1, r, g, b, a);
                }

                break;
            default:
                break;
        }
    }

    private static void faceEdges(Matrix4f matrix, VertexConsumer vc, HighlightFace face,
            double x0, double y0, double z0, double x1, double y1, double z1,
            float width, float r, float g, float b, float a)
    {
        emitBoxFrame(matrix, vc, x0, y0, z0, x1, y1, z1, Math.max(0.004F, width * 0.56F), face, r, g, b, a);
    }

    private static void ribbon(Matrix4f matrix, VertexConsumer vc, double ax, double ay, double az,
            double bx, double by, double bz, float half, float r, float g, float b, float a)
    {
        geomMatrix = matrix;
        geomVc = vc;
        HighlightGeometry.prism(GEOM_EMITTER, ax, ay, az, bx, by, bz, half, r, g, b, a);
    }

    private static void quad(Matrix4f matrix, VertexConsumer vc,
            double x0, double y0, double z0, double x1, double y1, double z1,
            double x2, double y2, double z2, double x3, double y3, double z3,
            float r, float g, float b, float a)
    {
        if (captureBuf != null)
        {
            appendCapturedQuad(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a);
            return;
        }

        addVertex(matrix, vc, x0, y0, z0, r, g, b, a);
        addVertex(matrix, vc, x1, y1, z1, r, g, b, a);
        addVertex(matrix, vc, x2, y2, z2, r, g, b, a);
        addVertex(matrix, vc, x3, y3, z3, r, g, b, a);
    }

    private static void addVertex(Matrix4f matrix, VertexConsumer vc,
            double x, double y, double z, float r, float g, float b, float a)
    {
        if (matrix == null)
        {
            vc.vertex(x, y, z).color(r, g, b, a).endVertex();
        }
        else
        {
            vc.vertex(matrix, (float) x, (float) y, (float) z).color(r, g, b, a).endVertex();
        }
    }
}
