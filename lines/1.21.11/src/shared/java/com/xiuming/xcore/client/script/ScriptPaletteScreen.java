package com.xiuming.xcore.client.script;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.xiuming.xcore.client.GuiDraw2D;
import com.xiuming.xcore.script.ScriptDef;
import com.xiuming.xcore.script.ScriptNodes;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class ScriptPaletteScreen extends Screen
{
    private final Screen parent;
    private final ScriptDef def;
    private final Consumer<String> onPick;
    private final ScriptUi.Hits hits = new ScriptUi.Hits();
    private int scroll;
    private int mouseX;
    private int mouseY;
    private int contentH;

    public ScriptPaletteScreen(Screen parent, ScriptDef def, Consumer<String> onPick)
    {
        super(Component.literal(ScriptUi.tr("xcore.script.text.56ba925f12")));
        this.parent = parent;
        this.def = def;
        this.onPick = onPick;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        graphics.fill(0, 0, this.width, this.height, 0xB4000000);
        final GuiDraw2D draw = new GuiDraw2D(graphics);
        this.hits.clear();
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.56ba925f12"), 16, 11, ScriptUi.ACCENT, false);
        graphics.drawString(this.font, ScriptUi.clip(this.font, this.def.name() + ScriptUi.tr("xcore.script.text.ab13c434b3"), this.width - 180), 84, 13, ScriptUi.DIM, false);
        this.hits.button(graphics, this.font, draw, this.width - 70, 6, 56, 18, ScriptUi.tr("xcore.script.text.6c14bd7f6f"), 0, mouseX, mouseY, this::onClose);

        final int panelX = 14;
        final int panelY = 32;
        final int panelW = this.width - 28;
        final int panelH = this.height - panelY - 14;
        ScriptUi.panel(draw, panelX, panelY, panelW, panelH);

        final int columns = Math.max(2, Math.min(4, (panelW - 16) / 220));
        final int cellW = (panelW - 16) / columns;
        final int cellH = 22;
        final int groupH = 20;
        int y = panelY + 6 - this.scroll;
        this.contentH = 0;

        for (final String[] group : ScriptNodes.groups())
        {
            final String groupId = group[0];
            final List<ScriptNodes.NodeType> types = ScriptNodes.inGroup(groupId);

            if (types.isEmpty())
            {
                continue;
            }

            if (y + groupH > panelY + 2 && y < panelY + panelH - 2)
            {
                graphics.drawString(this.font, ScriptUi.translated(ScriptNodes.groupLabelKey(groupId)), panelX + 10, y + 5, ScriptUi.ACCENT, false);
            }

            y += groupH;

            for (int i = 0; i < types.size(); i++)
            {
                final ScriptNodes.NodeType type = types.get(i);
                final int col = i % columns;
                final int cx = panelX + 8 + col * cellW;
                final int cy = y + (i / columns) * cellH;

                if (cy + cellH > panelY + 2 && cy < panelY + panelH - 2)
                {
                    final boolean hover = mouseX >= cx && mouseX < cx + cellW - 4 && mouseY >= cy && mouseY < cy + cellH - 2;
                    draw.roundedRect(cx, cy, cellW - 4, cellH - 2, 3.0F, hover ? ScriptUi.BTN_HOVER : 0xFF232C3E);
                    graphics.drawString(this.font, ScriptUi.clip(this.font, ScriptUi.translated(type.labelKey()), cellW - 16), cx + 6, cy + 6,
                            hover ? 0xFFFFFFFF : ScriptUi.TEXT, false);
                    final ScriptDef scriptDef = this.def;
                    final Consumer<String> pick = this.onPick;
                    this.hits.add(cx, cy, cellW - 4, cellH - 2, () ->
                    {
                        if (pick != null)
                        {
                            pick.accept(type.id());
                        }
                    });
                }
            }

            y += ((types.size() + columns - 1) / columns) * cellH + 4;
        }

        this.contentH = y + this.scroll;
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.535175dc9a"), 16, this.height - 11, ScriptUi.DIM, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (event.button() == 0 && this.hits.click(event.x(), event.y()))
        {
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        final int max = Math.max(0, this.contentH - (this.height - 60));
        this.scroll = Math.max(0, Math.min(max, this.scroll - (int) Math.round(scrollY * 24.0D)));
        return true;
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
