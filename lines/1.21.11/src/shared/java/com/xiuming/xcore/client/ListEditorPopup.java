package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.xiuming.xcore.config.ListKind;
import com.xiuming.xcore.config.ListValue;
import com.xiuming.xcore.config.OptionKind;
import com.xiuming.xcore.config.OptionSpec;

import net.minecraft.client.gui.GuiGraphics;

import com.xiuming.xcore.config.ConfigText;
import net.minecraft.world.item.ItemStack;

final class ListEditorPopup
{
    private static String tr(String key, Object... args)
    {
        return ConfigText.format(key, args);
    }

    private final ConfigScreenBase screen;
    private OptionSpec spec;
    private boolean open;
    private String search = "";

    private boolean searchFocused;
    private float scroll;
    private boolean draggingWindow;
    private boolean draggingScroll;
    private float dragFromX;
    private float dragFromY;
    private int baseX;
    private int baseY;
    private int offsetX;
    private int offsetY;
    private float scrollGrab;
    private int lastIndex = -1;
    private long lastClickAt;
    private final List<ListCatalog.Entry> filtered = new ArrayList<ListCatalog.Entry>();

    ListEditorPopup(ConfigScreenBase screen)
    {
        this.screen = screen;
    }

    boolean isOpen()
    {
        return this.open;
    }

    void open(OptionSpec optionSpec)
    {

        if (optionSpec == null || optionSpec.listKind() == null)
        {
            this.close();
            return;
        }

        this.spec = optionSpec;
        this.open = true;
        this.search = "";
        this.searchFocused = true;
        this.scroll = 0.0F;
        this.offsetX = 0;
        this.offsetY = 0;
        this.lastIndex = -1;
        this.filter();
        this.screen.focusListEditorSearch(this);
    }

    private void close()
    {
        this.open = false;
        this.spec = null;
        this.searchFocused = false;
        this.draggingWindow = false;
        this.draggingScroll = false;
        this.screen.blurListEditorSearch();
    }

    boolean searchFocusedForTest()
    {
        return this.open && this.searchFocused;
    }

    String searchForTest()
    {
        return this.search;
    }

    void setSearch(String value)
    {
        this.search = value == null ? "" : value;
        this.scroll = 0.0F;
        this.filter();
    }

    void focusSearch()
    {
        if (!this.open)
        {
            return;
        }

        this.searchFocused = true;
        this.screen.focusListEditorSearch(this);
    }

    void blurSearch()
    {
        if (!this.searchFocused)
        {
            return;
        }

        this.searchFocused = false;
        this.screen.blurListEditorSearch();
    }

    private int rowH()
    {
        return this.screen.entryH();
    }

    float scrollForTest()
    {
        return this.scroll;
    }

    int listTopForTest()
    {
        return this.listTop();
    }

    int rowHForTest()
    {
        return this.rowH();
    }

    int filteredCountForTest()
    {
        return this.filtered.size();
    }

    String filteredIdForTest(int index)
    {
        return index >= 0 && index < this.filtered.size() ? this.filtered.get(index).id() : null;
    }

    String badgeForTest(int index)
    {
        if (index < 0 || index >= this.filtered.size())
        {
            return "";
        }

        final ListCatalog.Entry entry = this.filtered.get(index);
        final boolean target = this.spec.kind() == OptionKind.LIST && this.spec.listKind().supportsDetail();
        final boolean already = target
                ? this.hasTargetBase(this.screen.store.get(this.spec.id()).asListValue(), entry.id())
                : this.currentEntries().contains(entry.id());
        return already ? (target ? tr("xcore.list.badge.owned") : tr("xcore.list.badge.added")) : "";
    }

    private List<String> currentEntries()
    {
        return this.spec.kind() == OptionKind.STRING_LIST
                ? this.screen.store.get(this.spec.id()).asList()
                : this.screen.store.get(this.spec.id()).asListValue().entries();
    }

    void setSearchForTest(String value)
    {
        this.setSearch(value);
        if (this.searchFocused)
        {
            this.screen.focusListEditorSearch(this);
        }
    }

