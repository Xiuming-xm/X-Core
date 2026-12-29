package com.xiuming.xcore.client;

import com.xiuming.xcore.config.KeybindSettings;
import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;

import net.minecraft.client.gui.GuiGraphics;

import com.xiuming.xcore.config.ConfigText;

final class TriggerPopup
{
    private static String tr(String key, Object... args)
    {
        return ConfigText.format(key, args);
    }

    private final ConfigScreenBase screen;
    private String optionId;
    private int x;
    private int y;
    private int width = 330;
    private int height = 240;
    private boolean dragging;
    private float dragFromX;
    private float dragFromY;
    private int baseX;
    private int baseY;
    private int offsetX;
    private int offsetY;

    TriggerPopup(ConfigScreenBase screen)
    {
        this.screen = screen;
    }

    boolean isOpen()
    {
        return this.optionId != null;
    }

    void open(String settingsId, int anchorX, int anchorY)
    {
        this.optionId = settingsId;
        this.offsetX = 0;
        this.offsetY = 0;
        this.x = Math.max(8, (this.screen.panelW() - this.w()) / 2);
        this.y = Math.max(ConfigScreenBase.HEADER_H + 4, (this.screen.panelH() - this.h()) / 2);
    }

    private void close()
    {
        this.optionId = null;
        this.dragging = false;
        this.screen.onTriggerClosed();
    }

    int leftForTest()
    {
        return this.px();
    }

    int topForTest()
    {
        return this.py();
    }

    int wForTest()
    {
        return this.w();
    }

    int hForTest()
    {
        return this.h();
    }

    private KeybindSettings settings()
    {
        return this.screen.store.get(this.optionId).asKeybindSettings();
    }

    private void set(KeybindSettings next)
    {
        this.screen.store.set(this.optionId, OptionValue.ofKeybindSettings(next));
        this.screen.store.flush();
    }

    private int w()
    {
        return Math.min(Math.round(330.0F * this.screen.textScale()),
                Math.max(200, this.screen.panelW() - 16));
    }

    private int h()
    {
        return Math.min(Math.round(240.0F * this.screen.textScale()),
                Math.max(160, this.screen.panelH() - 32));
    }

    private int chipWidth(String label)
    {
        return Math.max(72, this.screen.textW(label) + 16);
    }

    private int px()
    {
        return Math.max(8, Math.min(this.screen.panelW() - this.w() - 8, this.x + this.offsetX));
    }

    private int py()
    {
        return Math.max(ConfigScreenBase.HEADER_H + 2,
                Math.min(this.screen.panelH() - this.h() - 8, this.y + this.offsetY));
    }

