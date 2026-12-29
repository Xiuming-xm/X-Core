package com.xiuming.xcore.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import com.xiuming.xcore.log.Log;

public final class JsonConfigStore implements ConfigStore
{
    private static final Log SCHEMA_LOG = Log.of("x-core");

    private final ConfigSchema schema;
    private final Path file;
    private final Map<String, OptionValue> values = new LinkedHashMap<String, OptionValue>();
    private final List<ChangeListener> listeners = new CopyOnWriteArrayList<ChangeListener>();
    private final List<String> diagnostics = new CopyOnWriteArrayList<String>();
    private final Map<String, Object> unknown = new LinkedHashMap<String, Object>();
    private boolean dirty;
    private boolean loadFailed;

    public JsonConfigStore(ConfigSchema schema, Path file)
    {
        this.schema = GeneralOptions.ensure(schema);
        this.file = file;

        for (final OptionSpec spec : this.schema.options())
        {
            this.values.put(spec.id(), spec.defaultValue());
        }

        ConfigScreens.register(this);
    }

    public Path file()
    {
        return this.file;
    }

    public boolean loadFailed()
    {
        return this.loadFailed;
    }

    public List<String> diagnostics()
    {
        return java.util.Collections.unmodifiableList(new ArrayList<String>(this.diagnostics));
    }

    public boolean hasDiagnostics()
    {
        return !this.diagnostics.isEmpty();
    }

    public JsonConfigStore load()
    {
        this.diagnostics.clear();
        this.unknown.clear();

        try
        {
            if (!Files.isRegularFile(this.file))
            {
                this.dirty = true;
                return this;
            }

            final String text = new String(Files.readAllBytes(this.file), StandardCharsets.UTF_8);
            final Object parsed = Json.parse(text);

            if (!(parsed instanceof Map))
            {
                throw new IllegalArgumentException("根节点不是 object");
            }

            @SuppressWarnings("unchecked")
            final Map<String, Object> root = (Map<String, Object>) parsed;

            for (final OptionSpec spec : this.schema.options())
            {
                final Object raw = root.get(spec.id());

                if (raw == null)
                {
                    continue;
                }

                if (!this.rawCompatible(spec, raw))
                {
                    this.diagnose("配置项 " + spec.id() + " 的值类型不正确，已使用默认值: " + describe(raw));
                    continue;
                }

                try
                {
                    this.values.put(spec.id(), spec.clamp(this.coerce(spec, raw)));
                }
                catch (Throwable error)
                {
                    this.diagnose("配置项 " + spec.id() + " 无法读取，已使用默认值: " + error.getMessage());
                }
            }

            for (final Map.Entry<String, Object> entry : root.entrySet())
            {
                if (this.schema.find(entry.getKey()) == null)
                {
                    this.unknown.put(entry.getKey(), entry.getValue());
                    this.diagnose("忽略未知配置项: " + entry.getKey());
                }
            }
        }
        catch (Throwable error)
        {
            this.loadFailed = true;
            this.backupBroken();
            this.diagnose("无法解析配置文件，已使用默认值: " + error.getMessage());
        }

        return this;
    }

    @Override
    public ConfigSchema schema()
    {
        return this.schema;
    }

    @Override
    public OptionValue get(String optionId)
    {
        final OptionValue value = this.values.get(optionId);

        if (value != null)
        {
            return value;
        }

        final OptionSpec spec = this.schema.find(optionId);
        return spec == null ? OptionValue.ofString("") : spec.defaultValue();
    }

