package com.xiuming.xcore.client.script;

import com.xiuming.xcore.client.GuiDraw2D;
import com.xiuming.xcore.script.ScriptDef;
import com.xiuming.xcore.script.ScriptNodes;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ScriptNodeInfoScreen extends Screen
{
    public interface OnSave
    {
        void save(String title, String note, String groupTitle, String groupNote);
    }

    private final Screen parent;
    private final ScriptDef.Node node;
    private final String groupTitle;
    private final String groupNote;
    private final OnSave onSave;
    private final ScriptUi.Hits hits = new ScriptUi.Hits();
    private final int panelW = 360;
    private final int panelH = 236;
    private int panelX;
    private int panelY;
    private EditBox titleBox;
    private EditBox noteBox;
    private EditBox groupBox;
    private EditBox groupNoteBox;
    private int mouseX;
    private int mouseY;

    public ScriptNodeInfoScreen(Screen parent, ScriptDef def, ScriptDef.Node node, ScriptDef.Group group, OnSave onSave)
    {
        super(Component.literal(ScriptUi.tr("xcore.script.editor.node_info")));
        this.parent = parent;
        this.node = node;
        this.groupTitle = group == null || group.title == null ? "" : group.title;
        this.groupNote = group == null || group.note == null ? "" : group.note;
        this.onSave = onSave;
    }

    @Override
    protected void init()
    {
        this.panelX = Math.max(2, (this.width - this.panelW) / 2);
        this.panelY = Math.max(2, (this.height - this.panelH) / 2);
        final int boxX = this.panelX + 18;
        final int boxW = this.panelW - 36;
        this.titleBox = this.box(boxX, this.panelY + 35, boxW, this.node.title);
        this.noteBox = this.box(boxX, this.panelY + 68, boxW, this.node.note);
        this.groupBox = this.box(boxX, this.panelY + 101, boxW, this.groupTitle);
        this.groupNoteBox = this.box(boxX, this.panelY + 134, boxW, this.groupNote);
    }

    private EditBox box(int x, int y, int w, String value)
    {
        final EditBox box = new EditBox(this.font, x, y, w, 18, Component.empty());
        box.setMaxLength(512);
        box.setValue(value == null ? "" : value);
        this.addRenderableWidget(box);
        return box;
    }

    private String text(EditBox box)
    {
        return box == null ? "" : box.getValue();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        graphics.fill(0, 0, this.width, this.height, 0xC0000000);
        final GuiDraw2D draw = new GuiDraw2D(graphics);
        this.hits.clear();
        ScriptUi.panel(draw, this.panelX, this.panelY, this.panelW, this.panelH);
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.editor.node_info") + " · " + this.node.id,
                this.panelX + 14, this.panelY + 9, ScriptUi.ACCENT, false);
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.editor.meta_title"), this.panelX + 18,
                this.panelY + 24, ScriptUi.DIM, false);
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.editor.meta_note"), this.panelX + 18,
                this.panelY + 57, ScriptUi.DIM, false);
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.editor.group_title"), this.panelX + 18,
                this.panelY + 90, ScriptUi.DIM, false);
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.editor.group_note"), this.panelX + 18,
                this.panelY + 123, ScriptUi.DIM, false);
        super.render(graphics, mouseX, mouseY, partialTick);

        int y = this.panelY + 158;
        for (final String line : this.wrap(ScriptUi.tr("xcore.script.editor.group_hint"), this.panelW - 32))
        {
            graphics.drawString(this.font, line, this.panelX + 18, y, ScriptUi.DIM, false);
            y += 10;
        }

        final int by = this.panelY + 203;
        final int bw = 110;
        this.hits.button(graphics, this.font, draw, this.panelX + this.panelW / 2 - bw - 4, by, bw, 20,
                ScriptUi.tr("xcore.script.editor.save"), ScriptUi.ACCENT, mouseX, mouseY, this::save);
        this.hits.button(graphics, this.font, draw, this.panelX + this.panelW / 2 + 4, by, bw, 20,
                ScriptUi.tr("xcore.script.editor.cancel"), 0, mouseX, mouseY, this::onClose);
    }

    private java.util.List<String> wrap(String text, int maxWidth)
    {
        final java.util.List<String> lines = new java.util.ArrayList<String>();

        if (text == null || text.isEmpty())
        {
            lines.add("");
            return lines;
        }

        String line = "";

        for (final char c : text.toCharArray())
        {
            if (this.font.width(line + c) > maxWidth)
            {
                lines.add(line);
                line = String.valueOf(c);
            }
            else
            {
                line = line + c;
            }
        }

        lines.add(line);
        return lines;
    }

    private void save()
    {
        if (this.onSave != null)
        {
            this.onSave.save(this.text(this.titleBox), this.text(this.noteBox), this.text(this.groupBox),
                    this.text(this.groupNoteBox));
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
    public boolean keyPressed(KeyEvent event)
    {
        if (event.key() == 257 || event.key() == 335)
        {
            this.save();
            return true;
        }

        return super.keyPressed(event);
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
