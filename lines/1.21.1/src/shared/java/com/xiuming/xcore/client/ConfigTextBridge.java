package com.xiuming.xcore.client;

import com.xiuming.xcore.config.ConfigText;
import net.minecraft.locale.Language;

public final class ConfigTextBridge
{
    private ConfigTextBridge()
    {
    }

    public static void install()
    {
        ConfigText.install(key ->
        {
            final Language language = Language.getInstance();
            return language.has(key) ? language.getOrDefault(key) : null;
        });
    }
}
