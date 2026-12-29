package com.xiuming.xcore.config;

import java.util.Locale;

public final class ConfigText
{
    public interface Resolver
    {

        String resolve(String key);
    }

    private static volatile Resolver resolver;

    private ConfigText()
    {
    }

    public static void install(Resolver value)
    {
        resolver = value;
    }

    public static String resolve(String raw)
    {
        if (raw == null)
        {
            return "";
        }

        final Resolver current = resolver;

        if (current == null || raw.isEmpty())
        {
            return raw;
        }

        try
        {
            final String out = current.resolve(raw);
            return out == null ? raw : out;
        }
        catch (Throwable ignored)
        {
            return raw;
        }
    }

    public static String format(String raw, Object... args)
    {
        final String template = resolve(raw);

        if (args == null || args.length == 0)
        {
            return template;
        }

        try
        {
            return String.format(Locale.ROOT, template, args);
        }
        catch (Throwable ignored)
        {
            return template;
        }
    }
}
