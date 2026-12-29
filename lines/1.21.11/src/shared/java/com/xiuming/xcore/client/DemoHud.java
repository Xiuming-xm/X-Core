package com.xiuming.xcore.client;

import com.xiuming.xcore.client.hud.HudEditorTarget;
import com.xiuming.xcore.client.hud.XCoreHudEditScreen;
import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.OptionKind;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.gui.GuiTheme;
import com.xiuming.xcore.hud.HudAnchor;
import com.xiuming.xcore.hud.HudPlacement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class DemoHud implements HudEditorTarget
{
    private static final int W = 220;
    private static final int H = 64;
    private static final int PAD = 6;
    private static final int ICON_STEP = 20;
    private static final GuiTheme THEME = GuiTheme.terminalDark();
    private static final ItemStack ICON = new ItemStack(Items.DIAMOND_PICKAXE);

    private final ConfigStore store;

    public DemoHud(ConfigStore store)
    {
        this.store = store;
    }

    public static void open(ConfigStore store)
    {
        Minecraft minecraft = Minecraft.getInstance();
        Screen parent = minecraft.screen;
        minecraft.setScreen(new XCoreHudEditScreen(parent,
                Component.translatable("xcore.demo.hud.editor.title"),
                Component.translatable("xcore.hud.editor.hint"),
                THEME, new DemoHud(store)));
    }

    @Override
    public int[] measure(Minecraft minecraft)
    {
        return new int[] { W, H };
    }

    @Override
    public void renderPreview(GuiGraphics graphics, Minecraft minecraft, int x, int y)
    {
        final GuiDraw2D d = new GuiDraw2D(graphics);
        final int accent = THEME.accent();
        d.roundedRect(x, y, W, H, 7.0F, withAlpha(THEME.panel(), 0xDC));
        d.roundedOutline(x, y, W, H, 7.0F, 1.0F, withAlpha(accent, 0x80));

        d.roundedRect(x + PAD, y + PAD, W - PAD * 2, 18.0F, 5.0F, withAlpha(accent, 0x22));
        final int slotX = x + PAD + 2;
        final int slotY = y + PAD + 1;
        d.roundedRect(slotX, slotY, 16.0F, 16.0F, 4.0F, withAlpha(THEME.panelAlt(), 0xB0));
        graphics.renderItem(ICON, slotX, slotY);

        final int textX = x + PAD + ICON_STEP;
        final int maxText = W - PAD * 2 - ICON_STEP;
        draw(graphics, minecraft, Component.translatable("xcore.demo.hud.title"),
                textX, y + PAD + 5, THEME.text(), maxText);

        int rowY = y + PAD + 18 + 4;
        drawRow(graphics, minecraft, d, Component.translatable("xcore.demo.hud.line1"),
                x, rowY, textX, maxText, accent, 0.0F);
        rowY += 12;
        drawRow(graphics, minecraft, d, Component.translatable("xcore.demo.hud.line2"),
                x, rowY, textX, maxText, accent, 1234.0F / 4096.0F);
    }

    private static void drawRow(GuiGraphics graphics, Minecraft minecraft, GuiDraw2D d, Component text,
                                int x, int rowY, int textX, int maxText, int accent, float bar)
    {
        d.roundedRect(x + PAD + 7.0F, rowY + 3.0F, 3.0F, 3.0F, 1.5F, withAlpha(accent, 0xCC));
        draw(graphics, minecraft, text, textX, rowY, THEME.text(), maxText);

        if (bar > 0.0F)
        {
            final int barY = rowY + 10;
            d.roundedRect(textX, barY, maxText, 3.0F, 1.5F, withAlpha(THEME.textMuted(), 0x40));
            d.roundedRect(textX, barY, Math.max(2.0F, maxText * bar), 3.0F, 1.5F, accent);
        }
    }

    private static void draw(GuiGraphics graphics, Minecraft minecraft, Component text, int x, int y,
                             int color, int maxWidth)
    {
        String plain = text.getString();

        if (minecraft.font.width(plain) > maxWidth)
        {
            plain = minecraft.font.plainSubstrByWidth(plain, Math.max(8, maxWidth - 6)) + "…";
        }

        graphics.drawString(minecraft.font, plain, x, y, color, true);
    }

    @Override
    public HudPlacement placement()
    {
        final HudAnchor[] anchors = HudAnchor.values();
        final int index = Math.max(0, Math.min(anchors.length - 1,
                this.store.get("hud.anchor").asEnumIndex()));
        return new HudPlacement(anchors[index], this.store.get("hud.offset_x").asInt(),
                this.store.get("hud.offset_y").asInt());
    }

    @Override
    public void apply(HudPlacement placement)
    {
        this.store.set("hud.anchor", OptionValue.ofEnum(placement.anchor().ordinal()));
        this.store.set("hud.offset_x", OptionValue.ofNumber(OptionKind.INT, placement.offsetX()));
        this.store.set("hud.offset_y", OptionValue.ofNumber(OptionKind.INT, placement.offsetY()));
        this.store.flush();
    }

    @Override
    public HudPlacement defaultPlacement()
    {
        return new HudPlacement(HudAnchor.CROSSHAIR_RIGHT, 12, -24);
    }

    private static int withAlpha(int argb, int alpha)
    {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (argb & 0x00FFFFFF);
    }
}