    void render(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        if (!this.isOpen())
        {
            return;
        }

        final OptionSpec spec = this.screen.specById(this.optionId);

        if (spec == null)
        {
            this.close();
            return;
        }

        final int px = this.px();
        final int py = this.py();
        final KeybindSettings settings = this.settings();
        final GuiThemeRef ref = new GuiThemeRef(this.screen.theme);

        d.roundedRect(px, py, this.w(), this.h(), 7.0F, ref.panel);
        d.roundedOutline(px, py, this.w(), this.h(), 7.0F, 1.0F, ref.border);

        this.screen.drawText(graphics, tr("xcore.trigger.title"), px + 10, py + 8, ref.text, false);

        final int closeX = px + this.w() - 20;

        if (mouseX >= closeX && mouseX <= closeX + 14 && mouseY >= py + 4 && mouseY <= py + 18)
        {
            d.roundedRect(closeX, py + 4, 14, 14, 4, ref.panelAlt);
        }

        this.screen.drawText(graphics, "x", closeX + 5, py + 8,
                mouseX >= closeX && mouseX <= closeX + 14 ? ref.danger : ref.muted, false);

        int rowY = py + 28;
        rowY = this.chipRow(graphics, d, tr("xcore.trigger.time"), rowY, new String[]{
                tr(KeybindSettings.ActivateOn.PRESS.labelKey()),
                tr(KeybindSettings.ActivateOn.RELEASE.labelKey()),
                tr(KeybindSettings.ActivateOn.BOTH.labelKey())}, settings.activateOn().ordinal());
        rowY = this.chipRow(graphics, d, tr("xcore.trigger.context"), rowY, new String[]{
                tr(KeybindSettings.Context.INGAME.labelKey()),
                tr(KeybindSettings.Context.GUI.labelKey()),
                tr(KeybindSettings.Context.ANY.labelKey())}, settings.context().ordinal());

        rowY = this.toggleRow(graphics, d, tr("xcore.trigger.allow_empty"), rowY, settings.allowEmpty());
        rowY = this.toggleRow(graphics, d, tr("xcore.trigger.allow_extra"), rowY, settings.allowExtraKeys());
        rowY = this.toggleRow(graphics, d, tr("xcore.trigger.order"), rowY, settings.orderSensitive());
        rowY = this.toggleRow(graphics, d, tr("xcore.trigger.exclusive"), rowY, settings.exclusive());
        rowY = this.toggleRow(graphics, d, tr("xcore.trigger.cancel_vanilla"), rowY, settings.cancelVanilla());

        final int noteGap = Math.max(11, Math.round(11.0F * this.screen.textScale()));
        this.screen.drawText(graphics, tr("xcore.trigger.note1"), px + 10, rowY + 4,
                ref.muted, false);
        this.screen.drawText(graphics, tr("xcore.trigger.note2"), px + 10, rowY + 4 + noteGap,
                ref.muted, false);

        final int resetW = Math.max(64, this.screen.textW(tr("xcore.ui.restore_default")) + 16);
        final int resetX = px + this.w() - 10 - resetW;

        screen.box(d, resetX, py + this.h() - 24, resetW, 18.0F, 5.0F, ref.panelAlt, ref.border);
        this.screen.drawText(graphics, tr("xcore.ui.restore_default"),
                resetX + (resetW - this.screen.textW(tr("xcore.ui.restore_default"))) / 2, py + this.h() - 19, ref.muted, false);
    }

    private int chipRow(GuiGraphics graphics, GuiDraw2D d, String label, int y, String[] labels, int selected)
    {
        final GuiThemeRef ref = new GuiThemeRef(this.screen.theme);
        final int px = this.px();
        this.screen.drawText(graphics, label, px + 10, y + 5, ref.muted, false);

        int chipX = px + 76;

        for (int i = 0; i < labels.length; i++)
        {
            final boolean on = i == selected;
            final int chipW = this.chipWidth(labels[i]);
            screen.box(d, chipX, y, chipW, 18.0F, 4.0F, ref.panelAlt, on ? ref.accent : ref.border);
            this.screen.drawText(graphics, labels[i],
                    chipX + (chipW - this.screen.textW(labels[i])) / 2, y + 5, on ? ref.accent : ref.text,
                    false);
            chipX += chipW + 6;
        }

        return y + 26;
    }

    private int toggleRow(GuiGraphics graphics, GuiDraw2D d, String label, int y, boolean value)
    {
        final GuiThemeRef ref = new GuiThemeRef(this.screen.theme);
        final int px = this.px();
        this.screen.drawText(graphics, label, px + 10, y + 2, ref.text, false);

        final int tx = px + this.w() - 44;
        d.roundedRect(tx, y, 28.0F, 14.0F, 7.0F, value ? ref.accent : ref.panelAlt);
        d.circle(tx + 7.0F + (value ? 14.0F : 0.0F), y + 7.0F, 4.5F, value ? 0xFFFFFFFF : ref.muted);
        return y + 22;
    }

