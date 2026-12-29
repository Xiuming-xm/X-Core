package com.xiuming.xcore.layout;

import com.xiuming.xcore.hud.HudPlacement;

public final class ComponentPlacement
{
    private final String id;
    private final LayoutRegion region;
    private final int order;
    private final boolean visible;
    private final boolean pinned;
    private final boolean collapsed;
    private final int span;
    private final HudPlacement hud;
    private final double scale;
    private final int layer;

    public ComponentPlacement(String id, LayoutRegion region, int order, boolean visible, boolean pinned,
            boolean collapsed, int span, HudPlacement hud, double scale, int layer)
    {
        this.id = id;
        this.region = region == null ? LayoutRegion.LIST : region;
        this.order = order;
        this.visible = visible;
        this.pinned = pinned;
        this.collapsed = collapsed;
        this.span = Math.max(1, span);
        this.hud = hud;
        this.scale = scale;
        this.layer = layer;
    }

    public static ComponentPlacement defaults(ComponentSpec spec)
    {
        final LayoutRegion region = spec.defaultRegion();

        return new ComponentPlacement(spec.id(), region, spec.defaultOrder(), spec.defaultVisible(), false,
                spec.defaultCollapsed(), spec.defaultSpan(), spec.defaultHud(), spec.defaultScale(), 0);
    }

    public String id()
    {
        return this.id;
    }

    public LayoutRegion region()
    {
        return this.region;
    }

    public int order()
    {
        return this.order;
    }

    public boolean visible()
    {
        return this.visible;
    }

    public boolean pinned()
    {
        return this.pinned;
    }

    public boolean collapsed()
    {
        return this.collapsed;
    }

    public int span()
    {
        return this.span;
    }

    public HudPlacement hud()
    {
        return this.hud;
    }

    public double scale()
    {
        return this.scale;
    }

    public int layer()
    {
        return this.layer;
    }

    public ComponentPlacement withRegion(LayoutRegion value)
    {
        return new ComponentPlacement(this.id, value, this.order, this.visible, this.pinned, this.collapsed,
                this.span, this.hud, this.scale, this.layer);
    }

    public ComponentPlacement withOrder(int value)
    {
        return new ComponentPlacement(this.id, this.region, value, this.visible, this.pinned, this.collapsed,
                this.span, this.hud, this.scale, this.layer);
    }

    public ComponentPlacement withVisible(boolean value)
    {
        return new ComponentPlacement(this.id, this.region, this.order, value, this.pinned, this.collapsed,
                this.span, this.hud, this.scale, this.layer);
    }

    public ComponentPlacement withPinned(boolean value)
    {
        return new ComponentPlacement(this.id, this.region, this.order, this.visible, value, this.collapsed,
                this.span, this.hud, this.scale, this.layer);
    }

    public ComponentPlacement withCollapsed(boolean value)
    {
        return new ComponentPlacement(this.id, this.region, this.order, this.visible, this.pinned, value,
                this.span, this.hud, this.scale, this.layer);
    }

    public ComponentPlacement withSpan(int value)
    {
        return new ComponentPlacement(this.id, this.region, this.order, this.visible, this.pinned, this.collapsed,
                value, this.hud, this.scale, this.layer);
    }

    public ComponentPlacement withHud(HudPlacement placement, double newScale, int newLayer)
    {
        return new ComponentPlacement(this.id, this.region, this.order, this.visible, this.pinned, this.collapsed,
                this.span, placement, newScale, newLayer);
    }
}
