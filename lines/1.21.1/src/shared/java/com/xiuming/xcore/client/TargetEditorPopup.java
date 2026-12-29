package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.xiuming.xcore.config.ConfigText;
import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.ListKind;
import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;

import net.minecraft.client.gui.GuiGraphics;

final class TargetEditorPopup
{
    private static final int CONTENT_LEFT = 6;
    private static final int CONTENT_RIGHT_INSET = 22;
    private static final int DROP_ITEM_H = 18;
    private static final int TAB_FILTER = 0;
    private static final int TAB_STYLE = 1;
    private static final int STYLE_PANEL_W = 340;
    private static final int STYLE_PANEL_H = 122;
    private static final int STYLE_TOP_ROW_Y = 3;
    private static final int STYLE_TOP_ROW_H = 18;
    private static final int STYLE_TOP_TEXT_Y = STYLE_TOP_ROW_Y + (STYLE_TOP_ROW_H - 8) / 2;
    private static final int STYLE_TOP_CENTER_Y = STYLE_TOP_ROW_Y + STYLE_TOP_ROW_H / 2;
    private static final int STYLE_GRADIENT_BUTTON_X = 128;
    private static final int STYLE_GRADIENT_BUTTON_W = 40;
    private static final int STYLE_GRADIENT_TRACK_X = 176;
    private static final int STYLE_GRADIENT_TRACK_W = 84;
    private static final int STYLE_PALETTE_SIZE = 72;
    private static final int STYLE_HUE_W = 10;
    private static final String[] STYLE_CHANNEL_LABELS = {"R", "G", "B", "A"};

    private static String tr(String key, Object... args)
    {
        return ConfigText.format(key, args);
    }

    private final ConfigScreenBase screen;
    private OptionSpec spec;
    private int index;
    private ListKind kind;
    private String base = "";

    private ListTargets.Style legacyStyle;
    private String originalEntry = "";

    private int tab = TAB_FILTER;

    private ListTargets.Style style;
    private boolean styleDirty;

    private boolean styleCleared;

    private int styleDragMode;
    private boolean styleGradientDrag;
    private String styleColorEditKind;
    private String styleColorEditBuffer = "";
    private int styleColorEditCursor;
    private float styleColorHue;
    private boolean styleGradient;
    private float styleGradientSpeed = 1.0F;
    private final List<ListTargets.StateOption> props = new ArrayList<ListTargets.StateOption>();
    private final Map<String, String> selected = new LinkedHashMap<String, String>();

    private int propDrop = -1;
    private float propDropScroll;
    private boolean propDropClosing;
    private float propDropAnim;
    private String snbt = "";
    private int cursor;

    private int snbtHighlight = -1;
    private boolean snbtSelecting;
    private String error = "";
    private boolean open;
    private float scroll;
    private boolean draggingWindow;
    private float dragFromX;
    private float dragFromY;
    private int baseX;
    private int baseY;
    private int offsetX;
    private int offsetY;

    TargetEditorPopup(ConfigScreenBase screen)
    {
        this.screen = screen;
    }

    boolean isOpen()
    {
        return this.open;
    }

    void open(OptionSpec optionSpec, int entryIndex, String entry)
    {
        this.spec = optionSpec;
        this.index = entryIndex;
        this.kind = optionSpec.listKind();
        this.base = ListTargets.base(this.kind, entry);
        this.originalEntry = entry;
        this.legacyStyle = ListTargets.style(entry);
        this.tab = TAB_FILTER;
        this.styleDirty = false;
        this.styleCleared = false;
        this.styleDragMode = 0;
        this.styleGradientDrag = false;
        this.styleColorEditKind = null;
        this.styleColorEditBuffer = "";
        this.styleColorEditCursor = 0;
        final ListTargets.Style global = this.globalStyle();
        this.style = this.legacyStyle == null ? global : this.legacyStyle.inheritThrough(global);
        this.styleColorHue = ConfigScreenBase.rgbToHsv(this.style.color)[0];
        this.loadGradientState();
        this.resetPropDrop();
        this.propDropScroll = 0.0F;
        this.propDropClosing = false;
        this.propDropAnim = 0.0F;
        this.props.clear();
        this.selected.clear();
        this.error = "";
        this.scroll = 0.0F;
        this.offsetX = 0;
        this.offsetY = 0;

        if (this.kind == ListKind.BLOCK_TARGET)
        {
            this.props.addAll(ListTargets.blockProperties(this.base));
            final List<String[]> pairs = ListTargets.blockConditions(ListTargets.detail(this.kind, entry));

            if (pairs != null)
            {
                for (final String[] pair : pairs)
                {
                    this.selected.put(pair[0], pair[1]);
                }
            }

            this.snbt = "";
            this.cursor = 0;
        }
        else
        {
            this.snbt = ListTargets.detail(this.kind, entry);
            this.cursor = this.snbt.length();
        }

        this.snbtHighlight = -1;
        this.snbtSelecting = false;
        this.open = true;
    }

    private void close()
    {
        this.open = false;
        this.spec = null;
        this.draggingWindow = false;
        this.styleDragMode = 0;
        this.styleGradientDrag = false;
        this.styleColorEditKind = null;
        this.resetPropDrop();
        this.propDropClosing = false;
        this.propDropAnim = 0.0F;
    }

    private void cancel()
    {
        if (this.open && this.spec != null)
        {
            if (this.styleDirty)
            {
                this.writeEntryQuiet(this.originalEntry);

                if (this.styleGradient && this.isOwnGradientTarget())
                {
                    ConfigUiState.saveGradient(this.screen.store, false, this.styleGradientSpeed, "");
                }
            }
        }

        this.screen.rebuild();
        this.close();
    }

    private void openPropDrop(int index)
    {
        this.propDrop = index;
        this.propDropClosing = false;
        this.propDropAnim = 0.0F;
    }

    private void closePropDropAnimated()
    {
        if (this.propDrop >= 0 && this.propDrop < this.props.size())
        {
            this.propDropClosing = true;
        }
    }

    private void resetPropDrop()
    {
        this.propDrop = -1;
        this.propDropClosing = false;
        this.propDropAnim = 0.0F;
    }

    void stepAnimations(float dt)
    {
        if (this.propDrop < 0 || this.propDrop >= this.props.size())
        {
            this.propDropAnim = 0.0F;
            this.propDropClosing = false;
            return;
        }

        final float target = this.propDropClosing ? 0.0F : 1.0F;
        this.propDropAnim += (target - this.propDropAnim) * Math.min(1.0F, dt * 18.0F);

        if (Math.abs(target - this.propDropAnim) <= 0.01F)
        {
            this.propDropAnim = target;
        }

        if (this.propDropClosing && this.propDropAnim <= 0.01F)
        {
            this.resetPropDrop();
        }
    }

    private int w()
    {
        return Math.min(Math.round(460.0F * this.screen.textScale()), this.screen.panelW() - 60);
    }

    private int h()
    {
        final int baseH = this.tab == TAB_STYLE ? 360
                : (this.kind == ListKind.ENTITY_TARGET ? 244 : 364);
        return Math.min(Math.round(baseH * this.screen.textScale()), this.screen.panelH() - 80);
    }

    private int saveWidth()
    {
        return Math.max(52, this.screen.textW(tr("xcore.ui.save")) + 20);
    }

    private int cancelWidth()
    {
        return Math.max(52, this.screen.textW(tr("xcore.ui.cancel")) + 20);
    }

    private int contentRight(int px, int w)
    {
        return px + w - CONTENT_RIGHT_INSET;
    }

    private int saveX(int px, int w)
    {
        return this.contentRight(px, w) - this.saveWidth();
    }

    private int cancelX(int px, int w)
    {
        return this.saveX(px, w) - 6 - this.cancelWidth();
    }

    private int clearWidth()
    {
        return Math.max(64, this.screen.textW(tr("xcore.target.clear_conditions")) + 20);
    }

    private int clearStyleWidth()
    {
        return Math.max(84, this.screen.textW(tr("xcore.target.style.reset")) + 20);
    }

