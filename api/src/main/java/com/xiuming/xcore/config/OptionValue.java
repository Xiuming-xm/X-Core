package com.xiuming.xcore.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class OptionValue
{
    private final OptionKind kind;
    private final Object raw;

    private OptionValue(OptionKind kind, Object raw)
    {
        this.kind = kind;
        this.raw = raw;
    }

    public static OptionValue ofBoolean(boolean value)
    {
        return new OptionValue(OptionKind.BOOLEAN, Boolean.valueOf(value));
    }

    public static OptionValue ofNumber(OptionKind kind, double value)
    {
        return new OptionValue(kind, Double.valueOf(value));
    }

    public static OptionValue ofInt(int value)
    {
        return new OptionValue(OptionKind.INT, Double.valueOf(value));
    }

    public static OptionValue ofEnum(int index)
    {
        return new OptionValue(OptionKind.ENUM, Integer.valueOf(Math.max(0, index)));
    }

    public static OptionValue ofString(String value)
    {
        return new OptionValue(OptionKind.STRING, value == null ? "" : value);
    }

    public static OptionValue ofColor(int argb)
    {
        return new OptionValue(OptionKind.COLOR, Integer.valueOf(argb));
    }

    public static OptionValue ofKeyBind(String chord)
    {
        return new OptionValue(OptionKind.KEYBIND, chord == null ? "" : chord);
    }

    public static OptionValue ofAction()
    {
        return new OptionValue(OptionKind.ACTION, Boolean.FALSE);
    }

    public static OptionValue ofKeybindSettings(KeybindSettings settings)
    {
        return new OptionValue(OptionKind.KEYBIND_SETTINGS,
                settings == null ? KeybindSettings.defaults().format() : settings.format());
    }

    public static OptionValue ofList(ListValue value)
    {
        return new OptionValue(OptionKind.LIST, value == null ? ListValue.empty() : value);
    }

    public static OptionValue ofStructuredList(StructuredListValue value)
    {
        return new OptionValue(OptionKind.STRUCTURED_LIST,
                value == null ? StructuredListValue.empty() : value);
    }

    public static OptionValue ofStringList(List<String> values)
    {
        final List<String> copy = new ArrayList<String>();

        if (values != null)
        {
            for (final String value : values)
            {
                if (value != null)
                {
                    copy.add(value);
                }
            }
        }

        return new OptionValue(OptionKind.STRING_LIST, Collections.unmodifiableList(copy));
    }

    public OptionKind kind()
    {
        return this.kind;
    }

    public boolean asBoolean()
    {
        return this.raw instanceof Boolean && ((Boolean) this.raw).booleanValue();
    }

    public double asDouble()
    {
        return this.raw instanceof Number ? ((Number) this.raw).doubleValue() : 0.0D;
    }

    public int asInt()
    {
        return (int) Math.round(this.asDouble());
    }

    public int asEnumIndex()
    {
        return this.raw instanceof Number ? ((Number) this.raw).intValue() : 0;
    }

    public String asString()
    {
        if (this.raw instanceof String)
        {
            return (String) this.raw;
        }

        return this.raw == null ? "" : String.valueOf(this.raw);
    }

    public int asColor()
    {
        return this.raw instanceof Number ? ((Number) this.raw).intValue() : 0;
    }

    public KeybindSettings asKeybindSettings()
    {
        return KeybindSettings.parse(this.asString());
    }

    public ListValue asListValue()
    {
        if (this.raw instanceof ListValue)
        {
            return (ListValue) this.raw;
        }

        if (this.raw instanceof List)
        {
            final List<String> entries = new ArrayList<String>();

            for (final Object item : (List<?>) this.raw)
            {
                if (item != null)
                {
                    entries.add(String.valueOf(item));
                }
            }

            return ListValue.of(ListValue.Mode.BLACKLIST, entries);
        }

        return ListValue.empty();
    }

    public StructuredListValue asStructuredList()
    {
        if (this.raw instanceof StructuredListValue)
        {
            return (StructuredListValue) this.raw;
        }

        return StructuredListValue.empty();
    }

    public List<String> asList()
    {
        if (this.raw instanceof ListValue)
        {
            return ((ListValue) this.raw).entries();
        }

        if (this.raw instanceof List)
        {
            final List<String> out = new ArrayList<String>();

            for (final Object item : (List<?>) this.raw)
            {
                if (item != null)
                {
                    out.add(String.valueOf(item));
                }
            }

            return Collections.unmodifiableList(out);
        }

        return Collections.emptyList();
    }

    @Override
    public boolean equals(Object other)
    {
        if (this == other)
        {
            return true;
        }

        if (!(other instanceof OptionValue))
        {
            return false;
        }

        final OptionValue that = (OptionValue) other;
        return this.kind == that.kind && (this.raw == null ? that.raw == null : this.raw.equals(that.raw));
    }

    @Override
    public int hashCode()
    {
        return 31 * this.kind.hashCode() + (this.raw == null ? 0 : this.raw.hashCode());
    }

    @Override
    public String toString()
    {
        return this.kind + ":" + this.raw;
    }
}
