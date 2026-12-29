package com.xiuming.xcore.layout;

public enum LayoutRegion
{

    LIST("list"),

    DETAIL("detail"),

    HIDDEN("hidden"),

    HUD("hud");

    private final String id;

    LayoutRegion(String id)
    {
        this.id = id;
    }

    public String id()
    {
        return this.id;
    }

    public static LayoutRegion byId(String id, LayoutRegion fallback)
    {
        for (final LayoutRegion region : values())
        {
            if (region.id.equals(id))
            {
                return region;
            }
        }

        return fallback;
    }
}
