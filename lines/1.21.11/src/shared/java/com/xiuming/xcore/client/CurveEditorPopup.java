package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;

import net.minecraft.client.gui.GuiGraphics;

import com.xiuming.xcore.config.ConfigText;

final class CurveEditorPopup
{
    private static String tr(String key, Object... args)
    {
        return ConfigText.format(key, args);
    }

    private final ConfigScreenBase screen;
    private OptionSpec spec;
    private boolean open;
    private final List<float[]> points = new ArrayList<float[]>();
    private int dragIndex = -1;
    private boolean draggingWindow;
    private float dragFromX;
    private float dragFromY;
    private int baseX;
    private int baseY;
    private int offsetX;
    private int offsetY;
    private long lastClickAt;
    private float lastClickX;
    private float lastClickY;

    CurveEditorPopup(ConfigScreenBase screen)
    {
        this.screen = screen;
    }

    boolean isOpen()
    {
        return this.open;
    }

    int pointCountForTest()
    {
        return this.points.size();
    }

    float pointPixelXForTest(int index)
    {
        return index >= 0 && index < this.points.size() ? this.toPixelX(this.points.get(index)[0]) : -1.0F;
    }

    float pointPixelYForTest(int index)
    {
        return index >= 0 && index < this.points.size() ? this.toPixelY(this.points.get(index)[1]) : -1.0F;
    }

    void open(OptionSpec optionSpec)
    {
        this.spec = optionSpec;
        this.open = true;
        this.offsetX = 0;
        this.offsetY = 0;
        this.dragIndex = -1;
        this.parse(this.screen.store.get(optionSpec.id()).asString());
    }

    private void close()
    {
        this.open = false;
        this.spec = null;
        this.dragIndex = -1;
        this.draggingWindow = false;
    }

    private void parse(String raw)
    {
        this.points.clear();

        if (raw != null)
        {
            for (final String part : raw.split(";"))
            {
                final String text = part.trim();

                if (text.isEmpty())
                {
                    continue;
                }

                final String[] pair = text.split(",");

                if (pair.length != 2)
                {
                    continue;
                }

                try
                {
                    final float x = Math.max(0.0F, Math.min(1.0F, Float.parseFloat(pair[0].trim())));
                    final float y = Math.max(0.0F, Math.min(1.0F, Float.parseFloat(pair[1].trim())));
                    this.points.add(new float[]{x, y});
                }
                catch (Throwable ignored)
                {

                }
            }
        }

        if (this.points.size() < 2)
        {
            this.points.clear();
            this.points.add(new float[]{0.0F, 0.0F});
            this.points.add(new float[]{1.0F, 1.0F});
        }

        this.points.sort(Comparator.comparingDouble(point -> point[0]));
    }

    private void commit()
    {
        if (this.spec == null)
        {
            return;
        }

        this.points.sort(Comparator.comparingDouble(point -> point[0]));
        final StringBuilder out = new StringBuilder();

        for (int i = 0; i < this.points.size(); i++)
        {
            if (i > 0)
            {
                out.append(';');
            }

            out.append(String.format(Locale.ROOT, "%.3f,%.3f",
                    Float.valueOf(this.points.get(i)[0]), Float.valueOf(this.points.get(i)[1])));
        }

        this.screen.store.set(this.spec.id(), OptionValue.ofString(out.toString()));
        this.screen.store.flush();
    }

    private int w()
    {
        return Math.min(Math.round(340.0F * this.screen.textScale()), this.screen.panelW() - 60);
    }

    private int h()
    {
        return Math.min(Math.round(280.0F * this.screen.textScale()), this.screen.panelH() - 60);
    }

    private int px()
    {
        return Math.max(10, Math.min(this.screen.panelW() - this.w() - 10,
                (this.screen.panelW() - this.w()) / 2 + this.offsetX));
    }

    private int py()
    {
        return Math.max(ConfigScreenBase.HEADER_H + 4, Math.min(this.screen.panelH() - this.h() - 10,
                (this.screen.panelH() - this.h()) / 2 + this.offsetY));
    }

