package com.xiuming.xcore.client.script;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import com.xiuming.xcore.client.GuiDraw2D;
import com.xiuming.xcore.script.ScriptDef;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class ScriptManagerScreen extends Screen
{
    private final Screen parent;
    private final ScriptUi.Hits hits = new ScriptUi.Hits();
    private final List<ScriptDef> rows = new ArrayList<ScriptDef>();
    private String selectedId = "";
    private String pendingDeleteId = "";
    private int scroll;
    private int mouseX;
    private int mouseY;
    private String localNotice = "";
    private long localNoticeUntil;
    private int listX;
    private int listY;
    private int listW;
    private int listH;

    public ScriptManagerScreen(Screen parent)
    {
        super(Component.literal(ScriptUi.tr("xcore.script.text.dec8caff6e")));
        this.parent = parent;
    }

    public static void open()
    {
        final net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();

        if (minecraft != null)
        {
            minecraft.setScreen(new ScriptManagerScreen(minecraft.screen));
        }
    }

    private void notice(String text)
    {
        this.localNotice = text == null ? "" : text;
        this.localNoticeUntil = System.currentTimeMillis() + 5000L;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        graphics.fill(0, 0, this.width, this.height, 0xB4000000);
        final GuiDraw2D draw = new GuiDraw2D(graphics);
        this.hits.clear();

        graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.7fbccbeb8a"), 16, 11, ScriptUi.ACCENT, false);
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.2f61e3e5ab"), 52, 13, ScriptUi.DIM, false);

        int right = this.width - 14;
        final int topY = 6;
        right = this.hits.button(graphics, this.font, draw, right - 56, topY, 56, 18, ScriptUi.tr("xcore.script.text.6c14bd7f6f"), 0, mouseX, mouseY, this::onClose) - 6;
        right = this.hits.button(graphics, this.font, draw, right - 56, topY, 56, 18, ScriptUi.tr("xcore.script.text.60e2bcad85"), ScriptUi.WARN, mouseX, mouseY, this::importAll) - 6;
        this.hits.button(graphics, this.font, draw, right - 56, topY, 56, 18, ScriptUi.tr("xcore.script.text.0cda8d1c71"), ScriptUi.ACCENT, mouseX, mouseY, this::newScript);

        this.listX = 14;
        this.listY = 34;
        this.listW = Math.min(300, Math.max(190, (this.width - 44) / 2));
        this.listH = this.height - this.listY - 32;
        final int detailX = this.listX + this.listW + 12;
        final int detailW = this.width - detailX - 14;
        final int detailY = this.listY;
        final int detailH = this.listH;
        ScriptUi.panel(draw, this.listX, this.listY, this.listW, this.listH);
        ScriptUi.panel(draw, detailX, detailY, detailW, detailH);

        this.rows.clear();
        this.rows.addAll(ScriptStore.all());
        ScriptDef selected = ScriptStore.find(this.selectedId);

        if (selected == null && !this.rows.isEmpty())
        {
            selected = this.rows.get(0);
            this.selectedId = selected.id();
        }

        final int rowH = 32;
        final int total = this.rows.size() * rowH;
        final int maxScroll = Math.max(0, total - (this.listH - 8));
        this.scroll = Math.max(0, Math.min(this.scroll, maxScroll));

        if (this.rows.isEmpty())
        {
            graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.038fb9e34d"), this.listX + 12, this.listY + 14, ScriptUi.DIM, false);
            graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.4c69e5cd7a"), this.listX + 12, this.listY + 28, ScriptUi.DIM, false);
        }

        for (int i = 0; i < this.rows.size(); i++)
        {
            final ScriptDef def = this.rows.get(i);
            final int ry = this.listY + 4 + i * rowH - this.scroll;

            if (ry + rowH < this.listY + 2 || ry > this.listY + this.listH - 2)
            {
                continue;
            }

            final boolean isSel = def == selected;

            if (isSel)
            {
                draw.roundedRect(this.listX + 4, ry, this.listW - 8, rowH - 2, 4.0F, 0xFF283A57);
            }

            final int dotColor = def.enabled() ? ScriptUi.OK : 0xFF5A6578;
            draw.circle(this.listX + 16, ry + 12, 3.5F, dotColor);
            graphics.drawString(this.font, ScriptUi.clip(this.font, def.name(), this.listW - 80), this.listX + 26, ry + 6, ScriptUi.TEXT, false);
            graphics.drawString(this.font, ScriptUi.clip(this.font, def.id() + " · " + def.nodes().size() + ScriptUi.tr("xcore.script.text.ba7983367b"), this.listW - 80),
                    this.listX + 26, ry + 18, ScriptUi.DIM, false);
            final ScriptDef rowDef = def;
            this.hits.add(this.listX + 4, ry, this.listW - 8, rowH - 2, () ->
            {
                this.selectedId = rowDef.id();
                this.pendingDeleteId = "";
                this.scroll = 0;
            });
        }

        if (selected != null)
        {
            final ScriptDef def = selected;
            int y = detailY + 10;
            graphics.drawString(this.font, ScriptUi.clip(this.font, def.name(), detailW - 24), detailX + 12, y, ScriptUi.TEXT, false);
            y += 12;
            graphics.drawString(this.font, "id: " + def.id(), detailX + 12, y, ScriptUi.DIM, false);
            y += 12;

            if (!def.description().isEmpty())
            {
                for (final String line : wrap(this.font, def.description(), detailW - 24))
                {
                    graphics.drawString(this.font, line, detailX + 12, y, ScriptUi.DIM, false);
                    y += 10;
                }
            }

            y += 4;
            graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.cbacd8c6ea") + (def.enabled() ? ScriptUi.tr("xcore.script.text.25d2843150") : ScriptUi.tr("xcore.script.text.8bb38ef00c")), detailX + 12, y,
                    def.enabled() ? ScriptUi.OK : ScriptUi.DIM, false);
            final boolean running = ScriptRuntime.session() != null && ScriptRuntime.session().def.id().equals(def.id());
            graphics.drawString(this.font, running ? ScriptUi.tr("xcore.script.text.3488ded27c") : "", detailX + 110, y, ScriptUi.ACCENT, false);
            y += 12;
            graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.92cdcf9cc1") + (def.triggerKey().isEmpty() ? ScriptUi.tr("xcore.script.text.55a04b58cd") : def.triggerKey())
                    + ScriptUi.tr("xcore.script.text.27284e8613") + (def.stopKey().isEmpty() ? ScriptUi.tr("xcore.script.text.55a04b58cd") : def.stopKey()), detailX + 12, y, ScriptUi.DIM, false);
            y += 12;
            graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.fa002d2c54") + def.nodes().size() + ScriptUi.tr("xcore.script.text.5f327027f7") + def.stocks().size()
                    + ScriptUi.tr("xcore.script.text.fcbb029b25") + def.machines().size() + ScriptUi.tr("xcore.script.text.d64652538c") + def.variables().size(), detailX + 12, y, ScriptUi.DIM, false);
            y += 12;

            if (def.enabled() && !ScriptRuntime.globallyEnabled())
            {
                for (final String line : wrap(this.font, ScriptUi.tr("xcore.script.text.587cc02ebe"), detailW - 24))
                {
                    graphics.drawString(this.font, line, detailX + 12, y, ScriptUi.WARN, false);
                    y += 10;
                }
            }

            y += 8;
            final int bw = Math.min(150, (detailW - 36) / 2);
            final int bh = 20;
            final int bx = detailX + 12;
            final int bx2 = bx + bw + 8;

            this.hits.button(graphics, this.font, draw, bx, y, bw, bh, ScriptUi.tr("xcore.script.text.66e0694cdc"), ScriptUi.ACCENT, mouseX, mouseY,
                    () -> this.minecraft.setScreen(def.structured() ? new ScriptFormScreen(this, def)
                            : new ScriptFlowScreen(this, def)));
            this.hits.button(graphics, this.font, draw, bx2, y, bw, bh, ScriptUi.tr("xcore.script.text.06e7c7e2ad"), 0, mouseX, mouseY,
                    () -> this.minecraft.setScreen(new ScriptDataScreen(this, def)));
            y += bh + 6;
            this.hits.button(graphics, this.font, draw, bx, y, bw, bh, def.enabled() ? ScriptUi.tr("xcore.script.text.d989e55188") : ScriptUi.tr("xcore.script.text.d4e9ca3dd4"),
                    def.enabled() ? ScriptUi.WARN : ScriptUi.OK, mouseX, mouseY, () ->
                    {
                        def.setEnabled(!def.enabled());
                        ScriptStore.save(def);
                        this.notice(def.enabled() ? ScriptUi.tr("xcore.script.text.7c66d03dba") + def.name() : ScriptUi.tr("xcore.script.text.f0cfdabfab") + def.name());
                    });
            this.hits.button(graphics, this.font, draw, bx2, y, bw, bh, ScriptUi.tr("xcore.script.text.1cd80fd7a8"), 0, mouseX, mouseY, () -> this.rename(def));
            y += bh + 6;
            this.hits.button(graphics, this.font, draw, bx, y, bw, bh, ScriptUi.tr("xcore.script.text.188896795f"), 0, mouseX, mouseY, () -> this.export(def));
            final boolean confirming = this.pendingDeleteId.equals(def.id());
            this.hits.button(graphics, this.font, draw, bx2, y, bw, bh, confirming ? ScriptUi.tr("xcore.script.text.b2fb50aca0") : ScriptUi.tr("xcore.script.text.3755f56f2f"),
                    ScriptUi.DANGER, mouseX, mouseY, () -> this.delete(def, confirming));
            y += bh + 6;

            final List<String> problems = def.validate();

            if (!problems.isEmpty())
            {
                y = Math.min(y + 2, detailY + detailH - 34);

                for (int i = 0; i < Math.min(3, problems.size()); i++)
                {
                    graphics.drawString(this.font, ScriptUi.clip(this.font, "· " + problems.get(i), detailW - 24), detailX + 12, y, ScriptUi.WARN, false);
                    y += 10;
                }

                if (problems.size() > 3)
                {
                    graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.0f8118d848") + problems.size() + ScriptUi.tr("xcore.script.text.d1a26b083c"), detailX + 12, y, ScriptUi.DIM, false);
                }
            }
        }

        final String text = System.currentTimeMillis() < this.localNoticeUntil && !this.localNotice.isEmpty()
                ? this.localNotice : ScriptStore.lastNotice();
        graphics.drawString(this.font, ScriptUi.clip(this.font, text, this.width - 28), 14, this.height - 22, ScriptUi.WARN, false);
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.bff95c68f7"),
                14, this.height - 11, ScriptUi.DIM, false);
    }

    private static List<String> wrap(net.minecraft.client.gui.Font font, String text, int maxWidth)
    {
        final List<String> lines = new ArrayList<String>();

        if (text == null || text.isEmpty())
        {
            lines.add("");
            return lines;
        }

        for (final String raw : text.split("\n"))
        {
            String line = "";

            for (final char c : raw.toCharArray())
            {
                if (font.width(line + c) > maxWidth)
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
        }

        return lines;
    }

    private void newScript()
    {

        final boolean legacy = InputConstants.isKeyDown(this.minecraft.getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputConstants.isKeyDown(this.minecraft.getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT);
        this.minecraft.setScreen(new ScriptTextInputScreen(this, ScriptUi.tr("xcore.script.text.c4ffd3d527"), ScriptUi.tr("xcore.script.text.a16df5789f"), "", value ->
        {
            final String name = value == null ? "" : value.trim();

            if (name.isEmpty())
            {
                this.notice(ScriptUi.tr("xcore.script.text.46f3776c0c"));
                return;
            }

            final ScriptDef def = legacy ? ScriptStore.createNewLegacy(name) : ScriptStore.createNew(name);

            if (def == null)
            {
                this.notice(ScriptUi.tr("xcore.script.text.3acc59fba4") + ScriptStore.lastNotice());
                return;
            }

            this.selectedId = def.id();
            this.pendingDeleteId = "";
            this.notice(ScriptUi.tr("xcore.script.text.9625540ed8") + def.id() + ScriptUi.tr("xcore.script.text.7f9126a71e"));
        }));
    }

    private void importAll()
    {
        final List<String> imported = ScriptStore.importFiles();
        this.notice(imported.isEmpty() ? ScriptUi.tr("xcore.script.text.0cc221be91") + ScriptStore.importDir()
                : ScriptUi.tr("xcore.script.text.b3099af7be") + imported.size() + ScriptUi.tr("xcore.script.text.b5a1447f56") + String.join(", ", imported));
    }

    private void rename(ScriptDef def)
    {
        this.minecraft.setScreen(new ScriptTextInputScreen(this, ScriptUi.tr("xcore.script.text.56f919f0f4"),
                ScriptUi.tr("xcore.script.text.d9d54ab319"), def.id(), value ->
        {
            final String id = value == null ? "" : value.trim();

            if (!ScriptStore.rename(def, id))
            {
                this.notice(ScriptStore.lastNotice());
                return;
            }

            this.selectedId = def.id();
            this.notice(ScriptUi.tr("xcore.script.text.4abd4d5b5c") + def.id());
        }));
    }

    private void export(ScriptDef def)
    {
        final String path = ScriptStore.exportScript(def);
        this.notice(ScriptUi.tr("xcore.script.text.0f7b33dcb9") + path);
    }

    private void delete(ScriptDef def, boolean confirming)
    {
        if (!confirming)
        {
            this.pendingDeleteId = def.id();
            this.notice(ScriptUi.tr("xcore.script.text.6b193cde5e") + def.name());
            return;
        }

        final String name = def.name();

        if (ScriptStore.delete(def.id()))
        {
            this.selectedId = "";
            this.pendingDeleteId = "";
            this.notice(ScriptUi.tr("xcore.script.text.a5cc046547") + name);
        }
        else
        {
            this.notice(ScriptUi.tr("xcore.script.text.5a5a8a09cc") + ScriptStore.lastNotice());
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
        if (ScriptUi.inside(mouseX, mouseY, this.listX, this.listY, this.listW, this.listH))
        {
            this.scroll -= (int) Math.round(scrollY * 18.0D);
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose()
    {
        if (this.parent != null)
        {
            this.minecraft.setScreen(this.parent);
        }
        else
        {
            super.onClose();
        }
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }
}
