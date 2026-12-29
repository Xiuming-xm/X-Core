package com.xiuming.xcore;

import com.xiuming.xcore.config.ConfigUi;
import com.xiuming.xcore.highlight.HighlightLabelSink;
import com.xiuming.xcore.highlight.HighlightSink;
import com.xiuming.xcore.keybind.KeyBindRegistry;
import com.xiuming.xcore.platform.Platform;

public final class XCore
{

    public static final String API_VERSION = "0.25.0";

    private static volatile Platform platform;
    private static volatile HighlightSink highlights = HighlightSink.NONE;
    private static volatile HighlightLabelSink highlightLabels = HighlightLabelSink.NOOP;
    private static volatile ConfigUi configUi = ConfigUi.NONE;
    private static volatile KeyBindRegistry keyBinds = KeyBindRegistry.NONE;

    private XCore()
    {
    }

    public static void installPlatform(Platform value)
    {
        platform = value == null ? Platform.UNKNOWN : value;
    }

    public static Platform platform()
    {
        final Platform current = platform;
        return current == null ? Platform.UNKNOWN : current;
    }

    public static void installHighlights(HighlightSink value)
    {
        highlights = value == null ? HighlightSink.NONE : value;
    }

    public static HighlightSink highlights()
    {
        return highlights;
    }

    public static void installHighlightLabels(HighlightLabelSink value)
    {
        highlightLabels = value == null ? HighlightLabelSink.NOOP : value;
    }

    public static HighlightLabelSink highlightLabels()
    {
        return highlightLabels;
    }

    public static void installConfigUi(ConfigUi value)
    {
        configUi = value == null ? ConfigUi.NONE : value;
    }

    public static ConfigUi configUi()
    {
        return configUi;
    }

    public static void installKeyBinds(KeyBindRegistry value)
    {
        keyBinds = value == null ? KeyBindRegistry.NONE : value;
    }

    public static KeyBindRegistry keyBinds()
    {
        return keyBinds;
    }
}