    boolean click(double mouseX, double mouseY, int button)
    {
        if (!this.isOpen())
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

        final int closeX = px + this.w() - 20;

        if (mouseX >= closeX && mouseX <= closeX + 14 && mouseY >= py + 4 && mouseY <= py + 18)
        {
            this.close();
            return true;
        }

        if (mouseY <= py + 22)
        {
            this.dragging = true;
            this.dragFromX = (float) mouseX;
            this.dragFromY = (float) mouseY;
            this.baseX = this.offsetX;
            this.baseY = this.offsetY;
            return true;
        }

        final KeybindSettings settings = this.settings();
        int rowY = py + 28;

        if (mouseY >= rowY && mouseY <= rowY + 18)
        {
            final int index = this.chipIndex(mouseX, px,
                    new String[]{tr(KeybindSettings.ActivateOn.PRESS.labelKey()),
                            tr(KeybindSettings.ActivateOn.RELEASE.labelKey()),
                            tr(KeybindSettings.ActivateOn.BOTH.labelKey())});

            if (index >= 0)
            {
                this.set(settings.withActivateOn(KeybindSettings.ActivateOn.values()[index]));
            }

            return true;
        }

        rowY += 26;

        if (mouseY >= rowY && mouseY <= rowY + 18)
        {
            final int index = this.chipIndex(mouseX, px,
                    new String[]{tr(KeybindSettings.Context.INGAME.labelKey()),
                            tr(KeybindSettings.Context.GUI.labelKey()),
                            tr(KeybindSettings.Context.ANY.labelKey())});

            if (index >= 0)
            {
                this.set(settings.withContext(KeybindSettings.Context.values()[index]));
            }

            return true;
        }

        rowY += 26;

        final int[] rows = {0, 1, 2, 3, 4};

        for (final int index : rows)
        {
            final int ry = rowY + index * 22;

            if (mouseY >= ry && mouseY <= ry + 18 && mouseX >= px + 10)
            {
                switch (index)
                {
                    case 0:
                        this.set(settings.withAllowEmpty(!settings.allowEmpty()));
                        break;
                    case 1:
                        this.set(settings.withAllowExtraKeys(!settings.allowExtraKeys()));
                        break;
                    case 2:
                        this.set(settings.withOrderSensitive(!settings.orderSensitive()));
                        break;
                    case 3:
                        this.set(settings.withExclusive(!settings.exclusive()));
                        break;
                    default:
                        this.set(settings.withCancelVanilla(!settings.cancelVanilla()));
                        break;
                }

                return true;
            }
        }

        final int resetW = Math.max(64, this.screen.textW(tr("xcore.ui.restore_default")) + 16);

        if (mouseY >= py + this.h() - 24 && mouseX >= px + this.w() - 10 - resetW)
        {
            this.set(KeybindSettings.defaults());
            return true;
        }

        return true;
    }

    private int chipIndex(double mouseX, int px, String[] labels)
    {
        int chipX = px + 76;

        for (int i = 0; i < labels.length; i++)
        {
            final int chipW = this.chipWidth(labels[i]);

            if (mouseX >= chipX && mouseX <= chipX + chipW)
            {
                return i;
            }

            chipX += chipW + 6;
        }

        return -1;
    }

    boolean drag(double mouseX, double mouseY)
    {
        if (!this.isOpen() || !this.dragging)
        {
            return false;
        }

        this.offsetX = this.baseX + Math.round((float) mouseX - this.dragFromX);
        this.offsetY = this.baseY + Math.round((float) mouseY - this.dragFromY);
        return true;
    }

    boolean key(int keyCode)
    {
        if (keyCode == 256)
        {
            this.close();
        }

        return true;
    }

    private static final class GuiThemeRef
    {
        private final int panel;
        private final int panelAlt;
        private final int border;
        private final int text;
        private final int muted;
        private final int accent;
        private final int danger;

        private GuiThemeRef(com.xiuming.xcore.gui.GuiTheme theme)
        {
            this.panel = ConfigScreenBase.tint(theme.panel(), 0xFF);
            this.panelAlt = theme.panelAlt();
            this.border = theme.border();
            this.text = theme.text();
            this.muted = theme.textMuted();
            this.accent = theme.accent();
            this.danger = theme.danger();
        }
    }
}
