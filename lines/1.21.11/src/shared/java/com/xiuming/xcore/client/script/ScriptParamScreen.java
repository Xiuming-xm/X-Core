package com.xiuming.xcore.client.script;

import java.util.ArrayList;
import java.util.List;

import com.xiuming.xcore.client.GuiDraw2D;
import com.xiuming.xcore.script.ScriptDef;
import com.xiuming.xcore.script.ScriptNodes;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class ScriptParamScreen extends Screen
{
    private final Screen parent;
    private final ScriptDef def;
    private final String nodeId;
    private final ScriptUi.Hits hits = new ScriptUi.Hits();
    private int scroll;
    private int totalRows;

    public ScriptParamScreen(Screen parent, ScriptDef def, String nodeId)
    {
        super(Component.literal(ScriptUi.tr("xcore.script.text.ae3f2bca9d")));
        this.parent = parent;
        this.def = def;
        this.nodeId = nodeId;
    }

    private ScriptDef.Node node()
    {
        return this.def.node(this.nodeId);
    }

    private void save()
    {
        ScriptStore.save(this.def);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        graphics.fill(0, 0, this.width, this.height, 0xB4000000);
        final GuiDraw2D draw = new GuiDraw2D(graphics);
        this.hits.clear();
        final ScriptDef.Node node = this.node();
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.ae3f2bca9d"), 16, 11, ScriptUi.ACCENT, false);
        final ScriptNodes.NodeType spec = node == null ? null : ScriptNodes.find(node.type);
        final String title = node == null ? ScriptUi.tr("xcore.script.text.881d75694c")
                : node.id + " · " + (spec == null ? node.type : ScriptUi.translated(spec.labelKey()));
        final boolean canRecord = node != null && "click_block".equals(node.type);
        graphics.drawString(this.font, ScriptUi.clip(this.font, title, this.width - (canRecord ? 224 : 120)), 84, 13, ScriptUi.TEXT, false);

        if (canRecord)
        {
            this.hits.button(graphics, this.font, draw, this.width - 174, 6, 98, 18,
                    ScriptUi.tr("xcore.script.param.record_click"), ScriptUi.ACCENT, mouseX, mouseY, this::startRecording);
        }

        this.hits.button(graphics, this.font, draw, this.width - 70, 6, 56, 18, ScriptUi.tr("xcore.script.text.6c14bd7f6f"), 0, mouseX, mouseY, this::onClose);

        final int panelX = 14;
        final int panelY = 32;
        final int panelW = this.width - 28;
        final int panelH = this.height - panelY - 44;
        ScriptUi.panel(draw, panelX, panelY, panelW, panelH);

        if (node == null)
        {
            return;
        }

        final int rowH = 26;
        int y = panelY + 8 - this.scroll;
        int rows = 0;
        final ScriptDef.Node n = node;

        if (spec != null)
        {
            for (final ScriptNodes.Param param : spec.params())
            {
                final int ry = y + rows * rowH;

                if (ry + rowH > panelY + 2 && ry < panelY + panelH - 2)
                {
                    final boolean hover = mouseY >= ry && mouseY < ry + rowH - 2;
                    draw.roundedRect(panelX + 8, ry, panelW - 16, rowH - 2, 3.0F, hover ? 0xFF28344D : 0xFF202A3C);
                    graphics.drawString(this.font, ScriptUi.clip(this.font, ScriptUi.translated(param.labelKey(n.id)), panelW / 2 - 40),
                            panelX + 16, ry + 7, ScriptUi.DIM, false);
                    final String value = n.param(param.name());
                    final boolean bool = ScriptNodes.BOOL.equals(param.kind());
                    final boolean en = param.isEnum();
                    graphics.drawString(this.font, ScriptUi.clip(this.font, bool ? (isTrue(value) ? ScriptUi.tr("xcore.script.text.0ad45f3ce9") : ScriptUi.tr("xcore.script.text.d478238295"))
                            : en ? value + "  ⇄" : value.isEmpty() ? ScriptUi.tr("xcore.script.text.c6db273746") : value, panelW / 2 - 20),
                            panelX + panelW / 2 + 4, ry + 7, value.isEmpty() && !bool && !en ? ScriptUi.DIM : ScriptUi.ACCENT, false);
                    final String name = param.name();
                    final ScriptNodes.Param p = param;
                    this.hits.add(panelX + 8, ry, panelW - 16, rowH - 2, () -> this.edit(n, p));
                }

                rows++;
            }
        }
        else
        {
            graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.23d5012621") + n.type, panelX + 16, y + 8, ScriptUi.DANGER, false);
            rows++;
        }

        final int[] fy = {y + rows * rowH + 6};

        if (fy[0] + 20 > panelY && fy[0] < panelY + panelH)
        {
            graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.69c39c6b87"), panelX + 16, fy[0] + 4, ScriptUi.WARN, false);
        }

        rows++;
        fy[0] += rowH;
        final String[][] failureRows = {
                {ScriptUi.tr("xcore.script.text.d46e993de5"), n.failure.mode},
                {ScriptUi.tr("xcore.script.text.7a35a7d3fb"), String.valueOf(n.failure.retryCount)},
                {ScriptUi.tr("xcore.script.text.2ad82f4999"), String.valueOf(n.failure.intervalTicks)},
                {ScriptUi.tr("xcore.script.text.c156a6c705"), n.failure.gotoId},
                {ScriptUi.tr("xcore.script.text.612a8a2b13"), String.valueOf(n.failure.timeoutTicks)}};
        final String[] keys = {"mode", "retryCount", "interval", "goto", "timeout"};

        for (int i = 0; i < failureRows.length; i++)
        {
            final int ry = fy[0] + (i - 1) * rowH;

            if (ry + rowH > panelY + 2 && ry < panelY + panelH - 2)
            {
                final boolean hover = mouseY >= ry && mouseY < ry + rowH - 2;
                draw.roundedRect(panelX + 8, ry, panelW - 16, rowH - 2, 3.0F, hover ? 0xFF28344D : 0xFF202A3C);
                graphics.drawString(this.font, failureRows[i][0], panelX + 16, ry + 7, ScriptUi.DIM, false);
                graphics.drawString(this.font, ScriptUi.clip(this.font, failureRows[i][1], panelW / 2 - 20), panelX + panelW / 2 + 4, ry + 7,
                        i == 0 ? ScriptUi.ACCENT : ScriptUi.TEXT, false);
                final String key = keys[i];
                this.hits.add(panelX + 8, ry, panelW - 16, rowH - 2, () -> this.editFailure(n, key));
            }
        }

        this.totalRows = rows + failureRows.length;
        final int content = this.totalRows * rowH + 30;
        final int maxScroll = Math.max(0, content - (panelH - 8));

        if (this.scroll > maxScroll)
        {
            this.scroll = maxScroll;
        }

        graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.b575bb4410"),
                14, this.height - 22, ScriptUi.DIM, false);
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.2d75afad7a"), 14, this.height - 11, ScriptUi.DIM, false);
    }

    private static boolean isTrue(String value)
    {
        return "true".equalsIgnoreCase(value) || "1".equals(value) || "yes".equalsIgnoreCase(value) || "on".equalsIgnoreCase(value);
    }

    private void edit(ScriptDef.Node node, ScriptNodes.Param param)
    {
        final String name = param.name();
        final String value = node.param(name);

        if (ScriptNodes.BOOL.equals(param.kind()))
        {
            node.setParam(name, Boolean.valueOf(!isTrue(value)));
            this.save();
            return;
        }

        if (param.isEnum())
        {
            final String[] choices = param.choiceList();
            int current = 0;

            for (int i = 0; i < choices.length; i++)
            {
                if (choices[i].equals(value))
                {
                    current = i;
                    break;
                }
            }

            node.setParam(name, choices[(current + 1) % choices.length]);
            this.save();
            return;
        }

        String hint = ScriptUi.tr("xcore.script.text.8297fb34ec");

        if (ScriptNodes.POS.equals(param.kind()))
        {
            hint = ScriptUi.tr("xcore.script.text.39398ce35c");
        }
        else if (ScriptNodes.FILTER.equals(param.kind()) || ScriptNodes.ITEM.equals(param.kind()))
        {
            hint = ScriptUi.tr("xcore.script.text.65d0405a9a");
        }
        else if (ScriptNodes.VAR.equals(param.kind()))
        {
            hint = ScriptUi.tr("xcore.script.text.b008e24072");
        }
        else if (ScriptNodes.STOCK.equals(param.kind()))
        {
            hint = ScriptUi.tr("xcore.script.text.e13b7c3660");
        }
        else if (ScriptNodes.NODE.equals(param.kind()))
        {
            hint = ScriptUi.tr("xcore.script.text.564536f78d");
        }
        else if (ScriptNodes.SLOTS.equals(param.kind()))
        {
            hint = ScriptUi.tr("xcore.script.text.59b7d05e35");
        }
        else if (ScriptNodes.NUM.equals(param.kind()) || ScriptNodes.EXPR.equals(param.kind()) || ScriptNodes.COND.equals(param.kind()))
        {
            hint = ScriptUi.tr("xcore.script.text.17161658fd");
        }

        final String label = ScriptUi.translated(param.labelKey(node.id));
        this.minecraft.setScreen(new ScriptTextInputScreen(this, label + ScriptUi.tr("xcore.script.text.5170672444") + name + ScriptUi.tr("xcore.script.text.fa354ca634"), hint, value, text ->
        {
            node.setParam(name, text);
            this.save();
        }));
    }

    private void editFailure(ScriptDef.Node node, String key)
    {
        switch (key)
        {
            case "mode":
            {
                final String current = node.failure.mode;
                int index = 0;

                for (int i = 0; i < ScriptDef.FAIL_MODES.length; i++)
                {
                    if (ScriptDef.FAIL_MODES[i].equals(current))
                    {
                        index = i;
                        break;
                    }
                }

                node.failure.mode = ScriptDef.FAIL_MODES[(index + 1) % ScriptDef.FAIL_MODES.length];
                this.save();
                return;
            }
            case "retryCount":
                this.minecraft.setScreen(new ScriptTextInputScreen(this, ScriptUi.tr("xcore.script.text.7a35a7d3fb"), ScriptUi.tr("xcore.script.text.83709d08f4"), String.valueOf(node.failure.retryCount), text ->
                {
                    node.failure.retryCount = Math.max(1, parseInt(text, 3));
                    this.save();
                }));
                return;
            case "interval":
                this.minecraft.setScreen(new ScriptTextInputScreen(this, ScriptUi.tr("xcore.script.text.ac00f3ed11"), ScriptUi.tr("xcore.script.text.841024ca03"), String.valueOf(node.failure.intervalTicks), text ->
                {
                    node.failure.intervalTicks = Math.max(1, parseInt(text, 10));
                    this.save();
                }));
                return;
            case "goto":
                this.minecraft.setScreen(new ScriptTextInputScreen(this, ScriptUi.tr("xcore.script.text.ba27a929a0"), ScriptUi.tr("xcore.script.text.47dc09a53b"), node.failure.gotoId, text ->
                {
                    node.failure.gotoId = text.trim();
                    this.save();
                }));
                return;
            case "timeout":
                this.minecraft.setScreen(new ScriptTextInputScreen(this, ScriptUi.tr("xcore.script.text.d65dd18554"), ScriptUi.tr("xcore.script.text.972d7ed875"), String.valueOf(node.failure.timeoutTicks), text ->
                {
                    node.failure.timeoutTicks = Math.max(1, parseInt(text, 200));
                    this.save();
                }));
                return;
            default:
                break;
        }
    }

    private static int parseInt(String text, int fallback)
    {
        try
        {
            return Integer.parseInt(text == null ? "" : text.trim());
        }
        catch (NumberFormatException error)
        {
            return fallback;
        }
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
        this.scroll = Math.max(0, this.scroll - (int) Math.round(scrollY * 24.0D));
        return true;
    }

    private void startRecording()
    {
        if (this.minecraft == null || this.minecraft.player == null)
        {
            return;
        }

        ScriptClickRecorder.begin(this.parent, this.def, this.nodeId);
        this.minecraft.setScreen(null);
        this.minecraft.player.displayClientMessage(Component.translatable("xcore.script.param.record_hint"), false);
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
