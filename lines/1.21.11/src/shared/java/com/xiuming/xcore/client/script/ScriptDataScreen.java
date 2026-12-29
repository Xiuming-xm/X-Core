package com.xiuming.xcore.client.script;

import java.util.List;

import com.xiuming.xcore.client.GuiDraw2D;
import com.xiuming.xcore.script.ScriptDef;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class ScriptDataScreen extends Screen
{
    private final Screen parent;
    private final ScriptDef def;
    private final ScriptUi.Hits hits = new ScriptUi.Hits();
    private int scroll;
    private int contentHeight;

    public ScriptDataScreen(Screen parent, ScriptDef def)
    {
        super(Component.literal(ScriptUi.tr("xcore.script.text.06e7c7e2ad")));
        this.parent = parent;
        this.def = def;
    }

    private void save()
    {
        ScriptStore.save(this.def);
    }

    private void prompt(String title, String hint, String initial, java.util.function.Consumer<String> onOk)
    {
        this.minecraft.setScreen(new ScriptTextInputScreen(this, title, hint, initial, onOk));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        graphics.fill(0, 0, this.width, this.height, 0xB4000000);
        final GuiDraw2D draw = new GuiDraw2D(graphics);
        this.hits.clear();
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.06e7c7e2ad"), 16, 11, ScriptUi.ACCENT, false);
        graphics.drawString(this.font, ScriptUi.clip(this.font, this.def.name() + " (" + this.def.id() + ")", this.width - 120), 84, 13, ScriptUi.DIM, false);
        this.hits.button(graphics, this.font, draw, this.width - 70, 6, 56, 18, ScriptUi.tr("xcore.script.text.6c14bd7f6f"), 0, mouseX, mouseY, this::onClose);

        final int panelX = 14;
        final int panelY = 32;
        final int panelW = this.width - 28;
        final int panelH = this.height - panelY - 44;
        ScriptUi.panel(draw, panelX, panelY, panelW, panelH);

        int[] y = {panelY + 8 - this.scroll};
        final int rowH = 24;
        final int rowX = panelX + 8;
        final int rowW = panelW - 16;
        final int valueX = rowX + 160;
        int rowCount = 0;

        y[0] = this.header(graphics, y[0], panelY, panelH, panelX, ScriptUi.tr("xcore.script.text.b122f813d5"));
        final int fieldW = 54;
        final int delW = 44;

        this.fieldRow(graphics, draw, y[0], rowX, rowW, valueX, ScriptUi.tr("xcore.script.text.1be7ae4fc2"), this.def.name(), panelY, panelH, mouseX, mouseY, 0,
                () -> this.prompt(ScriptUi.tr("xcore.script.text.22dfd39931"), ScriptUi.tr("xcore.script.text.bafadd5490"), this.def.name(), text ->
                {
                    if (!text.trim().isEmpty())
                    {
                        this.def.setName(text.trim());
                        this.save();
                    }
                }));
        y[0] += rowH;
        this.fieldRow(graphics, draw, y[0], rowX, rowW, valueX, ScriptUi.tr("xcore.script.text.26670dda42"), this.def.description(), panelY, panelH, mouseX, mouseY, 0,
                () -> this.prompt(ScriptUi.tr("xcore.script.text.940728b04d"), ScriptUi.tr("xcore.script.text.07a31770ff"), this.def.description(), text ->
                {
                    this.def.setDescription(text.trim());
                    this.save();
                }));
        y[0] += rowH;
        this.fieldRow(graphics, draw, y[0], rowX, rowW, valueX, ScriptUi.tr("xcore.script.text.fd28a465f9"), this.def.triggerKey(), panelY, panelH, mouseX, mouseY, 0,
                () -> this.prompt(ScriptUi.tr("xcore.script.text.fd28a465f9"), ScriptUi.tr("xcore.script.text.42f512f59f"), this.def.triggerKey(), text ->
                {
                    this.def.setTriggerKey(text.trim().toUpperCase(java.util.Locale.ROOT));
                    this.save();
                }));
        y[0] += rowH;
        this.fieldRow(graphics, draw, y[0], rowX, rowW, valueX, ScriptUi.tr("xcore.script.text.6b57d4cbc0"), this.def.stopKey(), panelY, panelH, mouseX, mouseY, 0,
                () -> this.prompt(ScriptUi.tr("xcore.script.text.6b57d4cbc0"), ScriptUi.tr("xcore.script.text.f658e44113"), this.def.stopKey(), text ->
                {
                    this.def.setStopKey(text.trim().toUpperCase(java.util.Locale.ROOT));
                    this.save();
                }));
        y[0] += rowH;
        this.fieldRow(graphics, draw, y[0], rowX, rowW, valueX, ScriptUi.tr("xcore.script.text.0a23ca6452"), this.def.triggerSettings(), panelY, panelH, mouseX, mouseY, 0,
                () -> this.prompt(ScriptUi.tr("xcore.script.text.0a23ca6452"), ScriptUi.tr("xcore.script.text.8af1149d5c"), this.def.triggerSettings(), text ->
                {
                    this.def.setTriggerSettings(text.trim());
                    this.save();
                }));
        y[0] += rowH;
        this.toggleRow(graphics, draw, y[0], rowX, rowW, valueX, ScriptUi.tr("xcore.script.text.436e095f39"), this.def.enabled(), panelY, panelH, mouseX, mouseY,
                () ->
                {
                    this.def.setEnabled(!this.def.enabled());
                    this.save();
                });
        y[0] += rowH;
        this.toggleRow(graphics, draw, y[0], rowX, rowW, valueX, ScriptUi.tr("xcore.script.text.b1f3c88e9e"), this.def.showStatus(), panelY, panelH, mouseX, mouseY,
                () ->
                {
                    this.def.setShowStatus(!this.def.showStatus());
                    this.save();
                });
        y[0] += rowH;

        y[0] = this.headerButton(graphics, draw, y[0], panelY, panelH, panelX, ScriptUi.tr("xcore.script.text.d5edf2f8fc"), ScriptUi.tr("xcore.script.text.e8f8605962"), mouseX, mouseY,
                () -> this.prompt(ScriptUi.tr("xcore.script.text.9b74476e46"), ScriptUi.tr("xcore.script.text.dca19a9e96"),
                        ScriptUi.tr("xcore.script.text.09cf4c1569"), text -> this.applyStock(null, text)));
        final List<ScriptDef.Stock> stocks = this.def.stocks();

        for (int i = 0; i < stocks.size(); i++)
        {
            final ScriptDef.Stock stock = stocks.get(i);
            final String summary = stock.name + ScriptUi.tr("xcore.script.text.80a012ffa5") + stock.signText + " · " + stock.match + ScriptUi.tr("xcore.script.text.f62b7f3249") + stock.radius + (stock.readBack ? ScriptUi.tr("xcore.script.text.dfac9ca50b") : "");

            if (this.dataRow(graphics, draw, y[0], rowX, rowW, valueX, ScriptUi.tr("xcore.script.text.dc4af035b4") + (i + 1), summary, panelY, panelH, mouseX, mouseY,
                    () -> this.prompt(ScriptUi.tr("xcore.script.text.bd3478f0b8"), ScriptUi.tr("xcore.script.text.407273b940"), this.stockText(stock), text -> this.applyStock(stock, text)),
                    () ->
                    {
                        stocks.remove(stock);
                        this.save();
                    }))
            {
                rowCount++;
            }

            y[0] += rowH;
        }

        y[0] = this.headerButton(graphics, draw, y[0], panelY, panelH, panelX, ScriptUi.tr("xcore.script.text.3f496949e7"), ScriptUi.tr("xcore.script.text.e8f8605962"), mouseX, mouseY,
                () -> this.prompt(ScriptUi.tr("xcore.script.text.fdef7e7425"), ScriptUi.tr("xcore.script.text.705eddc4d9"), ScriptUi.tr("xcore.script.text.ca35b859f5"),
                        text -> this.applyMachine(null, text)));
        final List<ScriptDef.Machine> machines = this.def.machines();

        for (int i = 0; i < machines.size(); i++)
        {
            final ScriptDef.Machine machine = machines.get(i);

            if (this.dataRow(graphics, draw, y[0], rowX, rowW, valueX, ScriptUi.tr("xcore.script.text.f72d9d34bc") + (i + 1), machine.name + ScriptUi.tr("xcore.script.text.943bd7c116") + machine.target + ScriptUi.tr("xcore.script.text.d06a72c88c") + machine.facing,
                    panelY, panelH, mouseX, mouseY,
                    () -> this.prompt(ScriptUi.tr("xcore.script.text.8e511b9337"), ScriptUi.tr("xcore.script.text.4c1eba901f"), machine.name + "|" + machine.target + "|" + machine.facing,
                            text -> this.applyMachine(machine, text)),
                    () ->
                    {
                        machines.remove(machine);
                        this.save();
                    }))
            {
                rowCount++;
            }

            y[0] += rowH;

            if (this.hitRow(y[0], rowH, panelY, panelH))
            {
                this.hits.button(graphics, this.font, draw, rowX, y[0] + 3, fieldW, 16, ScriptUi.tr("xcore.script.text.ad2d09ba1c"), ScriptUi.OK, mouseX, mouseY,
                        () -> this.prompt(ScriptUi.tr("xcore.script.text.c51499a19e"), ScriptUi.tr("xcore.script.text.213eaadf00"), ScriptUi.tr("xcore.script.text.2e5bc90238"),
                                text -> this.applyPoint(machine, null, text)));
                graphics.drawString(this.font, ScriptUi.clip(this.font, ScriptUi.tr("xcore.script.text.38b4ceccc9"), rowW - 80), rowX + 44, y[0] + 7, ScriptUi.DIM, false);
                rowCount++;
            }

            y[0] += rowH;

            for (int j = 0; j < machine.points.size(); j++)
            {
                final ScriptDef.Point point = machine.points.get(j);
                final String summary = point.name + " · " + point.face + " · " + trim(point.x) + "," + trim(point.y) + "," + trim(point.z);

                if (this.dataRow(graphics, draw, y[0], rowX, rowW, valueX, ScriptUi.tr("xcore.script.text.9e5d04b8f7") + (j + 1), summary, panelY, panelH, mouseX, mouseY,
                        () -> this.prompt(ScriptUi.tr("xcore.script.text.33a3f744f3"), ScriptUi.tr("xcore.script.text.355fd4aeec"), this.pointText(point),
                                text -> this.applyPoint(machine, point, text)),
                        () ->
                        {
                            machine.points.remove(point);
                            this.save();
                        }))
                {
                    rowCount++;
                }

                y[0] += rowH;
            }
        }

        y[0] = this.headerButton(graphics, draw, y[0], panelY, panelH, panelX, ScriptUi.tr("xcore.script.text.8afa119339"), ScriptUi.tr("xcore.script.text.e8f8605962"), mouseX, mouseY,
                () -> this.prompt(ScriptUi.tr("xcore.script.text.b7ef5a38bd"), ScriptUi.tr("xcore.script.text.c1c9366bb9"), ScriptUi.tr("xcore.script.text.0035692a5e"), text -> this.applyVar(null, text)));
        final List<ScriptDef.Var> vars = this.def.variables();

        for (int i = 0; i < vars.size(); i++)
        {
            final ScriptDef.Var var = vars.get(i);

            if (this.dataRow(graphics, draw, y[0], rowX, rowW, valueX, ScriptUi.tr("xcore.script.text.c812a72271") + (i + 1), var.name + " = " + String.valueOf(var.initial),
                    panelY, panelH, mouseX, mouseY,
                    () -> this.prompt(ScriptUi.tr("xcore.script.text.2991b4a74d"), ScriptUi.tr("xcore.script.text.75138a37b4"), var.name + " = " + String.valueOf(var.initial),
                            text -> this.applyVar(var, text)),
                    () ->
                    {
                        vars.remove(var);
                        this.save();
                    }))
            {
                rowCount++;
            }

            y[0] += rowH;
        }

        this.contentHeight = (int) (y[0] - panelY + this.scroll) + 8;
        final int maxScroll = Math.max(0, this.contentHeight - (panelH - 8));

        if (this.scroll > maxScroll)
        {
            this.scroll = maxScroll;
        }

        graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.a395f94298"),
                14, this.height - 22, ScriptUi.DIM, false);
        graphics.drawString(this.font, ScriptUi.tr("xcore.script.text.32935672d5"), 14, this.height - 11, ScriptUi.DIM, false);
    }

    private static String trim(double value)
    {
        return value == Math.rint(value) ? String.valueOf((int) value) : String.valueOf(value);
    }

    private boolean hitRow(int y, int rowH, int panelY, int panelH)
    {
        return y + rowH > panelY + 2 && y < panelY + panelH - 2;
    }

    private int header(GuiGraphics graphics, int y, int panelY, int panelH, int panelX, String label)
    {
        if (this.hitRow(y, 18, panelY, panelH))
        {
            graphics.drawString(this.font, label, panelX + 12, y + 4, ScriptUi.ACCENT, false);
        }

        return y + 18;
    }

    private int headerButton(GuiGraphics graphics, GuiDraw2D draw, int y, int panelY, int panelH, int panelX, String label,
            String button, int mouseX, int mouseY, Runnable action)
    {
        if (this.hitRow(y, 20, panelY, panelH))
        {
            graphics.drawString(this.font, label, panelX + 12, y + 6, ScriptUi.ACCENT, false);
            this.hits.button(graphics, this.font, draw, this.width - 14 - 8 - 60, y + 2, 60, 17, button, ScriptUi.OK, mouseX, mouseY, action);
        }

        return y + 22;
    }

    private boolean fieldRow(GuiGraphics graphics, GuiDraw2D draw, int y, int x, int w, int valueX, String label, String value,
            int panelY, int panelH, int mouseX, int mouseY, int color, Runnable edit)
    {
        if (!this.hitRow(y, 22, panelY, panelH))
        {
            return false;
        }

        final boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 22;
        draw.roundedRect(x, y, w, 22, 3.0F, hover ? 0xFF28344D : 0xFF202A3C);
        graphics.drawString(this.font, label, x + 6, y + 7, ScriptUi.DIM, false);
        graphics.drawString(this.font, ScriptUi.clip(this.font, value == null || value.isEmpty() ? ScriptUi.tr("xcore.script.text.c6db273746") : value, x + w - valueX - 8), valueX,
                y + 7, value == null || value.isEmpty() ? ScriptUi.DIM : ScriptUi.TEXT, false);
        this.hits.add(x, y, w, 22, edit);
        return true;
    }

    private boolean toggleRow(GuiGraphics graphics, GuiDraw2D draw, int y, int x, int w, int valueX, String label, boolean value,
            int panelY, int panelH, int mouseX, int mouseY, Runnable toggle)
    {
        if (!this.hitRow(y, 22, panelY, panelH))
        {
            this.hitsClearRow();
            return false;
        }

        final boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 22;
        draw.roundedRect(x, y, w, 22, 3.0F, hover ? 0xFF28344D : 0xFF202A3C);
        graphics.drawString(this.font, label, x + 6, y + 7, ScriptUi.DIM, false);
        graphics.drawString(this.font, value ? ScriptUi.tr("xcore.script.text.11af3d1404") : ScriptUi.tr("xcore.script.text.89292fb9e0"), valueX, y + 7, value ? ScriptUi.OK : ScriptUi.DIM, false);
        this.hits.add(x, y, w, 22, toggle);
        return true;
    }

    private void hitsClearRow()
    {
    }

    private boolean dataRow(GuiGraphics graphics, GuiDraw2D draw, int y, int x, int w, int valueX, String label, String value,
            int panelY, int panelH, int mouseX, int mouseY, Runnable edit, Runnable delete)
    {
        if (!this.hitRow(y, 22, panelY, panelH))
        {
            return false;
        }

        final boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 22;
        draw.roundedRect(x, y, w, 22, 3.0F, hover ? 0xFF28344D : 0xFF202A3C);
        graphics.drawString(this.font, label, x + 6, y + 7, ScriptUi.DIM, false);
        graphics.drawString(this.font, ScriptUi.clip(this.font, value == null || value.isEmpty() ? ScriptUi.tr("xcore.script.text.c6db273746") : value, valueX - x - 100), valueX,
                y + 7, ScriptUi.TEXT, false);
        this.hits.button(graphics, this.font, draw, x + w - 96, y + 2, 42, 17, ScriptUi.tr("xcore.script.text.a7f814c0a4"), 0, mouseX, mouseY, edit);
        this.hits.button(graphics, this.font, draw, x + w - 48, y + 2, 42, 17, "✕", ScriptUi.DANGER, mouseX, mouseY, delete);
        return true;
    }

    private String stockText(ScriptDef.Stock stock)
    {
        return stock.name + "|" + stock.signText + "|" + stock.match + "|" + stock.radius + "|" + (stock.readBack ? "yes" : "no");
    }

    private void applyStock(ScriptDef.Stock stock, String text)
    {
        final String[] parts = split(text, 5);

        if (parts[0].isEmpty())
        {
            return;
        }

        final ScriptDef.Stock target = stock == null ? new ScriptDef.Stock() : stock;
        target.name = parts[0];
        target.signText = parts[1];
        target.match = "contains".equalsIgnoreCase(parts[2]) ? "contains" : "exact";
        target.radius = Math.max(1, parseInt(parts[3], 16));
        target.readBack = "yes".equalsIgnoreCase(parts[4]) || "true".equalsIgnoreCase(parts[4]) || "1".equals(parts[4]);

        if (stock == null)
        {
            this.def.stocks().add(target);
        }

        this.save();
    }

    private void applyMachine(ScriptDef.Machine machine, String text)
    {
        final String[] parts = split(text, 3);

        if (parts[0].isEmpty())
        {
            return;
        }

        final ScriptDef.Machine target = machine == null ? new ScriptDef.Machine() : machine;
        target.name = parts[0];
        target.target = parts[1];
        target.facing = parts[2].isEmpty() ? "auto" : parts[2];

        if (machine == null)
        {
            this.def.machines().add(target);
        }

        this.save();
    }

    private String pointText(ScriptDef.Point point)
    {
        return point.name + "|" + point.face + "|" + trim(point.x) + "|" + trim(point.y) + "|" + trim(point.z);
    }

    private void applyPoint(ScriptDef.Machine machine, ScriptDef.Point point, String text)
    {
        final String[] parts = split(text, 5);

        if (parts[0].isEmpty())
        {
            return;
        }

        final ScriptDef.Point target = point == null ? new ScriptDef.Point() : point;
        target.name = parts[0];
        target.face = parts[1].isEmpty() ? "up" : parts[1].toLowerCase(java.util.Locale.ROOT);
        target.x = parseDouble(parts[2], 0.5D);
        target.y = parseDouble(parts[3], 0.5D);
        target.z = parseDouble(parts[4], 0.5D);

        if (point == null)
        {
            machine.points.add(target);
        }

        this.save();
    }

    private void applyVar(ScriptDef.Var var, String text)
    {
        final int eq = text == null ? -1 : text.indexOf('=');

        if (eq <= 0)
        {
            return;
        }

        final String name = text.substring(0, eq).trim();
        final String value = text.substring(eq + 1).trim();

        if (name.isEmpty())
        {
            return;
        }

        final ScriptDef.Var target = var == null ? new ScriptDef.Var() : var;
        target.name = name;
        target.initial = value;

        if (var == null)
        {
            this.def.variables().add(target);
        }

        this.save();
    }

    private static String[] split(String text, int count)
    {
        final String[] out = new String[count];
        final String[] raw = (text == null ? "" : text).split("\\|", count);
        java.util.Arrays.fill(out, "");

        for (int i = 0; i < Math.min(count, raw.length); i++)
        {
            out[i] = raw[i].trim();
        }

        return out;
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

    private static double parseDouble(String text, double fallback)
    {
        try
        {
            return Double.parseDouble(text == null ? "" : text.trim());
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
