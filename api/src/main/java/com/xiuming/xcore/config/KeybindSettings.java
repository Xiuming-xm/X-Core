package com.xiuming.xcore.config;

public final class KeybindSettings
{
    public enum ActivateOn
    {
        PRESS("按下"),
        RELEASE("松开"),
        BOTH("按下与松开");

        private final String label;

        private ActivateOn(String label)
        {
            this.label = label;
        }

        public String label()
        {
            return this.label;
        }

        public String labelKey()
        {
            return "xcore.trigger.activate." + this.name().toLowerCase(java.util.Locale.ROOT);
        }

        public ActivateOn next()
        {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    public enum Context
    {
        INGAME("游戏中"),
        GUI("界面中"),
        ANY("任意场景");

        private final String label;

        private Context(String label)
        {
            this.label = label;
        }

        public String label()
        {
            return this.label;
        }

        public String labelKey()
        {
            return "xcore.trigger.context." + this.name().toLowerCase(java.util.Locale.ROOT);
        }

        public Context next()
        {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private final ActivateOn activateOn;
    private final Context context;
    private final boolean allowEmpty;
    private final boolean allowExtraKeys;
    private final boolean orderSensitive;
    private final boolean exclusive;
    private final boolean cancelVanilla;

    private KeybindSettings(ActivateOn activateOn, Context context, boolean allowEmpty, boolean allowExtraKeys,
            boolean orderSensitive, boolean exclusive, boolean cancelVanilla)
    {
        this.activateOn = activateOn;
        this.context = context;
        this.allowEmpty = allowEmpty;
        this.allowExtraKeys = allowExtraKeys;
        this.orderSensitive = orderSensitive;
        this.exclusive = exclusive;
        this.cancelVanilla = cancelVanilla;
    }

    public static KeybindSettings defaults()
    {
        return new KeybindSettings(ActivateOn.PRESS, Context.ANY, false, false, false, false, false);
    }

    public static KeybindSettings parse(String raw)
    {
        if (raw == null || raw.trim().isEmpty())
        {
            return defaults();
        }

        final String[] parts = raw.split(",");
        ActivateOn activateOn = ActivateOn.PRESS;
        Context context = Context.ANY;
        boolean allowEmpty = false;
        boolean extra = false;
        boolean order = false;
        boolean exclusive = false;
        boolean cancel = false;

        try
        {
            if (parts.length > 0)
            {
                activateOn = ActivateOn.valueOf(parts[0].trim().toUpperCase(java.util.Locale.ROOT));
            }

            if (parts.length > 1)
            {
                context = Context.valueOf(parts[1].trim().toUpperCase(java.util.Locale.ROOT));
            }

            allowEmpty = flag(parts, 2);
            extra = flag(parts, 3);
            order = flag(parts, 4);
            exclusive = flag(parts, 5);
            cancel = flag(parts, 6);
        }
        catch (Throwable ignored)
        {
            return defaults();
        }

        return new KeybindSettings(activateOn, context, allowEmpty, extra, order, exclusive, cancel);
    }

    private static boolean flag(String[] parts, int index)
    {
        if (index >= parts.length)
        {
            return false;
        }

        final String text = parts[index].trim();
        return "1".equals(text) || "true".equalsIgnoreCase(text);
    }

    public String format()
    {
        return this.activateOn.name() + "," + this.context.name() + ","
                + (this.allowEmpty ? "1" : "0") + "," + (this.allowExtraKeys ? "1" : "0") + ","
                + (this.orderSensitive ? "1" : "0") + "," + (this.exclusive ? "1" : "0") + ","
                + (this.cancelVanilla ? "1" : "0");
    }

    public ActivateOn activateOn()
    {
        return this.activateOn;
    }

    public Context context()
    {
        return this.context;
    }

    public boolean allowEmpty()
    {
        return this.allowEmpty;
    }

    public boolean allowExtraKeys()
    {
        return this.allowExtraKeys;
    }

    public boolean orderSensitive()
    {
        return this.orderSensitive;
    }

    public boolean exclusive()
    {
        return this.exclusive;
    }

    public boolean cancelVanilla()
    {
        return this.cancelVanilla;
    }

    public KeybindSettings withActivateOn(ActivateOn value)
    {
        return new KeybindSettings(value, this.context, this.allowEmpty, this.allowExtraKeys,
                this.orderSensitive, this.exclusive, this.cancelVanilla);
    }

    public KeybindSettings withContext(Context value)
    {
        return new KeybindSettings(this.activateOn, value, this.allowEmpty, this.allowExtraKeys,
                this.orderSensitive, this.exclusive, this.cancelVanilla);
    }

    public KeybindSettings withAllowEmpty(boolean value)
    {
        return new KeybindSettings(this.activateOn, this.context, value, this.allowExtraKeys,
                this.orderSensitive, this.exclusive, this.cancelVanilla);
    }

    public KeybindSettings withAllowExtraKeys(boolean value)
    {
        return new KeybindSettings(this.activateOn, this.context, this.allowEmpty, value,
                this.orderSensitive, this.exclusive, this.cancelVanilla);
    }

    public KeybindSettings withOrderSensitive(boolean value)
    {
        return new KeybindSettings(this.activateOn, this.context, this.allowEmpty, this.allowExtraKeys,
                value, this.exclusive, this.cancelVanilla);
    }

    public KeybindSettings withExclusive(boolean value)
    {
        return new KeybindSettings(this.activateOn, this.context, this.allowEmpty, this.allowExtraKeys,
                this.orderSensitive, value, this.cancelVanilla);
    }

    public KeybindSettings withCancelVanilla(boolean value)
    {
        return new KeybindSettings(this.activateOn, this.context, this.allowEmpty, this.allowExtraKeys,
                this.orderSensitive, this.exclusive, value);
    }

    @Override
    public boolean equals(Object other)
    {
        if (this == other)
        {
            return true;
        }

        if (!(other instanceof KeybindSettings))
        {
            return false;
        }

        final KeybindSettings that = (KeybindSettings) other;
        return this.activateOn == that.activateOn && this.context == that.context
                && this.allowEmpty == that.allowEmpty && this.allowExtraKeys == that.allowExtraKeys
                && this.orderSensitive == that.orderSensitive && this.exclusive == that.exclusive
                && this.cancelVanilla == that.cancelVanilla;
    }

    @Override
    public int hashCode()
    {
        return this.format().hashCode();
    }

    @Override
    public String toString()
    {
        return this.format();
    }
}
