package com.xiuming.xcore.client;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;

public final class MathText
{
    private static final Map<String, String> SYMBOLS = new HashMap<String, String>();
    private static final float SCRIPT_SCALE = 0.72F;

    static
    {
        SYMBOLS.put("alpha", "α");
        SYMBOLS.put("beta", "β");
        SYMBOLS.put("gamma", "γ");
        SYMBOLS.put("delta", "δ");
        SYMBOLS.put("epsilon", "ε");
        SYMBOLS.put("zeta", "ζ");
        SYMBOLS.put("eta", "η");
        SYMBOLS.put("theta", "θ");
        SYMBOLS.put("iota", "ι");
        SYMBOLS.put("kappa", "κ");
        SYMBOLS.put("lambda", "λ");
        SYMBOLS.put("mu", "μ");
        SYMBOLS.put("nu", "ν");
        SYMBOLS.put("xi", "ξ");
        SYMBOLS.put("pi", "π");
        SYMBOLS.put("rho", "ρ");
        SYMBOLS.put("sigma", "σ");
        SYMBOLS.put("tau", "τ");
        SYMBOLS.put("phi", "φ");
        SYMBOLS.put("chi", "χ");
        SYMBOLS.put("psi", "ψ");
        SYMBOLS.put("omega", "ω");
        SYMBOLS.put("Omega", "Ω");
        SYMBOLS.put("Delta", "Δ");
        SYMBOLS.put("Sigma", "Σ");
        SYMBOLS.put("sum", "∑");
        SYMBOLS.put("int", "∫");
        SYMBOLS.put("infty", "∞");
        SYMBOLS.put("times", "×");
        SYMBOLS.put("cdot", "·");
        SYMBOLS.put("pm", "±");
        SYMBOLS.put("le", "≤");
        SYMBOLS.put("leq", "≤");
        SYMBOLS.put("ge", "≥");
        SYMBOLS.put("geq", "≥");
        SYMBOLS.put("ne", "≠");
        SYMBOLS.put("neq", "≠");
        SYMBOLS.put("approx", "≈");
        SYMBOLS.put("to", "→");
        SYMBOLS.put("rightarrow", "→");
        SYMBOLS.put("degree", "°");
    }

    private MathText()
    {
    }

    public static int draw(GuiGraphics graphics, Font font, String text, int x, int baseY, int color)
    {
        if (text == null || text.isEmpty())
        {
            return 9;
        }

        int cursor = x;
        int i = 0;

        while (i < text.length())
        {
            final char c = text.charAt(i);

            if (c == '\\' && i + 1 < text.length() && text.charAt(i + 1) == '$')
            {
                cursor = drawPlain(graphics, font, "$", cursor, baseY, color);
                i += 2;
                continue;
            }

            if (c != '$')
            {
                final int next = text.indexOf('$', i);
                final int end = next < 0 ? text.length() : next;
                cursor = drawPlain(graphics, font, text.substring(i, end), cursor, baseY, color);
                i = end;
                continue;
            }

            final int close = text.indexOf('$', i + 1);

            if (close < 0)
            {
                cursor = drawPlain(graphics, font, text.substring(i), cursor, baseY, color);
                break;
            }

            cursor = drawMath(graphics, font, text.substring(i + 1, close), cursor, baseY, color);
            i = close + 1;
        }

        return font.lineHeight;
    }

    private static int drawPlain(GuiGraphics graphics, Font font, String text, int x, int y, int color)
    {
        if (text.isEmpty())
        {
            return x;
        }

        graphics.drawString(font, text, x, y, color, false);
        return x + font.width(text);
    }

