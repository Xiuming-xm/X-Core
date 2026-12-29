package com.xiuming.xcore.config;

public final class ConfigGroup
{
    private final String id;
    private final String labelKey;
    private final int order;
    private final boolean collapsedByDefault;
    private final boolean feature;

    private final boolean section;
    private final String enabledId;
    private final String keybindId;
    private final String settingsId;

    private final String commentKey;
    private final String categoryId;
    private final String categoryLabelKey;
    private final boolean debugOnly;

    private final String parentId;

    private ConfigGroup(String id, String labelKey, int order, boolean collapsedByDefault, boolean feature,
            boolean section, String enabledId, String keybindId, String settingsId, String categoryId,
            String categoryLabelKey, boolean debugOnly)
    {
        this(id, labelKey, order, collapsedByDefault, feature, section, enabledId, keybindId, settingsId,
                null, categoryId, categoryLabelKey, debugOnly, null);
    }

    private ConfigGroup(String id, String labelKey, int order, boolean collapsedByDefault, boolean feature,
            boolean section, String enabledId, String keybindId, String settingsId, String commentKey,
            String categoryId, String categoryLabelKey, boolean debugOnly, String parentId)
    {
        this.id = id;
        this.labelKey = labelKey;
        this.order = order;
        this.collapsedByDefault = collapsedByDefault;
        this.feature = feature;
        this.section = section;
        this.enabledId = enabledId;
        this.keybindId = keybindId;
        this.settingsId = settingsId;
        this.commentKey = commentKey;
        this.categoryId = categoryId;
        this.categoryLabelKey = categoryLabelKey;
        this.debugOnly = debugOnly;
        this.parentId = parentId;
    }

    public static ConfigGroup of(String id, String labelKey, int order)
    {
        return new ConfigGroup(id, labelKey, order, false, false, false, null, null, null, null, null, false);
    }

    public static ConfigGroup feature(String id, String labelKey, int order)
    {
        return new ConfigGroup(id, labelKey, order, false, true, false,
                id + ".enabled", id + ".keybind", id + ".trigger", null, null, false);
    }

    public static ConfigGroup section(String id, String labelKey, int order)
    {
        return new ConfigGroup(id, labelKey, order, false, false, true, null, null, null, null, null, false);
    }

    public ConfigGroup collapsed(boolean value)
    {
        return new ConfigGroup(this.id, this.labelKey, this.order, value, this.feature, this.section,
                this.enabledId, this.keybindId, this.settingsId, this.commentKey, this.categoryId, this.categoryLabelKey, this.debugOnly,
                this.parentId);
    }

    public ConfigGroup comment(String key)
    {
        return new ConfigGroup(this.id, this.labelKey, this.order, this.collapsedByDefault, this.feature, this.section,
                this.enabledId, this.keybindId, this.settingsId, key, this.categoryId, this.categoryLabelKey, this.debugOnly,
                this.parentId);
    }

    public ConfigGroup section(boolean value)
    {
        return new ConfigGroup(this.id, this.labelKey, this.order, this.collapsedByDefault, this.feature, value,
                this.enabledId, this.keybindId, this.settingsId, this.commentKey, this.categoryId, this.categoryLabelKey, this.debugOnly,
                this.parentId);
    }

    public ConfigGroup category(String categoryId, String categoryLabelKey)
    {
        return new ConfigGroup(this.id, this.labelKey, this.order, this.collapsedByDefault, this.feature, this.section,
                this.enabledId, this.keybindId, this.settingsId, this.commentKey, categoryId, categoryLabelKey, this.debugOnly,
                this.parentId);
    }

    public ConfigGroup debugOnly(boolean value)
    {
        return new ConfigGroup(this.id, this.labelKey, this.order, this.collapsedByDefault, this.feature, this.section,
                this.enabledId, this.keybindId, this.settingsId, this.commentKey, this.categoryId, this.categoryLabelKey, value,
                this.parentId);
    }

    public ConfigGroup parent(String parentId)
    {
        return new ConfigGroup(this.id, this.labelKey, this.order, this.collapsedByDefault, this.feature, this.section,
                this.enabledId, this.keybindId, this.settingsId, this.commentKey, this.categoryId, this.categoryLabelKey, this.debugOnly,
                parentId);
    }

    public String parentId()
    {
        return this.parentId;
    }

    public boolean debugOnly()
    {
        return this.debugOnly;
    }

    public String id()
    {
        return this.id;
    }

    public String labelKey()
    {
        return this.labelKey;
    }

    public String commentKey()
    {
        return this.commentKey;
    }

    public int order()
    {
        return this.order;
    }

    public boolean collapsedByDefault()
    {
        return this.collapsedByDefault;
    }

    public boolean feature()
    {
        return this.feature;
    }

    public boolean section()
    {
        return this.section;
    }

    public String enabledId()
    {
        return this.enabledId;
    }

    public String keybindId()
    {
        return this.keybindId;
    }

    public String settingsId()
    {
        return this.settingsId;
    }

    public String categoryId()
    {
        return this.categoryId;
    }

    public String categoryLabelKey()
    {
        return this.categoryLabelKey;
    }
}
