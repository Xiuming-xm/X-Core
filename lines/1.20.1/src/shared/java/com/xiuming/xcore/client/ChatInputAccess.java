package com.xiuming.xcore.client;

import java.lang.reflect.Field;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;

public final class ChatInputAccess
{
    private static Field field;
    private static boolean resolved;

    private ChatInputAccess()
    {
    }

    private static Field resolve()
    {
        if (resolved)
        {
            return field;
        }
        resolved = true;
        Field preferred = null;
        Field fallback = null;
        for (Field candidate : ChatScreen.class.getDeclaredFields())
        {
            if (!EditBox.class.isAssignableFrom(candidate.getType()))
            {
                continue;
            }
            if ("input".equals(candidate.getName()))
            {
                preferred = candidate;
            }
            else if (fallback == null)
            {
                fallback = candidate;
            }
        }
        field = preferred != null ? preferred : fallback;
        if (field != null)
        {
            try
            {
                field.setAccessible(true);
            }
            catch (RuntimeException ignored)
            {
                field = null;
            }
        }
        return field;
    }

    public static EditBox input(ChatScreen screen)
    {
        final Field target = resolve();
        if (target == null || screen == null)
        {
            return null;
        }
        try
        {
            return (EditBox) target.get(screen);
        }
        catch (ReflectiveOperationException | RuntimeException ignored)
        {
            return null;
        }
    }

    public static boolean available()
    {
        return resolve() != null;
    }
}