    @Override
    public boolean set(String optionId, OptionValue value)
    {
        final OptionSpec spec = this.schema.find(optionId);

        if (spec == null || value == null)
        {
            return false;
        }

        final OptionValue next = spec.clamp(value);
        final OptionValue old = this.get(optionId);

        if (next.equals(old))
        {
            return false;
        }

        if (spec.kind() == OptionKind.BOOLEAN && next.asBoolean() && !old.asBoolean())
        {

            for (final String partnerId : this.schema.exclusivePartners(optionId))
            {
                final OptionValue partnerOld = this.get(partnerId);

                if (partnerOld.asBoolean())
                {
                    this.values.put(partnerId, OptionValue.ofBoolean(false));
                    this.dirty = true;

                    for (final ChangeListener listener : this.listeners)
                    {
                        try
                        {
                            listener.onChanged(partnerId, partnerOld, OptionValue.ofBoolean(false));
                        }
                        catch (Throwable ignored)
                        {
                        }
                    }
                }
            }
        }

        this.values.put(optionId, next);
        this.dirty = true;

        for (final ChangeListener listener : this.listeners)
        {
            try
            {
                listener.onChanged(optionId, old, next);
            }
            catch (Throwable ignored)
            {
            }
        }

        return true;
    }

    @Override
    public boolean isModified(String optionId)
    {
        final OptionSpec spec = this.schema.find(optionId);
        return spec != null && !spec.defaultValue().equals(this.get(optionId));
    }

    @Override
    public void reset(String optionId)
    {
        final OptionSpec spec = this.schema.find(optionId);

        if (spec != null)
        {
            this.set(optionId, spec.defaultValue());
        }
    }

