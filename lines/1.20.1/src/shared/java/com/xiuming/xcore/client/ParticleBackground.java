package com.xiuming.xcore.client;

import java.util.Random;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.gui.GuiGraphics;

public final class ParticleBackground
{
    private static final int MAX_LINES = 260;
    private static final int MAX_MOUSE_LINES = 96;
    private static final float MARGIN = 5.0F;
    private static final float TWO_PI = (float) (Math.PI * 2.0D);

    private final Random random = new Random();
    private float[] px = new float[0];
    private float[] py = new float[0];
    private float[] angles = new float[0];
    private float[] speedScale = new float[0];
    private float[] activation = new float[0];
    private int count;
    private float[] segPts = new float[0];
    private int[] segColors = new int[0];
    private float[] segWidths = new float[0];
    private int segCount;
    private int width = -1;
    private int height = -1;
    private long lastFrameNanos;

    public void render(GuiGraphics graphics, int screenWidth, int screenHeight, int mouseX, int mouseY,
            int density, double speed, int linkDistance, int mouseRadius, int opacityPercent,
            int lineColor, int particleColor, boolean mouseInfluence)
    {
        this.render(graphics, screenWidth, screenHeight, mouseX, mouseY, density, speed, linkDistance,
                mouseRadius, opacityPercent, lineColor, particleColor, mouseInfluence, 0.0F);
    }