    private int gridX()
    {
        return this.px() + 16;
    }

    private int gridY()
    {
        return this.py() + 34;
    }

    private int gridW()
    {
        return this.w() - 32;
    }

    private int gridH()
    {
        return this.h() - 66;
    }

    private float toPixelX(float x)
    {
        return this.gridX() + x * this.gridW();
    }

    private float toPixelY(float y)
    {
        return this.gridY() + (1.0F - y) * this.gridH();
    }

    void render(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        if (!this.open || this.spec == null)
        {
            return;
        }

        final int px = this.px();
        final int py = this.py();
        final int w = this.w();
        final int h = this.h();
        final int border = this.screen.theme.border();
        final int panel = ConfigScreenBase.tint(this.screen.theme.panel(), 0xFF);
        final int panelAlt = this.screen.theme.panelAlt();
        final int text = this.screen.theme.text();
        final int muted = this.screen.theme.textMuted();
        final int accent = this.screen.theme.accent();

        d.roundedRect(px, py, w, h, 7.0F, border);
        d.roundedRect(px + 1, py + 1, w - 2, h - 2, 6.0F, panel);

        final String title = this.screen.labelOf(this.spec);
        final String shownTitle = title.equals(tr("xcore.curve.title")) ? title : tr("xcore.curve.title_with", title);
        this.screen.drawText(graphics, this.screen.trimTo(shownTitle, w - 40), px + 10, py + 8,
                text, false);
        this.screen.drawText(graphics, this.screen.trimTo(tr("xcore.curve.hint"), w - 20),
                px + 10, py + h - 18, muted, false);

        final int closeX = px + w - 22;

        if (mouseX >= closeX && mouseX <= closeX + 14 && mouseY >= py + 4 && mouseY <= py + 18)
        {
            d.roundedRect(closeX, py + 4, 14, 14, 4, panelAlt);
        }

        this.screen.drawText(graphics, "x", closeX + 5, py + 8,
                mouseX >= closeX && mouseX <= closeX + 14 ? this.screen.theme.danger() : muted, false);

        final int gx = this.gridX();
        final int gy = this.gridY();
        final int gw = this.gridW();
        final int gh = this.gridH();

        d.rect(gx, gy, gw, gh, ConfigScreenBase.tint(panelAlt, 0x66));

        for (int i = 1; i < 5; i++)
        {
            d.rect(gx + gw * i / 5.0F, gy, 1.0F, gh, ConfigScreenBase.tint(border, 0x88));
            d.rect(gx, gy + gh * i / 5.0F, gw, 1.0F, ConfigScreenBase.tint(border, 0x88));
        }

        d.rect(gx, gy, gw, 1.0F, border);
        d.rect(gx, gy + gh, gw, 1.0F, border);
        d.rect(gx, gy, 1.0F, gh, border);
        d.rect(gx + gw, gy, 1.0F, gh, border);

        final StringBuilder raw = new StringBuilder();

        for (final float[] point : this.points)
        {
            if (raw.length() > 0)
            {
                raw.append(';');
            }

            raw.append(String.format(Locale.ROOT, "%.4f,%.4f", Float.valueOf(point[0]), Float.valueOf(point[1])));
        }

        final int perSpan = Math.max(16, Math.min(96, Math.max(8, gw / 3)));
        final List<float[]> samples = CurveMath.sample(raw.toString(), perSpan);
        final List<float[]> path = new ArrayList<float[]>();

        for (final float[] sample : samples)
        {
            path.add(new float[] {this.toPixelX(sample[0]), this.toPixelY(sample[1])});
        }

        d.polyline(path, 2.0F, accent);

        for (int i = 0; i < this.points.size(); i++)
        {
            final float cx = this.toPixelX(this.points.get(i)[0]);
            final float cy = this.toPixelY(this.points.get(i)[1]);
            final boolean hover = (mouseX - cx) * (mouseX - cx) + (mouseY - cy) * (mouseY - cy) < 49.0F;
            d.circle(cx, cy, hover || i == this.dragIndex ? 5.0F : 3.6F, text);
        }
    }

