package com.xiuming.xcore.client.script;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

public final class SlotNumberOverlay
{
    private static boolean visible;

    private SlotNumberOverlay()
    {
    }

    public static boolean visible()
    {
        return visible;
    }

    public static void setVisible(boolean value)
    {
        visible = value;
    }

    public static boolean toggle()
    {
        visible = !visible;
        return visible;
    }

    public static void render(GuiGraphics graphics, AbstractContainerScreen<?> screen)
    {
        if (!visible || graphics == null || screen == null || screen.getMenu() == null)
        {
            return;
        }

        final Minecraft minecraft = Minecraft.getInstance();

        if (minecraft == null || minecraft.font == null)
        {
            return;
        }

        final Font font = minecraft.font;
        final int left = ScriptScreenBridge.left(screen);
        final int top = ScriptScreenBridge.top(screen);
        final List<Slot> slots = screen.getMenu().slots;

        for (int i = 0; i < slots.size(); i++)
        {
            final Slot slot = slots.get(i);

            if (slot == null || !slot.isActive())
            {
                continue;
            }

            final int x = left + slot.x;
            final int y = top + slot.y;

            if (slot.x < 0 || slot.y < 0 || x < -8 || y < -8 || x > screen.width + 8 || y > screen.height + 8)
            {
                continue;
            }

            final String menuIndex = Integer.toString(i);
            graphics.fill(x, y, x + 9, y + 9, 0xB0000000);
            graphics.drawString(font, menuIndex, x + 1, y + 1, 0xFFFFFF00, false);

            final int playerStart = Math.max(0, slots.size() - 36);
            final int innerIndex = i < playerStart ? i : (i - playerStart + 9) % 36;
            final String inner = Integer.toString(innerIndex);
            final int w = Math.max(1, font.width(inner));
            graphics.fill(x + 16 - w - 2, y + 8, x + 16, y + 17, 0xB0000000);
            graphics.drawString(font, inner, x + 16 - w - 1, y + 9, 0xFF55FFFF, false);
        }
    }
}
