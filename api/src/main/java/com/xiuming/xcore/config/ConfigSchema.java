package com.xiuming.xcore.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ConfigSchema
{
    private final String ownerId;
    private final List<ConfigGroup> groups;
    private final Map<String, ConfigGroup> groupById;
    private final List<OptionSpec> options;
    private final Map<String, OptionSpec> byId;
    private final String themeOptionId;
    private final Map<String, java.util.Set<String>> exclusive;

    private ConfigSchema(String ownerId, List<ConfigGroup> groups, List<OptionSpec> options, String themeOptionId,
            Map<String, java.util.Set<String>> exclusive)
    {
        this.ownerId = ownerId;
        this.groups = Collections.unmodifiableList(groups);
        this.options = Collections.unmodifiableList(options);
        this.themeOptionId = themeOptionId;
        this.exclusive = exclusive;

        final Map<String, ConfigGroup> groupMap = new LinkedHashMap<String, ConfigGroup>();

        for (final ConfigGroup group : groups)
        {
            groupMap.put(group.id(), group);
        }

        this.groupById = Collections.unmodifiableMap(groupMap);

        final Map<String, OptionSpec> map = new LinkedHashMap<String, OptionSpec>();

        for (final OptionSpec spec : options)
        {
            map.put(spec.id(), spec);
        }

        this.byId = Collections.unmodifiableMap(map);
    }

    public static Builder of(String ownerId)
    {
        return new Builder(ownerId);
    }

    public static Builder extending(ConfigSchema base)
    {
        if (base == null)
        {
            throw new IllegalArgumentException("base schema 不能为 null");
        }

        return new Builder(base.ownerId, false, base.groups, base.options, base.themeOptionId);
    }

    public String ownerId()
    {
        return this.ownerId;
    }

    public List<ConfigGroup> groups()
    {
        return this.groups;
    }

    public List<OptionSpec> options()
    {
        return this.options;
    }

    public List<OptionSpec> optionsOf(String groupId)
    {
        final List<OptionSpec> out = new ArrayList<OptionSpec>();

        for (final OptionSpec spec : this.options)
        {
            if (spec.groupId().equals(groupId))
            {
                out.add(spec);
            }
        }

        return out;
    }

    public List<com.xiuming.xcore.layout.ComponentSpec> components()
    {
        return com.xiuming.xcore.layout.Layouts.specsOf(this);
    }

    public OptionSpec find(String id)
    {
        return this.byId.get(id);
    }

    public ConfigGroup findGroup(String id)
    {
        return this.groupById.get(id);
    }

    public List<ConfigGroup> rootGroups()
    {
        final List<ConfigGroup> out = new ArrayList<ConfigGroup>();

        for (final ConfigGroup group : this.groups)
        {
            if (group.parentId() == null)
            {
                out.add(group);
            }
        }

        return out;
    }

    public List<ConfigGroup> childrenOf(String parentId)
    {
        final List<ConfigGroup> out = new ArrayList<ConfigGroup>();

        if (parentId == null)
        {
            return out;
        }

        for (final ConfigGroup group : this.groups)
        {
            if (parentId.equals(group.parentId()))
            {
                out.add(group);
            }
        }

        return out;
    }

    public List<ConfigGroup> ancestorsOf(String groupId)
    {
        final List<ConfigGroup> out = new ArrayList<ConfigGroup>();
        final java.util.Set<String> seen = new java.util.LinkedHashSet<String>();
        ConfigGroup current = this.groupById.get(groupId);

        while (current != null && current.parentId() != null && seen.add(current.id()))
        {
            current = this.groupById.get(current.parentId());

            if (current != null)
            {
                out.add(current);
            }
        }

        return out;
    }

    public String themeOptionId()
    {
        return this.themeOptionId;
    }

    public java.util.Set<String> exclusivePartners(String optionId)
    {
        final java.util.Set<String> partners = this.exclusive.get(optionId);
        return partners == null ? java.util.Collections.<String>emptySet() : partners;
    }

    public static final class Builder
    {
        private final String ownerId;
        private final List<ConfigGroup> groups = new ArrayList<ConfigGroup>();
        private final List<OptionSpec> options = new ArrayList<OptionSpec>();
        private String themeOptionId;

        private Builder(String ownerId)
        {
            this(ownerId, true, java.util.Collections.<ConfigGroup>emptyList(),
                    java.util.Collections.<OptionSpec>emptyList(), null);
        }

        private Builder(String ownerId, boolean includeDefaultGroup, List<ConfigGroup> baseGroups,
                List<OptionSpec> baseOptions, String baseTheme)
        {
            if (ownerId == null || !ownerId.matches("[a-z0-9_]+"))
            {
                throw new IllegalArgumentException("ownerId 只允许小写字母/数字/下划线: " + ownerId);
            }

            this.ownerId = ownerId;
            this.themeOptionId = baseTheme;
            this.groups.addAll(baseGroups);
            this.options.addAll(baseOptions);

            if (includeDefaultGroup)
            {
                this.groups.add(ConfigGroup.of("general", "core.config.group.general", 0));
            }
        }

        public Builder group(ConfigGroup group)
        {
            this.groups.add(group);
            return this;
        }

        public Builder option(OptionSpec spec)
        {
            this.options.add(spec);
            return this;
        }

        public Builder themeOption(String optionId)
        {
            this.themeOptionId = optionId;
            return this;
        }

        private static void requireOption(Map<String, OptionSpec> byId, ConfigGroup group, String optionId,
                OptionKind kind, String what)
        {
            final OptionSpec spec = byId.get(optionId);

            if (spec == null)
            {
                throw new IllegalArgumentException("功能组 " + group.id() + " 缺少" + what + "配置项: " + optionId);
            }

            if (spec.kind() != kind)
            {
                throw new IllegalArgumentException("功能组 " + group.id() + " 的" + what + "类型必须是 " + kind
                        + "，实际是 " + spec.kind() + ": " + optionId);
            }

            if (!group.id().equals(spec.groupId()))
            {
                throw new IllegalArgumentException("功能组 " + group.id() + " 的" + what + "必须声明在同一分组: " + optionId);
            }
        }

        public ConfigSchema build()
        {
            try
            {
                return this.buildChecked();
            }
            catch (IllegalArgumentException error)
            {
                final String message = error.getMessage();

                if (message != null && message.startsWith("配置 schema '"))
                {
                    throw error;
                }

                throw new IllegalArgumentException("配置 schema '" + this.ownerId + "' 无效: " + message, error);
            }
        }

        private ConfigSchema buildChecked()
        {
            final List<ConfigGroup> sortedGroups = new ArrayList<ConfigGroup>(this.groups);
            sortedGroups.sort(Comparator.comparingInt(ConfigGroup::order));

            final Map<String, ConfigGroup> groupById = new LinkedHashMap<String, ConfigGroup>();

            for (final ConfigGroup group : sortedGroups)
            {
                if (groupById.put(group.id(), group) != null)
                {
                    throw new IllegalArgumentException("分组 id 重复: " + group.id());
                }
            }

            for (final ConfigGroup group : sortedGroups)
            {
                if (group.parentId() == null)
                {
                    continue;
                }

                if (group.parentId().equals(group.id()))
                {
                    throw new IllegalArgumentException("分组不能以自己为父分组: " + group.id());
                }

                if (!groupById.containsKey(group.parentId()))
                {
                    throw new IllegalArgumentException("分组 " + group.id() + " 的父分组不存在: " + group.parentId());
                }

                final java.util.Set<String> seen = new java.util.LinkedHashSet<String>();
                String current = group.id();

                while (current != null)
                {
                    if (!seen.add(current))
                    {
                        throw new IllegalArgumentException("分组父子关系存在循环: " + group.id());
                    }

                    final ConfigGroup cursor = groupById.get(current);
                    current = cursor == null ? null : cursor.parentId();
                }
            }

            final Map<String, OptionSpec> byId = new LinkedHashMap<String, OptionSpec>();
            final Map<String, Boolean> seen = new LinkedHashMap<String, Boolean>();

            for (final OptionSpec spec : this.options)
            {
                if (seen.put(spec.id(), Boolean.TRUE) != null)
                {
                    throw new IllegalArgumentException("配置项 id 重复: " + spec.id());
                }

                boolean groupFound = false;

                for (final ConfigGroup group : sortedGroups)
                {
                    if (group.id().equals(spec.groupId()))
                    {
                        groupFound = true;
                        break;
                    }
                }

                if (!groupFound)
                {
                    throw new IllegalArgumentException("配置项 " + spec.id() + " 指向不存在的分组: " + spec.groupId());
                }

                byId.put(spec.id(), spec);
            }

            for (final ConfigGroup group : sortedGroups)
            {
                if (!group.feature())
                {
                    continue;
                }

                requireOption(byId, group, group.enabledId(), OptionKind.BOOLEAN, "功能开关");
                requireOption(byId, group, group.keybindId(), OptionKind.KEYBIND, "功能热键");
                requireOption(byId, group, group.settingsId(), OptionKind.KEYBIND_SETTINGS, "按键触发方式");
            }

            if (this.themeOptionId != null)
            {
                final OptionSpec theme = byId.get(this.themeOptionId);

                if (theme == null)
                {
                    throw new IllegalArgumentException("主题配色配置项不存在: " + this.themeOptionId);
                }

                if (theme.kind() != OptionKind.BOOLEAN && theme.kind() != OptionKind.ENUM)
                {
                    throw new IllegalArgumentException("主题配色配置项必须是 BOOLEAN 或 ENUM，实际是 " + theme.kind()
                            + ": " + this.themeOptionId);
                }

                if (theme.kind() == OptionKind.ENUM && theme.enumNames().size() < 2)
                {
                    throw new IllegalArgumentException("主题配色 ENUM 至少需要两个取值（0=深色,1=浅色）: " + this.themeOptionId);
                }
            }

            final Map<String, java.util.Set<String>> exclusive = new LinkedHashMap<String, java.util.Set<String>>();

            for (final OptionSpec spec : this.options)
            {
                if (spec.exclusiveWith().isEmpty())
                {
                    continue;
                }

                if (spec.kind() != OptionKind.BOOLEAN)
                {
                    throw new IllegalArgumentException("互斥配置只能是 BOOLEAN: " + spec.id());
                }

                for (final String partnerId : spec.exclusiveWith())
                {
                    final OptionSpec partner = byId.get(partnerId);

                    if (partner == null)
                    {
                        throw new IllegalArgumentException("互斥配置项不存在: " + spec.id() + " -> " + partnerId);
                    }

                    if (partner.kind() != OptionKind.BOOLEAN)
                    {
                        throw new IllegalArgumentException("互斥配置只能是 BOOLEAN: " + spec.id() + " -> " + partnerId);
                    }

                    exclusive.computeIfAbsent(spec.id(), key -> new java.util.LinkedHashSet<String>()).add(partnerId);
                    exclusive.computeIfAbsent(partnerId, key -> new java.util.LinkedHashSet<String>()).add(spec.id());
                }
            }

            final Map<String, java.util.Set<String>> frozen = new LinkedHashMap<String, java.util.Set<String>>();

            for (final Map.Entry<String, java.util.Set<String>> entry : exclusive.entrySet())
            {
                frozen.put(entry.getKey(), java.util.Collections.unmodifiableSet(entry.getValue()));
            }

            return new ConfigSchema(this.ownerId, sortedGroups, this.options, this.themeOptionId,
                    java.util.Collections.unmodifiableMap(frozen));
        }
    }
}
