package com.xiuming.xcore.keybind;

public final class KeyBindSpec
{
    private final String id;
    private final String categoryKey;
    private final String labelKey;
    private final String defaultChord;
    private final boolean allowInGui;

    private KeyBindSpec(String id, String categoryKey, String labelKey, String defaultChord, boolean allowInGui)
    {
        this.id = id;
        this.categoryKey = categoryKey;
        this.labelKey = labelKey;
        this.defaultChord = defaultChord;
        this.allowInGui = allowInGui;
    }

    public static KeyBindSpec of(String id, String categoryKey, String labelKey, String defaultChord)
    {
        return new KeyBindSpec(id, categoryKey, labelKey, defaultChord, false);
    }

    public KeyBindSpec allowInGui(boolean value)
    {
        return new KeyBindSpec(this.id, this.categoryKey, this.labelKey, this.defaultChord, value);
    }

    public String id()
    {
        return this.id;
    }

    public String categoryKey()
    {
        return this.categoryKey;
    }

    public String labelKey()
    {
        return this.labelKey;
    }

    public String defaultChord()
    {
        return this.defaultChord;
    }

    public boolean allowInGui()
    {
        return this.allowInGui;
    }
}
