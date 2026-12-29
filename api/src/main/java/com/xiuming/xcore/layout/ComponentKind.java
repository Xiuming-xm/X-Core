package com.xiuming.xcore.layout;

public enum ComponentKind
{

    FEATURE("feature"),

    SECTION("section"),

    OPTION("option"),

    HUD("hud");

    private final String id;

    ComponentKind(String id)
    {
        this.id = id;
    }

    public String id()
    {
        return this.id;
    }

    public static ComponentKind byId(String id, ComponentKind fallback)
    {
        for (final ComponentKind kind : values())
        {
            if (kind.id.equals(id))
            {
                return kind;
            }
        }

        return fallback;
    }
}
