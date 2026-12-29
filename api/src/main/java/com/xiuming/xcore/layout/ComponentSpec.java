package com.xiuming.xcore.layout;

import com.xiuming.xcore.hud.HudPlacement;

public final class ComponentSpec
{
    private final String id;
    private final ComponentKind kind;
    private final String parentId;
    private final String labelKey;
    private final LayoutRegion defaultRegion;
    private final int defaultOrder;
    private final int defaultSpan;
    private final int maxSpan;
    private final boolean defaultVisible;
    private final boolean defaultCollapsed;
    private final boolean pinnable;
    private final boolean locked;
    private final boolean hideable;
    private final HudPlacement defaultHud;
    private final double defaultScale;
    private final double minScale;
    private final double maxScale;

    private ComponentSpec(Builder b)
    {
        this.id = b.id;
        this.kind = b.kind;
        this.parentId = b.parentId;
        this.labelKey = b.labelKey;
        this.defaultRegion = b.defaultRegion;
        this.defaultOrder = b.defaultOrder;
        this.defaultSpan = b.defaultSpan;
        this.maxSpan = Math.max(1, b.maxSpan);
        this.defaultVisible = b.defaultVisible;
        this.defaultCollapsed = b.defaultCollapsed;
        this.pinnable = b.pinnable;
        this.locked = b.locked;
        this.hideable = b.hideable;
        this.defaultHud = b.defaultHud;
        this.defaultScale = b.defaultScale;
        this.minScale = b.minScale;
        this.maxScale = b.maxScale;
    }

    public static Builder of(String id, ComponentKind kind)
    {
        return new Builder(id, kind);
    }

    public String id()
    {
        return this.id;
    }

    public ComponentKind kind()
    {
        return this.kind;
    }

    public String parentId()
    {
        return this.parentId;
    }

    public String labelKey()
    {
        return this.labelKey;
    }

    public LayoutRegion defaultRegion()
    {
        return this.defaultRegion;
    }

    public int defaultOrder()
    {
        return this.defaultOrder;
    }

    public int defaultSpan()
    {
        return this.defaultSpan;
    }

    public int maxSpan()
    {
        return this.maxSpan;
    }

    public boolean defaultVisible()
    {
        return this.defaultVisible;
    }

    public boolean defaultCollapsed()
    {
        return this.defaultCollapsed;
    }

    public boolean pinnable()
    {
        return this.pinnable;
    }

    public boolean locked()
    {
        return this.locked;
    }

    public boolean hideable()
    {
        return this.hideable;
    }

    public HudPlacement defaultHud()
    {
        return this.defaultHud;
    }

    public double defaultScale()
    {
        return this.defaultScale;
    }

    public double minScale()
    {
        return this.minScale;
    }

    public double maxScale()
    {
        return this.maxScale;
    }

    public static final class Builder
    {
        private final String id;
        private final ComponentKind kind;
        private String parentId;
        private String labelKey = "";
        private LayoutRegion defaultRegion = LayoutRegion.LIST;
        private int defaultOrder;
        private int defaultSpan = 1;
        private int maxSpan = 2;
        private boolean defaultVisible = true;
        private boolean defaultCollapsed;
        private boolean pinnable = true;
        private boolean locked;
        private boolean hideable = true;
        private HudPlacement defaultHud;
        private double defaultScale = 1.0D;
        private double minScale = 0.5D;
        private double maxScale = 2.0D;

        private Builder(String id, ComponentKind kind)
        {
            if (id == null || id.isEmpty())
            {
                throw new IllegalArgumentException("组件 id 不能为空");
            }

            this.id = id;
            this.kind = kind == null ? ComponentKind.SECTION : kind;

            if (this.kind == ComponentKind.OPTION)
            {
                this.defaultRegion = LayoutRegion.DETAIL;
                this.pinnable = false;
                this.maxSpan = 1;
            }
            else if (this.kind == ComponentKind.HUD)
            {
                this.defaultRegion = LayoutRegion.HUD;
                this.maxSpan = 1;
            }
        }

        public Builder parentId(String value)
        {
            this.parentId = value;
            return this;
        }

        public Builder labelKey(String value)
        {
            this.labelKey = value == null ? "" : value;
            return this;
        }

        public Builder defaultRegion(LayoutRegion value)
        {
            this.defaultRegion = value == null ? LayoutRegion.LIST : value;
            return this;
        }

        public Builder defaultOrder(int value)
        {
            this.defaultOrder = value;
            return this;
        }

        public Builder defaultSpan(int value)
        {
            this.defaultSpan = value;
            return this;
        }

        public Builder maxSpan(int value)
        {
            this.maxSpan = value;
            return this;
        }

        public Builder defaultVisible(boolean value)
        {
            this.defaultVisible = value;
            return this;
        }

        public Builder defaultCollapsed(boolean value)
        {
            this.defaultCollapsed = value;
            return this;
        }

        public Builder pinnable(boolean value)
        {
            this.pinnable = value;
            return this;
        }

        public Builder locked(boolean value)
        {
            this.locked = value;
            return this;
        }

        public Builder hideable(boolean value)
        {
            this.hideable = value;
            return this;
        }

        public Builder defaultHud(HudPlacement value)
        {
            this.defaultHud = value;
            return this;
        }

        public Builder scaleRange(double min, double max, double def)
        {
            this.minScale = Math.max(0.25D, min);
            this.maxScale = Math.max(this.minScale, max);
            this.defaultScale = Math.max(this.minScale, Math.min(this.maxScale, def));
            return this;
        }

        public ComponentSpec build()
        {
            return new ComponentSpec(this);
        }
    }
}
