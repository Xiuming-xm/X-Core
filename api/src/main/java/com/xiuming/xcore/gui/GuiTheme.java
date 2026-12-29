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
    private final int surface;
    private final int surfaceRaised;
    private final int divider;
    private final int accentSoft;
    private final int dangerMuted;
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
        this.surface = b.surface;
        this.surfaceRaised = b.surfaceRaised;
        this.divider = b.divider;
        this.accentSoft = b.accentSoft;
        this.dangerMuted = b.dangerMuted;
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
                .surface(mix(a.surface, b.surface, t))
                .surfaceRaised(mix(a.surfaceRaised, b.surfaceRaised, t))
                .divider(mix(a.divider, b.divider, t))
                .accentSoft(mix(a.accentSoft, b.accentSoft, t))
                .dangerMuted(mix(a.dangerMuted, b.dangerMuted, t))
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
                .background(0xF00C0C0D)
                .panel(0xF0161617)
                .panelAlt(0xFF1F1F21)
                .border(0xFF2A2A2E)
                .text(0xFFFAFAFA)
                .textMuted(0xFFA1A1AA)
                .accent(0xFF4F8CC9)
                .danger(0xFFD9736F)
                .surface(0xF0161617)
                .surfaceRaised(0xFF1F1F21)
                .divider(0x14FFFFFF)
                .accentSoft(0x144F8CC9)
                .dangerMuted(0xFFD9736F)
                .rowHeight(13)
                .radius(0)
                .scrollbarWidth(3)
                .build();
    }

    public static GuiTheme terminalLight()
    {
        return builder()
                .background(0xF0EEF0F2)
                .panel(0xFFFFFFFF)
                .panelAlt(0xFFF3F4F6)
                .border(0xFFD9DCE1)
                .text(0xFF17171B)
                .textMuted(0xFF55555F)
                .accent(0xFF2E5D89)
                .danger(0xFFA84545)
                .surface(0xFFFFFFFF)
                .surfaceRaised(0xFFF3F4F6)
                .divider(0x14000000)
                .accentSoft(0x142E5D89)
                .dangerMuted(0xFFA84545)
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

    public int surface()
    {
        return this.surface;
    }

    public int surfaceRaised()
    {
        return this.surfaceRaised;
    }

    public int divider()
    {
        return this.divider;
    }

    public int accentSoft()
    {
        return this.accentSoft;
    }

    public int dangerMuted()
    {
        return this.dangerMuted;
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
        private int surface = 0xF01C1C1C;
        private int surfaceRaised = 0xF0262626;
        private int divider = 0x143A3A3A;
        private int accentSoft = 0x144F8CC9;
        private int dangerMuted = 0xFFFF5555;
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

        public Builder surface(int argb)
        {
            this.surface = argb;
            return this;
        }

        public Builder surfaceRaised(int argb)
        {
            this.surfaceRaised = argb;
            return this;
        }

        public Builder divider(int argb)
        {
            this.divider = argb;
            return this;
        }

        public Builder accentSoft(int argb)
        {
            this.accentSoft = argb;
            return this;
        }

        public Builder dangerMuted(int argb)
        {
            this.dangerMuted = argb;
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
