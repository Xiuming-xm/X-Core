package com.xiuming.xcore.client.script;

import java.util.ArrayList;
import java.util.List;

import com.xiuming.xcore.client.GuiDraw2D;
import com.xiuming.xcore.script.ScriptDef;
import com.xiuming.xcore.script.ScriptNodes;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ScriptOutlineScreen extends Screen
{
    private static final int ROW_H = 22;
    private final ScriptFlowScreen parent;
    private final ScriptDef def;
    private final ScriptUi.Hits hits = new ScriptUi.Hits();
    private final List<Row> rows = new ArrayList<Row>();
    private EditBox search;
    private String query = "";
    private int scroll;
    private int contentH;
    private int listX;
    private int listY;
    private int listW;
    private int listH;
    private int mouseX;
    private int mouseY;

    private static final class Row
    {
        final boolean header;
        final String title;
        final ScriptDef.Node node;

        Row(boolean header, String title, ScriptDef.Node node)
        {
            this.header = header;
            this.title = title;
            this.node = node;
        }
    }

    public ScriptOutlineScreen(ScriptFlowScreen parent, ScriptDef def)
    {
        super(Component.literal(ScriptUi.tr("xcore.script.editor.outline_title")));
        this.parent = parent;
        this.def = def;
    }

    @Override
    protected void init()
    {
        final int panelX = 10;
        final int panelY = 30;
        final int panelW = Math.min(620, this.width - 20);
        this.listX = panelX + 8;
        this.listY = panelY + 34;
        this.listW = panelW - 16;
        this.listH = Math.max(30, this.height - this.listY - 26);
        this.search = new EditBox(this.font, panelX + 8, panelY + 8, panelW - 16, 18, Component.empty());
        this.search.setMaxLength(80);
        this.search.setValue(this.query);
        this.search.setHint(Component.literal(ScriptUi.tr("xcore.script.editor.outline_search")));
        this.search.setResponder(value ->
        {
            this.query = value == null ? "" : value;
            this.scroll = 0;
        });
        this.addRenderableWidget(this.search);
        this.search.setFocused(true);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        graphics.fill(0, 0, this.width, this.height, 0xD8000000);
        final GuiDraw2D draw = new GuiDraw2D(graphics);
        this.hits.clear();
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.editor.outline_title"), 16, 11, ScriptUi.ACCENT, false);
        graphics.drawString(this.font, ScriptUi.clip(this.font, this.def.name(), this.width - 190), 16, 21,
                ScriptUi.DIM, false);
        this.hits.button(graphics, this.font, draw, this.width - 66, 7, 54, 18,
                ScriptUi.tr("xcore.script.editor.back"), 0, mouseX, mouseY, this::onClose);
        final int panelX = 10;
        final int panelY = 30;
        final int panelW = Math.min(620, this.width - 20);
        final int panelH = this.height - panelY - 18;
        ScriptUi.panel(draw, panelX, panelY, panelW, panelH);
        this.buildRows();
        super.render(graphics, mouseX, mouseY, partialTick);

        int y = this.listY - this.scroll;

        for (final Row row : this.rows)
        {
            if (y + ROW_H >= this.listY && y <= this.listY + this.listH)
            {
                if (row.header)
                {
                    draw.roundedRect(this.listX, y, this.listW, ROW_H - 2, 3.0F, 0xFF232C3E);
                    graphics.drawString(this.font, ScriptUi.clip(this.font, row.title, this.listW - 16), this.listX + 8,
                            y + 7, ScriptUi.ACCENT, false);
                }
                else
                {
                    final boolean hover = mouseX >= this.listX && mouseX < this.listX + this.listW && mouseY >= y
                            && mouseY < y + ROW_H - 2;

                    if (hover)
                    {
                        draw.roundedRect(this.listX, y, this.listW, ROW_H - 2, 3.0F, 0xFF2A3A57);
                    }

                    graphics.drawString(this.font, ScriptUi.clip(this.font, this.nodeLine(row.node), this.listW - 16),
                            this.listX + 8, y + 4, ScriptUi.TEXT, false);
                    graphics.drawString(this.font,
                            ScriptUi.clip(this.font, this.nodeDetail(row.node), this.listW - 16), this.listX + 8,
                            y + 13, ScriptUi.DIM, false);
                    final ScriptDef.Node node = row.node;
                    this.hits.add(this.listX, y, this.listW, ROW_H - 2, () -> this.jump(node));
                }
            }

            y += ROW_H;
        }

        if (this.rows.isEmpty())
        {
            graphics.drawString(this.font, ScriptUi.tr("xcore.script.editor.outline_empty"), this.listX + 8,
                    this.listY + 8, ScriptUi.DIM, false);
        }

        graphics.drawString(this.font, ScriptUi.clip(this.font, ScriptUi.tr("xcore.script.editor.outline_hint"),
                this.width - 28), 14, this.height - 14, ScriptUi.DIM, false);
    }

    private String nodeLine(ScriptDef.Node node)
    {
        final String title = node.title == null ? "" : node.title.trim();
        final ScriptNodes.NodeType spec = ScriptNodes.find(node.type);
        final String typeLabel = spec == null ? node.type : ScriptUi.translated(spec.labelKey());
        return title.isEmpty() ? node.id + " · " + typeLabel : title + " · " + node.id;
    }

    private String nodeDetail(ScriptDef.Node node)
    {
        final ScriptNodes.NodeType spec = ScriptNodes.find(node.type);
        final String typeLabel = spec == null ? node.type : ScriptUi.translated(spec.labelKey());
        final String note = node.note == null ? "" : node.note;
        return note.isEmpty() ? typeLabel : typeLabel + " · " + note;
    }

    private void buildRows()
    {
        this.rows.clear();
        final String q = this.query == null ? "" : this.query.trim().toLowerCase();

        for (final ScriptDef.Group group : this.def.groups())
        {
            final String groupTitle = ScriptUi.groupLabel(group);
            final boolean groupHit = !q.isEmpty() && this.contains(groupTitle, q)
                    || !q.isEmpty() && this.contains(group.id, q)
                    || !q.isEmpty() && this.contains(group.note, q);
            final List<ScriptDef.Node> members = new ArrayList<ScriptDef.Node>();

            for (final ScriptDef.Node node : this.def.nodes())
            {
                if (!group.id.equals(node.group))
                {
                    continue;
                }

                if (q.isEmpty() || groupHit || this.nodeMatches(node, q))
                {
                    members.add(node);
                }
            }

            if (!members.isEmpty())
            {
                this.rows.add(new Row(true, groupTitle + " · " + members.size(), null));

                for (final ScriptDef.Node node : members)
                {
                    this.rows.add(new Row(false, "", node));
                }
            }
        }

        final List<ScriptDef.Node> loose = new ArrayList<ScriptDef.Node>();

        for (final ScriptDef.Node node : this.def.nodes())
        {
            if (node.group == null || node.group.isEmpty())
            {
                if (q.isEmpty() || this.nodeMatches(node, q))
                {
                    loose.add(node);
                }
            }
        }

        if (!loose.isEmpty())
        {
            this.rows.add(new Row(true, ScriptUi.tr("xcore.script.editor.ungrouped") + " · " + loose.size(), null));

            for (final ScriptDef.Node node : loose)
            {
                this.rows.add(new Row(false, "", node));
            }
        }

        this.contentH = this.rows.size() * ROW_H;
    }

    private boolean nodeMatches(ScriptDef.Node node, String q)
    {
        final ScriptNodes.NodeType spec = ScriptNodes.find(node.type);
        return this.contains(node.title, q) || this.contains(node.id, q) || this.contains(node.note, q)
                || this.contains(spec == null ? node.type : ScriptUi.translated(spec.labelKey()), q);
    }

    private boolean contains(String text, String q)
    {
        return text != null && text.toLowerCase().contains(q);
    }

    private void jump(ScriptDef.Node node)
    {
        if (this.parent != null)
        {
            this.parent.focusNode(node.id);
        }

        this.onClose();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        final double mouseX = event.x();
        final double mouseY = event.y();
        final int button = event.button();
        if (button == 0 && this.hits.click(mouseX, mouseY))
        {
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (ScriptUi.inside(mouseX, mouseY, this.listX, this.listY, this.listW, this.listH))
        {
            final int max = Math.max(0, this.contentH - this.listH);
            this.scroll = Math.max(0, Math.min(max, this.scroll - (int) Math.round(scrollY * 24.0D)));
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose()
    {
        if (this.minecraft != null && this.parent != null)
        {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }
}