    @Override
    public void flush()
    {
        if (!this.dirty)
        {
            return;
        }

        try
        {
            final Map<String, Object> root = new LinkedHashMap<String, Object>(this.unknown);

            for (final OptionSpec spec : this.schema.options())
            {
                final OptionValue value = this.get(spec.id());

                if (!value.equals(spec.defaultValue()))
                {
                    root.put(spec.id(), toJson(spec, value));
                }
            }

            Files.createDirectories(this.file.getParent());
            final Path tmp = this.file.resolveSibling(this.file.getFileName() + ".tmp");
            Files.write(tmp, Json.write(root).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            this.dirty = false;
        }
        catch (Throwable error)
        {
            this.diagnose("写入配置文件失败: " + error.getMessage());
        }
    }

    public String toJson()
    {
        final Map<String, Object> root = new LinkedHashMap<String, Object>();

        for (final OptionSpec spec : this.schema.options())
        {
            root.put(spec.id(), toJson(spec, this.get(spec.id())));
        }

        return Json.write(root);
    }

    public String toSparseJson()
    {
        final Map<String, Object> root = new LinkedHashMap<String, Object>(this.unknown);

        for (final OptionSpec spec : this.schema.options())
        {
            final OptionValue value = this.get(spec.id());

            if (!value.equals(spec.defaultValue()))
            {
                root.put(spec.id(), toJson(spec, value));
            }
        }

        return Json.write(root);
    }

    public int loadJson(String text)
    {
        try
        {
            final Object parsed = Json.parse(text == null ? "" : text);

            if (!(parsed instanceof Map))
            {
                return -1;
            }

            @SuppressWarnings("unchecked")
            final Map<String, Object> root = (Map<String, Object>) parsed;
            final Map<String, OptionValue> next = new LinkedHashMap<String, OptionValue>();

            for (final OptionSpec spec : this.schema.options())
            {
                final Object raw = root.get(spec.id());

                if (raw == null)
                {
                    next.put(spec.id(), spec.defaultValue());
                }
                else if (!this.rawCompatible(spec, raw))
                {
                    this.diagnose("导入项 " + spec.id() + " 的值类型不正确，已使用默认值: " + describe(raw));
                    next.put(spec.id(), spec.defaultValue());
                }
                else
                {
                    next.put(spec.id(), spec.clamp(this.coerce(spec, raw)));
                }
            }

            int count = 0;

            for (final OptionSpec spec : this.schema.options())
            {
                final OptionValue value = next.get(spec.id());
                final OptionValue old = this.get(spec.id());

                if (!value.equals(old))
                {
                    this.values.put(spec.id(), value);
                    this.dirty = true;
                    count++;

                    for (final ChangeListener listener : this.listeners)
                    {
                        try
                        {
                            listener.onChanged(spec.id(), old, value);
                        }
                        catch (Throwable ignored)
                        {
                        }
                    }
                }
            }

            return count;
        }
        catch (Throwable error)
        {
            SCHEMA_LOG.warn("配置", "导入", "无法解析配置 JSON | 原因={}", error.getMessage());
            return -1;
        }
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
        final List<OptionValue> out = new ArrayList<OptionValue>(this.schema.options().size());

        for (final OptionSpec spec : this.schema.options())
        {
            out.add(this.get(spec.id()));
        }

        return out;
    }

    private OptionValue coerce(OptionSpec spec, Object raw)
    {
        switch (spec.kind())
        {
            case BOOLEAN:
                return OptionValue.ofBoolean(raw instanceof Boolean ? ((Boolean) raw).booleanValue() : "true".equalsIgnoreCase(String.valueOf(raw)));
            case INT:
                return OptionValue.ofInt(raw instanceof Number ? ((Number) raw).intValue() : parseInt(raw));
            case DOUBLE:
                return OptionValue.ofNumber(spec.kind(), raw instanceof Number ? ((Number) raw).doubleValue() : parseDouble(raw));
            case ENUM:
                return OptionValue.ofEnum(this.enumIndex(spec, raw));
            case COLOR:
                return OptionValue.ofColor(raw instanceof Number ? ((Number) raw).intValue() : parseColor(raw));
            case KEYBIND:
                return OptionValue.ofKeyBind(String.valueOf(raw));
            case KEYBIND_SETTINGS:
                return OptionValue.ofKeybindSettings(KeybindSettings.parse(String.valueOf(raw)));
            case ACTION:
                return OptionValue.ofAction();
            case LIST:
                return OptionValue.ofList(this.listValue(raw));
            case STRUCTURED_LIST:
                return OptionValue.ofStructuredList(this.structuredList(spec, raw));
            case STRING_LIST:
                return OptionValue.ofStringList(this.stringList(raw));
            case BOOLEAN_KEY:
                return OptionValue.ofBoolean(raw instanceof Boolean ? ((Boolean) raw).booleanValue()
                        : "true".equalsIgnoreCase(String.valueOf(raw)));
            case CURVE:
                return OptionValue.ofString(String.valueOf(raw));
            case STRING:
            default:
                return OptionValue.ofString(String.valueOf(raw));
        }
    }

    private ListValue listValue(Object raw)
    {
        if (raw instanceof Map)
        {
            final Map<?, ?> map = (Map<?, ?>) raw;
            final Object profilesRaw = map.get("profiles");

            if (profilesRaw instanceof Map && !((Map<?, ?>) profilesRaw).isEmpty())
            {
                final Map<String, ListValue.Profile> profiles = new LinkedHashMap<String, ListValue.Profile>();

                for (final Map.Entry<?, ?> entry : ((Map<?, ?>) profilesRaw).entrySet())
                {
                    if (!(entry.getValue() instanceof Map))
                    {
                        continue;
                    }

                    final Map<?, ?> profile = (Map<?, ?>) entry.getValue();
                    profiles.put(String.valueOf(entry.getKey()),
                            ListValue.profileOf(this.listMode(profile.get("mode")), this.stringList(profile.get("entries"))));
                }

                if (!profiles.isEmpty())
                {
                    final Object active = map.get("active");
                    return ListValue.ofProfiles(profiles, active == null ? null : String.valueOf(active));
                }
            }

            return ListValue.of(this.listMode(map.get("mode")), this.stringList(map.get("entries")));
        }

        return ListValue.of(ListValue.Mode.BLACKLIST, this.stringList(raw));
    }

    private ListValue.Mode listMode(Object raw)
    {
        return raw != null && "whitelist".equalsIgnoreCase(String.valueOf(raw))
                ? ListValue.Mode.WHITELIST : ListValue.Mode.BLACKLIST;
    }

    private StructuredListValue structuredList(OptionSpec spec, Object raw)
    {
        final List<StructuredListValue.Item> items = new ArrayList<StructuredListValue.Item>();

        if (raw instanceof List)
        {
            int index = 0;

            for (final Object element : (List<?>) raw)
            {
                final int itemIndex = index++;

                if (!(element instanceof Map))
                {
                    this.diagnose("配置项 " + spec.id() + "[" + itemIndex + "] 不是 object，已跳过");
                    continue;
                }

                final Map<?, ?> map = (Map<?, ?>) element;
                final Map<String, OptionValue> values = new LinkedHashMap<String, OptionValue>();

                for (final OptionSpec field : spec.itemSchema().options())
                {
                    final Object fieldRaw = map.get(field.id());

                    if (fieldRaw != null)
                    {
                        if (!this.rawCompatible(field, fieldRaw))
                        {
                            this.diagnose("配置项 " + spec.id() + "[" + itemIndex + "]." + field.id()
                                    + " 的值类型不正确，已使用默认值: " + describe(fieldRaw));
                            continue;
                        }

                        values.put(field.id(), this.coerce(field, fieldRaw));
                    }
                }

                items.add(new StructuredListValue.Item(values));
            }
        }

        return StructuredListValue.of(items);
    }

    private List<String> stringList(Object raw)
    {
        final List<String> out = new ArrayList<String>();

        if (raw instanceof List)
        {
            for (final Object item : (List<?>) raw)
            {
                if (item != null)
                {
                    out.add(String.valueOf(item));
                }
            }
        }

        return out;
    }

    private int enumIndex(OptionSpec spec, Object raw)
    {
        if (raw instanceof Number)
        {
            return ((Number) raw).intValue();
        }

        final String name = String.valueOf(raw);
        final int index = spec.enumNames().indexOf(name);
        return index < 0 ? spec.defaultValue().asEnumIndex() : index;
    }

    private static int parseInt(Object raw)
    {
        try
        {
            return (int) Double.parseDouble(String.valueOf(raw));
        }
        catch (Throwable ignored)
        {
            return 0;
        }
    }

    private static double parseDouble(Object raw)
    {
        try
        {
            return Double.parseDouble(String.valueOf(raw));
        }
        catch (Throwable ignored)
        {
            return 0.0D;
        }
    }

    private static int parseColor(Object raw)
    {
        if (raw instanceof String)
        {
            final String hex = ((String) raw).replace("#", "").trim();

            if (hex.length() != 6 && hex.length() != 8)
            {
                return 0;
            }

            try
            {
                final long parsed = Long.parseLong(hex, 16);
                return hex.length() == 6 ? (int) (0xFF000000L | parsed) : (int) parsed;
            }
            catch (Throwable ignored)
            {
                return 0;
            }
        }

        return 0;
    }

    private static Object toJson(OptionSpec spec, OptionValue value)
    {
        switch (spec.kind())
        {
            case BOOLEAN:
                return Boolean.valueOf(value.asBoolean());
            case INT:
                return Integer.valueOf(value.asInt());
            case DOUBLE:
                return Double.valueOf(value.asDouble());
            case ENUM:
                final int index = value.asEnumIndex();
                return index >= 0 && index < spec.enumNames().size()
                        ? spec.enumNames().get(index)
                        : Integer.valueOf(index);
            case COLOR:
                return String.format("#%08X", Integer.valueOf(value.asColor()));
            case KEYBIND:
                return value.asString();
            case KEYBIND_SETTINGS:
                return value.asString();
            case ACTION:
                return Boolean.FALSE;
            case LIST:
            {
                final ListValue listValue = value.asListValue();
                final Map<String, Object> list = new LinkedHashMap<String, Object>();
                list.put("mode", listValue.mode() == ListValue.Mode.WHITELIST ? "whitelist" : "blacklist");
                list.put("entries", new ArrayList<String>(listValue.entries()));

                if (listValue.profileNames().size() > 1 || !ListValue.DEFAULT_PROFILE.equals(listValue.activeProfile()))
                {
                    list.put("active", listValue.activeProfile());
                    final Map<String, Object> profiles = new LinkedHashMap<String, Object>();

                    for (final String name : listValue.profileNames())
                    {
                        final ListValue.Profile profile = listValue.profile(name);

                        if (profile == null)
                        {
                            continue;
                        }

                        final Map<String, Object> profileJson = new LinkedHashMap<String, Object>();
                        profileJson.put("mode", profile.mode() == ListValue.Mode.WHITELIST ? "whitelist" : "blacklist");
                        profileJson.put("entries", new ArrayList<String>(profile.entries()));
                        profiles.put(name, profileJson);
                    }

                    list.put("profiles", profiles);
                }

                return list;
            }
            case STRUCTURED_LIST:
            {
                final List<Object> items = new ArrayList<Object>();

                for (final StructuredListValue.Item item : value.asStructuredList().items())
                {
                    final Map<String, Object> obj = new LinkedHashMap<String, Object>();

                    for (final OptionSpec field : spec.itemSchema().options())
                    {
                        OptionValue fieldValue = item.get(field.id());

                        if (fieldValue == null)
                        {
                            fieldValue = field.defaultValue();
                        }

                        obj.put(field.id(), toJson(field, fieldValue));
                    }

                    items.add(obj);
                }

                return items;
            }
            case STRING_LIST:
                return new ArrayList<String>(value.asList());
            case BOOLEAN_KEY:
                return Boolean.valueOf(value.asBoolean());
            case CURVE:
            case STRING:
            default:
                return value.asString();
        }
    }

    private void diagnose(String message)
    {
        if (message == null || message.isEmpty())
        {
            return;
        }

        this.diagnostics.add(message);
        SCHEMA_LOG.warn("配置", "诊断", "{} ({}) | {}", this.schema.ownerId(), this.file, message);
    }

    private static String describe(Object raw)
    {
        final String text = String.valueOf(raw);
        return text.length() <= 80 ? text : text.substring(0, 77) + "...";
    }

    private boolean rawCompatible(OptionSpec spec, Object raw)
    {
        switch (spec.kind())
        {
            case BOOLEAN:
            case BOOLEAN_KEY:
                return raw instanceof Boolean
                        || (raw instanceof String && ("true".equalsIgnoreCase((String) raw)
                                || "false".equalsIgnoreCase((String) raw)));
            case INT:
            case DOUBLE:
                if (raw instanceof Number)
                {
                    return true;
                }

                if (raw instanceof String)
                {
                    try
                    {
                        Double.parseDouble(((String) raw).trim());
                        return true;
                    }
                    catch (Throwable ignored)
                    {
                        return false;
                    }
                }

                return false;
            case ENUM:
                if (raw instanceof Number)
                {
                    return true;
                }

                return raw instanceof String && spec.enumNames().contains(raw);
            case COLOR:
                if (raw instanceof Number)
                {
                    return true;
                }

                if (raw instanceof String)
                {
                    final String hex = ((String) raw).replace("#", "").trim();

                    if (hex.length() != 6 && hex.length() != 8)
                    {
                        return false;
                    }

                    try
                    {
                        Long.parseLong(hex, 16);
                        return true;
                    }
                    catch (Throwable ignored)
                    {
                        return false;
                    }
                }

                return false;
            case LIST:
                return raw instanceof Map || raw instanceof List;
            case STRUCTURED_LIST:
            case STRING_LIST:
                return raw instanceof List;
            case KEYBIND:
            case KEYBIND_SETTINGS:
            case CURVE:
            case STRING:
            case ACTION:
            default:
                return true;
        }
    }

    private void backupBroken()
    {
        try
        {
            if (Files.isRegularFile(this.file))
            {
                Files.copy(this.file, this.file.resolveSibling(this.file.getFileName() + ".bak"),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        }
        catch (IOException ignored)
        {
        }
    }
}