    private static int drawMath(GuiGraphics graphics, Font font, String expr, int x, int y, int color)
    {
        int cursor = x;
        int i = 0;

        while (i < expr.length())
        {
            final char c = expr.charAt(i);

            if (c == '\\')
            {
                final int end = commandEnd(expr, i);

                if (end < 0)
                {
                    cursor = drawPlain(graphics, font, expr.substring(i), cursor, y, color);
                    break;
                }

                final String name = expr.substring(i + 1, end);
                i = end;

                if ("frac".equals(name))
                {
                    final String a = group(expr, i);
                    final int afterA = skipGroup(expr, i);
                    final String b = group(expr, afterA);
                    cursor = drawFraction(graphics, font, a, b, cursor, y, color);
                    i = skipGroup(expr, afterA);
                    continue;
                }

                if ("sqrt".equals(name))
                {
                    final String inner = group(expr, i);
                    cursor = drawRoot(graphics, font, inner, cursor, y, color);
                    i = skipGroup(expr, i);
                    continue;
                }

                final String symbol = SYMBOLS.get(name);
                cursor = drawPlain(graphics, font, symbol == null ? "\\" + name : symbol, cursor, y, color);
                continue;
            }

            if (c == '^' || c == '_')
            {
                final String inner = group(expr, i + 1);
                final int next = skipGroup(expr, i + 1);
                cursor = drawScript(graphics, font, inner, cursor, y, color, c == '^');
                i = next;
                continue;
            }

            if (c == '{' || c == '}')
            {
                i++;
                continue;
            }

            cursor = drawPlain(graphics, font, String.valueOf(c), cursor, y, color);
            i++;
        }

        return cursor;
    }

    private static int commandEnd(String text, int start)
    {
        int i = start + 1;

        while (i < text.length() && Character.isLetter(text.charAt(i)))
        {
            i++;
        }

        return i == start + 1 ? -1 : i;
    }

    private static String group(String text, int start)
    {
        if (start >= text.length())
        {
            return "";
        }

        if (text.charAt(start) == '{')
        {
            final int close = matching(text, start);

            if (close < 0)
            {
                return text.substring(start + 1);
            }

            return text.substring(start + 1, close);
        }

        return String.valueOf(text.charAt(start));
    }

    private static int skipGroup(String text, int start)
    {
        if (start >= text.length())
        {
            return start;
        }

        if (text.charAt(start) == '{')
        {
            final int close = matching(text, start);
            return close < 0 ? text.length() : close + 1;
        }

        return start + 1;
    }

    private static int matching(String text, int open)
    {
        int depth = 0;

        for (int i = open; i < text.length(); i++)
        {
            final char c = text.charAt(i);

            if (c == '{')
            {
                depth++;
            }
            else if (c == '}')
            {
                depth--;

                if (depth == 0)
                {
                    return i;
                }
            }
        }

        return -1;
    }

    private static int drawScript(GuiGraphics graphics, Font font, String inner, int x, int y, int color,
            boolean superscript)
    {
        if (inner.isEmpty())
        {
            return x;
        }

        final int width = Math.round(font.width(inner) * SCRIPT_SCALE);
        final int dy = superscript ? -4 : 4;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y + dy, 0.0F);
        graphics.pose().scale(SCRIPT_SCALE, SCRIPT_SCALE, 1.0F);
        graphics.drawString(font, inner, 0, 0, color, false);
        graphics.pose().popPose();
        return x + width;
    }

    private static int drawFraction(GuiGraphics graphics, Font font, String top, String bottom, int x, int y,
            int color)
    {
        final float scale = 0.76F;
        final int topWidth = Math.round(font.width(top) * scale);
        final int bottomWidth = Math.round(font.width(bottom) * scale);
        final int width = Math.max(topWidth, bottomWidth) + 3;

        graphics.pose().pushPose();
        graphics.pose().translate(x + 1, y - 3, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, top, Math.round((width - topWidth) / (2.0F * scale)), 0, color, false);
        graphics.pose().popPose();

        graphics.fill(x, y + 5, x + width - 1, y + 6, color);

        graphics.pose().pushPose();
        graphics.pose().translate(x + 1, y + 6, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, bottom, Math.round((width - bottomWidth) / (2.0F * scale)), 0, color, false);
        graphics.pose().popPose();
        return x + width;
    }

    private static int drawRoot(GuiGraphics graphics, Font font, String inner, int x, int y, int color)
    {
        final int width = Math.round(font.width(inner) * 0.82F);
        graphics.drawString(font, "√", x, y, color, false);
        final int startX = x + font.width("√");

        graphics.pose().pushPose();
        graphics.pose().translate(startX, y + 1, 0.0F);
        graphics.pose().scale(0.82F, 0.82F, 1.0F);
        graphics.drawString(font, inner, 0, 0, color, false);
        graphics.pose().popPose();
        graphics.fill(startX, y, startX + width, y + 1, color);
        return startX + width;
    }

    public static int width(Font font, String text)
    {
        if (text == null || text.isEmpty())
        {
            return 0;
        }

        return font.width(text.replace("$", ""));
    }
}