    public void render(GuiGraphics graphics, int screenWidth, int screenHeight, int mouseX, int mouseY,
            int density, double speed, int linkDistance, int mouseRadius, int opacityPercent,
            int lineColor, int particleColor, boolean mouseInfluence, float lightMix)
    {
        final int desired = Math.max(10, Math.min(260, density));

        if (this.width != screenWidth || this.height != screenHeight)
        {
            this.width = screenWidth;
            this.height = screenHeight;
            this.reshape(desired, true);
        }
        else
        {
            this.reshape(desired, false);
        }

        final long now = System.nanoTime();
        float dt = this.lastFrameNanos == 0L ? 0.016F : (now - this.lastFrameNanos) / 1_000_000_000.0F;
        this.lastFrameNanos = now;
        dt = Math.max(0.001F, Math.min(dt, 0.08F));

        final float pxSpeed = (float) Math.max(0.0D, speed);
        final float link = Math.max(1.0F, linkDistance);
        final float linkSq = link * link;
        final float radius = Math.max(0.0F, mouseRadius);
        final float radiusSq = radius * radius;
        final boolean influence = mouseInfluence && radius > 0.0F;

        for (int i = 0; i < this.count; i++)
        {
            float angle = this.angles[i] + (this.random.nextFloat() - 0.5F) * 1.8F * dt;

            if (angle > Math.PI)
            {
                angle -= TWO_PI;
            }
            else if (angle < -Math.PI)
            {
                angle += TWO_PI;
            }

            this.angles[i] = angle;

            final float step = pxSpeed * this.speedScale[i] * dt;
            float x = this.px[i] + (float) Math.cos(angle) * step;
            float y = this.py[i] + (float) Math.sin(angle) * step;

            if (x < MARGIN)
            {
                x = MARGIN;
                this.angles[i] = (float) Math.PI - angle;
            }
            else if (x > this.width - MARGIN)
            {
                x = this.width - MARGIN;
                this.angles[i] = (float) Math.PI - angle;
            }

            if (y < MARGIN)
            {
                y = MARGIN;
                this.angles[i] = -this.angles[i];
            }
            else if (y > this.height - MARGIN)
            {
                y = this.height - MARGIN;
                this.angles[i] = -this.angles[i];
            }

            this.px[i] = x;
            this.py[i] = y;

            float target = 0.0F;

            if (influence)
            {
                final float dx = x - mouseX;
                final float dy = y - mouseY;
                final float distanceSq = dx * dx + dy * dy;

                if (distanceSq <= radiusSq)
                {
                    target = 1.0F - 0.55F * ((float) Math.sqrt(distanceSq) / radius);
                }
            }

            this.activation[i] += (target - this.activation[i]) * Math.min(1.0F, dt * 9.0F);

            if (this.activation[i] < 0.001F)
            {
                this.activation[i] = 0.0F;
            }
        }

        final float light = Math.max(0.0F, Math.min(1.0F, lightMix));
        final int adaptedLine = adaptForTheme(lineColor, light, 0.40F);
        final int adaptedParticle = adaptForTheme(particleColor, light, 0.30F);
        final int lineBaseAlpha = Math.max(0, Math.min(100, opacityPercent)) * 255 / 100;
        final int lineRgb = adaptedLine & 0x00FFFFFF;
        final float lineGain = 1.0F + 0.95F * light;
        final float baseActFactor = 0.35F + 0.30F * light;
        final boolean sdfLines = com.xiuming.xcore.client.sdf.SdfRectRenderer.linesAvailable();
        this.segCount = 0;
        int drawn = 0;

        for (int i = 0; i < this.count && drawn < MAX_LINES; i++)
        {
            for (int j = i + 1; j < this.count && drawn < MAX_LINES; j++)
            {
                final float dx = this.px[j] - this.px[i];
                final float dy = this.py[j] - this.py[i];
                final float distanceSq = dx * dx + dy * dy;

                if (distanceSq > linkSq || distanceSq <= 1.0F)
                {
                    continue;
                }

                final float distance = (float) Math.sqrt(distanceSq);
                final float fade = 1.0F - distance / link;

                if (fade <= 0.02F)
                {
                    continue;
                }

                final float act = (this.activation[i] + this.activation[j]) * 0.5F;
                final int alpha = (int) (Math.min(255.0F, lineBaseAlpha * lineGain) * fade * (baseActFactor + 0.9F * act));

                if (alpha < 2)
                {
                    continue;
                }

                this.queueOrDrawLine(graphics, sdfLines, this.px[i], this.py[i], this.px[j], this.py[j],
                        (Math.min(alpha, 255) << 24) | lineRgb);
                drawn++;
            }
        }

        if (influence)
        {
            final float mouseLink = Math.max(link, radius);
            final float mouseLinkSq = mouseLink * mouseLink;
            int mouseLines = 0;

            for (int i = 0; i < this.count && mouseLines < MAX_MOUSE_LINES; i++)
            {
                if (this.activation[i] < 0.08F)
                {
                    continue;
                }

                for (int j = i + 1; j < this.count && mouseLines < MAX_MOUSE_LINES; j++)
                {
                    if (this.activation[j] < 0.08F)
                    {
                        continue;
                    }

                    final float dx = this.px[j] - this.px[i];
                    final float dy = this.py[j] - this.py[i];
                    final float distanceSq = dx * dx + dy * dy;

                    if (distanceSq > mouseLinkSq || distanceSq <= 1.0F)
                    {
                        continue;
                    }

                    final float distance = (float) Math.sqrt(distanceSq);
                    final float fade = 1.0F - distance / mouseLink;

                    if (fade <= 0.02F)
                    {
                        continue;
                    }

                    final float act = Math.min(1.0F, (this.activation[i] + this.activation[j]) * 0.5F);
                    final int alpha = (int) (Math.min(255.0F, lineBaseAlpha * lineGain) * fade * (baseActFactor + 0.15F + 1.2F * act));

                    if (alpha < 2)
                    {
                        continue;
                    }

                    this.queueOrDrawLine(graphics, sdfLines, this.px[i], this.py[i], this.px[j], this.py[j],
                            (Math.min(alpha, 255) << 24) | lineRgb);
                    mouseLines++;
                }
            }
        }

        final int particleDraw = light > 0.01F
                ? boostAlpha(adaptedParticle, 0.72F + 0.28F * light) : adaptedParticle;
        final int dotR = light > 0.5F ? 2 : 1;

        if (sdfLines)
        {
            final float dotWidth = dotR * 2.0F + 0.6F;

            for (int i = 0; i < this.count; i++)
            {
                this.addSeg(this.px[i], this.py[i], this.px[i], this.py[i], particleDraw, dotWidth);
            }

            if (this.segCount > 0)
            {
                com.xiuming.xcore.client.sdf.SdfRectRenderer.segments(graphics, this.segPts, this.segColors,
                        this.segWidths, this.segCount);
            }
        }
        else
        {
            for (int i = 0; i < this.count; i++)
            {
                final int x = (int) this.px[i];
                final int y = (int) this.py[i];
                graphics.fill(x - dotR, y - dotR, x + dotR, y + dotR, particleDraw);
            }
        }
    }

    private void queueOrDrawLine(GuiGraphics graphics, boolean sdfLines, float x1, float y1, float x2, float y2,
            int argb)
    {
        if (sdfLines)
        {
            this.addSeg(x1, y1, x2, y2, argb, 1.0F);
        }
        else
        {
            drawLine(graphics, x1, y1, x2, y2, argb);
        }
    }

