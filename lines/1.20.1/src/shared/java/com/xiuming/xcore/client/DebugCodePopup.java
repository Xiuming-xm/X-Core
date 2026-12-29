package com.xiuming.xcore.client;

import com.xiuming.xcore.config.ConfigText;
import com.xiuming.xcore.gui.GuiTheme;

import net.minecraft.client.gui.GuiGraphics;

final class DebugCodePopup
{
    private static String tr(String key, Object... args)
    {
        return ConfigText.format(key, args);
    }

    private final ConfigScreenBase screen;
    private boolean open;
    private String error = "";
    private boolean draggingWindow;
    private float dragFromX;
    private float dragFromY;
    private int baseX;
    private int baseY;
    private int offsetX;
    private int offsetY;

    DebugCodePopup(ConfigScreenBase screen)
    {
        this.screen = screen;
    }

    boolean isOpen()
    {
        return this.open;
    }

    void open()
    {
        this.open = true;
        this.error = "";
        this.offsetX = 0;
        this.offsetY = 0;
        this.draggingWindow = false;
        this.screen.beginDebugCodeEntry();
    }

    void close()
    {
        if (this.open)
        {
            this.screen.cancelDebugCodeEntry();
        }

        this.open = false;
        this.error = "";
        this.draggingWindow = false;
    }

    void submit()
    {
        if (!this.open)
        {
            return;
        }

        final String code = this.screen.debugCodeText();

        if (!ConfigUiSettings.verifyDeveloperCode(code))
        {
            this.error = tr("xcore.debug.verify.invalid");
            this.screen.beginDebugCodeEntry();
            return;
        }

        ConfigUiSettings.unlockDeveloper();
        this.screen.enableDebugAfterVerification();
        this.close();
    }

    private int w()
    {
        return Math.min(Math.round(300.0F * this.screen.textScale()), this.screen.panelW() - 40);
    }

    private int h()
    {
        return Math.min(Math.round(154.0F * this.screen.textScale()), this.screen.panelH() - 50);
    }

    private int px()
    {
        return Math.max(8, Math.min(this.screen.panelW() - this.w() - 8,
                (this.screen.panelW() - this.w()) / 2 + this.offsetX));
    }

    private int py()
    {
        return Math.max(ConfigScreenBase.HEADER_H + 4, Math.min(this.screen.panelH() - this.h() - 8,
                (this.screen.panelH() - this.h()) / 2 + this.offsetY));
    }

    private int buttonW(String label)
    {
        return Math.max(64, this.screen.textW(label) + 20);
    }

    private void drawButton(GuiGraphics graphics, GuiDraw2D d, int x, int y, int width, String label,
            boolean accent, boolean hover)
    {
        this.screen.box(d, x, y, width, 20.0F, 5.0F,
                accent ? this.screen.theme.accent()
                        : (hover ? this.screen.theme.panelAlt() : this.screen.theme.panel()),
                accent ? this.screen.theme.accent() : this.screen.theme.border());
        this.screen.drawText(graphics, label, x + (width - this.screen.textW(label)) / 2, y + 6,
                accent ? 0xFF10151C : this.screen.theme.text(), false);
    }

