package com.xiuming.xcore.client;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.gui.GuiTheme;
import com.xiuming.xcore.highlight.HighlightLabelSpec;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public final class HighlightLabelOverlay
{
    public static final HighlightLabelOverlay INSTANCE = new HighlightLabelOverlay();
    private static final double MAX_DISTANCE = 128.0D;
    private static final int ICON_SIZE = 16;

    private final Matrix4f projection = new Matrix4f();
    private final Matrix4f modelView = new Matrix4f();
    private double cameraX;
    private double cameraY;
    private double cameraZ;
    private boolean valid;

    private HighlightLabelOverlay()
    {
    }

    public void captureWorldFrame(PoseStack pose, Vec3 camera)
    {
        try
        {
            final Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix());

            if (pose != null)
            {
                view.mul(pose.last().pose());
            }

            final Matrix4f proj = readProjection();

            if (proj == null || camera == null)
            {
                this.valid = false;
                return;
            }

            this.modelView.set(view);
            this.projection.set(proj);
            this.cameraX = camera.x;
            this.cameraY = camera.y;
            this.cameraZ = camera.z;
            this.valid = true;
        }
        catch (Throwable ignored)
        {
            this.valid = false;
        }
    }

    private static Matrix4f readProjection()
    {
        try
        {
            final GpuBufferSlice slice = RenderSystem.getProjectionMatrixBuffer();

            if (slice == null)
            {
                return null;
            }

            try (GpuBuffer.MappedView view = RenderSystem.getDevice().createCommandEncoder().mapBuffer(slice, true, false))
            {
                final ByteBuffer data = view.data();

                if (data == null || data.remaining() < 64)
                {
                    return null;
                }

                final ByteBuffer copy = data.duplicate().order(ByteOrder.nativeOrder());
                copy.position(0);
                final FloatBuffer floats = copy.asFloatBuffer();

                if (floats.remaining() < 16)
                {
                    return null;
                }

                final Matrix4f matrix = new Matrix4f();
                matrix.set(floats);
                return matrix;
            }
        }
        catch (Throwable ignored)
        {
            return null;
        }
    }

    private static ItemStack resolveIcon(String key)
    {
        try
        {
            final Identifier id = Identifier.tryParse(key);

            if (id == null)
            {
                return ItemStack.EMPTY;
            }

            final net.minecraft.world.item.Item item = BuiltInRegistries.ITEM.getValue(id);

            if (item == null)
            {
                return ItemStack.EMPTY;
            }

            final ItemStack stack = new ItemStack(item);
            return stack.isEmpty() ? ItemStack.EMPTY : stack;
        }
        catch (Throwable ignored)
        {
            return ItemStack.EMPTY;
        }
    }

    public boolean isReady()
    {
        return this.valid;
    }

    public void render(GuiGraphics graphics)
    {
        if (graphics == null)
        {
            return;
        }

        try
        {
            if (!this.valid || !HighlightLabels.isEnabled())
            {
                return;
            }

            final Minecraft minecraft = Minecraft.getInstance();

            if (minecraft == null || minecraft.level == null || minecraft.getWindow() == null)
            {
                return;
            }

            final int guiWidth = minecraft.getWindow().getGuiScaledWidth();
            final int guiHeight = minecraft.getWindow().getGuiScaledHeight();

            if (guiWidth <= 0 || guiHeight <= 0)
            {
                return;
            }

            final List<HighlightLabelSpec> specs = HighlightLabels.INSTANCE.snapshot();

            if (specs.isEmpty())
            {
                return;
            }

            final ConfigStore store = DemoConfig.store();
            boolean showIcon = true;
            boolean showCount = true;
            boolean showDistance = true;
            GuiTheme theme = GuiTheme.terminalDark();

            if (store != null)
            {
                try
                {
                    showIcon = store.get("highlight.label.show_icon").asBoolean();
                    showCount = store.get("highlight.label.show_count").asBoolean();
                    showDistance = store.get("highlight.label.show_distance").asBoolean();
                    theme = store.get("ui.theme").asEnumIndex() == 1 ? GuiTheme.terminalLight() : GuiTheme.terminalDark();
                }
                catch (Throwable ignored)
                {
                }
            }

            final Font font = minecraft.font;
            final double[] screen = new double[2];
            int drawn = 0;

            for (int i = 0; i < specs.size() && drawn < HighlightLabels.MAX_LABELS; i++)
            {
                final HighlightLabelSpec spec = specs.get(i);

                if (!this.project(spec, guiWidth, guiHeight, screen))
                {
                    continue;
                }

                final List<String> lines = new ArrayList<String>();

                if (spec.lines() != null)
                {
                    lines.addAll(spec.lines());
                }

                if (showCount && spec.count() >= 0L)
                {
                    lines.add("\u00d7" + spec.count());
                }

                if (showDistance && spec.showDistance())
                {
                    lines.add(String.format(Locale.ROOT, "%.1fm", this.distanceTo(spec)));
                }

                ItemStack icon = ItemStack.EMPTY;

                if (showIcon && spec.iconItemKey() != null && !spec.iconItemKey().isEmpty())
                {
                    icon = resolveIcon(spec.iconItemKey());
                }

                final boolean hasIcon = !icon.isEmpty();
                final int lineHeight = font.lineHeight + 1;
                int textWidth = 0;

                for (int li = 0; li < lines.size(); li++)
                {
                    textWidth = Math.max(textWidth, font.width(lines.get(li)));
                }

                final int iconWidth = hasIcon ? ICON_SIZE + 2 : 0;
                final int contentWidth = Math.max(1, iconWidth + textWidth);
                final int contentHeight = Math.max(hasIcon ? ICON_SIZE : 0, lines.size() * lineHeight);
                final int padX = 4;
                final int padY = 3;
                final int boxWidth = contentWidth + padX * 2;
                final int boxHeight = contentHeight + padY * 2;

                float boxX = (float) (screen[0] + spec.offsetX() - boxWidth / 2.0D);
                float boxY = (float) (screen[1] + spec.offsetY() - boxHeight - 4.0D);

                if (boxX + boxWidth < 0.0F || boxX > guiWidth || boxY + boxHeight < 0.0F || boxY > guiHeight)
                {
                    continue;
                }

                boxX = Math.max(0.0F, Math.min(guiWidth - boxWidth, boxX));
                boxY = Math.max(0.0F, Math.min(guiHeight - boxHeight, boxY));

                int alpha = spec.alpha() >= 0 ? spec.alpha() : HighlightLabels.defaultAlpha();
                alpha = Math.max(0, Math.min(255, alpha));

                if (alpha <= 0)
                {
                    continue;
                }

                final GuiDraw2D draw = new GuiDraw2D(graphics);
                draw.roundedRect(boxX, boxY, boxWidth, boxHeight, 4.0F,
                        withAlpha(theme.panel(), (int) Math.round(alpha * 0.88D)));
                draw.roundedOutline(boxX, boxY, boxWidth, boxHeight, 4.0F, 1.0F, withAlpha(theme.border(), alpha));
                final int textTop = Math.round(boxY + (boxHeight - contentHeight) / 2.0F);

                if (hasIcon)
                {
                    graphics.renderItem(icon, Math.round(boxX + padX),
                            Math.round(boxY + (boxHeight - ICON_SIZE) / 2.0F));
                }

                final int textLeft = Math.round(boxX + padX + iconWidth);
                final int textColor = withAlpha(theme.text(), alpha);

                for (int li = 0; li < lines.size(); li++)
                {
                    graphics.drawString(font, lines.get(li), textLeft, textTop + li * lineHeight, textColor, false);
                }

                drawn++;
            }
        }
        catch (Throwable ignored)
        {
        }
    }

    private boolean project(HighlightLabelSpec spec, int guiWidth, int guiHeight, double[] out)
    {
        final double anchorX = spec.anchorX() + 0.5D;
        final double anchorY = spec.anchorY() + 1.0D;
        final double anchorZ = spec.anchorZ() + 0.5D;
        final double dx = anchorX - this.cameraX;
        final double dy = anchorY - this.cameraY;
        final double dz = anchorZ - this.cameraZ;

        if (dx * dx + dy * dy + dz * dz > MAX_DISTANCE * MAX_DISTANCE)
        {
            return false;
        }

        final Vector4f clip = new Vector4f((float) anchorX, (float) anchorY, (float) anchorZ, 1.0F);
        clip.mul(this.modelView);
        clip.mul(this.projection);

        if (clip.w <= 0.0001F)
        {
            return false;
        }

        final float ndcX = clip.x / clip.w;
        final float ndcY = clip.y / clip.w;

        if (ndcX < -1.2F || ndcX > 1.2F || ndcY < -1.2F || ndcY > 1.2F)
        {
            return false;
        }

        out[0] = (ndcX * 0.5F + 0.5F) * guiWidth;
        out[1] = (1.0D - (ndcY * 0.5F + 0.5F)) * guiHeight;
        return true;
    }

    private double distanceTo(HighlightLabelSpec spec)
    {
        final double dx = spec.anchorX() + 0.5D - this.cameraX;
        final double dy = spec.anchorY() + 1.0D - this.cameraY;
        final double dz = spec.anchorZ() + 0.5D - this.cameraZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static int withAlpha(int argb, int alpha)
    {
        final int a = Math.max(0, Math.min(255, alpha));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    public static boolean projectForTest(Matrix4f modelView, Matrix4f projection, double worldX, double worldY,
            double worldZ, int guiWidth, int guiHeight, double[] out)
    {
        if (modelView == null || projection == null || out == null || out.length < 2 || guiWidth <= 0
                || guiHeight <= 0)
        {
            return false;
        }

        final Vector4f clip = new Vector4f((float) worldX, (float) worldY, (float) worldZ, 1.0F);
        clip.mul(modelView);
        clip.mul(projection);

        if (clip.w <= 0.0001F)
        {
            return false;
        }

        final float ndcX = clip.x / clip.w;
        final float ndcY = clip.y / clip.w;

        if (ndcX < -1.2F || ndcX > 1.2F || ndcY < -1.2F || ndcY > 1.2F)
        {
            return false;
        }

        out[0] = (ndcX * 0.5F + 0.5F) * guiWidth;
        out[1] = (1.0D - (ndcY * 0.5F + 0.5F)) * guiHeight;
        return true;
    }
}