    private void addSeg(float x1, float y1, float x2, float y2, int argb, float width)
    {
        final int at = this.segCount;

        if (this.segPts.length < (at + 1) * 4)
        {
            final int cap = Math.max(16, at + 64);
            final float[] np = new float[cap * 4];
            final int[] nc = new int[cap];
            final float[] nw = new float[cap];
            System.arraycopy(this.segPts, 0, np, 0, at * 4);
            System.arraycopy(this.segColors, 0, nc, 0, at);
            System.arraycopy(this.segWidths, 0, nw, 0, at);
            this.segPts = np;
            this.segColors = nc;
            this.segWidths = nw;
        }

        this.segPts[at * 4] = x1;
        this.segPts[at * 4 + 1] = y1;
        this.segPts[at * 4 + 2] = x2;
        this.segPts[at * 4 + 3] = y2;
        this.segColors[at] = argb;
        this.segWidths[at] = width;
        this.segCount = at + 1;
    }

    private static int adaptForTheme(int argb, float light, float targetLum)
    {
        if (light <= 0.01F)
        {
            return argb;
        }
        final int a = (argb >>> 24) & 0xFF;
        float r = ((argb >>> 16) & 0xFF) / 255.0F;
        float g = ((argb >>> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;
        final float lum = 0.299F * r + 0.587F * g + 0.114F * b;
        if (lum > targetLum)
        {
            final float scale = targetLum / Math.max(0.05F, lum);
            final float mixed = 1.0F - light;
            r = r * (mixed + light * scale);
            g = g * (mixed + light * scale);
            b = b * (mixed + light * scale);
        }
        final int nr = Math.max(0, Math.min(255, Math.round(r * 255.0F)));
        final int ng = Math.max(0, Math.min(255, Math.round(g * 255.0F)));
        final int nb = Math.max(0, Math.min(255, Math.round(b * 255.0F)));
        return (a << 24) | (nr << 16) | (ng << 8) | nb;
    }

    private static int boostAlpha(int argb, float floor)
    {
        final int a = (argb >>> 24) & 0xFF;
        final int na = Math.max(a, Math.round(255.0F * Math.max(0.0F, Math.min(1.0F, floor))));
        return (na << 24) | (argb & 0x00FFFFFF);
    }

    private void reshape(int desired, boolean reset)
    {
        if (this.px.length < desired)
        {
            final float[] nextX = new float[desired];
            final float[] nextY = new float[desired];
            final float[] nextAngle = new float[desired];
            final float[] nextScale = new float[desired];
            final float[] nextActivation = new float[desired];
            System.arraycopy(this.px, 0, nextX, 0, this.count);
            System.arraycopy(this.py, 0, nextY, 0, this.count);
            System.arraycopy(this.angles, 0, nextAngle, 0, this.count);
            System.arraycopy(this.speedScale, 0, nextScale, 0, this.count);
            System.arraycopy(this.activation, 0, nextActivation, 0, this.count);
            this.px = nextX;
            this.py = nextY;
            this.angles = nextAngle;
            this.speedScale = nextScale;
            this.activation = nextActivation;
            this.count = Math.min(this.count, desired);
        }

        if (reset)
        {
            this.count = 0;
        }

        final int from = this.count;

        for (int i = from; i < desired; i++)
        {
            this.px[i] = MARGIN + this.random.nextFloat() * Math.max(1.0F, this.width - MARGIN * 2.0F);
            this.py[i] = MARGIN + this.random.nextFloat() * Math.max(1.0F, this.height - MARGIN * 2.0F);
            this.angles[i] = this.random.nextFloat() * TWO_PI;
            this.speedScale[i] = 0.65F + this.random.nextFloat() * 0.7F;
            this.activation[i] = 0.0F;
        }

        this.count = desired;

        for (int i = 0; i < this.count; i++)
        {
            if (this.px[i] < MARGIN)
            {
                this.px[i] = MARGIN;
            }
            else if (this.px[i] > this.width - MARGIN)
            {
                this.px[i] = Math.max(MARGIN, this.width - MARGIN);
            }

            if (this.py[i] < MARGIN)
            {
                this.py[i] = MARGIN;
            }
            else if (this.py[i] > this.height - MARGIN)
            {
                this.py[i] = Math.max(MARGIN, this.height - MARGIN);
            }
        }
    }

    private static void drawLine(GuiGraphics graphics, float x1, float y1, float x2, float y2, int argb)
    {
        final float dx = x2 - x1;
        final float dy = y2 - y1;
        final float length = (float) Math.sqrt(dx * dx + dy * dy);

        if (length < 1.0F)
        {
            return;
        }

        final PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x1, y1, 0.0F);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        graphics.fill(0, 0, (int) Math.ceil(length), 1, argb);
        pose.popPose();
    }
}
