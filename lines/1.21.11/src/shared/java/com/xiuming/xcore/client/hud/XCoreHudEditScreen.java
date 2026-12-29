package com.xiuming.xcore.client.hud;

import java.util.ArrayList;
import java.util.List;

import com.xiuming.xcore.client.GuiDraw2D;
import com.xiuming.xcore.client.blur.ScreenBlur;
import com.xiuming.xcore.gui.GuiTheme;
import com.xiuming.xcore.hud.HudAnchor;
import com.xiuming.xcore.hud.HudPlacement;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class XCoreHudEditScreen extends Screen
{
    private static final int CHIP_H = 20;
    private static final int CHIP_GAP = 6;
    private static final int CHIP_TOP = 46;
    private static final int BUTTON_H = 20;
    private static final int BAR_H = 28;
    private static final int BAR_BOTTOM = 10;

    private final Screen parent;
    private final Component hint;
    private final GuiTheme theme;
    private final HudEditorTarget target;
    private final List<Chip> chips = new ArrayList<Chip>();

    private HudPlacement placement = new HudPlacement(HudAnchor.CROSSHAIR_RIGHT, 0, 0);
    private int panelW = 1;
    private int panelH = 1;
    private int originX;
    private int originY;
    private int dragStartOriginX;
    private int dragStartOriginY;
    private boolean dragging;
    private double grabX;
    private double grabY;

    private int barX;
    private int barY;
    private int barW;
    private int closeX;
    private int closeW;
    private int resetX;
    private int resetW;
    private boolean hasReset;

    private record ChipWidth(HudAnchor anchor, int w, String label)
    {
    }

    private record Chip(HudAnchor anchor, int x, int y, int w, int h, String label)
    {
    }

    public XCoreHudEditScreen(Screen parent, Component title, Component hint, HudEditorTarget target)
    {
        this(parent, title, hint, null, target);
    }

    public XCoreHudEditScreen(Screen parent, Component title, Component hint, GuiTheme theme,
                              HudEditorTarget target)
    {
        super(title == null ? Component.empty() : title);
        this.parent = parent;
        this.hint = hint == null ? Component.empty() : hint;
        this.theme = theme == null ? GuiTheme.dark() : theme;
        this.target = target;
    }

    @Override
    protected void init()
    {
        super.init();
        ScreenBlur.invalidate();
        final HudPlacement stored = this.target.placement();
        this.placement = stored == null ? new HudPlacement(HudAnchor.CROSSHAIR_RIGHT, 0, 0) : stored;
        final int[] size = this.target.measure(this.minecraft);
        this.panelW = Math.max(1, size[0]);
        this.panelH = Math.max(1, size[1]);
        this.syncOrigin();
        this.layout();
    }

    private void syncOrigin()
    {
        final int[] origin = this.placement.resolveOrigin(this.width, this.height, this.panelW, this.panelH);
        this.originX = origin[0];
        this.originY = origin[1];
    }

    private void layout()
    {
        this.chips.clear();
        final List<HudAnchor> anchors = this.target.anchors();
        final int available = Math.max(80, this.width - 16);
        final List<List<ChipWidth>> rows = new ArrayList<List<ChipWidth>>();
        List<ChipWidth> row = new ArrayList<ChipWidth>();
        int used = 0;

        if (anchors != null)
        {
            for (final HudAnchor anchor : anchors)
            {
                if (anchor == null)
                {
                    continue;
                }

                final String label = this.tr(anchor.translationKey());
                final int w = Math.min(available, Math.max(40, this.font.width(label) + 16));
                final int need = row.isEmpty() ? w : used + CHIP_GAP + w;

                if (!row.isEmpty() && need > available)
                {
                    rows.add(row);
                    row = new ArrayList<ChipWidth>();
                    used = 0;
                }

                row.add(new ChipWidth(anchor, w, label));
                used = row.size() == 1 ? w : used + CHIP_GAP + w;
            }
        }

        if (!row.isEmpty())
        {
            rows.add(row);
        }

        int y = CHIP_TOP;

        for (final List<ChipWidth> line : rows)
        {
            int total = 0;

            for (int i = 0; i < line.size(); i++)
            {
                total += line.get(i).w + (i == 0 ? 0 : CHIP_GAP);
            }

            int x = Math.max(8, (this.width - total) / 2);

            for (final ChipWidth item : line)
            {
                this.chips.add(new Chip(item.anchor, x, y, item.w, CHIP_H, item.label));
                x += item.w + CHIP_GAP;
            }

            y += CHIP_H + CHIP_GAP;
        }

        final String closeLabel = this.tr("xcore.ui.close");
        this.closeW = Math.max(44, this.font.width(closeLabel) + 16);
        this.hasReset = this.target.defaultPlacement() != null;
        final String resetLabel = this.tr("xcore.hud.editor.reset");
        this.resetW = Math.max(44, this.font.width(resetLabel) + 16);
        final int sampleW = this.font.width(this.tr("xcore.hud.editor.offset", "-800", "-800"));
        int width = 12 + sampleW + 16 + this.closeW + 12;

        if (this.hasReset)
        {
            width += this.resetW + 8;
        }

        this.barW = Math.min(Math.max(120, this.width - 16), width);
        this.barX = (this.width - this.barW) / 2;
        this.barY = this.height - BAR_H - BAR_BOTTOM;
        this.closeX = this.barX + this.barW - 12 - this.closeW;
        this.resetX = this.closeX - 8 - this.resetW;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        ScreenBlur.render(graphics, this.width, this.height, 0.0F);
        graphics.fill(0, 0, this.width, this.height, 0x55000000);
        final GuiDraw2D d = new GuiDraw2D(graphics);
        final int cx = this.width / 2;
        final int cy = this.height / 2;

        this.target.renderPreview(graphics, this.minecraft, this.originX, this.originY);

        final int cross = withAlpha(this.theme.textMuted(), 0x90);
        d.rect(cx - 7.0F, cy, 14.0F, 1.0F, cross);
        d.rect(cx, cy - 7.0F, 1.0F, 14.0F, cross);
        d.circle(cx, cy, 1.5F, cross);

        d.roundedOutline(this.originX - 1.0F, this.originY - 1.0F, this.panelW + 2.0F, this.panelH + 2.0F,
                7.0F, this.dragging ? 2.0F : 1.0F,
                this.dragging ? this.theme.accent() : withAlpha(this.theme.accent(), 0xD0));

        graphics.drawCenteredString(this.font, this.title, cx, 12, this.theme.text());

        if (!this.hint.getString().isEmpty())
        {
            graphics.drawCenteredString(this.font, this.hint, cx, 26, this.theme.textMuted());
        }

        for (final Chip chip : this.chips)
        {
            final boolean selected = chip.anchor == this.placement.anchor();
            final boolean hover = inside(mouseX, mouseY, chip.x, chip.y, chip.w, chip.h);
            final int fill = selected ? this.theme.accent() : withAlpha(this.theme.panelAlt(), 0xDD);
            d.roundedRect(chip.x, chip.y, chip.w, chip.h, 6.0F, fill);
            d.roundedOutline(chip.x, chip.y, chip.w, chip.h, 6.0F, selected || hover ? 1.5F : 1.0F,
                    selected || hover ? this.theme.accent() : this.theme.border());
            final String label = this.trimToWidth(chip.label, chip.w - 8);
            graphics.drawString(this.font, label,
                    chip.x + (chip.w - this.font.width(label)) / 2, chip.y + 6,
                    selected ? this.theme.background() : this.theme.text(), false);
        }

        d.roundedRect(this.barX, this.barY, this.barW, BAR_H, 8.0F, withAlpha(this.theme.panel(), 0xF2));
        d.roundedOutline(this.barX, this.barY, this.barW, BAR_H, 8.0F, 1.0F, this.theme.border());

        final String closeLabel = this.tr("xcore.ui.close");
        this.drawButton(graphics, d, this.closeX, this.closeW, closeLabel,
                inside(mouseX, mouseY, this.closeX, this.barY + 4, this.closeW, BUTTON_H), true);

        if (this.hasReset)
        {
            final String resetLabel = this.tr("xcore.hud.editor.reset");
            this.drawButton(graphics, d, this.resetX, this.resetW, resetLabel,
                    inside(mouseX, mouseY, this.resetX, this.barY + 4, this.resetW, BUTTON_H), false);
        }

        final String offset = this.tr("xcore.hud.editor.offset",
                String.valueOf(this.placement.offsetX()), String.valueOf(this.placement.offsetY()));
        final int rightEdge = this.hasReset ? this.resetX : this.closeX;
        final int offsetWidth = Math.max(0, rightEdge - 8 - (this.barX + 12));
        final String offsetText = this.trimToWidth(offset, offsetWidth);

        if (!offsetText.isEmpty())
        {
            graphics.drawString(this.font, offsetText, this.barX + 12, this.barY + 10,
                    this.theme.textMuted(), false);
        }
    }

    private void drawButton(GuiGraphics graphics, GuiDraw2D d, int x, int width, String label,
                            boolean hover, boolean primary)
    {
        final int y = this.barY + 4;
        final int fill = primary
                ? (hover ? this.theme.accent() : withAlpha(this.theme.accent(), 0xE0))
                : (hover ? this.theme.panelAlt() : withAlpha(this.theme.panelAlt(), 0xC8));
        final int border = primary || hover ? this.theme.accent() : this.theme.border();
        final int color = primary ? this.theme.background() : this.theme.text();
        d.roundedRect(x, y, width, BUTTON_H, 6.0F, fill);
        d.roundedOutline(x, y, width, BUTTON_H, 6.0F, hover ? 1.5F : 1.0F, border);
        final String text = this.trimToWidth(label, width - 8);
        graphics.drawString(this.font, text, x + (width - this.font.width(text)) / 2, y + 6, color, false);
    }

    private String trimToWidth(String text, int maxWidth)
    {
        if (maxWidth <= 0)
        {
            return "";
        }

        if (this.font.width(text) <= maxWidth)
        {
            return text;
        }

        String value = text;

        while (value.length() > 1 && this.font.width(value + "…") > maxWidth)
        {
            value = value.substring(0, value.length() - 1);
        }

        return value + "…";
    }

    private String tr(String key, Object... args)
    {
        return Component.translatable(key, args).getString();
    }

    private static int withAlpha(int argb, int alpha)
    {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (argb & 0x00FFFFFF);
    }

    private static boolean inside(double x, double y, int left, int top, int width, int height)
    {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private boolean handleClick(double mouseX, double mouseY, int button)
    {
        if (button != 0)
        {
            return false;
        }

        if (inside(mouseX, mouseY, this.closeX, this.barY + 4, this.closeW, BUTTON_H))
        {
            this.onClose();
            return true;
        }

        if (this.hasReset && inside(mouseX, mouseY, this.resetX, this.barY + 4, this.resetW, BUTTON_H))
        {
            this.applyDefault();
            return true;
        }

        for (final Chip chip : this.chips)
        {
            if (inside(mouseX, mouseY, chip.x, chip.y, chip.w, chip.h))
            {
                this.selectAnchor(chip.anchor);
                return true;
            }
        }

        if (inside(mouseX, mouseY, this.originX, this.originY, this.panelW, this.panelH))
        {
            this.dragging = true;
            this.grabX = mouseX;
            this.grabY = mouseY;
            this.dragStartOriginX = this.originX;
            this.dragStartOriginY = this.originY;
            return true;
        }

        return false;
    }

    private boolean handleDrag(double mouseX, double mouseY, int button, double dragX, double dragY)
    {
        if (!this.dragging || button != 0)
        {
            return false;
        }

        final int desiredX = this.dragStartOriginX + (int) Math.round(mouseX - this.grabX);
        final int desiredY = this.dragStartOriginY + (int) Math.round(mouseY - this.grabY);
        final HudPlacement moved = this.placement.withOrigin(desiredX, desiredY,
                this.width, this.height, this.panelW, this.panelH);

        if (!moved.equals(this.placement))
        {
            this.placement = moved;
            this.syncOrigin();
        }

        return true;
    }

    private boolean handleRelease(double mouseX, double mouseY, int button)
    {
        if (!this.dragging)
        {
            return false;
        }

        this.dragging = false;
        this.target.apply(this.placement);
        return true;
    }

    private void selectAnchor(HudAnchor anchor)
    {
        if (anchor == null || anchor == this.placement.anchor())
        {
            return;
        }

        this.placement = this.placement.withAnchor(anchor);
        this.syncOrigin();
        this.target.apply(this.placement);
    }

    private void applyDefault()
    {
        final HudPlacement fallback = this.target.defaultPlacement();

        if (fallback == null)
        {
            return;
        }

        this.placement = fallback;
        this.syncOrigin();
        this.target.apply(this.placement);
    }

    @Override
    public void onClose()
    {
        if (this.parent == null)
        {
            super.onClose();
        }
        else
        {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        return this.handleClick(event.x(), event.y(), event.button())
                || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY)
    {
        return this.handleDrag(event.x(), event.y(), event.button(), dragX, dragY)
                || super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        return this.handleRelease(event.x(), event.y(), event.button()) || super.mouseReleased(event);
    }
}
