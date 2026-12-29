package com.xiuming.xcore.client.script;

import java.lang.reflect.Field;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

public final class ScriptScreenBridge
{
    public interface Access
    {
        int leftPos(AbstractContainerScreen<?> screen);

        int topPos(AbstractContainerScreen<?> screen);
    }

    private static final Access DEFAULT = new Access()
    {
        @Override
        public int leftPos(AbstractContainerScreen<?> screen)
        {
            return readField(screen, "leftPos");
        }

        @Override
        public int topPos(AbstractContainerScreen<?> screen)
        {
            return readField(screen, "topPos");
        }
    };

    private static volatile Access access = DEFAULT;

    private ScriptScreenBridge()
    {
    }

    public static void install(Access newAccess)
    {
        access = newAccess == null ? DEFAULT : newAccess;
    }

    public static int left(AbstractContainerScreen<?> screen)
    {
        if (screen == null)
        {
            return 0;
        }

        try
        {
            return access.leftPos(screen);
        }
        catch (Throwable ignored)
        {
            return 0;
        }
    }

    public static int top(AbstractContainerScreen<?> screen)
    {
        if (screen == null)
        {
            return 0;
        }

        try
        {
            return access.topPos(screen);
        }
        catch (Throwable ignored)
        {
            return 0;
        }
    }

    public static int readField(Object target, String... names)
    {
        if (target == null || names == null)
        {
            return 0;
        }

        for (final String name : names)
        {
            if (name == null || name.isEmpty())
            {
                continue;
            }

            try
            {
                Field field = null;
                Class<?> type = target.getClass();

                while (field == null && type != null && type != Object.class)
                {
                    try
                    {
                        field = type.getDeclaredField(name);
                    }
                    catch (NoSuchFieldException ignored)
                    {
                        type = type.getSuperclass();
                    }
                }

                if (field == null)
                {
                    continue;
                }

                field.setAccessible(true);
                return field.getInt(target);
            }
            catch (Throwable ignored)
            {

            }
        }

        return 0;
    }
}
