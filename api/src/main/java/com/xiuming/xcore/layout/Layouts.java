package com.xiuming.xcore.layout;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.xiuming.xcore.config.ConfigGroup;
import com.xiuming.xcore.config.ConfigSchema;
import com.xiuming.xcore.config.OptionSpec;

public final class Layouts
{
    private Layouts()
    {
    }

    public static List<ComponentSpec> specsOf(ConfigSchema schema)
    {
        final List<ComponentSpec> out = new ArrayList<ComponentSpec>();

        if (schema == null)
        {
            return out;
        }

        int groupOrder = 0;

        for (final ConfigGroup group : schema.groups())
        {
            final ComponentSpec.Builder builder = ComponentSpec.of("group:" + group.id(),
                    group.feature() ? ComponentKind.FEATURE : ComponentKind.SECTION)
                    .labelKey(group.labelKey())
                    .defaultOrder(groupOrder++)
                    .defaultCollapsed(group.collapsedByDefault())
                    .defaultSpan(1)
                    .maxSpan(2);
            out.add(builder.build());

            int optionIndex = 0;

            for (final OptionSpec option : schema.optionsOf(group.id()))
            {
                out.add(ComponentSpec.of("option:" + option.id(), ComponentKind.OPTION)
                        .parentId("group:" + group.id())
                        .labelKey(option.labelKey())
                        .defaultOrder(optionIndex++)
                        .build());
            }
        }

        return out;
    }

    public static FileLayoutStore file(Path file, String ownerId, List<ComponentSpec> specs)
    {
        return new FileLayoutStore(file, ownerId, specs);
    }

    public static FileLayoutStore of(Path file, ConfigSchema schema)
    {
        return new FileLayoutStore(file, schema == null ? "" : schema.ownerId(), specsOf(schema));
    }
}