    void render(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        if (!this.open)
        {
            return;
        }

        final int px = this.px();
        final int py = this.py();
        final int w = this.w();
        final int h = this.h();
        final GuiTheme theme = this.screen.theme;
        final int panel = ConfigScreenBase.tint(theme.panel(), 0xFF);

        d.roundedRect(px, py, w, h, 7.0F, theme.border());
        d.roundedRect(px + 1, py + 1, w - 2, h - 2, 6.0F, panel);

        this.screen.drawText(graphics, tr("xcore.debug.verify.title"), px + 12, py + 8, theme.text(), false);
        this.screen.drawText(graphics, tr("xcore.debug.verify.prompt"), px + 12, py + 26, theme.textMuted(), false);

        final int fieldX = px + 12;
        final int fieldY = py + 46;
        final int fieldW = w - 24;
        final int fieldH = 22;
        this.screen.box(d, fieldX, fieldY, fieldW, fieldH, 5.0F, theme.panelAlt(), theme.accent());
        final String value = this.screen.editBuffer == null ? "" : this.screen.editBuffer;
        this.screen.recordTextField(this.screen.editId, value, fieldX + 7, fieldY + 7, fieldW - 14, 96);

        this.screen.drawTextSelection(graphics, d, this.screen.editId, value, fieldX + 7, fieldY + 7, fieldW - 14);

        if (value.isEmpty())
        {
            this.screen.drawText(graphics, tr("xcore.debug.verify.code"), fieldX + 7, fieldY + 7, theme.textMuted(), false);
        }
        else
        {
            this.screen.drawText(graphics, this.screen.trimTo(value, fieldW - 14), fieldX + 7, fieldY + 7, theme.text(), false);
        }

        if ((System.currentTimeMillis() / 500L) % 2L == 0L)
        {
            final int cursor = Math.min(this.screen.editCursor, value.length());
            final int cx = Math.min(fieldX + 7 + this.screen.textW(value.substring(0, cursor)), fieldX + fieldW - 7);
            d.rect(cx, fieldY + 5.0F, 1.0F, 12.0F, theme.accent());
        }

        final int buttonY = py + h - 30;
        final int cancelW = this.buttonW(tr("xcore.ui.close"));
        final int confirmW = this.buttonW(tr("xcore.debug.verify.confirm"));
        final int confirmX = px + 12;
        final int cancelX = px + w - 12 - cancelW;
        final boolean confirmHover = mouseX >= confirmX && mouseX <= confirmX + confirmW
                && mouseY >= buttonY && mouseY <= buttonY + 20;
        final boolean cancelHover = mouseX >= cancelX && mouseX <= cancelX + cancelW
                && mouseY >= buttonY && mouseY <= buttonY + 20;
        this.drawButton(graphics, d, confirmX, buttonY, confirmW, tr("xcore.debug.verify.confirm"), true, confirmHover);
        this.drawButton(graphics, d, cancelX, buttonY, cancelW, tr("xcore.ui.close"), false, cancelHover);

        if (!this.error.isEmpty())
        {
            this.screen.drawText(graphics, this.screen.trimTo(this.error, w - 24), px + 12, py + 78, theme.danger(), false);
        }
    }

    boolean click(double mouseX, double mouseY, int button)
    {
        if (!this.open)
        {
            return false;
        }

        final int px = this.px();
        final int py = this.py();
        final int w = this.w();
        final int h = this.h();

        if (mouseX < px || mouseX > px + w || mouseY < py || mouseY > py + h)
        {
            this.close();
            return true;
        }

        if (button == 0 && mouseY >= py && mouseY <= py + 24)
        {
            this.draggingWindow = true;
            this.dragFromX = (float) mouseX;
            this.dragFromY = (float) mouseY;
            this.baseX = this.offsetX;
            this.baseY = this.offsetY;
            return true;
        }

        if (button != 0)
        {
            return true;
        }

        final int buttonY = py + h - 30;
        final int cancelW = this.buttonW(tr("xcore.ui.close"));
        final int confirmW = this.buttonW(tr("xcore.debug.verify.confirm"));
        final int confirmX = px + 12;
        final int cancelX = px + w - 12 - cancelW;

        if (mouseX >= confirmX && mouseX <= confirmX + confirmW && mouseY >= buttonY && mouseY <= buttonY + 20)
        {
            this.submit();
            return true;
        }

        if (mouseX >= cancelX && mouseX <= cancelX + cancelW && mouseY >= buttonY && mouseY <= buttonY + 20)
        {
            this.close();
            return true;
        }

        return true;
    }

    boolean drag(double mouseX, double mouseY)
    {
        if (!this.open || !this.draggingWindow)
        {
            return false;
        }

        this.offsetX = this.baseX + (int) Math.round(mouseX - this.dragFromX);
        this.offsetY = this.baseY + (int) Math.round(mouseY - this.dragFromY);
        return true;
    }

    void release()
    {
        this.draggingWindow = false;
    }
}
