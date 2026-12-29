package com.xiuming.xcore.client.script;

import java.util.ArrayList;
import java.util.List;

import com.xiuming.xcore.client.GuiDraw2D;
import com.xiuming.xcore.script.ScriptDef;
import com.xiuming.xcore.script.ScriptNodes;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class ScriptUi
{
    public static final int TEXT = 0xFFE8EDF6;
    public static final int DIM = 0xFF9AA6BC;
    public static final int ACCENT = 0xFF5CC8FF;
    public static final int OK = 0xFF57D68D;
    public static final int WARN = 0xFFFFC83C;
    public static final int DANGER = 0xFFFF6B6B;
    public static final int PANEL = 0xF01A2130;
    public static final int PANEL_SOFT = 0xE8202A3C;
    public static final int BORDER = 0xFF36425C;
    public static final int BTN = 0xFF2A3448;
    public static final int BTN_HOVER = 0xFF3B4C6B;

    private ScriptUi()
    {
    }

    public static final class Hit
    {
        final int x;
        final int y;
        final int w;
        final int h;
        final Runnable action;

        Hit(int x, int y, int w, int h, Runnable action)
        {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.action = action;
        }

        public boolean inside(double mx, double my)
        {
            return mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
        }
    }

    public static final class Hits
    {
        private final List<Hit> hits = new ArrayList<Hit>();

        public void clear()
        {
            this.hits.clear();
        }

        public void add(int x, int y, int w, int h, Runnable action)
        {
            this.hits.add(new Hit(x, y, w, h, action));
        }

        public boolean click(double mx, double my)
        {
            for (int i = this.hits.size() - 1; i >= 0; i--)
            {
                final Hit hit = this.hits.get(i);

                if (hit.inside(mx, my))
                {
                    hit.action.run();
                    return true;
                }
            }

            return false;
        }

        public int button(GuiGraphics graphics, Font font, GuiDraw2D draw, int x, int y, int w, int h,
                String label, int color, int mouseX, int mouseY, Runnable action)
        {
            final boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
            final int bg = color == 0 ? (hover ? BTN_HOVER : BTN) : (hover ? lighten(color, 0.25F) : color);
            draw.roundedRect(x, y, w, h, 4.0F, bg);
            draw.roundedOutline(x, y, w, h, 4.0F, 1.0F, hover ? 0xFFFFFFFF : BORDER);
            final int textColor = color == 0 || color == DANGER ? 0xFFFFFFFF : 0xFF10202E;
            graphics.drawString(font, clip(font, label, w - 6), x + Math.max(2, (w - font.width(clip(font, label, w - 6))) / 2),
                    y + (h - 8) / 2, textColor, false);
            this.add(x, y, w, h, action);
            return x + w;
        }

        public int small(GuiGraphics graphics, Font font, GuiDraw2D draw, int x, int y, int w, int h,
                String label, int color, int mouseX, int mouseY, Runnable action)
        {
            return button(graphics, font, draw, x, y, w, h, label, color, mouseX, mouseY, action);
        }
    }

    public static void panel(GuiDraw2D draw, int x, int y, int w, int h)
    {
        draw.roundedRect(x, y, w, h, 6.0F, PANEL);
        draw.roundedOutline(x, y, w, h, 6.0F, 1.2F, BORDER);
    }

    public static int lighten(int argb, float amount)
    {
        final int a = (argb >>> 24) & 0xFF;
        final int r = (argb >>> 16) & 0xFF;
        final int g = (argb >>> 8) & 0xFF;
        final int b = argb & 0xFF;
        final int nr = (int) (r + (255 - r) * amount);
        final int ng = (int) (g + (255 - g) * amount);
        final int nb = (int) (b + (255 - b) * amount);
        return (a << 24) | (nr << 16) | (ng << 8) | nb;
    }

    public static String clip(Font font, String text, int maxWidth)
    {
        if (font == null || text == null)
        {
            return "";
        }

        if (font.width(text) <= maxWidth)
        {
            return text;
        }

        String cut = text;

        while (cut.length() > 1 && font.width(cut + "…") > maxWidth)
        {
            cut = cut.substring(0, cut.length() - 1);
        }

        return cut + "…";
    }

    public static boolean inside(double x, double y, int left, int top, int width, int height)
    {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    public static String translated(String key)
    {
        if (key == null || key.isEmpty())
        {
            return "";
        }

        return net.minecraft.network.chat.Component.translatable(key).getString();
    }

    public static String nodeLabel(ScriptDef.Node node)
    {
        if (node == null)
        {
            return "";
        }

        if (node.title != null && !node.title.isEmpty())
        {
            return node.title;
        }

        final ScriptNodes.NodeType spec = ScriptNodes.find(node.type);
        return spec == null ? node.type : translated(spec.labelKey());
    }

    public static String nodeRef(ScriptDef.Node node)
    {
        if (node == null)
        {
            return "";
        }

        if (node.title != null && !node.title.isEmpty())
        {
            return node.title + " (" + node.id + ")";
        }

        return node.id;
    }

    public static String groupLabel(ScriptDef.Group group)
    {
        if (group == null)
        {
            return "";
        }

        return group.title == null || group.title.isEmpty() ? group.id : group.title;
    }

    public static String tr(String key, Object... args)
    {
        if (key == null || key.isEmpty())
        {
            return "";
        }

        return net.minecraft.network.chat.Component.translatable(key, args).getString();
    }
}