    private int w()
    {
        return Math.min(Math.round(440.0F * this.screen.textScale()), this.screen.panelW() - 60);
    }

    private int h()
    {
        return Math.min(Math.round(370.0F * this.screen.textScale()), this.screen.panelH() - 80);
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
        return this.py() + 56;
    }

    private int listBottom()
    {
        return this.py() + this.h() - 26;
    }

    private int visibleRows()
    {
        return Math.max(1, (this.listBottom() - this.listTop()) / this.rowH());
    }

    private float maxScroll()
    {
        return Math.max(0.0F, this.filtered.size() * this.rowH()
                - (this.listBottom() - this.listTop()));
    }

    private void filter()
    {
        this.filtered.clear();
        final String needle = this.search.trim().toLowerCase(Locale.ROOT);
        final ListKind kind = this.spec == null ? null : this.spec.listKind();

        if (kind == null)
        {
            return;
        }

        final List<ListCatalog.Entry> all = ListCatalog.entries(kind);

        for (final ListCatalog.Entry entry : all)
        {
            if (entry.matches(needle))
            {
                this.filtered.add(entry);
            }
        }

        this.scroll = Math.max(0.0F, Math.min(this.maxScroll(), this.scroll));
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

        d.roundedRect(px, py, w, h, 7.0F, border);
        d.roundedRect(px + 1, py + 1, w - 2, h - 2, 6.0F, panel);

        final String title = tr("xcore.list.title_add", kindLabel(this.spec.listKind()));
        this.screen.drawText(graphics, title, px + 10, py + 8, text, false);

        final int closeX = px + w - 22;

        if (mouseX >= closeX && mouseX <= closeX + 14 && mouseY >= py + 4 && mouseY <= py + 18)
        {
            d.roundedRect(closeX, py + 4, 14, 14, 4, panelAlt);
        }

        this.screen.drawText(graphics, "x", closeX + 5, py + 8,
                mouseX >= closeX && mouseX <= closeX + 14 ? this.screen.theme.danger() : muted, false);

        this.screen.box(d, px + 10, py + 28, w - 20, 20.0F, 5.0F, panelAlt, this.screen.theme.accent());
        final String shown = this.search.isEmpty() ? tr("xcore.list.search_placeholder") : this.search;
        this.screen.recordTextField("list_search", this.search, px + 16, py + 34, w - 40, 32);
        this.screen.drawTextSelection(graphics, d, "list_search", this.search, px + 16, py + 34, w - 40);
        this.screen.drawText(graphics, this.screen.trimTo(shown, w - 40), px + 16, py + 34,
                this.search.isEmpty() ? muted : text, false);

        if ((System.currentTimeMillis() / 500L) % 2L == 0L)
        {
            final int caret = Math.min(px + 16 + this.screen.textW(this.search), px + w - 20);
            final int caretH = this.screen.caretHeight();
            d.rect(caret, py + 38 - caretH / 2.0F, 1.0F, caretH, this.screen.theme.accent());
        }

        final int rowH = this.rowH();
        final int nameW = Math.min(Math.round(240.0F * this.screen.textScale()), (w - 40) * 55 / 100);
        final int idX = px + 28 + nameW + 10;
        this.screen.enableScissor(graphics, px + 6, this.listTop(), px + w - 12, this.listBottom());

        final int firstRow = (int) Math.floor(this.scroll / (float) rowH);

        for (int row = 0; row <= this.visibleRows(); row++)
        {
            final int index = firstRow + row;

            if (index < 0 || index >= this.filtered.size())
            {
                continue;
            }

            final ListCatalog.Entry entry = this.filtered.get(index);

            final int rowY = this.listTop() + index * rowH - Math.round(this.scroll);
            final boolean hover = mouseX >= px + 6 && mouseX <= px + w - 12 && mouseY >= rowY
                    && mouseY < rowY + rowH;

            if (hover)
            {
                d.rect(px + 6, rowY, w - 18, rowH - 1.0F, panelAlt);
            }

            final ItemStack icon = entry.icon();
            graphics.renderItem(icon, px + 8, rowY + (rowH - 16) / 2);
            final boolean target = this.spec.kind() == OptionKind.LIST && this.spec.listKind().supportsDetail();

            final boolean already = target
                    ? this.hasTargetBase(this.screen.store.get(this.spec.id()).asListValue(), entry.id())
                    : this.currentEntries().contains(entry.id());
            final boolean duplicate = entry.name().equalsIgnoreCase(entry.id());
            final int textY = rowY + rowH / 2 - 4;

            if (duplicate)
            {

                this.screen.drawText(graphics, this.screen.trimTo(entry.id(), w - 70), px + 28,
                        textY, already ? muted : text, false);
            }
            else
            {
                this.screen.drawText(graphics, this.screen.trimTo(entry.name(), nameW), px + 28,
                        textY, already ? muted : text, false);
                this.screen.drawText(graphics,
                        this.screen.trimTo(entry.id(), Math.max(40, w - (idX - px) - 60)), idX, textY, muted,
                        false);
            }

            if (already)
            {
                final String badge = target ? tr("xcore.list.badge.owned") : tr("xcore.list.badge.added");
                this.screen.drawText(graphics, badge, px + w - 12 - this.screen.textW(badge), textY,
                        this.screen.theme.accent(), false);
            }
        }

        if (this.filtered.isEmpty())
        {
            final ListKind currentKind = this.spec.listKind();
            final String empty = currentKind == ListKind.STRUCTURE
                    ? tr("xcore.list.empty.structure")
                    : currentKind == ListKind.ENCHANTMENT
                    ? tr("xcore.list.empty.registry")
                    : tr("xcore.list.empty.none");
            this.screen.drawText(graphics, this.screen.trimTo(empty, w - 40), px + 14,
                    this.listTop() + 8, muted, false);
        }

        graphics.disableScissor();

        if (this.maxScroll() > 0)
        {
            d.roundedRect(px + w - 10, this.listTop(), 4.0F, this.listBottom() - this.listTop(), 2.0F, panelAlt);
            d.roundedRect(px + w - 10, this.thumbY(), 4.0F, this.thumbH(), 2.0F, muted);
        }

        final String info = tr("xcore.list.count", Integer.valueOf(this.filtered.size()))
                + (this.filtered.size() == ListCatalog.entries(this.spec.listKind()).size() ? ""
                        : tr("xcore.list.count_total", Integer.valueOf(ListCatalog.entries(this.spec.listKind()).size())));
        this.screen.drawText(graphics, info, px + 10, py + h - 18, muted, false);

        final String hint = this.spec.kind() == OptionKind.LIST && this.spec.listKind().supportsDetail()
                ? tr("xcore.list.hint.target")
                : tr("xcore.list.hint.normal");
        final int hintMax = Math.max(20, w - 20 - this.screen.textW(info) - 12);
        final String shownHint = this.screen.trimTo(hint, hintMax);
        this.screen.drawText(graphics, shownHint, px + w - 10 - this.screen.textW(shownHint), py + h - 18,
                muted, false);
    }

