package com.xiuming.xcore.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class StructuredListValue
{

    public static final class Item
    {
        private final Map<String, OptionValue> values;

        public Item(Map<String, OptionValue> values)
        {
            final Map<String, OptionValue> copy = new LinkedHashMap<String, OptionValue>();

            if (values != null)
            {
                for (final Map.Entry<String, OptionValue> entry : values.entrySet())
                {
                    if (entry.getKey() != null && entry.getValue() != null)
                    {
                        copy.put(entry.getKey(), entry.getValue());
                    }
                }
            }

            this.values = Collections.unmodifiableMap(copy);
        }

        public OptionValue get(String fieldId)
        {
            return this.values.get(fieldId);
        }

        public Map<String, OptionValue> values()
        {
            return this.values;
        }

        public Item with(String fieldId, OptionValue value)
        {
            final Map<String, OptionValue> copy = new LinkedHashMap<String, OptionValue>(this.values);
            copy.put(fieldId, value);
            return new Item(copy);
        }

        @Override
        public boolean equals(Object other)
        {
            if (this == other)
            {
                return true;
            }

            if (!(other instanceof Item))
            {
                return false;
            }

            return this.values.equals(((Item) other).values);
        }

        @Override
        public int hashCode()
        {
            return this.values.hashCode();
        }

        @Override
        public String toString()
        {
            return this.values.toString();
        }
    }

    private final List<Item> items;

    private StructuredListValue(List<Item> items)
    {
        this.items = Collections.unmodifiableList(new ArrayList<Item>(items));
    }

    public static StructuredListValue empty()
    {
        return new StructuredListValue(Collections.<Item>emptyList());
    }

    public static StructuredListValue of(List<Item> items)
    {
        return items == null ? empty() : new StructuredListValue(items);
    }

    public List<Item> items()
    {
        return this.items;
    }

    public int size()
    {
        return this.items.size();
    }

    public boolean isEmpty()
    {
        return this.items.isEmpty();
    }

    public Item get(int index)
    {
        return index >= 0 && index < this.items.size() ? this.items.get(index) : null;
    }

    public StructuredListValue withItem(int index, Item item)
    {
        if (index < 0 || index >= this.items.size())
        {
            return this;
        }

        final List<Item> copy = new ArrayList<Item>(this.items);
        copy.set(index, item);
        return new StructuredListValue(copy);
    }

    public StructuredListValue withItems(List<Item> next)
    {
        return new StructuredListValue(next == null ? Collections.<Item>emptyList() : next);
    }

    public StructuredListValue add(Item item)
    {
        final List<Item> copy = new ArrayList<Item>(this.items);
        copy.add(item);
        return new StructuredListValue(copy);
    }

    public StructuredListValue remove(int index)
    {
        if (index < 0 || index >= this.items.size())
        {
            return this;
        }

        final List<Item> copy = new ArrayList<Item>(this.items);
        copy.remove(index);
        return new StructuredListValue(copy);
    }

    public StructuredListValue move(int index, int delta)
    {
        final int target = index + delta;

        if (index < 0 || index >= this.items.size() || target < 0 || target >= this.items.size())
        {
            return this;
        }

        final List<Item> copy = new ArrayList<Item>(this.items);
        final Item moved = copy.remove(index);
        copy.add(target, moved);
        return new StructuredListValue(copy);
    }

    @Override
    public boolean equals(Object other)
    {
        if (this == other)
        {
            return true;
        }

        if (!(other instanceof StructuredListValue))
        {
            return false;
        }

        return this.items.equals(((StructuredListValue) other).items);
    }

    @Override
    public int hashCode()
    {
        return this.items.hashCode();
    }

    @Override
    public String toString()
    {
        return this.items.toString();
    }
}
