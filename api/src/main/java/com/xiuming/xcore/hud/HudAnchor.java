package com.xiuming.xcore.hud;

public enum HudAnchor
{
    TOP_LEFT("top_left"),
    TOP_RIGHT("top_right"),
    BOTTOM_LEFT("bottom_left"),
    BOTTOM_RIGHT("bottom_right"),
    CROSSHAIR_RIGHT("crosshair_right"),
    CROSSHAIR_LEFT("crosshair_left");

    private final String id;

    HudAnchor(String id)
    {
        this.id = id;
    }

    public String id()
    {
        return this.id;
    }

    public String translationKey()
    {
        return "xcore.hud.anchor." + this.id;
    }

    public boolean crosshair()
    {
        return this == CROSSHAIR_RIGHT || this == CROSSHAIR_LEFT;
    }

    public int signX()
    {
        return switch (this)
        {
            case TOP_RIGHT, BOTTOM_RIGHT -> -1;
            default -> 1;
        };
    }

    public int signY()
    {
        return switch (this)
        {
            case BOTTOM_LEFT, BOTTOM_RIGHT -> -1;
            default -> 1;
        };
    }

    public static HudAnchor byId(String id)
    {
        return byId(id, CROSSHAIR_RIGHT);
    }

    public static HudAnchor byId(String id, HudAnchor fallback)
    {
        for (final HudAnchor anchor : values())
        {
            if (anchor.id.equals(id))
            {
                return anchor;
            }
        }

        return fallback == null ? CROSSHAIR_RIGHT : fallback;
    }
}