    private boolean hasTargetBase(ListValue current, String baseId)
    {
        for (final String entry : current.entries())
        {
            if (ListTargets.base(this.spec.listKind(), entry).equals(baseId))
            {
                return true;
            }
        }

        return false;
    }

    private int thumbH()
    {
        final int trackH = this.listBottom() - this.listTop();

        if (this.maxScroll() <= 0)
        {
            return trackH;
        }

        final float content = this.filtered.size() * this.rowH();
        return Math.max(16, Math.min(trackH, (int) (trackH * trackH / content)));
    }

    private int thumbY()
    {
        final int trackH = this.listBottom() - this.listTop();
        final int thumbH = this.thumbH();
        final float max = this.maxScroll();

        if (max <= 0.0F)
        {
            return this.listTop();
        }

        return this.listTop() + (int) ((trackH - thumbH) * this.scroll / max);
    }

    private static String kindLabel(ListKind kind)
    {
        if (kind == null)
        {
            return tr("xcore.list.kind.generic");
        }

        switch (kind)
        {
            case ITEM:
                return tr("xcore.list.kind.item");
            case BLOCK:
                return tr("xcore.list.kind.block");
            case ITEM_TAG:
                return tr("xcore.list.kind.item_tag");
            case BLOCK_TAG:
                return tr("xcore.list.kind.block_tag");
            case ENTITY:
                return tr("xcore.list.kind.entity");
            case PARTICLE:
                return tr("xcore.list.kind.particle");
            case BIOME:
                return tr("xcore.list.kind.biome");
            case STRUCTURE:
                return tr("xcore.list.kind.structure");
            case BLOCK_TARGET:
                return tr("xcore.list.kind.block_target");
            case ENTITY_TARGET:
                return tr("xcore.list.kind.entity_target");
            case MOB_EFFECT:
                return tr("xcore.list.kind.mob_effect");
            case POTION:
                return tr("xcore.list.kind.potion");
            case ENCHANTMENT:
                return tr("xcore.list.kind.enchantment");
            case SOUND_EVENT:
                return tr("xcore.list.kind.sound_event");
            case ATTRIBUTE:
                return tr("xcore.list.kind.attribute");
            default:
                return tr("xcore.list.kind.generic");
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
            this.blurSearch();
            this.draggingWindow = true;
            this.dragFromX = (float) mouseX;
            this.dragFromY = (float) mouseY;
            this.baseX = this.offsetX;
            this.baseY = this.offsetY;
            return true;
        }

        if (mouseY >= py + 28 && mouseY <= py + 48)
        {

            this.focusSearch();
            this.screen.beginTextFieldDrag("list_search", mouseX);
            return true;
        }

        this.blurSearch();

        if (this.maxScroll() > 0 && mouseX >= px + this.w() - 14 && mouseX <= px + this.w() - 4)
        {
            this.draggingScroll = true;
            this.scrollGrab = (float) mouseY - this.thumbY();
            this.scrollTo((float) mouseY);
            return true;
        }

        if (mouseY >= this.listTop() && mouseY <= this.listBottom())
        {
            final int index = (int) Math.floor((mouseY - this.listTop() + this.scroll) / this.rowH());

            if (index >= 0 && index < this.filtered.size())
            {
                final long now = System.currentTimeMillis();

                if (index == this.lastIndex && now - this.lastClickAt < 400L)
                {
                    final ListCatalog.Entry entry = this.filtered.get(index);

                    this.screen.toggleListEntry(this.spec, entry.id());
                    this.lastIndex = -1;
                }
                else
                {
                    this.lastIndex = index;
                    this.lastClickAt = now;
                }

                return true;
            }
        }

        return true;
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

        if (this.draggingScroll)
        {
            this.scrollTo((float) mouseY);
            return true;
        }

        return false;
    }

    private void scrollTo(float mouseY)
    {
        final int trackH = this.listBottom() - this.listTop();
        final int thumbH = this.thumbH();
        final int travel = Math.max(1, trackH - thumbH);
        final float max = this.maxScroll();
        final float top = Math.max(0.0F, Math.min(travel, mouseY - this.listTop() - this.scrollGrab));
        this.scroll = Math.max(0.0F, Math.min(max, max * top / travel));
    }

    void scroll(double delta)
    {
        if (!this.open)
        {
            return;
        }

        this.scroll = Math.max(0.0F, Math.min(this.maxScroll(),
                this.scroll - (float) delta * this.rowH() * 2.0F));
    }

    boolean key(int keyCode)
    {
        if (keyCode == 256)
        {
            this.close();
        }
        else if (keyCode == 259 && !this.search.isEmpty())
        {
            this.search = this.search.substring(0, this.search.length() - 1);
            this.filter();
        }

        return true;
    }

    boolean charTyped(char typed)
    {
        if (typed >= 32 && this.search.length() < 32)
        {
            this.search = this.search + typed;
            this.filter();
        }

        return true;
    }
}
