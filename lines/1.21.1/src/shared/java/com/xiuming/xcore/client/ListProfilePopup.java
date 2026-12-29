package com.xiuming.xcore.client;

import com.xiuming.xcore.config.ConfigText;
import com.xiuming.xcore.config.ListValue;
import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;

import net.minecraft.client.gui.GuiGraphics;

final class ListProfilePopup
{
    private static String tr(String key, Object... args)
    {
        return ConfigText.format(key, args);
    }

    private final ConfigScreenBase screen;
    private OptionSpec spec;
    private boolean open;
    private String error = "";
    private float scroll;
    private boolean draggingWindow;
    private float dragFromX;
    private float dragFromY;
    private int baseX;
    private int baseY;
    private int offsetX;
    private int offsetY;

    ListProfilePopup(ConfigScreenBase screen)
    {
        this.screen = screen;
    }

    boolean isOpen()
    {
        return this.open;
    }

    OptionSpec spec()
    {
        return this.spec;
    }

    void open(OptionSpec optionSpec)
    {
        this.spec = optionSpec;
        this.open = true;
        this.error = "";
        this.scroll = 0.0F;
        this.offsetX = 0;
        this.offsetY = 0;
        this.draggingWindow = false;
    }

    void close()
    {
        if (this.screen.profileEditActive())
        {
            this.screen.cancelProfileRename();
        }

        this.open = false;
        this.spec = null;
        this.error = "";
        this.draggingWindow = false;
    }

    private ListValue value()
    {
        return this.spec == null ? ListValue.empty() : this.screen.store.get(this.spec.id()).asListValue();
    }

    private int w()
    {
        return Math.min(Math.round(330.0F * this.screen.textScale()), this.screen.panelW() - 60);
    }

