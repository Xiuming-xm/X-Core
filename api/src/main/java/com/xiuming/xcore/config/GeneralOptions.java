package com.xiuming.xcore.config;

import com.xiuming.xcore.XCore;

public final class GeneralOptions
{
    public static final String GROUP_ID = "xcore_general";
    public static final String OPEN_CONFIG_ID = "ui.open_config";
    public static final String TITLE_ID = "display.title";
    public static final String OPEN_CONFIG_BIND_PREFIX = "xcore.open_config.";

    private GeneralOptions()
    {
    }

    public static ConfigSchema ensure(ConfigSchema schema)
    {
        if (schema == null)
        {
            return null;
        }

        final boolean hasGroup = schema.findGroup(GROUP_ID) != null;
        final boolean hasOpen = schema.find(OPEN_CONFIG_ID) != null;
        final boolean hasTitle = schema.find(TITLE_ID) != null;

        if (hasGroup && hasOpen && hasTitle)
        {
            return schema;
        }

        final ConfigSchema.Builder builder = ConfigSchema.extending(schema);

        if (!hasGroup)
        {
            builder.group(ConfigGroup.of(GROUP_ID, "xcore.group.general", -1000)
                    .category("general", "xcore.category.general")
                    .comment("xcore.group.general.comment"));
        }

        if (!hasOpen)
        {
            builder.option(OptionSpec.of(OPEN_CONFIG_ID, OptionKind.KEYBIND).defaultKeyBind("")
                    .group(GROUP_ID).label("xcore.opt.general.open_config.label")
                    .comment("xcore.opt.general.open_config.comment.0").build());
        }

        if (!hasTitle)
        {
            builder.option(OptionSpec.of(TITLE_ID, OptionKind.STRING).defaultString(displayName(schema.ownerId()))
                    .group(GROUP_ID).label("xcore.opt.general.title.label")
                    .comment("xcore.opt.general.title.comment.0").build());
        }

        return builder.build();
    }

    public static String bindId(String modId)
    {
        return OPEN_CONFIG_BIND_PREFIX + String.valueOf(modId);
    }

    public static boolean isOpenConfigBind(String bindId)
    {
        return bindId != null && bindId.startsWith(OPEN_CONFIG_BIND_PREFIX)
                && bindId.length() > OPEN_CONFIG_BIND_PREFIX.length();
    }

    public static String moduleIdFromBind(String bindId)
    {
        return isOpenConfigBind(bindId) ? bindId.substring(OPEN_CONFIG_BIND_PREFIX.length()) : null;
    }

    public static String displayName(String ownerId)
    {
        final String name = XCore.platform().modName(ownerId);
        return name == null || name.isEmpty() ? String.valueOf(ownerId) : name;
    }
}