    boolean click(double mouseX, double mouseY, int button)
    {
        if (!this.open || this.spec == null)
        {
            return false;
        }

        final int px = this.px();
        final int py = this.py();

        if (mouseX < px || mouseX > px + this.w() || mouseY < py || mouseY > py + this.h())
        {
            this.close();
            return true;
        }

        final int closeX = px + this.w() - 22;

        if (mouseX >= closeX && mouseX <= closeX + 14 && mouseY >= py + 4 && mouseY <= py + 18)
        {
            this.close();
            return true;
        }

        if (mouseY <= py + 24)
        {
            if (button != 0)
            {
                return true;
            }

            this.draggingWindow = true;
            this.dragFromX = (float) mouseX;
            this.dragFromY = (float) mouseY;
            this.baseX = this.offsetX;
            this.baseY = this.offsetY;
            return true;
        }

        final int gx = this.gridX();
        final int gy = this.gridY();

        if (mouseX < gx || mouseX > gx + this.gridW() || mouseY < gy || mouseY > gy + this.gridH())
        {
            return true;
        }

        final int nearest = this.nearest((float) mouseX, (float) mouseY);

        if (button == 1)
        {
            if (nearest >= 0 && this.points.size() > 2)
            {
                this.points.remove(nearest);
                this.commit();
            }

            return true;
        }

        if (button != 0)
        {
            return true;
        }

        if (nearest >= 0)
        {
            this.dragIndex = nearest;
            return true;
        }

        final long now = System.currentTimeMillis();
        final boolean doubleClick = now - this.lastClickAt < 380L
                && Math.abs(mouseX - this.lastClickX) < 8.0F && Math.abs(mouseY - this.lastClickY) < 8.0F;
        this.lastClickAt = now;
        this.lastClickX = (float) mouseX;
        this.lastClickY = (float) mouseY;

        if (doubleClick && this.points.size() < 64)
        {
            this.points.add(new float[]{
                    Math.max(0.0F, Math.min(1.0F, (float) (mouseX - gx) / this.gridW())),
                    Math.max(0.0F, Math.min(1.0F, 1.0F - (float) (mouseY - gy) / this.gridH()))});
            this.commit();
        }

        return true;
    }

    private int nearest(float mouseX, float mouseY)
    {
        int best = -1;
        float bestDistance = 64.0F;

        for (int i = 0; i < this.points.size(); i++)
        {
            final float dx = this.toPixelX(this.points.get(i)[0]) - mouseX;
            final float dy = this.toPixelY(this.points.get(i)[1]) - mouseY;
            final float distance = dx * dx + dy * dy;

            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = i;
            }
        }

        return best;
    }

    boolean drag(double mouseX, double mouseY)
    {
        if (!this.open)
        {
            return false;
        }

        if (this.draggingWindow)
        {
            this.offsetX = this.baseX + Math.round((float) mouseX - this.dragFromX);
            this.offsetY = this.baseY + Math.round((float) mouseY - this.dragFromY);
            return true;
        }

        if (this.dragIndex >= 0 && this.dragIndex < this.points.size())
        {
            final int gx = this.gridX();
            final int gy = this.gridY();
            this.points.get(this.dragIndex)[0] = Math.max(0.0F, Math.min(1.0F,
                    (float) (mouseX - gx) / this.gridW()));
            this.points.get(this.dragIndex)[1] = Math.max(0.0F, Math.min(1.0F,
                    1.0F - (float) (mouseY - gy) / this.gridH()));
            return true;
        }

        return false;
    }

    boolean key(int keyCode)
    {
        if (keyCode == 256)
        {
            this.close();
        }
        else if (keyCode == 82)
        {
            this.points.clear();
            this.points.add(new float[]{0.0F, 0.0F});
            this.points.add(new float[]{1.0F, 1.0F});
            this.commit();
        }

        return true;
    }

    void release()
    {
        if (this.dragIndex >= 0)
        {
            this.dragIndex = -1;
            this.commit();
        }

        this.draggingWindow = false;
    }
}
