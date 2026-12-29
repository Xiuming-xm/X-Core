package com.xiuming.xcore.gui;

public final class GuiTheme
{
    private final int background;
    private final int panel;
    private final int panelAlt;
    private final int border;
    private final int text;
    private final int textMuted;
    private final int accent;
    private final int danger;
    private final int rowHeight;
    private final int padding;
    private final int radius;
    private final int scrollbarWidth;

    private GuiTheme(Builder b)
    {
        this.background = b.background;
        this.panel = b.panel;
        this.panelAlt = b.panelAlt;
        this.border = b.border;
        this.text = b.text;
        this.textMuted = b.textMuted;
        this.accent = b.accent;
        this.danger = b.danger;
        this.rowHeight = b.rowHeight;
        this.padding = b.padding;
        this.radius = b.radius;
        this.scrollbarWidth = b.scrollbarWidth;
    }

    public static Builder builder()
    {
        return new Builder();
    }

    public static GuiTheme lerp(GuiTheme a, GuiTheme b, float t)
    {
        if (t <= 0.0F)
        {
            return a;
        }

        if (t >= 1.0F)
        {
            return b;
        }

        return builder()
                .background(mix(a.background, b.background, t))
                .panel(mix(a.panel, b.panel, t))
                .panelAlt(mix(a.panelAlt, b.panelAlt, t))
                .border(mix(a.border, b.border, t))
                .text(mix(a.text, b.text, t))
                .textMuted(mix(a.textMuted, b.textMuted, t))
                .accent(mix(a.accent, b.accent, t))
                .danger(mix(a.danger, b.danger, t))
                .rowHeight(b.rowHeight)
                .radius(b.radius)
                .scrollbarWidth(b.scrollbarWidth)
                .build();
    }

    private static int mix(int x, int y, float t)
    {
        final int aa = (x >>> 24) & 0xFF;
        final int ar = (x >>> 16) & 0xFF;
        final int ag = (x >>> 8) & 0xFF;
        final int ab = x & 0xFF;
        final int ba = (y >>> 24) & 0xFF;
        final int br = (y >>> 16) & 0xFF;
        final int bg = (y >>> 8) & 0xFF;
        final int bb = y & 0xFF;
        final int ca = Math.round(aa + (ba - aa) * t);
        final int cr = Math.round(ar + (br - ar) * t);
        final int cg = Math.round(ag + (bg - ag) * t);
        final int cb = Math.round(ab + (bb - ab) * t);
        return (ca << 24) | (cr << 16) | (cg << 8) | cb;
    }

    public static GuiTheme dark()
    {
        return builder().build();
    }

    public static GuiTheme terminalDark()
    {
        return builder()
                .background(0xF00B1116)
                .panel(0xF0121A20)
                .panelAlt(0xFF1A2630)
                .border(0xFF2A3B47)
                .text(0xFFD9E6EE)
                .textMuted(0xFF7E97A6)
                .accent(0xFF4F8CC9)
                .danger(0xFFE39B9B)
                .rowHeight(13)
                .radius(0)
                .scrollbarWidth(3)
                .build();
    }

    public static GuiTheme terminalLight()
    {
        return builder()
                .background(0xF0E8EDF1)
                .panel(0xFFF4F7F9)
                .panelAlt(0xFFE2E9EE)
                .border(0xFFB4C3CE)
                .text(0xFF24323B)
                .textMuted(0xFF526575)
                .accent(0xFF2E5D89)
                .danger(0xFFA84545)
                .rowHeight(13)
                .radius(0)
                .scrollbarWidth(3)
                .build();
    }

    public int background()
    {
        return this.background;
    }

    public int panel()
    {
        return this.panel;
    }

    public int panelAlt()
    {
        return this.panelAlt;
    }

    public int border()
    {
        return this.border;
    }

    public int text()
    {
        return this.text;
    }

    public int textMuted()
    {
        return this.textMuted;
    }

    public int accent()
    {
        return this.accent;
    }

    public int danger()
    {
        return this.danger;
    }

    public int rowHeight()
    {
        return this.rowHeight;
    }

    public int padding()
    {
        return this.padding;
    }

    public int radius()
    {
        return this.radius;
    }

    public int scrollbarWidth()
    {
        return this.scrollbarWidth;
    }

    public static final class Builder
    {
        private int background = 0xF0101010;
        private int panel = 0xF01C1C1C;
        private int panelAlt = 0xF0262626;
        private int border = 0xFF3A3A3A;
        private int text = 0xFFEDEDED;
        private int textMuted = 0xFF9A9A9A;
        private int accent = 0xFF4F8CC9;
        private int danger = 0xFFFF5555;
        private int rowHeight = 20;
        private int padding = 6;
        private int radius = 3;
        private int scrollbarWidth = 6;

        public Builder background(int argb)
        {
            this.background = argb;
            return this;
        }

        public Builder panel(int argb)
        {
            this.panel = argb;
            return this;
        }

        public Builder panelAlt(int argb)
        {
            this.panelAlt = argb;
            return this;
        }

        public Builder border(int argb)
        {
            this.border = argb;
            return this;
        }

        public Builder text(int argb)
        {
            this.text = argb;
            return this;
        }

        public Builder textMuted(int argb)
        {
            this.textMuted = argb;
            return this;
        }

        public Builder accent(int argb)
        {
            this.accent = argb;
            return this;
        }

        public Builder danger(int argb)
        {
            this.danger = argb;
            return this;
        }

        public Builder scrollbarWidth(int value)
        {
            this.scrollbarWidth = Math.max(2, value);
            return this;
        }

        public Builder rowHeight(int value)
        {
            this.rowHeight = Math.max(12, value);
            return this;
        }

        public Builder radius(int value)
        {
            this.radius = Math.max(0, value);
            return this;
        }

        public GuiTheme build()
        {
            return new GuiTheme(this);
        }
    }
}
