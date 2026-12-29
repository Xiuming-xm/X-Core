package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.List;

import com.xiuming.xcore.config.ConfigSchema;
import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.config.StructuredListValue;

public final class StructuredItemStore implements ConfigStore
{
    private final ConfigStore parent;
    private final OptionSpec option;
    private final ConfigSchema schema;
    private final int index;
    private final List<ChangeListener> listeners = new ArrayList<ChangeListener>();
    private String validationMessage = "";

    public StructuredItemStore(ConfigStore parent, OptionSpec option, int index)
    {
        this.parent = parent;
        this.option = option;
        this.schema = option.itemSchema();
        this.index = index;
    }

    @Override
    public ConfigSchema schema()
    {
        return this.schema;
    }

    @Override
    public OptionValue get(String optionId)
    {
        final OptionSpec field = this.schema.find(optionId);

        if (field == null)
        {
            return OptionValue.ofString("");
        }

        final StructuredListValue.Item item = this.list().get(this.index);
        final OptionValue value = item == null ? null : item.get(optionId);
        return value == null ? field.defaultValue() : value;
    }

    @Override
    public boolean set(String optionId, OptionValue value)
    {
        final OptionSpec field = this.schema.find(optionId);

        if (field == null || value == null)
        {
            return false;
        }

        this.validationMessage = "";
        OptionValue next = value;

        if (optionId.equals(this.option.titleFieldId()))
        {
            final String title = value.asString().trim();

            if (title.isEmpty())
            {
                this.validationMessage = "xcore.ui.name_required";
                return false;
            }

            final StructuredListValue list = this.list();

            for (int i = 0; i < list.size(); i++)
            {
                if (i != this.index && title.equals(this.titleOf(list.get(i))))
                {
                    this.validationMessage = "xcore.ui.name_duplicate";
                    return false;
                }
            }

            next = OptionValue.ofString(title);
        }
        else
        {
            next = field.clamp(value);
        }

        final StructuredListValue list = this.list();
        final StructuredListValue.Item old = list.get(this.index);

        if (old == null)
        {
            return false;
        }

        final OptionValue oldValue = old.get(optionId) == null ? field.defaultValue() : old.get(optionId);
        final boolean changed = this.parent.set(this.option.id(),
                OptionValue.ofStructuredList(list.withItem(this.index, old.with(optionId, next))));

        if (changed)
        {
            for (final ChangeListener listener : this.listeners)
            {
                try
                {
                    listener.onChanged(optionId, oldValue, next);
                }
                catch (Throwable ignored)
                {
                }
            }
        }

        return changed;
    }

    @Override
    public boolean isModified(String optionId)
    {
        final OptionSpec field = this.schema.find(optionId);
        return field != null && !field.defaultValue().equals(this.get(optionId));
    }

    @Override
    public void reset(String optionId)
    {
        final OptionSpec field = this.schema.find(optionId);

        if (field != null)
        {
            this.set(optionId, field.defaultValue());
        }
    }

    @Override
    public void flush()
    {
        this.parent.flush();
    }

    @Override
    public void addListener(ChangeListener listener)
    {
        if (listener != null)
        {
            this.listeners.add(listener);
        }
    }

    @Override
    public void removeListener(ChangeListener listener)
    {
        this.listeners.remove(listener);
    }

    @Override
    public List<OptionValue> snapshot()
    {
        final List<OptionValue> out = new ArrayList<OptionValue>();

        for (final OptionSpec field : this.schema.options())
        {
            out.add(this.get(field.id()));
        }

        return out;
    }

    public String validationMessage()
    {
        return this.validationMessage;
    }

    public String title()
    {
        final StructuredListValue.Item item = this.list().get(this.index);
        return item == null ? "" : this.titleOf(item);
    }

    private StructuredListValue list()
    {
        return this.parent.get(this.option.id()).asStructuredList();
    }

    private String titleOf(StructuredListValue.Item item)
    {
        OptionValue value = item == null ? null : item.get(this.option.titleFieldId());

        if (value == null)
        {
            final OptionSpec title = this.schema.find(this.option.titleFieldId());
            value = title == null ? null : title.defaultValue();
        }

        return value == null ? "" : value.asString().trim();
    }
}