    private int h()
    {
        return Math.min(Math.round(270.0F * this.screen.textScale()), this.screen.panelH() - 80);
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

    private int rowH()
    {
        return 22;
    }

    private int listTop()
    {
        return this.py() + 76;
    }

    private int listBottom()
    {
        return this.py() + this.h() - 38;
    }

    private int visibleRows()
    {
        return Math.max(1, (this.listBottom() - this.listTop()) / this.rowH());
    }

    private float maxScroll()
    {
        final int count = this.value().profileNames().size();
        return Math.max(0, count - this.visibleRows()) * (float) this.rowH();
    }

    private void clampScroll()
    {
        this.scroll = Math.max(0.0F, Math.min(this.maxScroll(), this.scroll));
    }

    void scroll(double delta)
    {
        this.scroll -= (float) delta * 24.0F;
        this.clampScroll();
    }

    private int buttonW(String label)
    {
        return Math.max(52, this.screen.textW(label) + 18);
    }

    private void drawButton(GuiGraphics graphics, GuiDraw2D d, int x, int y, int width, int height, String label,
            boolean accent, boolean hover, boolean disabled)
    {
        final int border = this.screen.theme.border();
        this.screen.box(d, x, y, width, height, 5.0F,
                accent ? this.screen.theme.accent() : (hover && !disabled ? this.screen.theme.panelAlt() : this.screen.theme.panel()),
                accent ? this.screen.theme.accent() : border);
        this.screen.drawText(graphics, label, x + (width - this.screen.textW(label)) / 2, y + (height - 8) / 2,
                disabled ? this.screen.theme.textMuted() : (accent ? 0xFF10151C : this.screen.theme.text()), false);
    }

    void render(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        if (!this.open || this.spec == null)
        {
            return;
        }

        this.clampScroll();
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

        this.screen.drawText(graphics, tr("xcore.ui.instance.title"), px + 10, py + 8, text, false);
        final int closeX = px + w - 22;

        if (mouseX >= closeX && mouseX <= closeX + 14 && mouseY >= py + 4 && mouseY <= py + 18)
        {
            d.roundedRect(closeX, py + 4, 14, 14, 4, panelAlt);
        }

        this.screen.drawText(graphics, "x", closeX + 5, py + 8,
                mouseX >= closeX && mouseX <= closeX + 14 ? this.screen.theme.danger() : muted, false);
        this.screen.drawText(graphics, this.screen.trimTo(this.screen.labelOf(this.spec), w - 24), px + 10, py + 25,
                muted, false);

        final ListValue current = this.value();
        final boolean editing = this.screen.profileEditActive();
        final int fieldX = px + 10;
        final int fieldY = py + 43;
        final int fieldW = w - 44;
        this.screen.box(d, fieldX, fieldY, fieldW, 20.0F, 5.0F, panelAlt, editing ? accent : border);

        if (editing)
        {
            final String shown = this.screen.editBuffer == null ? "" : this.screen.editBuffer;
            this.screen.recordTextField(this.screen.editId, shown, fieldX + 7, fieldY + 6, fieldW - 14, 96);
            this.screen.drawTextSelection(graphics, d, this.screen.editId, shown, fieldX + 7, fieldY + 6, fieldW - 14);
            this.screen.drawText(graphics, this.screen.trimTo(shown, fieldW - 14), fieldX + 7, fieldY + 6, text, false);
            final int cursor = fieldX + 7 + Math.min(fieldW - 14,
                    this.screen.textW(shown.substring(0, Math.min(this.screen.editCursor, shown.length()))));
            d.rect(cursor, fieldY + 4.0F, 1.0F, 12.0F, accent);
            this.screen.drawText(graphics, tr("xcore.ui.instance.name_hint"), px + w - 30, fieldY + 6, muted, false);
        }
        else
        {
            this.screen.drawText(graphics, tr("xcore.ui.instance.hint"), fieldX + 7, fieldY + 6, muted, false);
        }

        final int top = this.listTop();
        final int bottom = this.listBottom();
        final int rowH = this.rowH();
        final int scissorX = px + 8;
        final int scissorRight = px + w - 8;
        final int first = (int) Math.floor(this.scroll / rowH);
        final int last = Math.min(current.profileNames().size() - 1, first + this.visibleRows() + 1);
        this.screen.enableScissor(graphics, scissorX, top, scissorRight, bottom);

        for (int i = first; i <= last; i++)
        {
            final String name = current.profileNames().get(i);
            final int y = top + i * rowH - Math.round(this.scroll);
            final boolean active = name.equals(current.activeProfile());
            final boolean hover = mouseX >= scissorX && mouseX <= scissorRight && mouseY >= y && mouseY < y + rowH - 1;
            final int rowFill = active ? ConfigScreenBase.tint(accent, 0x44) : (hover ? ConfigScreenBase.tint(panelAlt, 0xAA) : 0);
            if (rowFill != 0)
            {
                d.rect(scissorX, y, scissorRight - scissorX, rowH - 1.0F, rowFill);
            }

            this.screen.drawText(graphics, this.screen.trimTo(name, scissorRight - scissorX - 58), px + 14, y + 7,
                    active ? accent : text, false);

            if (active)
            {
                final String currentLabel = tr("xcore.ui.instance.current");
                this.screen.drawText(graphics, currentLabel, scissorRight - 8 - this.screen.textW(currentLabel), y + 7,
                        muted, false);
            }
        }

        if (current.profileNames().isEmpty())
        {
            this.screen.drawText(graphics, tr("xcore.ui.instance.empty"), px + 14, top + 8, muted, false);
        }

        graphics.disableScissor();

        if (this.maxScroll() > 0.0F)
        {
            final int trackH = bottom - top;
            final int thumbH = Math.max(16, Math.round(trackH * this.visibleRows() / (float) current.profileNames().size()));
            final int thumbY = top + (int) ((trackH - thumbH) * this.scroll / Math.max(1.0F, this.maxScroll()));
            d.roundedRect(px + w - 13, top, 3.0F, trackH, 1.5F, panelAlt);
            d.roundedRect(px + w - 13, thumbY, 3.0F, thumbH, 1.5F, muted);
        }

        final int btnY = py + h - 28;
        final int deleteW = this.buttonW(tr("xcore.ui.instance.delete"));
        final int renameW = this.buttonW(editing ? tr("xcore.ui.instance.done") : tr("xcore.ui.instance.rename"));
        final int newW = this.buttonW(tr("xcore.ui.instance.new"));
        int bx = px + 10;
        final boolean onlyOne = current.profileNames().size() <= 1;
        this.drawButton(graphics, d, bx, btnY, newW, 20, tr("xcore.ui.instance.new"), false,
                mouseX >= bx && mouseX <= bx + newW && mouseY >= btnY && mouseY <= btnY + 20, false);
        bx += newW + 6;
        this.drawButton(graphics, d, bx, btnY, renameW, 20,
                editing ? tr("xcore.ui.instance.done") : tr("xcore.ui.instance.rename"), editing,
                mouseX >= bx && mouseX <= bx + renameW && mouseY >= btnY && mouseY <= btnY + 20, false);
        bx += renameW + 6;
        this.drawButton(graphics, d, bx, btnY, deleteW, 20, tr("xcore.ui.instance.delete"), false,
                mouseX >= bx && mouseX <= bx + deleteW && mouseY >= btnY && mouseY <= btnY + 20, onlyOne);

        if (!this.error.isEmpty())
        {
            this.screen.drawText(graphics, this.screen.trimTo(this.error, w - 30), px + 10, py + h - 44,
                    this.screen.theme.danger(), false);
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
        final int w = this.w();
        final int h = this.h();
        final boolean editing = this.screen.profileEditActive();

        if (editing)
        {
            this.screen.handleTextFieldClick(mouseX, mouseY);
            final int btnY = py + h - 28;
            final int newW = this.buttonW(tr("xcore.ui.instance.new"));
            final int renameW = this.buttonW(tr("xcore.ui.instance.done"));
            final int renameX = px + 10 + newW + 6;
            if (mouseX >= renameX && mouseX <= renameX + renameW && mouseY >= btnY && mouseY <= btnY + 20)
            {
                this.screen.commitProfileRename();
                return true;
            }

            return true;
        }

        if (mouseX < px || mouseX > px + w || mouseY < py || mouseY > py + h)
        {
            this.close();
            return true;
        }

        final int closeX = px + w - 22;

        if (mouseX >= closeX && mouseX <= closeX + 14 && mouseY >= py + 4 && mouseY <= py + 18)
        {
            this.close();
            return true;
        }

        if (mouseY >= py && mouseY <= py + 38 && button == 0)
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

        final int top = this.listTop();
        final int bottom = this.listBottom();

        if (mouseY >= top && mouseY <= bottom && mouseX >= px + 8 && mouseX <= px + w - 8)
        {
            final int index = (int) Math.floor((mouseY - top + this.scroll) / this.rowH());

            if (index >= 0 && index < this.value().profileNames().size())
            {
                final String name = this.value().profileNames().get(index);
                this.switchTo(name);
            }

            return true;
        }

        final int btnY = py + h - 28;
        if (mouseY < btnY || mouseY > btnY + 20)
        {
            return true;
        }

        final ListValue current = this.value();
        final int newW = this.buttonW(tr("xcore.ui.instance.new"));
        final int renameW = this.buttonW(tr("xcore.ui.instance.rename"));
        final int deleteW = this.buttonW(tr("xcore.ui.instance.delete"));
        int bx = px + 10;

        if (mouseX >= bx && mouseX <= bx + newW)
        {
            this.createProfile(current);
            return true;
        }

        bx += newW + 6;

        if (mouseX >= bx && mouseX <= bx + renameW)
        {
            this.screen.beginProfileRename(this.spec, mouseX);
            this.error = "";
            return true;
        }

        bx += renameW + 6;

        if (mouseX >= bx && mouseX <= bx + deleteW)
        {
            this.deleteActive(current);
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

    private void switchTo(String name)
    {
        final ListValue current = this.value();
        this.screen.store.set(this.spec.id(), OptionValue.ofList(current.withActiveProfile(name)));
        this.screen.store.flush();
        this.screen.rebuild();

    }

    private void createProfile(ListValue current)
    {
        String name = null;

        for (int i = 1; i < 100000; i++)
        {
            final String candidate = tr("xcore.ui.instance.new_name", Integer.valueOf(i));

            if (!current.hasProfile(candidate))
            {
                name = candidate;
                break;
            }
        }

        if (name == null)
        {
            name = tr("xcore.ui.instance.new_name", Integer.valueOf(100000));
        }

        this.screen.store.set(this.spec.id(), OptionValue.ofList(
                current.withProfile(name, current.mode(), java.util.Collections.<String>emptyList())));
        this.screen.store.flush();
        this.screen.rebuild();
        this.error = "";
    }

    private void deleteActive(ListValue current)
    {
        if (current.profileNames().size() <= 1)
        {
            this.error = tr("xcore.ui.instance.last");
            return;
        }

        this.screen.store.set(this.spec.id(), OptionValue.ofList(current.withoutProfile(current.activeProfile())));
        this.screen.store.flush();
        this.screen.rebuild();
        this.error = "";
    }

    void applyRename(String text)
    {
        if (!this.open || this.spec == null)
        {
            return;
        }

        final String next = text == null ? "" : text.trim();
        final ListValue current = this.value();

        if (next.isEmpty())
        {
            this.error = tr("xcore.ui.instance.name_empty");
            return;
        }

        final String old = current.activeProfile();

        if (next.equals(old))
        {
            this.error = "";
            return;
        }

        if (current.hasProfile(next))
        {
            this.error = tr("xcore.ui.instance.name_exists");
            return;
        }

        this.screen.store.set(this.spec.id(), OptionValue.ofList(current.renameProfile(old, next)));
        this.screen.store.flush();
        this.screen.rebuild();
        this.error = "";
    }
}
