package com.xiuming.xcore.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public final class OptionSpec
{
    private final String id;
    private final OptionKind kind;
    private final OptionValue defaultValue;
    private final double min;
    private final double max;
    private final double step;
    private final List<String> enumNames;
    private final List<String> enumLabels;
    private final String labelKey;
    private final List<String> comments;
    private final List<String> details;
    private final String condition;
    private final String groupId;
    private final Set<OptionFlag> flags;
    private final Predicate<ConfigStore> visibleWhen;
    private final ListKind listKind;
    private final String hotkeyId;
    private final String actionLabel;
    private final java.util.function.Consumer<ConfigStore> action;
    private final boolean numericInput;
    private final boolean subItem;
    private final ConfigSchema itemSchema;
    private final String titleFieldId;
    private final String newItemTitleKey;
    private final String newItemHintKey;
    private final boolean listModeVisible;
    private final List<String> exclusiveWith;

    private OptionSpec(Builder b)
    {
        this.id = b.id;
        this.kind = b.kind;
        this.defaultValue = b.defaultValue;
        this.min = b.min;
        this.max = b.max;
        this.step = b.step;
        this.enumNames = Collections.unmodifiableList(new ArrayList<String>(b.enumNames));
        this.enumLabels = Collections.unmodifiableList(new ArrayList<String>(b.enumLabels));
        this.labelKey = b.labelKey;
        this.comments = Collections.unmodifiableList(new ArrayList<String>(b.comments));
        this.details = Collections.unmodifiableList(new ArrayList<String>(b.details));
        this.condition = b.condition;
        this.groupId = b.groupId;
        this.flags = b.flags;
        this.visibleWhen = b.visibleWhen;
        this.listKind = b.listKind;
        this.hotkeyId = b.hotkeyId == null ? (b.kind == OptionKind.BOOLEAN_KEY ? b.id + ".hotkey" : null) : b.hotkeyId;
        this.actionLabel = b.actionLabel;
        this.action = b.action;
        this.numericInput = b.numericInput;
        this.subItem = b.subItem;
        this.itemSchema = b.itemSchema;
        this.titleFieldId = b.titleFieldId;
        this.newItemTitleKey = b.newItemTitleKey;
        this.newItemHintKey = b.newItemHintKey;
        this.listModeVisible = b.listModeVisible;
        this.exclusiveWith = Collections.unmodifiableList(new ArrayList<String>(b.exclusiveWith));
    }

    public static Builder of(String id, OptionKind kind)
    {
        return new Builder(id, kind);
    }

    public static Builder bool(String id, boolean def)
    {
        return new Builder(id, OptionKind.BOOLEAN).defaultBoolean(def);
    }

    public static Builder intRange(String id, int def, int min, int max)
    {
        return new Builder(id, OptionKind.INT).defaultNumber(def).range(min, max, 1);
    }

    public static Builder doubleRange(String id, double def, double min, double max, double step)
    {
        return new Builder(id, OptionKind.DOUBLE).defaultNumber(def).range(min, max, step);
    }

    public static Builder enumOf(String id, int def, String... names)
    {
        final Builder b = new Builder(id, OptionKind.ENUM).defaultEnum(def);

        for (final String name : names)
        {
            b.enumNames.add(name);
        }

        return b;
    }

    public static Builder list(String id, ListKind kind, ListValue def)
    {
        return new Builder(id, OptionKind.LIST).listKind(kind).defaultList(def == null ? ListValue.empty() : def);
    }

    public static Builder structuredList(String id, ConfigSchema itemSchema, String titleFieldId, StructuredListValue def)
    {
        return new Builder(id, OptionKind.STRUCTURED_LIST)
                .itemSchema(itemSchema)
                .titleFieldId(titleFieldId)
                .defaultStructuredList(def == null ? StructuredListValue.empty() : def);
    }

    public static Builder stringList(String id, String... defaults)
    {
        final List<String> values = new ArrayList<String>();

        for (final String value : defaults)
        {
            values.add(value);
        }

        return new Builder(id, OptionKind.STRING_LIST).defaultStringList(values);
    }

    public static Builder curve(String id, String def)
    {
        return new Builder(id, OptionKind.CURVE).defaultString(def);
    }

    public static Builder keybindSettings(String id, KeybindSettings def)
    {
        return new Builder(id, OptionKind.KEYBIND_SETTINGS)
                .defaultKeybindSettings(def == null ? KeybindSettings.defaults() : def);
    }

    public static Builder boolKey(String id, boolean def, String hotkeyId)
    {
        return new Builder(id, OptionKind.BOOLEAN_KEY).defaultBoolean(def).hotkey(hotkeyId);
    }

    public String id()
    {
        return this.id;
    }

    public OptionKind kind()
    {
        return this.kind;
    }

    public OptionValue defaultValue()
    {
        return this.defaultValue;
    }

    public double min()
    {
        return this.min;
    }

    public double max()
    {
        return this.max;
    }

    public double step()
    {
        return this.step;
    }

    public List<String> enumNames()
    {
        return this.enumNames;
    }

    public List<String> enumLabels()
    {
        return this.enumLabels;
    }

    public String enumLabel(int index)
    {
        if (index < 0 || index >= this.enumNames.size())
        {
            return "";
        }

        if (index < this.enumLabels.size())
        {
            final String label = this.enumLabels.get(index);

            if (label != null && !label.isEmpty())
            {
                return label;
            }
        }

        return this.enumNames.get(index);
    }

    public List<String> details()
    {
        return this.details;
    }

    public String labelKey()
    {
        return this.labelKey;
    }

    public String commentKey()
    {
        return this.comments.isEmpty() ? null : this.comments.get(0);
    }

    public List<String> comments()
    {
        return this.comments;
    }

    public String condition()
    {
        return this.condition;
    }

    public String groupId()
    {
        return this.groupId;
    }

    public Set<OptionFlag> flags()
    {
        return this.flags;
    }

    public boolean has(OptionFlag flag)
    {
        return this.flags.contains(flag);
    }

    public ListKind listKind()
    {
        return this.listKind;
    }

    public ConfigSchema itemSchema()
    {
        return this.itemSchema;
    }

    public String titleFieldId()
    {
        return this.titleFieldId;
    }

    public String newItemTitleKey()
    {
        return this.newItemTitleKey;
    }

    public String newItemHintKey()
    {
        return this.newItemHintKey;
    }

    public boolean listModeVisible()
    {
        return this.listModeVisible;
    }

    public List<String> exclusiveWith()
    {
        return this.exclusiveWith;
    }

    public String hotkeyId()
    {
        return this.hotkeyId;
    }

    public String actionLabel()
    {
        return this.actionLabel;
    }

    public java.util.function.Consumer<ConfigStore> action()
    {
        return this.action;
    }

    public boolean numericInput()
    {
        return this.numericInput;
    }

    public boolean subItem()
    {
        return this.subItem;
    }

    public double ratioOf(OptionValue value)
    {
        if (this.kind != OptionKind.INT && this.kind != OptionKind.DOUBLE)
        {
            return 0.0D;
        }

        final double span = this.max - this.min;

        if (span <= 0.0D)
        {
            return 0.0D;
        }

        return clamp01((value.asDouble() - this.min) / span);
    }

    public OptionValue fromRatio(double ratio)
    {
        if (this.kind == OptionKind.INT)
        {
            return OptionValue.ofInt((int) Math.round(this.min + clamp01(ratio) * (this.max - this.min)));
        }

        if (this.kind == OptionKind.DOUBLE)
        {
            final double raw = this.min + clamp01(ratio) * (this.max - this.min);
            return OptionValue.ofNumber(OptionKind.DOUBLE, this.clamp(raw));
        }

        return this.defaultValue;
    }

    public OptionValue clamp(OptionValue value)
    {
        switch (this.kind)
        {
            case INT:
                return OptionValue.ofInt((int) Math.max(this.min, Math.min(this.max, Math.round(value.asDouble()))));
            case DOUBLE:
                return OptionValue.ofNumber(OptionKind.DOUBLE, this.clamp(value.asDouble()));
            case ENUM:
                return OptionValue.ofEnum(Math.max(0, Math.min(this.enumNames.size() - 1, value.asEnumIndex())));
            case COLOR:
                return OptionValue.ofColor(value.asColor());
            case BOOLEAN:
            case BOOLEAN_KEY:
                return OptionValue.ofBoolean(value.asBoolean());
            case KEYBIND:
                return OptionValue.ofKeyBind(value.asString());
            case KEYBIND_SETTINGS:
                return OptionValue.ofKeybindSettings(KeybindSettings.parse(value.asString()));
            case ACTION:
                return OptionValue.ofAction();
            case LIST:
                return OptionValue.ofList(value.asListValue());
            case STRUCTURED_LIST:
                return OptionValue.ofStructuredList(this.clampStructuredList(value.asStructuredList()));
            case STRING_LIST:
                return OptionValue.ofStringList(value.asList());
            case CURVE:
                return OptionValue.ofString(this.clampCurve(value.asString()));
            case STRING:
            default:
                return OptionValue.ofString(value.asString());
        }
    }

    private StructuredListValue clampStructuredList(StructuredListValue list)
    {
        if (this.itemSchema == null)
        {
            return list;
        }

        final List<StructuredListValue.Item> items = new ArrayList<StructuredListValue.Item>();

        for (final StructuredListValue.Item item : list.items())
        {
            final Map<String, OptionValue> values = new LinkedHashMap<String, OptionValue>();

            for (final OptionSpec field : this.itemSchema.options())
            {
                final OptionValue value = item.get(field.id());
                values.put(field.id(), field.clamp(value == null ? field.defaultValue() : value));
            }

            items.add(new StructuredListValue.Item(values));
        }

        return StructuredListValue.of(items);
    }

    private String clampCurve(String raw)
    {
        final String text = raw == null ? "" : raw.trim();

        if (text.isEmpty())
        {
            return this.defaultValue.asString();
        }

        return text;
    }

    private double clamp(double raw)
    {

        double value = raw;

        if (Double.isNaN(value))
        {
            value = this.defaultValue.asDouble();
        }
        else if (value == Double.POSITIVE_INFINITY)
        {
            value = this.max;
        }
        else if (value == Double.NEGATIVE_INFINITY)
        {
            value = this.min;
        }

        value = Math.max(this.min, Math.min(this.max, value));

        if (this.step > 0.0D)
        {
            value = this.min + Math.round((value - this.min) / this.step) * this.step;
        }

        return Math.max(this.min, Math.min(this.max, value));
    }

    private static double clamp01(double value)
    {
        return value < 0.0D ? 0.0D : (value > 1.0D ? 1.0D : value);
    }

    public boolean visible(ConfigStore store)
    {
        if (this.has(OptionFlag.HIDDEN))
        {
            return false;
        }

        return this.visibleWhen == null || this.visibleWhen.test(store);
    }

    void validate()
    {
        if (this.id == null || !this.id.matches("[a-z0-9_.\\-]+"))
        {
            throw new IllegalArgumentException("option id 只允许小写字母/数字/下划线/点/短横线: " + this.id);
        }

        if (this.defaultValue == null)
        {
            throw new IllegalArgumentException("缺少默认值: " + this.id);
        }

        for (final String partner : this.exclusiveWith)
        {
            if (partner == null || !partner.matches("[a-z0-9_.\\-]+"))
            {
                throw new IllegalArgumentException("互斥配置项 id 非法: " + this.id + " -> " + partner);
            }

            if (partner.equals(this.id))
            {
                throw new IllegalArgumentException("配置项不能与自己互斥: " + this.id);
            }
        }

        final OptionKind defaultKind = this.defaultValue.kind();
        final boolean kindOk = defaultKind == this.kind
                || (this.kind == OptionKind.BOOLEAN_KEY && defaultKind == OptionKind.BOOLEAN)
                || (this.kind == OptionKind.CURVE && defaultKind == OptionKind.STRING);

        if (!kindOk)
        {
            throw new IllegalArgumentException("默认值类型与 kind 不一致: " + this.id);
        }

        if (this.kind == OptionKind.ENUM && (this.enumNames.isEmpty() || this.defaultValue.asEnumIndex() >= this.enumNames.size()))
        {
            throw new IllegalArgumentException("ENUM 默认序号越界或没有候选值: " + this.id);
        }

        if (this.kind == OptionKind.LIST && this.listKind == null)
        {
            throw new IllegalArgumentException("LIST 必须指定 ListKind: " + this.id);
        }

        if (this.kind == OptionKind.STRUCTURED_LIST)
        {
            if (this.itemSchema == null)
            {
                throw new IllegalArgumentException("STRUCTURED_LIST 必须指定 itemSchema: " + this.id);
            }

            if (this.titleFieldId == null || this.titleFieldId.isEmpty())
            {
                throw new IllegalArgumentException("STRUCTURED_LIST 必须指定标题字段: " + this.id);
            }

            final OptionSpec title = this.itemSchema.find(this.titleFieldId);

            if (title == null)
            {
                throw new IllegalArgumentException("STRUCTURED_LIST 的标题字段不存在: " + this.id + " -> " + this.titleFieldId);
            }

            if (title.kind() != OptionKind.STRING || title.has(OptionFlag.HIDDEN))
            {
                throw new IllegalArgumentException("STRUCTURED_LIST 的标题字段必须是可见 STRING: " + this.titleFieldId);
            }

            for (final OptionSpec field : this.itemSchema.options())
            {
                if (field.kind() == OptionKind.ACTION || field.kind() == OptionKind.STRUCTURED_LIST)
                {
                    throw new IllegalArgumentException("STRUCTURED_LIST 条目不支持字段类型 " + field.kind() + ": "
                            + field.id());
                }
            }
        }

        if (this.kind == OptionKind.INT || this.kind == OptionKind.DOUBLE)
        {
            if (this.max < this.min)
            {
                throw new IllegalArgumentException("max < min: " + this.id);
            }

            if (this.defaultValue.asDouble() < this.min || this.defaultValue.asDouble() > this.max)
            {
                throw new IllegalArgumentException("默认值超出范围: " + this.id);
            }
        }
    }

    public static final class Builder
    {
        private final String id;
        private final OptionKind kind;
        private final List<String> enumNames = new ArrayList<String>();
        private final List<String> enumLabels = new ArrayList<String>();
        private final List<String> comments = new ArrayList<String>();
        private final List<String> details = new ArrayList<String>();
        private OptionValue defaultValue;
        private double min = 0.0D;
        private double max = 1.0D;
        private double step = 0.0D;
        private String labelKey;
        private String condition;
        private String groupId = "general";
        private Set<OptionFlag> flags = OptionFlag.set();
        private Predicate<ConfigStore> visibleWhen;
        private ListKind listKind;
        private String hotkeyId;
        private String actionLabel;
        private java.util.function.Consumer<ConfigStore> action;
        private boolean numericInput;
        private boolean subItem;
        private ConfigSchema itemSchema;
        private String titleFieldId;
        private String newItemTitleKey = "xcore.ui.new_item_name";
        private String newItemHintKey = "xcore.ui.list_placeholder_item";
        private boolean listModeVisible = true;
        private final List<String> exclusiveWith = new ArrayList<String>();

        private Builder(String id, OptionKind kind)
        {
            this.id = id;
            this.kind = kind;
        }

        public Builder defaultBoolean(boolean value)
        {
            this.defaultValue = OptionValue.ofBoolean(value);
            return this;
        }

        public Builder defaultNumber(double value)
        {
            this.defaultValue = OptionValue.ofNumber(this.kind, value);
            return this;
        }

        public Builder defaultEnum(int index)
        {
            this.defaultValue = OptionValue.ofEnum(index);
            return this;
        }

        public Builder defaultString(String value)
        {
            this.defaultValue = OptionValue.ofString(value);
            return this;
        }

        public Builder defaultColor(int argb)
        {
            this.defaultValue = OptionValue.ofColor(argb);
            return this;
        }

        public Builder defaultKeyBind(String chord)
        {
            this.defaultValue = OptionValue.ofKeyBind(chord);
            return this;
        }

        public Builder defaultAction()
        {
            this.defaultValue = OptionValue.ofAction();
            return this;
        }

        public Builder defaultList(ListValue value)
        {
            this.defaultValue = OptionValue.ofList(value);
            return this;
        }

        public Builder defaultStringList(List<String> values)
        {
            this.defaultValue = OptionValue.ofStringList(values);
            return this;
        }

        public Builder defaultStructuredList(StructuredListValue value)
        {
            this.defaultValue = OptionValue.ofStructuredList(value);
            return this;
        }

        public Builder itemSchema(ConfigSchema value)
        {
            this.itemSchema = value;
            return this;
        }

        public Builder titleFieldId(String value)
        {
            this.titleFieldId = value;
            return this;
        }

        public Builder newItemTitleKey(String value)
        {
            this.newItemTitleKey = value;
            return this;
        }

        public Builder newItemHintKey(String value)
        {
            this.newItemHintKey = value;
            return this;
        }

        public Builder listModeVisible(boolean value)
        {
            this.listModeVisible = value;
            return this;
        }

        public Builder exclusiveWith(String... ids)
        {
            if (ids != null)
            {
                for (final String id : ids)
                {
                    if (id != null && !this.exclusiveWith.contains(id))
                    {
                        this.exclusiveWith.add(id);
                    }
                }
            }

            return this;
        }

        public Builder defaultKeybindSettings(KeybindSettings value)
        {
            this.defaultValue = OptionValue.ofKeybindSettings(value);
            return this;
        }

        public Builder listKind(ListKind value)
        {
            this.listKind = value;
            return this;
        }

        public Builder hotkey(String value)
        {
            this.hotkeyId = value;
            return this;
        }

        public Builder actionLabel(String value)
        {
            this.actionLabel = value;
            return this;
        }

        public Builder onAction(java.util.function.Consumer<ConfigStore> value)
        {
            this.action = value;
            return this;
        }

        public Builder numericInput(boolean value)
        {
            this.numericInput = value;
            return this;
        }

        public Builder subItem(boolean value)
        {
            this.subItem = value;
            return this;
        }

        public Builder range(double min, double max, double step)
        {
            this.min = min;
            this.max = max;
            this.step = step;
            return this;
        }

        public Builder group(String groupId)
        {
            this.groupId = groupId;
            return this;
        }

        public Builder label(String labelKey)
        {
            this.labelKey = labelKey;
            return this;
        }

        public Builder comment(String... lines)
        {
            if (lines != null)
            {
                for (final String line : lines)
                {
                    if (line != null)
                    {
                        this.comments.add(line);
                    }
                }
            }

            return this;
        }

        public Builder enumLabels(String... labels)
        {
            if (labels != null)
            {
                for (final String label : labels)
                {
                    this.enumLabels.add(label == null ? "" : label);
                }
            }

            return this;
        }

        public Builder detail(String... lines)
        {
            if (lines != null)
            {
                for (final String line : lines)
                {
                    if (line != null)
                    {
                        this.details.add(line);
                    }
                }
            }

            return this;
        }

        public Builder condition(String text)
        {
            this.condition = text;
            return this;
        }

        public Builder flags(OptionFlag... flags)
        {
            this.flags = OptionFlag.set(flags);
            return this;
        }

        public Builder visibleWhen(Predicate<ConfigStore> condition)
        {
            this.visibleWhen = condition;
            return this;
        }

        public OptionSpec build()
        {
            final OptionSpec spec = new OptionSpec(this);
            spec.validate();
            return spec;
        }
    }
}