    private int clearStyleX(int px)
    {
        return px + 10 + (this.kind == ListKind.BLOCK_TARGET ? this.clearWidth() + 6 : 0);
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

    private int listTop()
    {
        return this.py() + 64;
    }

    private int listBottom()
    {
        return this.py() + this.h() - 36;
    }

    private int rowH()
    {
        return 24;
    }

    private int dropItemH()
    {
        return DROP_ITEM_H;
    }

    private int maxScroll()
    {
        return Math.max(0, this.props.size() * this.rowH() - (this.listBottom() - this.listTop()));
    }

    private void cycle(int propertyIndex)
    {
        if (propertyIndex < 0 || propertyIndex >= this.props.size())
        {
            return;
        }

        final ListTargets.StateOption option = this.props.get(propertyIndex);
        final String current = this.selected.get(option.name);
        String next = null;

        if (current == null || current.isEmpty())
        {
            next = option.values.isEmpty() ? null : option.values.get(0);
        }
        else
        {
            final int at = option.values.indexOf(current);
            next = at < 0 || at + 1 >= option.values.size() ? null : option.values.get(at + 1);
        }

        if (next == null)
        {
            this.selected.remove(option.name);
        }
        else
        {
            this.selected.put(option.name, next);
        }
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

        final String title = tr("xcore.target.title") + (this.kind == ListKind.BLOCK_TARGET ? tr("xcore.target.kind.block") : tr("xcore.target.kind.entity"));
        this.screen.drawText(graphics, title, px + 10, py + 8, text, false);
        final int closeX = px + w - 22;

        if (mouseX >= closeX && mouseX <= closeX + 14 && mouseY >= py + 4 && mouseY <= py + 18)
        {
            d.roundedRect(closeX, py + 4, 14, 14, 4, panelAlt);
        }

        this.screen.drawText(graphics, "x", closeX + 5, py + 8,
                mouseX >= closeX && mouseX <= closeX + 14 ? this.screen.theme.danger() : muted, false);
        this.screen.drawText(graphics, this.screen.trimTo(this.base, w - 24), px + 10, py + 26,
                muted, false);

        final String[] tabLabels = {tr("xcore.target.tab.filter"), tr("xcore.target.tab.style")};
        int tx = px + 10;

        for (int i = 0; i < tabLabels.length; i++)
        {
            final int tw = Math.max(64, this.screen.textW(tabLabels[i]) + 22);
            final boolean active = this.tab == i;
            final boolean hover = mouseX >= tx && mouseX <= tx + tw && mouseY >= py + 38 && mouseY <= py + 58;
            this.screen.box(d, tx, py + 38, tw, 20.0F, 4.0F, active ? accent : (hover ? panelAlt : panel),
                    active ? accent : border);
            this.screen.drawText(graphics, tabLabels[i], tx + (tw - this.screen.textW(tabLabels[i])) / 2, py + 44,
                    active ? 0xFF10151C : text, false);
            tx += tw + 6;
        }

        if (this.tab == TAB_STYLE)
        {
            this.syncGradientColor();
            this.renderStyle(graphics, d, mouseX, mouseY, px, py, w, h, text, muted, panelAlt, accent, border);
        }
        else if (this.kind == ListKind.BLOCK_TARGET)
        {
            this.renderBlock(graphics, d, mouseX, mouseY, px, w, text, muted, panelAlt, accent);
        }
        else
        {
            this.renderEntity(graphics, d, px, w, text, muted, panelAlt, accent);
        }

        final int btnY = py + h - 28;
        final int saveW = this.saveWidth();
        final int saveX = this.saveX(px, w);
        final int cancelW = this.cancelWidth();
        final int cancelX = this.cancelX(px, w);
        this.screen.box(d, saveX, btnY, saveW, 20.0F, 5.0F, accent, accent);
        this.screen.drawText(graphics, tr("xcore.ui.save"), saveX + (saveW - this.screen.textW(tr("xcore.ui.save"))) / 2, btnY + 6,
                0xFFFFFFFF, false);
        this.screen.box(d, cancelX, btnY, cancelW, 20.0F, 5.0F, panelAlt, border);
        this.screen.drawText(graphics, tr("xcore.ui.cancel"), cancelX + (cancelW - this.screen.textW(tr("xcore.ui.cancel"))) / 2, btnY + 6,
                text, false);

        if (this.tab == TAB_FILTER && this.kind == ListKind.BLOCK_TARGET)
        {
            final int clearW = this.clearWidth();
            this.screen.box(d, px + 10, btnY, clearW, 20.0F, 5.0F, panelAlt, border);
            this.screen.drawText(graphics, tr("xcore.target.clear_conditions"),
                    px + 10 + (clearW - this.screen.textW(tr("xcore.target.clear_conditions"))) / 2, btnY + 6, muted, false);
        }

        if (this.tab == TAB_STYLE)
        {
            final int csX = px + 10;
            final int csW = this.clearStyleWidth();
            this.screen.box(d, csX, btnY, csW, 20.0F, 5.0F, panelAlt, border);
            this.screen.drawText(graphics, tr("xcore.target.style.reset"),
                    csX + (csW - this.screen.textW(tr("xcore.target.style.reset"))) / 2, btnY + 6, muted, false);
        }

        if (!this.error.isEmpty())
        {
            this.screen.drawText(graphics, this.screen.trimTo(this.error, w - 30), px + 10,
                    py + h - 44, this.screen.theme.danger(), false);
        }
    }

    private int stylePanelX(int px, int w)
    {
        return px + Math.max(0, (w - STYLE_PANEL_W) / 2);
    }

    private int stylePanelY()
    {
        return this.listTop();
    }

    private int styleControlY(int row)
    {

        return this.listTop() + STYLE_PANEL_H + 2 + row * 19;
    }

    private int styleTrackX(int px, int w)
    {
        return this.stylePanelX(px, w) + 150;
    }

    private int styleTrackW()
    {
        return 132;
    }

    private void renderStyle(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY, int px, int py, int w, int h,
            int text, int muted, int panelAlt, int accent, int border)
    {
        final int sx = this.stylePanelX(px, w);
        final int sy = this.stylePanelY();
        final int argb = this.style.color;
        d.roundedRect(sx, sy, STYLE_PANEL_W, STYLE_PANEL_H, 6.0F, this.screen.theme.panel());
        d.roundedOutline(sx, sy, STYLE_PANEL_W, STYLE_PANEL_H, 6.0F, 1.0F, border);

        final int hexX = sx + 6;
        final int hexY = sy + STYLE_TOP_ROW_Y;
        final boolean hexEdit = "hex".equals(this.styleColorEditKind);
        final boolean hexHover = mouseX >= hexX && mouseX <= hexX + 118 && mouseY >= hexY && mouseY <= hexY + 18;

        if (hexEdit || hexHover)
        {
            d.roundedRect(hexX, hexY, 118, 18, 3.0F, panelAlt);
            d.roundedOutline(hexX, hexY, 118, 18, 3.0F, 1.0F, hexEdit ? accent : border);
        }

        if (hexEdit)
        {
            this.screen.drawText(graphics, "#" + this.styleColorEditBuffer, hexX + 4, sy + STYLE_TOP_TEXT_Y, text, false);
            final int cursorX = hexX + 4 + this.screen.textW("#" + this.styleColorEditBuffer.substring(0, this.styleColorEditCursor));
            d.rect(cursorX, sy + STYLE_TOP_TEXT_Y - 1.0F, 1.0F, 10.0F, accent);
        }
        else
        {
            this.screen.drawText(graphics, String.format("#%08X", Integer.valueOf(argb)), hexX + 4, sy + STYLE_TOP_TEXT_Y, text, false);
        }

        this.screen.box(d, sx + STYLE_PANEL_W - 58.0F, sy + STYLE_TOP_CENTER_Y - 6.0F, 30.0F, 12.0F, 3.0F, argb, border);

        final int bx = sx + STYLE_GRADIENT_BUTTON_X;
        final int by = sy + STYLE_TOP_ROW_Y;
        final int textY = by + (STYLE_TOP_ROW_H - 8) / 2;
        final boolean gradOn = this.styleGradient;
        final boolean hover = mouseX >= bx && mouseX <= bx + STYLE_GRADIENT_BUTTON_W
                && mouseY >= by && mouseY <= by + STYLE_TOP_ROW_H;
        this.screen.box(d, bx, by, STYLE_GRADIENT_BUTTON_W, STYLE_TOP_ROW_H, 3.0F,
                gradOn ? accent : (hover ? panelAlt : this.screen.theme.panel()), gradOn ? accent : border);
        final String label = tr("xcore.ui.color_gradient");
        this.screen.drawText(graphics, label, bx + (STYLE_GRADIENT_BUTTON_W - this.screen.textW(label)) / 2, textY,
                gradOn ? 0xFF10151C : text, false);
        final int trackX = sx + STYLE_GRADIENT_TRACK_X;
        final int trackW = STYLE_GRADIENT_TRACK_W;
        final int trackY = by + STYLE_TOP_ROW_H / 2;
        final float ratio = (this.styleGradientSpeed - 0.1F) / 2.9F;
        d.roundedRect(trackX, trackY - 1.5F, trackW, 3.0F, 1.5F, panelAlt);
        d.roundedRect(trackX, trackY - 1.5F, Math.max(2.0F, trackW * ratio), 3.0F, 1.5F, accent);
        d.circle(trackX + trackW * ratio, trackY, 4.0F, text);
        final String speedText = String.format(java.util.Locale.ROOT, "%.1fx", Float.valueOf(this.styleGradientSpeed));
        this.screen.drawText(graphics, speedText, trackX + trackW + 5, textY, muted, false);

        final float[] hsv = ConfigScreenBase.rgbToHsv(argb);
        final float hue = hsv[1] > 0.001F ? hsv[0] : this.styleColorHue;
        final int ppx = sx + 10;
        final int ppy = sy + 34;
        final int ps = STYLE_PALETTE_SIZE;
        final int strips = 36;
        for (int i = 0; i < strips; i++)
        {
            final float s = i / (float) (strips - 1);
            final float x0 = ppx + i * (ps / (float) strips);
            final float x1 = ppx + (i + 1) * (ps / (float) strips);
            d.gradientRect(x0, ppy, Math.max(1.0F, x1 - x0 + 0.5F), ps,
                    ConfigScreenBase.hsvToArgb(hue, s, 1.0F, 0xFF), ConfigScreenBase.hsvToArgb(hue, s, 0.0F, 0xFF));
        }
        d.rect(ppx - 1.0F, ppy - 1.0F, ps + 2.0F, 1.0F, border);
        d.rect(ppx - 1.0F, ppy + ps, ps + 2.0F, 1.0F, border);
        d.rect(ppx - 1.0F, ppy, 1.0F, ps, border);
        d.rect(ppx + ps, ppy, 1.0F, ps, border);
        final float markerX = ppx + ps * hsv[1];
        final float markerY = ppy + ps * (1.0F - hsv[2]);
        d.line(markerX - 4.0F, markerY, markerX + 4.0F, markerY, 1.0F, 0xFF000000);
        d.line(markerX, markerY - 4.0F, markerX, markerY + 4.0F, 1.0F, 0xFF000000);
        d.line(markerX - 2.5F, markerY, markerX + 2.5F, markerY, 1.0F, 0xFFFFFFFF);
        d.line(markerX, markerY - 2.5F, markerX, markerY + 2.5F, 1.0F, 0xFFFFFFFF);

        final int hx = ppx + ps + 6;
        final int hw = STYLE_HUE_W;
        final int segments = 6;
        final float segH = ps / (float) segments;
        for (int i = 0; i < segments; i++)
        {
            d.gradientRect(hx, ppy + i * segH, hw, segH + 0.5F,
                    ConfigScreenBase.hsvToArgb(i * 60.0F, 1.0F, 1.0F, 0xFF),
                    ConfigScreenBase.hsvToArgb((i + 1) * 60.0F, 1.0F, 1.0F, 0xFF));
        }
        d.rect(hx - 1.0F, ppy - 1.0F, hw + 2.0F, 1.0F, border);
        d.rect(hx - 1.0F, ppy + ps, hw + 2.0F, 1.0F, border);
        d.rect(hx - 1.0F, ppy, 1.0F, ps, border);
        d.rect(hx + hw, ppy, 1.0F, ps, border);
        final float hueY = ppy + ps * (hue / 360.0F);
        d.rect(hx - 2.0F, hueY - 1.0F, hw + 4.0F, 2.0F, 0xFF000000);
        d.rect(hx - 1.0F, hueY - 0.5F, hw + 2.0F, 1.0F, 0xFFFFFFFF);

        final int[] channels = {(argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF};
        final int numberBoxX = sx + STYLE_PANEL_W - 42;
        final int ctrackX = sx + 130;
        final int ctrackW = STYLE_PANEL_W - 130 - 76;
        for (int i = 0; i < 4; i++)
        {
            final int cy = sy + 32 + i * 20;
            final float cRatio = channels[i] / 255.0F;
            final boolean editing = STYLE_CHANNEL_LABELS[i].equals(this.styleColorEditKind);
            this.screen.drawText(graphics, STYLE_CHANNEL_LABELS[i], sx + 110, cy, muted, false);
            d.roundedRect(ctrackX, cy + 4.0F, ctrackW, 3.0F, 1.5F, panelAlt);
            d.roundedRect(ctrackX, cy + 4.0F, Math.max(2.0F, ctrackW * cRatio), 3.0F, 1.5F, accent);
            d.circle(ctrackX + ctrackW * cRatio, cy + 5.5F, 4.0F, text);
            if (editing)
            {
                d.roundedRect(numberBoxX, cy - 3.0F, 36.0F, 17.0F, 3.0F, panelAlt);
                d.roundedOutline(numberBoxX, cy - 3.0F, 36.0F, 17.0F, 3.0F, 1.0F, accent);
                this.screen.drawText(graphics, this.styleColorEditBuffer, numberBoxX + 3, cy, text, false);
                final int cursorX = numberBoxX + 3 + this.screen.textW(this.styleColorEditBuffer.substring(0, this.styleColorEditCursor));
                d.rect(cursorX, cy - 1.0F, 1.0F, 12.0F, accent);
            }
            else
            {
                final String number = String.valueOf(channels[i]);
                final boolean numberHover = mouseX >= numberBoxX && mouseX <= numberBoxX + 36
                        && mouseY >= cy - 3 && mouseY <= cy + 14;
                if (numberHover)
                {
                    d.roundedRect(numberBoxX, cy - 3.0F, 36.0F, 17.0F, 3.0F, panelAlt);
                }
                this.screen.drawText(graphics, number, sx + STYLE_PANEL_W - 10 - this.screen.textW(number), cy,
                        numberHover ? text : muted, false);
            }
        }

        this.renderStyleRow(graphics, d, mouseX, mouseY, px, w, 0, tr("xcore.target.style.through"), this.style.through ? 1 : 0, -1, text, muted, panelAlt, accent, border);
        this.renderStyleRow(graphics, d, mouseX, mouseY, px, w, 1, tr("xcore.target.style.faces"), this.style.renderFaces ? 1 : 0, -1, text, muted, panelAlt, accent, border);
        this.renderStyleRow(graphics, d, mouseX, mouseY, px, w, 2, tr("xcore.target.style.fill"), -1, this.style.fillOpacity, text, muted, panelAlt, accent, border);
        this.renderStyleRow(graphics, d, mouseX, mouseY, px, w, 3, tr("xcore.target.style.line"), -1, this.style.lineOpacity, text, muted, panelAlt, accent, border);
        this.renderStyleRow(graphics, d, mouseX, mouseY, px, w, 4, tr("xcore.target.style.width"), -1, this.style.width, text, muted, panelAlt, accent, border);
    }

    private void renderStyleRow(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY, int px, int w, int row,
            String label, int toggle, int slider, int text, int muted, int panelAlt, int accent, int border)
    {
        final int sx = this.stylePanelX(px, w);
        final int y = this.styleControlY(row);
        this.screen.drawText(graphics, this.screen.trimTo(label, 136), sx + 6, y + 6, text, false);

        if (toggle >= 0)
        {
            final int bx = sx + 238;
            final boolean hover = mouseX >= bx && mouseX <= bx + 92 && mouseY >= y && mouseY <= y + 18;
            this.screen.box(d, bx, y, 92.0F, 18.0F, 4.0F, toggle > 0 ? accent : (hover ? panelAlt : this.screen.theme.panel()),
                    toggle > 0 ? accent : border);
            final String state = toggle > 0 ? tr("xcore.ui.on") : tr("xcore.ui.off");
            this.screen.drawText(graphics, state, bx + (92 - this.screen.textW(state)) / 2, y + 5,
                    toggle > 0 ? 0xFF10151C : muted, false);
            return;
        }

        final int trackX = this.styleTrackX(px, w);
        final int trackW = this.styleTrackW();
        final float ratio = row == 4 ? (slider - 1) / 5.0F : slider / 100.0F;
        d.roundedRect(trackX, y + 8.0F, trackW, 3.0F, 1.5F, panelAlt);
        d.roundedRect(trackX, y + 8.0F, Math.max(2.0F, trackW * ratio), 3.0F, 1.5F, accent);
        d.circle(trackX + trackW * ratio, y + 9.5F, 4.0F, text);
        final String value = String.valueOf(slider);
        this.screen.drawText(graphics, value, sx + STYLE_PANEL_W - 12 - this.screen.textW(value), y + 6, muted, false);
    }

    private void renderBlock(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY, int px, int w,
            int text, int muted, int panelAlt, int accent)
    {
        final int top = this.listTop();
        final int bottom = this.listBottom();
        final int rowH = this.rowH();
        this.screen.enableScissor(graphics, px + CONTENT_LEFT, top, this.contentRight(px, w) + 2, bottom);
        final int first = (int) Math.floor(Math.max(0.0F, this.scroll) / (float) rowH);

        for (int row = 0; row <= (bottom - top) / rowH + 1; row++)
        {
            final int index = first + row;

            if (index < 0 || index >= this.props.size())
            {
                continue;
            }

            final ListTargets.StateOption option = this.props.get(index);
            final int y = top + index * rowH - Math.round(this.scroll);
            final boolean hover = mouseX >= px + CONTENT_LEFT && mouseX <= this.contentRight(px, w) && mouseY >= y
                    && mouseY < y + rowH;

            if (hover)
            {
                d.rect(px + CONTENT_LEFT, y, this.contentRight(px, w) - (px + CONTENT_LEFT), rowH - 1.0F, panelAlt);
            }

            this.screen.drawText(graphics, this.screen.trimTo(option.name, 150), px + 12, y + 7,
                    text, false);
            final String value = this.selected.get(option.name);
            final int bx = this.contentRight(px, w) - 128;
            this.screen.box(d, bx, y + 2.0F, 128.0F, 20.0F, 5.0F, panelAlt,
                    hover ? accent : this.screen.theme.border());
            this.screen.drawText(graphics,
                    this.screen.trimTo(value == null ? tr("xcore.target.any") : value, 112), bx + 7, y + 8,
                    value == null ? muted : accent, false);
        }

        if (this.props.isEmpty())
        {
            final String empty = this.base.startsWith("#") ? tr("xcore.target.tag_no_props")
                    : tr("xcore.target.no_props");
            this.screen.drawText(graphics, this.screen.trimTo(empty, this.contentRight(px, w) - (px + 14)), px + 14, top + 8, muted,
                    false);
        }

        graphics.disableScissor();

        if (this.maxScroll() > 0)
        {
            final int trackH = bottom - top;
            d.roundedRect(px + w - 14, top, 4.0F, trackH, 2.0F, panelAlt);
            final int thumbH = Math.max(16, trackH * trackH / Math.max(1, this.props.size() * rowH));
            final int thumbY = top + (int) ((trackH - thumbH) * this.scroll / Math.max(1, this.maxScroll()));
            d.roundedRect(px + w - 14, thumbY, 4.0F, thumbH, 2.0F, muted);
        }

        this.renderPropertyDropdown(graphics, d, mouseX, mouseY, px, w, panelAlt, accent, muted, text);
    }

    private int dropMenuX(int px, int w)
    {
        return this.contentRight(px, w) - 128;
    }

    private int dropMenuHeight(int propertyIndex)
    {
        return Math.min((this.props.get(propertyIndex).values.size() + 1) * this.dropItemH() + 2,
                this.listBottom() - this.listTop());
    }

    private int dropMenuY(int px, int w, int propertyIndex)
    {
        final int rowY = this.listTop() + propertyIndex * this.rowH() - Math.round(this.scroll);
        int menuY = rowY + this.rowH() - 2;

        if (menuY + this.dropMenuHeight(propertyIndex) > this.listBottom())
        {
            menuY = this.listBottom() - this.dropMenuHeight(propertyIndex);
        }

        return Math.max(this.listTop(), menuY);
    }

    private float dropMaxScroll(int propertyIndex, int menuH)
    {
        return Math.max(0, (this.props.get(propertyIndex).values.size() + 1) * this.dropItemH() - (menuH - 2));
    }

    private void renderPropertyDropdown(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY, int px, int w,
            int panelAlt, int accent, int muted, int text)
    {
        if (this.propDrop < 0 || this.propDrop >= this.props.size())
        {
            return;
        }

        final ListTargets.StateOption option = this.props.get(this.propDrop);
        final int menuX = this.dropMenuX(px, w);
        final int menuW = 128;
        final int menuY = this.dropMenuY(px, w, this.propDrop);
        final int fullH = this.dropMenuHeight(this.propDrop);
        final float anim = Math.max(0.0F, Math.min(1.0F, this.propDropAnim));
        final float eased = 1.0F - (1.0F - anim) * (1.0F - anim) * (1.0F - anim);
        final int menuH = Math.max(0, Math.round(fullH * eased));
        final int itemH = this.dropItemH();
        final float maxDrop = this.dropMaxScroll(this.propDrop, fullH);
        this.propDropScroll = Math.max(0.0F, Math.min(maxDrop, this.propDropScroll));
        final String current = this.selected.get(this.props.get(this.propDrop).name);
        final int selectedIndex = current == null || current.isEmpty() ? 0
                : option.values.indexOf(current) + 1;

        if (menuH <= 1)
        {
            return;
        }

        this.screen.enableScissor(graphics, menuX, menuY, menuX + menuW, menuY + menuH);
        this.screen.box(d, menuX, menuY, menuW, menuH, 5.0F, panelAlt, this.screen.theme.border());
        final int first = (int) Math.floor(this.propDropScroll / itemH);

        for (int i = first; i <= first + menuH / itemH + 1; i++)
        {
            if (i < 0 || i > option.values.size())
            {
                continue;
            }

            final int itemY = menuY + 2 + i * itemH - Math.round(this.propDropScroll);
            final boolean hover = !this.propDropClosing && mouseX >= menuX && mouseX <= menuX + menuW
                    && mouseY >= itemY && mouseY < itemY + itemH;
            final String label = i == 0 ? tr("xcore.target.any") : option.values.get(i - 1);

            if (hover)
            {
                d.rect(menuX + 1, itemY, menuW - 2.0F, itemH - 1.0F, accent);
            }
            else if (i == selectedIndex)
            {
                d.rect(menuX + 1, itemY, menuW - 2.0F, itemH - 1.0F, this.screen.theme.panel());
            }

            this.screen.drawText(graphics, this.screen.trimTo(label, menuW - 16), menuX + 8,
                    itemY + (itemH - 8) / 2, hover ? 0xFF10151C : (i == selectedIndex ? accent : text), false);
        }

        if (maxDrop > 0.0F)
        {
            final int trackH = Math.max(0, menuH - 4);
            final int thumbH = Math.max(8, Math.round(trackH * Math.max(1, menuH - 2) / (float) ((option.values.size() + 1)
                    * itemH)));
            final int thumbY = menuY + 2 + Math.round((trackH - thumbH) * this.propDropScroll / maxDrop);
            d.roundedRect(menuX + menuW - 6, menuY + 2, 3.0F, trackH, 1.5F, this.screen.theme.panel());
            d.roundedRect(menuX + menuW - 6, thumbY, 3.0F, thumbH, 1.5F, muted);
        }

        graphics.disableScissor();
    }

    private void renderEntity(GuiGraphics graphics, GuiDraw2D d, int px, int w, int text, int muted,
            int panelAlt, int accent)
    {
        final int fieldX = px + 10;
        final int fieldY = this.listTop();
        this.screen.box(d, fieldX, fieldY, this.contentRight(px, w) - fieldX, 24.0F, 5.0F, panelAlt,
                accent);
        int start = 0;

        while (start < this.cursor && this.screen.textW(this.snbt.substring(start, this.cursor)) > w - 48)
        {
            start++;
        }

        if (this.snbtHasSelection())
        {
            final int a = Math.max(start, Math.min(this.cursor, this.snbtHighlight));
            final int b = Math.min(this.snbt.length(), Math.max(this.cursor, this.snbtHighlight));

            if (b > a)
            {
                final int sx1 = fieldX + 7 + this.screen.textW(this.snbt.substring(start, a));
                final int sx2 = Math.min(this.contentRight(px, w) - 7,
                        fieldX + 7 + this.screen.textW(this.snbt.substring(start, b)));
                d.rect(sx1, fieldY + 4.0F, Math.max(0, sx2 - sx1), 16.0F,
                        ConfigScreenBase.tint(accent, 0x66));
            }
        }

        final String shown = this.snbt.substring(start);
        this.screen.drawText(graphics, this.screen.trimTo(shown, this.contentRight(px, w) - fieldX - 14), fieldX + 7, fieldY + 8,
                text, false);
        final int caret = fieldX + 7 + this.screen.textW(this.snbt.substring(start, this.cursor));
        final int caretH = this.screen.caretHeight();
        d.rect(caret, fieldY + 12 - caretH / 2.0F, 1.0F, caretH, accent);
        final String hint = tr("xcore.target.snbt.hint1");
        this.screen.drawText(graphics, this.screen.trimTo(hint, this.contentRight(px, w) - (px + 12)), px + 12,
                fieldY + 34, muted, false);
        final String example = tr("xcore.target.snbt.hint2");
        this.screen.drawText(graphics, this.screen.trimTo(example, this.contentRight(px, w) - (px + 12)), px + 12,
                fieldY + 48, muted, false);
        final String empty = tr("xcore.target.snbt.hint3");
        this.screen.drawText(graphics, this.screen.trimTo(empty, this.contentRight(px, w) - (px + 12)), px + 12,
                fieldY + 62, muted, false);
    }

    boolean click(double mouseX, double mouseY, int button)
    {
        if (!this.open)
        {
            return false;
        }

        if (this.propDropClosing)
        {
            this.resetPropDrop();
        }

        final int px = this.px();
        final int py = this.py();
        final int w = this.w();
        final int h = this.h();

        if (mouseX < px || mouseX > px + w || mouseY < py || mouseY > py + h)
        {
            this.cancel();
            return true;
        }

        if (this.tab == TAB_FILTER && this.propDrop >= 0 && this.propDrop < this.props.size())
        {
            final int openIndex = this.propDrop;
            final int menuX = this.dropMenuX(px, w);
            final int menuW = 128;
            final int menuY = this.dropMenuY(px, w, openIndex);
            final int menuH = this.dropMenuHeight(openIndex);
            final ListTargets.StateOption option = this.props.get(openIndex);

            if (mouseX >= menuX && mouseX <= menuX + menuW && mouseY >= menuY && mouseY <= menuY + menuH)
            {
                if (button == 0 && this.propDropAnim >= 0.98F && mouseX <= menuX + menuW - 8)
                {
                    final int item = (int) Math.floor((mouseY - menuY - 2 + this.propDropScroll) / this.dropItemH());

                    if (item >= 0 && item <= option.values.size())
                    {
                        if (item == 0)
                        {
                            this.selected.remove(option.name);
                        }
                        else
                        {
                            this.selected.put(option.name, option.values.get(item - 1));
                        }
                    }
                }

                this.closePropDropAnimated();
                return true;
            }

            final int rowY = this.listTop() + openIndex * this.rowH() - Math.round(this.scroll);
            final int bx = this.dropMenuX(px, w);
            final boolean clickedAnchor = this.kind == ListKind.BLOCK_TARGET && mouseX >= bx && mouseX <= bx + menuW
                    && mouseY >= rowY + 2 && mouseY <= rowY + 22;
            this.closePropDropAnimated();

            if (clickedAnchor)
            {
                return true;
            }
        }

        final int closeX = px + w - 22;

        if (mouseX >= closeX && mouseX <= closeX + 14 && mouseY >= py + 4 && mouseY <= py + 18)
        {
            this.cancel();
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

        if (button != 0)
        {
            return true;
        }

        if (mouseY >= py + 38 && mouseY <= py + 58)
        {
            final String[] labels = {tr("xcore.target.tab.filter"), tr("xcore.target.tab.style")};
            int tx = px + 10;

            for (int i = 0; i < labels.length; i++)
            {
                final int tw = Math.max(64, this.screen.textW(labels[i]) + 22);

                if (mouseX >= tx && mouseX <= tx + tw)
                {
                    this.switchTab(i);
                    return true;
                }

                tx += tw + 6;
            }
        }

        if (this.tab == TAB_FILTER && this.kind == ListKind.ENTITY_TARGET
                && mouseX >= px + 10 && mouseX <= this.contentRight(px, w)
                && mouseY >= this.listTop() && mouseY <= this.listTop() + 24)
        {
            final int index = this.snbtIndexAt(mouseX, px, w);
            this.cursor = index;
            this.snbtHighlight = index;
            this.snbtSelecting = true;
            return true;
        }

        final int btnY = py + h - 28;

        if (mouseY >= btnY && mouseY <= btnY + 20)
        {
            if (this.tab == TAB_FILTER && this.kind == ListKind.BLOCK_TARGET && mouseX >= px + 10
                    && mouseX <= px + 10 + this.clearWidth())
            {
                this.selected.clear();
                this.resetPropDrop();
                return true;
            }

            if (this.tab == TAB_STYLE)
            {
                final int csX = px + 10;

                if (mouseX >= csX && mouseX <= csX + this.clearStyleWidth())
                {
                    this.resetStyleToGlobal();
                    return true;
                }
            }

            final int saveX = this.saveX(px, w);

            if (mouseX >= saveX && mouseX <= saveX + this.saveWidth())
            {
                this.save();
                return true;
            }

            final int cancelX = this.cancelX(px, w);

            if (mouseX >= cancelX && mouseX <= cancelX + this.cancelWidth())
            {
                this.cancel();
                return true;
            }
        }

        if (this.tab == TAB_STYLE)
        {
            this.clickStyle(mouseX, mouseY, px, w);
            return true;
        }

        if (this.kind == ListKind.BLOCK_TARGET && mouseY >= this.listTop() && mouseY < this.listBottom())
        {
            final int row = (int) Math.floor((mouseY - this.listTop() + this.scroll) / this.rowH());

            if (row >= 0 && row < this.props.size())
            {
                final int rowY = this.listTop() + row * this.rowH() - Math.round(this.scroll);
                final int bx = this.dropMenuX(px, w);

                if (mouseX >= bx && mouseX <= bx + 128 && mouseY >= rowY + 2 && mouseY <= rowY + 22)
                {
                    if (this.propDrop == row)
                    {
                        this.closePropDropAnimated();
                    }
                    else
                    {
                        this.openPropDrop(row);
                        final ListTargets.StateOption option = this.props.get(row);
                        final String current = this.selected.get(option.name);
                        final int selectedIndex = current == null || current.isEmpty() ? 0
                                : option.values.indexOf(current) + 1;
                        final int menuH = this.dropMenuHeight(row);
                        float start = 0.0F;

                        if (selectedIndex * this.dropItemH() + 2 + this.dropItemH() > menuH)
                        {
                            start = selectedIndex * this.dropItemH() + 2 + this.dropItemH() - menuH;
                        }

                        this.propDropScroll = Math.max(0.0F,
                                Math.min(this.dropMaxScroll(row, menuH), start));
                    }
                }
            }
        }

        return true;
    }

    private void save()
    {
        if (!this.open || this.spec == null)
        {
            return;
        }

        if (this.styleColorEditKind != null)
        {
            this.commitStyleColorEdit();
        }

        String entry;

        if (this.kind == ListKind.BLOCK_TARGET)
        {
            final List<String[]> pairs = new ArrayList<String[]>();

            for (final ListTargets.StateOption option : this.props)
            {
                final String value = this.selected.get(option.name);

                if (value != null && !value.isEmpty())
                {
                    pairs.add(new String[]{option.name, value});
                }
            }

            entry = ListTargets.join(this.base, ListTargets.formatBlockDetail(pairs));
        }
        else
        {
            final String text = this.snbt.trim();

            if (!text.isEmpty() && ListTargets.parseEntityNbt(text) == null)
            {
                this.error = tr("xcore.target.snbt.error");
                return;
            }

            entry = ListTargets.join(this.base, text);
        }

        if (this.styleDirty)
        {
            if (!this.styleCleared)
            {
                entry = ListTargets.withStyle(entry, this.explicitStyle());
            }
        }
        else if (this.legacyStyle != null)
        {
            entry = ListTargets.withStyle(entry, this.legacyStyle);
        }

        this.screen.replaceListEntry(this.spec, this.index, entry);
        this.close();
    }

    private void switchTab(int next)
    {
        if (this.tab == next)
        {
            return;
        }

        if (this.styleColorEditKind != null)
        {
            this.commitStyleColorEdit();
        }

        this.resetPropDrop();
        this.tab = next;
        this.snbtHighlight = -1;
        this.snbtSelecting = false;
    }

    private boolean snbtHasSelection()
    {
        return this.snbtHighlight >= 0 && this.snbtHighlight != this.cursor;
    }

    private void deleteSnbtSelection()
    {
        if (!this.snbtHasSelection())
        {
            return;
        }

        final int a = Math.min(this.cursor, this.snbtHighlight);
        final int b = Math.max(this.cursor, this.snbtHighlight);
        this.snbt = this.snbt.substring(0, a) + this.snbt.substring(b);
        this.cursor = a;
        this.snbtHighlight = -1;
    }

    private int snbtIndexAt(double mouseX, int px, int w)
    {
        int start = 0;

        while (start < this.cursor && this.screen.textW(this.snbt.substring(start, this.cursor)) > w - 48)
        {
            start++;
        }

        final int rel = (int) Math.round(mouseX - (px + 17));
        int best = start;

        for (int i = start + 1; i <= this.snbt.length(); i++)
        {
            if (this.screen.textW(this.snbt.substring(start, i)) <= rel)
            {
                best = i;
            }
            else
            {
                break;
            }
        }

        return best;
    }

    private boolean controlDown()
    {
        return net.minecraft.client.gui.screens.Screen.hasControlDown();
    }

    private ListTargets.Style globalStyle()
    {
        final ConfigStore store = this.screen.store;
        final int color = store.get("highlight.color").asColor();
        final boolean through = store.get("highlight.through_walls").asBoolean();
        final int width = (int) Math.round(store.get("highlight.width").asDouble());
        final int fill = (int) Math.round(store.get("highlight.fill_opacity").asDouble());
        final int line = (int) Math.round(store.get("highlight.line_opacity").asDouble());
        return ListTargets.Style.of(color, through, width, fill, line);
    }

    private ListTargets.Style explicitStyle()
    {
        return new ListTargets.Style(this.style.color, this.style.through, this.style.width,
                this.style.fillOpacity, this.style.lineOpacity, false, this.style.renderFaces, false);
    }

    private String gradientTargetId()
    {
        return "entry:" + (this.spec == null ? "" : this.spec.id()) + ":" + this.index;
    }

    private boolean isOwnGradientTarget()
    {
        final ConfigUiState.State state = ConfigUiState.load(this.screen.store);
        return state.gradient && this.gradientTargetId().equals(state.gradientTarget);
    }

    private void loadGradientState()
    {
        final ConfigUiState.State state = ConfigUiState.load(this.screen.store);
        this.styleGradient = state.gradient && this.gradientTargetId().equals(state.gradientTarget);
        this.styleGradientSpeed = state.gradientSpeed;
    }

    private void syncGradientColor()
    {
        if (!this.styleGradient || !this.isOwnGradientTarget() || this.spec == null)
        {
            return;
        }

        final List<String> entries = this.screen.store.get(this.spec.id()).asListValue().entries();

        if (this.index < 0 || this.index >= entries.size())
        {
            return;
        }

        final ListTargets.Style stored = ListTargets.style(entries.get(this.index));

        if (stored != null && stored.color != this.style.color)
        {
            this.style = new ListTargets.Style(stored.color, stored.through, stored.width, stored.fillOpacity,
                    stored.lineOpacity, stored.throughInherit, stored.renderFaces, stored.facesInherit);

            if (this.styleDragMode != 2 && this.styleDragMode != 3)
            {
                this.styleColorHue = ConfigScreenBase.rgbToHsv(stored.color)[0];
            }
        }
    }

    private void writeEntryQuiet(String entry)
    {
        if (this.spec == null)
        {
            return;
        }

        final List<String> current = new ArrayList<String>(this.screen.store.get(this.spec.id()).asListValue().entries());

        if (this.index < 0 || this.index >= current.size())
        {
            return;
        }

        current.set(this.index, entry);
        this.screen.store.set(this.spec.id(), OptionValue.ofList(this.screen.store.get(this.spec.id()).asListValue().withEntries(current)));
        this.screen.store.flush();
    }

    private void applyStyleLive()
    {
        if (this.spec == null)
        {
            return;
        }

        final String core = ListTargets.join(this.base, ListTargets.detail(this.kind, this.originalEntry));
        final String entry = this.styleCleared || this.style == null ? core
                : ListTargets.withStyle(core, this.explicitStyle());
        this.writeEntryQuiet(entry);
    }

    private void mutateStyle(int color, boolean through, int width, int fill, int line, boolean faces)
    {
        this.style = new ListTargets.Style(color, through, width, fill, line, false, faces, false);
        this.styleDirty = true;
        this.styleCleared = false;
        this.applyStyleLive();
    }

    private void mutateStyleColor(int color)
    {
        this.mutateStyle(color, this.style.through, this.style.width, this.style.fillOpacity, this.style.lineOpacity,
                this.style.renderFaces);
    }

    private void resetStyleToGlobal()
    {
        if (this.styleGradient && this.isOwnGradientTarget())
        {
            ConfigUiState.saveGradient(this.screen.store, false, this.styleGradientSpeed, "");
        }

        final ListTargets.Style global = this.globalStyle();
        this.style = global;
        this.styleColorHue = ConfigScreenBase.rgbToHsv(global.color)[0];
        this.styleGradient = false;
        this.styleDirty = true;
        this.styleCleared = true;
        this.applyStyleLive();
    }

    private void clickStyle(double mouseX, double mouseY, int px, int w)
    {
        final int sx = this.stylePanelX(px, w);
        final int sy = this.stylePanelY();
        final int hexX = sx + 6;
        final int hexY = sy + STYLE_TOP_ROW_Y;

        if (mouseX >= hexX && mouseX <= hexX + 118 && mouseY >= hexY && mouseY <= hexY + 18)
        {
            this.commitStyleColorEdit();
            this.beginStyleColorEdit("hex", String.format("%08X", Integer.valueOf(this.style.color)));
            return;
        }

        if (mouseY >= sy + STYLE_TOP_ROW_Y && mouseY <= sy + STYLE_TOP_ROW_Y + STYLE_TOP_ROW_H)
        {
            final int gbx = sx + STYLE_GRADIENT_BUTTON_X;

            if (mouseX >= gbx && mouseX <= gbx + STYLE_GRADIENT_BUTTON_W)
            {
                this.commitStyleColorEdit();
                this.styleGradient = !this.styleGradient;
                this.styleDirty = true;
                this.styleCleared = false;
                this.applyStyleLive();
                ConfigUiState.saveGradient(this.screen.store, this.styleGradient, this.styleGradientSpeed,
                        this.styleGradient ? this.gradientTargetId() : "");
                return;
            }

            final int gtx = sx + STYLE_GRADIENT_TRACK_X;

            if (mouseX >= gtx - 4 && mouseX <= gtx + STYLE_GRADIENT_TRACK_W + 4)
            {
                this.commitStyleColorEdit();
                this.styleGradientDrag = true;
                this.applyStyleGradientSpeed(mouseX);
                return;
            }
        }

        final int ppx = sx + 10;
        final int ppy = sy + 34;
        final int ps = STYLE_PALETTE_SIZE;

        if (mouseX >= ppx - 2 && mouseX <= ppx + ps + 2 && mouseY >= ppy - 2 && mouseY <= ppy + ps + 2)
        {
            this.commitStyleColorEdit();
            this.styleDragMode = 2;
            this.applyStyleSv(mouseX, mouseY);
            return;
        }

        final int hx = ppx + ps + 6;

        if (mouseX >= hx - 3 && mouseX <= hx + STYLE_HUE_W + 3 && mouseY >= ppy - 2 && mouseY <= ppy + ps + 2)
        {
            this.commitStyleColorEdit();
            this.styleDragMode = 3;
            this.applyStyleHue(mouseY);
            return;
        }

        final int channel = (int) Math.floor((mouseY - (sy + 32)) / 20.0D);

        if (channel >= 0 && channel <= 3 && mouseY >= sy + 30)
        {
            final int cy = sy + 32 + channel * 20;
            final int numberBoxX = sx + STYLE_PANEL_W - 42;

            if (mouseX >= numberBoxX && mouseX <= numberBoxX + 36 && mouseY >= cy - 3 && mouseY <= cy + 15)
            {
                this.commitStyleColorEdit();
                final int value = (this.style.color >> styleChannelShift(channel)) & 0xFF;
                this.beginStyleColorEdit(STYLE_CHANNEL_LABELS[channel], String.valueOf(value));
                return;
            }

            final int ctrackX = sx + 130;
            final int ctrackW = STYLE_PANEL_W - 130 - 76;

            if (mouseX >= ctrackX - 4 && mouseX <= ctrackX + ctrackW + 4)
            {
                this.commitStyleColorEdit();
                this.styleDragMode = 1;
                this.applyStyleChannel(channel, mouseX);
                return;
            }

            this.commitStyleColorEdit();
            this.setStyleChannel(channel, mouseX < ctrackX ? 0 : 255);
            return;
        }

        for (int row = 0; row < 5; row++)
        {
            final int y = this.styleControlY(row);

            if (mouseY < y || mouseY > y + 18)
            {
                continue;
            }

            if (row == 0)
            {
                this.mutateStyle(this.style.color, !this.style.through, this.style.width, this.style.fillOpacity,
                        this.style.lineOpacity, this.style.renderFaces);
                return;
            }

            if (row == 1)
            {
                this.mutateStyle(this.style.color, this.style.through, this.style.width, this.style.fillOpacity,
                        this.style.lineOpacity, !this.style.renderFaces);
                return;
            }

            final int trackX = this.styleTrackX(px, w);
            final int trackW = this.styleTrackW();

            if (mouseX >= trackX - 4 && mouseX <= trackX + trackW + 4)
            {
                this.styleDragMode = row + 2;
                this.applyStyleSlider(row + 2, mouseX, px, w);
                return;
            }

            this.applyStyleSlider(row + 2, mouseX < trackX ? px - 1000 : px + 1000, px, w);
            return;
        }
    }

    private static int styleChannelShift(int channel)
    {
        return channel == 3 ? 24 : (2 - channel) * 8;
    }

    private int styleGradientTrackX(int px, int w)
    {
        return this.stylePanelX(px, w) + STYLE_GRADIENT_TRACK_X;
    }

    private void applyStyleGradientSpeed(double mouseX)
    {
        final double ratio = Math.max(0.0D, Math.min(1.0D,
                (mouseX - this.styleGradientTrackX(this.px(), this.w())) / Math.max(1, STYLE_GRADIENT_TRACK_W)));
        this.styleGradientSpeed = (float) (0.1D + ratio * 2.9D);
        ConfigUiState.saveGradient(this.screen.store, this.styleGradient, this.styleGradientSpeed,
                this.styleGradient ? this.gradientTargetId() : "");
    }

    private void applyStyleSlider(int mode, double mouseX, int px, int w)
    {
        final int trackX = this.styleTrackX(px, w);
        final int trackW = this.styleTrackW();
        final double ratio = Math.max(0.0D, Math.min(1.0D, (mouseX - trackX) / Math.max(1, trackW)));

        if (mode == 4)
        {
            final int value = (int) Math.round(ratio * 100.0D);
            this.mutateStyle(this.style.color, this.style.through, this.style.width, value, this.style.lineOpacity,
                    this.style.renderFaces);
        }
        else if (mode == 5)
        {
            final int value = (int) Math.round(ratio * 100.0D);
            this.mutateStyle(this.style.color, this.style.through, this.style.width, this.style.fillOpacity, value,
                    this.style.renderFaces);
        }
        else if (mode == 6)
        {
            final int value = 1 + (int) Math.round(ratio * 5.0D);
            this.mutateStyle(this.style.color, this.style.through, value, this.style.fillOpacity, this.style.lineOpacity,
                    this.style.renderFaces);
        }
    }

    private void applyStyleDrag(double mouseX, double mouseY)
    {
        final int px = this.px();
        final int w = this.w();
        final int sx = this.stylePanelX(px, w);
        final int sy = this.stylePanelY();

        if (this.styleDragMode == 1)
        {
            final int channel = (int) Math.floor((mouseY - (sy + 32)) / 20.0D);

            if (channel >= 0 && channel <= 3)
            {
                this.applyStyleChannel(channel, mouseX);
            }
        }
        else if (this.styleDragMode == 2)
        {
            this.applyStyleSv(mouseX, mouseY);
        }
        else if (this.styleDragMode == 3)
        {
            this.applyStyleHue(mouseY);
        }
        else if (this.styleDragMode >= 4)
        {
            this.applyStyleSlider(this.styleDragMode, mouseX, px, w);
        }
    }

    private void applyStyleSv(double mouseX, double mouseY)
    {
        final int px = this.px();
        final int w = this.w();
        final int sx = this.stylePanelX(px, w);
        final int sy = this.stylePanelY();
        final float sat = ConfigScreenBase.clamp01((float) ((mouseX - (sx + 10)) / STYLE_PALETTE_SIZE));
        final float val = 1.0F - ConfigScreenBase.clamp01((float) ((mouseY - (sy + 34)) / STYLE_PALETTE_SIZE));
        this.mutateStyleColor(ConfigScreenBase.hsvToArgb(this.styleColorHue, sat, val, this.style.color & 0xFF000000));
    }

    private void applyStyleHue(double mouseY)
    {
        final int sy = this.stylePanelY();
        this.styleColorHue = 360.0F * ConfigScreenBase.clamp01((float) ((mouseY - (sy + 34)) / STYLE_PALETTE_SIZE));
        final float[] hsv = ConfigScreenBase.rgbToHsv(this.style.color);
        this.mutateStyleColor(ConfigScreenBase.hsvToArgb(this.styleColorHue, hsv[1], hsv[2], this.style.color & 0xFF000000));
    }

    private void applyStyleChannel(int channel, double mouseX)
    {
        final int px = this.px();
        final int w = this.w();
        final int trackX = this.stylePanelX(px, w) + 130;
        final int trackW = STYLE_PANEL_W - 130 - 76;
        final double ratio = Math.max(0.0D, Math.min(1.0D, (mouseX - trackX) / Math.max(1, trackW)));
        this.setStyleChannel(channel, (int) Math.round(ratio * 255.0D));
    }

    private void setStyleChannel(int channel, int value)
    {
        final int v = Math.max(0, Math.min(255, value));
        final int shift = styleChannelShift(channel);
        final int color = (this.style.color & ~(0xFF << shift)) | (v << shift);
        this.mutateStyleColor(color);
        final float[] hsv = ConfigScreenBase.rgbToHsv(color);

        if (hsv[1] > 0.001F)
        {
            this.styleColorHue = hsv[0];
        }
    }

    private void beginStyleColorEdit(String kind, String initial)
    {
        this.styleColorEditKind = kind;
        this.styleColorEditBuffer = initial;
        this.styleColorEditCursor = initial.length();
    }

    private void commitStyleColorEdit()
    {
        if (this.styleColorEditKind == null)
        {
            return;
        }

        final String kind = this.styleColorEditKind;
        final String text = this.styleColorEditBuffer.trim();
        this.styleColorEditKind = null;
        this.styleColorEditBuffer = "";

        if ("hex".equals(kind))
        {
            String hex = text;

            if (hex.startsWith("#"))
            {
                hex = hex.substring(1);
            }

            if (hex.length() != 6 && hex.length() != 8)
            {
                return;
            }

            try
            {
                final long parsed = Long.parseLong(hex, 16);
                final int argb = hex.length() == 6 ? (0xFF000000 | (int) parsed) : (int) parsed;
                this.mutateStyleColor(argb);
                final float[] hsv = ConfigScreenBase.rgbToHsv(argb);

                if (hsv[1] > 0.001F)
                {
                    this.styleColorHue = hsv[0];
                }
            }
            catch (NumberFormatException ignored)
            {

            }

            return;
        }

        int channel = -1;

        for (int i = 0; i < STYLE_CHANNEL_LABELS.length; i++)
        {
            if (STYLE_CHANNEL_LABELS[i].equals(kind))
            {
                channel = i;
                break;
            }
        }

        if (channel >= 0)
        {
            try
            {
                this.setStyleChannel(channel, Integer.parseInt(text));
            }
            catch (NumberFormatException ignored)
            {

            }
        }
    }

    boolean drag(double mouseX, double mouseY)
    {
        if (!this.open)
        {
            return false;
        }

        if (this.snbtSelecting)
        {
            this.cursor = this.snbtIndexAt(mouseX, this.px(), this.w());
            return true;
        }

        if (this.styleDragMode != 0)
        {
            this.applyStyleDrag(mouseX, mouseY);
            return true;
        }

        if (this.styleGradientDrag)
        {
            this.applyStyleGradientSpeed(mouseX);
            return true;
        }

        if (!this.draggingWindow)
        {
            return false;
        }

        this.offsetX = this.baseX + Math.round((float) mouseX - this.dragFromX);
        this.offsetY = this.baseY + Math.round((float) mouseY - this.dragFromY);
        return true;
    }

    void release()
    {
        this.snbtSelecting = false;
        this.draggingWindow = false;
        this.styleDragMode = 0;
        this.styleGradientDrag = false;
    }

    boolean key(int keyCode)
    {
        if (!this.open)
        {
            return false;
        }

        if (this.tab == TAB_FILTER && this.kind == ListKind.ENTITY_TARGET && this.controlDown())
        {
            final int a = Math.min(this.cursor, this.snbtHighlight < 0 ? this.cursor : this.snbtHighlight);
            final int b = Math.max(this.cursor, this.snbtHighlight < 0 ? this.cursor : this.snbtHighlight);

            if (keyCode == 65)
            {
                this.cursor = this.snbt.length();
                this.snbtHighlight = 0;
                this.screen.showNotice(this.screen.tr("xcore.ui.notice.select_all"));
                return true;
            }

            if (keyCode == 67)
            {
                if (a == b)
                {
                    this.screen.showNotice(this.screen.tr("xcore.ui.notice.copy_empty"));
                }
                else
                {
                    final String copied = this.snbt.substring(a, b);
                    net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(copied);
                    this.screen.showNotice(this.screen.tr("xcore.ui.notice.copied", copied));
                }

                return true;
            }

            if (keyCode == 88)
            {
                if (a == b)
                {
                    this.screen.showNotice(this.screen.tr("xcore.ui.notice.copy_empty"));
                }
                else
                {
                    final String copied = this.snbt.substring(a, b);
                    net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(copied);
                    this.snbt = this.snbt.substring(0, a) + this.snbt.substring(b);
                    this.cursor = a;
                    this.snbtHighlight = -1;
                    this.screen.showNotice(this.screen.tr("xcore.ui.notice.cut", copied));
                }

                return true;
            }

            if (keyCode == 86)
            {
                String clipboard = net.minecraft.client.Minecraft.getInstance().keyboardHandler.getClipboard();

                if (clipboard == null)
                {
                    clipboard = "";
                }

                clipboard = clipboard.replace('\n', ' ').replace('\r', ' ');
                final int room = Math.max(0, 1024 - a - (this.snbt.length() - b));
                final String insert = clipboard.length() > room ? clipboard.substring(0, room) : clipboard;

                if (insert.isEmpty())
                {
                    this.screen.showNotice(this.screen.tr("xcore.ui.notice.paste_empty"));
                }
                else
                {
                    this.snbt = this.snbt.substring(0, a) + insert + this.snbt.substring(b);
                    this.cursor = a + insert.length();
                    this.snbtHighlight = -1;
                    this.screen.showNotice(this.screen.tr("xcore.ui.notice.pasted", insert));
                }

                return true;
            }
        }

        if (this.tab == TAB_FILTER && this.kind == ListKind.ENTITY_TARGET)
        {
            final boolean shift = this.screen.shiftDown();
            final boolean hasSelection = this.snbtHasSelection();

            if ((keyCode == 259 || keyCode == 261) && hasSelection)
            {
                this.deleteSnbtSelection();
                return true;
            }

            if (keyCode == 263 || keyCode == 262 || keyCode == 268 || keyCode == 269)
            {
                int target;

                if (keyCode == 268)
                {
                    target = 0;
                }
                else if (keyCode == 269)
                {
                    target = this.snbt.length();
                }
                else if (shift)
                {
                    target = this.cursor + (keyCode == 263 ? -1 : 1);
                }
                else if (hasSelection)
                {
                    target = keyCode == 263 ? Math.min(this.cursor, this.snbtHighlight)
                            : Math.max(this.cursor, this.snbtHighlight);
                }
                else
                {
                    target = this.cursor + (keyCode == 263 ? -1 : 1);
                }

                target = Math.max(0, Math.min(this.snbt.length(), target));

                if (shift)
                {
                    if (!hasSelection)
                    {
                        this.snbtHighlight = this.cursor;
                    }
                }
                else
                {
                    this.snbtHighlight = -1;
                }

                this.cursor = target;
                return true;
            }
        }

        if (this.styleColorEditKind != null)
        {
            if (keyCode == 256)
            {
                this.styleColorEditKind = null;
                this.styleColorEditBuffer = "";
                this.styleColorEditCursor = 0;
            }
            else if (keyCode == 257 || keyCode == 335)
            {
                this.commitStyleColorEdit();
            }
            else if (keyCode == 259)
            {
                if (this.styleColorEditCursor > 0)
                {
                    this.styleColorEditBuffer = this.styleColorEditBuffer.substring(0, this.styleColorEditCursor - 1)
                            + this.styleColorEditBuffer.substring(this.styleColorEditCursor);
                    this.styleColorEditCursor--;
                }
            }
            else if (keyCode == 261)
            {
                if (this.styleColorEditCursor < this.styleColorEditBuffer.length())
                {
                    this.styleColorEditBuffer = this.styleColorEditBuffer.substring(0, this.styleColorEditCursor)
                            + this.styleColorEditBuffer.substring(this.styleColorEditCursor + 1);
                }
            }
            else if (keyCode == 263 && this.styleColorEditCursor > 0)
            {
                this.styleColorEditCursor--;
            }
            else if (keyCode == 262 && this.styleColorEditCursor < this.styleColorEditBuffer.length())
            {
                this.styleColorEditCursor++;
            }

            return true;
        }

        if (keyCode == 256)
        {
            if (this.propDrop >= 0)
            {
                this.resetPropDrop();
                return true;
            }

            this.cancel();
            return true;
        }

        if (keyCode == 257 || keyCode == 335)
        {
            this.save();
            return true;
        }

        if (this.tab == TAB_FILTER && this.kind == ListKind.ENTITY_TARGET)
        {
            if (keyCode == 259 && this.cursor > 0)
            {
                this.snbt = this.snbt.substring(0, this.cursor - 1) + this.snbt.substring(this.cursor);
                this.cursor--;
            }
            else if (keyCode == 261 && this.cursor < this.snbt.length())
            {
                this.snbt = this.snbt.substring(0, this.cursor) + this.snbt.substring(this.cursor + 1);
            }
            else if (keyCode == 263 && this.cursor > 0)
            {
                this.cursor--;
            }
            else if (keyCode == 262 && this.cursor < this.snbt.length())
            {
                this.cursor++;
            }
            else if (keyCode == 268)
            {
                this.cursor = 0;
            }
            else if (keyCode == 269)
            {
                this.cursor = this.snbt.length();
            }
        }

        return true;
    }

    boolean charTyped(char typed)
    {
        if (!this.open || typed < 32)
        {
            return this.open;
        }

        if (this.styleColorEditKind != null)
        {
            final boolean hex = "hex".equals(this.styleColorEditKind);
            final boolean ok = hex ? Character.digit(typed, 16) >= 0 : Character.isDigit(typed);

            if (ok && this.styleColorEditBuffer.length() < (hex ? 8 : 3))
            {
                this.styleColorEditBuffer = this.styleColorEditBuffer.substring(0, this.styleColorEditCursor) + typed
                        + this.styleColorEditBuffer.substring(this.styleColorEditCursor);
                this.styleColorEditCursor++;
            }

            return true;
        }

        if (this.tab != TAB_FILTER || this.kind != ListKind.ENTITY_TARGET)
        {
            return this.open;
        }

        this.deleteSnbtSelection();

        if (this.snbt.length() >= 1024)
        {
            return this.open;
        }

        this.snbt = this.snbt.substring(0, this.cursor) + typed + this.snbt.substring(this.cursor);
        this.cursor++;
        return true;
    }

    void scroll(double delta)
    {
        if (!this.open)
        {
            return;
        }

        if (this.tab == TAB_FILTER && this.propDrop >= 0 && this.propDrop < this.props.size())
        {
            final int menuH = this.dropMenuHeight(this.propDrop);
            this.propDropScroll = Math.max(0.0F, Math.min(this.dropMaxScroll(this.propDrop, menuH),
                    this.propDropScroll - (float) (delta * 26.0D)));
            return;
        }

        if (this.tab != TAB_FILTER || this.kind != ListKind.BLOCK_TARGET)
        {
            return;
        }

        this.scroll = Math.max(0.0F, Math.min(this.maxScroll(), this.scroll - (float) (delta * 26.0D)));
    }

    int pxForTest()
    {
        return this.px();
    }

    int wForTest()
    {
        return this.w();
    }

    int contentRightForTest()
    {
        return this.contentRight(this.px(), this.w());
    }

    int dropItemHForTest()
    {
        return this.dropItemH();
    }

    void saveForTest()
    {
        this.save();
    }

    void typeForTest(String text)
    {
        this.snbt = text == null ? "" : text;
        this.cursor = this.snbt.length();
    }

    boolean cycleForTest(String property)
    {
        final int propertyIndex = this.propertyIndexForTest(property);

        if (propertyIndex < 0)
        {
            return false;
        }

        this.cycle(propertyIndex);
        return true;
    }

    boolean clickPropertyValueForTest(String property)
    {
        final int propertyIndex = this.propertyIndexForTest(property);

        if (propertyIndex < 0)
        {
            return false;
        }

        final int px = this.px();
        final int w = this.w();
        final int rowY = this.listTop() + propertyIndex * this.rowH() - Math.round(this.scroll);
        return this.click(this.contentRight(px, w) - 128 + 64, rowY + 12, 0);
    }

    List<String> propertiesForTest()
    {
        final List<String> out = new ArrayList<String>();

        for (final ListTargets.StateOption option : this.props)
        {
            out.add(option.name);
        }

        return out;
    }

    int propertyIndexForTest(String name)
    {
        for (int i = 0; i < this.props.size(); i++)
        {
            if (this.props.get(i).name.equals(name))
            {
                return i;
            }
        }

        return -1;
    }

    int propertyValueIndexForTest(String property, String value)
    {
        final int index = this.propertyIndexForTest(property);

        if (index < 0)
        {
            return -1;
        }

        return this.props.get(index).values.indexOf(value);
    }

    String valueForTest(String property)
    {
        return this.selected.get(property);
    }

    int propDropForTest()
    {
        return this.propDrop;
    }

    boolean propDropClosingForTest()
    {
        return this.propDropClosing;
    }

    float propDropAnimForTest()
    {
        return this.propDropAnim;
    }

    int snbtCursorForTest()
    {
        return this.cursor;
    }

    boolean clickPropertyForTest(int index)
    {
        final int px = this.px();
        final int w = this.w();
        final int rowY = this.listTop() + index * this.rowH() - Math.round(this.scroll);
        return this.click(this.contentRight(px, w) - 128 + 64, rowY + 12, 0);
    }

    boolean clickPropertyOptionForTest(int item)
    {
        if (this.propDrop < 0 || this.propDrop >= this.props.size())
        {
            return false;
        }

        final int px = this.px();
        final int w = this.w();
        final int menuY = this.dropMenuY(px, w, this.propDrop);
        return this.click(this.contentRight(px, w) - 128 + 64,
                menuY + 2 + item * this.dropItemH() - Math.round(this.propDropScroll) + this.dropItemH() / 2.0, 0);
    }

    boolean hasLegacyStyleForTest()
    {
        return this.legacyStyle != null;
    }

    boolean clickClearStyleForTest()
    {
        if (this.legacyStyle == null)
        {
            return false;
        }

        this.resetStyleToGlobal();
        return true;
    }

    int tabForTest()
    {
        return this.tab;
    }

    boolean switchTabForTest(int index)
    {
        if (index < 0 || index > 1 || !this.open)
        {
            return false;
        }

        this.switchTab(index);
        return true;
    }

    ListTargets.Style styleForTest()
    {
        return this.style;
    }

    boolean styleDirtyForTest()
    {
        return this.styleDirty;
    }

    boolean clickStyleToggleForTest(int row)
    {
        if (this.tab != TAB_STYLE)
        {
            return false;
        }

        final int px = this.px();
        final int w = this.w();
        final int sx = this.stylePanelX(px, w);
        final int y = this.styleControlY(row);
        return this.click(sx + 238 + 46, y + 9, 0);
    }

    boolean clickStyleSliderForTest(int row, float ratio)
    {
        if (this.tab != TAB_STYLE)
        {
            return false;
        }

        final int px = this.px();
        final int w = this.w();
        final int x = this.styleTrackX(px, w);
        final int y = this.styleControlY(row);
        return this.click(x + this.styleTrackW() * Math.max(0.0F, Math.min(1.0F, ratio)), y + 9, 0);
    }

    boolean clickStyleGradientForTest()
    {
        if (this.tab != TAB_STYLE)
        {
            return false;
        }

        final int sx = this.stylePanelX(this.px(), this.w());
        final int sy = this.stylePanelY();
        return this.click(sx + STYLE_GRADIENT_BUTTON_X + 20, sy + STYLE_TOP_ROW_Y + 9, 0);
    }

    boolean styleGradientForTest()
    {
        return this.styleGradient;
    }

    boolean clickStyleResetForTest()
    {
        if (this.tab != TAB_STYLE)
        {
            return false;
        }

        final int px = this.px();
        return this.click(px + 20, this.py() + this.h() - 18, 0);
    }
}
