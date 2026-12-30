package com.xiuming.xcore.client;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.xiuming.xcore.config.ConfigGroup;
import com.xiuming.xcore.config.ConfigSchema;
import com.xiuming.xcore.config.KeybindSettings;
import com.xiuming.xcore.config.ListKind;
import com.xiuming.xcore.config.ListValue;
import com.xiuming.xcore.config.OptionFlag;
import com.xiuming.xcore.config.OptionKind;
import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.config.StructuredListValue;

public final class DemoSchema
{
    private DemoSchema()
    {
    }

    public static ConfigSchema create()
    {
        final ConfigSchema.Builder builder = ConfigSchema.of("xcore")
                .group(ConfigGroup.of("xcore_general", "xcore.group.general", -1000)
                        .category("general", "xcore.category.general").comment("xcore.group.general.comment"))
                .group(ConfigGroup.of("ui", "xcore.group.ui", 5).category("general", "xcore.category.general").comment("xcore.group.ui.comment"))
                .group(ConfigGroup.section("display", "xcore.group.display", 10).category("general", "xcore.category.general").comment("xcore.group.display.comment"))
                .group(ConfigGroup.feature("particles", "xcore.group.particles", 15).category("general", "xcore.category.general").comment("xcore.group.particles.comment").comment("xcore.group.particles.comment"))
                .group(ConfigGroup.feature("highlight", "xcore.group.highlight", 20).category("general", "xcore.category.general").comment("xcore.group.highlight.comment").debugOnly(true).comment("xcore.group.highlight.comment"))

                .group(ConfigGroup.section("path", "xcore.group.path", 22).category("path", "xcore.category.path").comment("xcore.group.path.comment"))
                .group(ConfigGroup.section("path_move", "xcore.group.path_move", 23).category("path", "xcore.category.path"))
                .group(ConfigGroup.section("path_mine", "xcore.group.path_mine", 24).category("path", "xcore.category.path"))
                .group(ConfigGroup.section("path_plan", "xcore.group.path_plan", 25).category("path", "xcore.category.path"))
                .group(ConfigGroup.section("path_special", "xcore.group.path_special", 26).category("path", "xcore.category.path"))
                .group(ConfigGroup.section("path_route", "xcore.group.path_route", 27).category("path", "xcore.category.path"))
                .group(ConfigGroup.section("hud", "xcore.group.hud", 40).category("general", "xcore.category.general").comment("xcore.group.hud.comment").comment("xcore.group.hud.comment"))
                .group(ConfigGroup.of("demo", "xcore.group.demo", 50).category("demo", "xcore.category.demo").debugOnly(true).comment("xcore.group.demo.comment"))
                .group(ConfigGroup.section("demo_lists", "xcore.group.demo_lists", 51).category("demo", "xcore.category.demo").debugOnly(true))
                .group(ConfigGroup.of("debug", "xcore.group.debug", 90).category("general", "xcore.category.general").comment("xcore.group.debug.comment"));

        builder.option(OptionSpec.of("ui.open_config", OptionKind.KEYBIND).defaultKeyBind("X+O")
                .group("xcore_general").label("xcore.opt.general.open_config.label")
                .comment("xcore.opt.general.open_config.comment.0").build());
        builder.option(OptionSpec.of("display.title", OptionKind.STRING).defaultString("X-Core")
                .group("xcore_general").label("xcore.opt.general.title.label")
                .comment("xcore.opt.general.title.comment.0").build());

        builder.option(OptionSpec.enumOf("ui.theme", 0, "深色", "浅色").enumLabels("xcore.opt.ui.theme.enum.0", "xcore.opt.ui.theme.enum.1").group("ui").label("xcore.opt.ui.theme.label")
                .comment("xcore.opt.ui.theme.comment.0", "xcore.opt.ui.theme.comment.1").build());
        builder.option(OptionSpec.bool("ui.sounds", true).group("ui").label("xcore.opt.ui.sounds.label")
                .comment("xcore.opt.ui.sounds.comment.0").build());
        builder.option(OptionSpec.bool("ui.keyboard", false).group("ui").label("xcore.opt.ui.keyboard.label")
                .comment("xcore.opt.ui.keyboard.comment.0").build());

        builder.option(OptionSpec.doubleRange("display.scale", 1.0D, 0.5D, 2.0D, 0.05D)
                .group("display").label("xcore.opt.display.scale.label")
                .comment("xcore.opt.display.scale.comment.0", "xcore.opt.display.scale.comment.1")
                .numericInput(false).detail("xcore.opt.display.scale.detail.0", "xcore.opt.display.scale.detail.1").build());
        builder.option(OptionSpec.intRange("display.text_size", 100, 100, 150).group("display")
                .label("xcore.opt.display.text_size.label").comment("xcore.opt.display.text_size.comment.0").detail("xcore.opt.display.text_size.detail.0").build());

        builder.option(OptionSpec.enumOf("hud.anchor", 4, "top_left", "top_right", "bottom_left", "bottom_right",
                        "crosshair_right", "crosshair_left")
                .enumLabels("xcore.hud.anchor.top_left", "xcore.hud.anchor.top_right", "xcore.hud.anchor.bottom_left",
                        "xcore.hud.anchor.bottom_right", "xcore.hud.anchor.crosshair_right",
                        "xcore.hud.anchor.crosshair_left")
                .group("hud").label("xcore.opt.hud.anchor.label")
                .comment("xcore.opt.hud.anchor.comment.0").build());
        builder.option(OptionSpec.intRange("hud.offset_x", 12, -800, 800).group("hud")
                .label("xcore.opt.hud.offset_x.label").comment("xcore.opt.hud.offset_x.comment.0").build());
        builder.option(OptionSpec.intRange("hud.offset_y", -24, -800, 800).group("hud")
                .label("xcore.opt.hud.offset_y.label").comment("xcore.opt.hud.offset_y.comment.0").build());
        builder.option(OptionSpec.of("hud.edit", OptionKind.ACTION).defaultAction().group("hud")
                .label("xcore.opt.hud.edit.label").comment("xcore.opt.hud.edit.comment.0")
                .actionLabel("xcore.opt.hud.edit.action").onAction(DemoHud::open).build());

        builder.option(OptionSpec.bool("particles.enabled", true).group("particles").label("xcore.opt.particles.enabled.label")
                .comment("xcore.opt.particles.enabled.comment.0").build());
        builder.option(OptionSpec.of("particles.keybind", OptionKind.KEYBIND).defaultKeyBind("")
                .group("particles").label("xcore.opt.particles.keybind.label").comment("xcore.opt.particles.keybind.comment.0").build());
        builder.option(OptionSpec.keybindSettings("particles.trigger",
                KeybindSettings.defaults().withContext(KeybindSettings.Context.GUI))
                .group("particles").label("xcore.opt.particles.trigger.label").comment("xcore.opt.particles.trigger.comment.0").build());
        builder.option(OptionSpec.intRange("particles.density", 90, 10, 260).group("particles").label("xcore.opt.particles.density.label")
                .subItem(true).comment("xcore.opt.particles.density.comment.0").build());
        builder.option(OptionSpec.doubleRange("particles.speed", 14.0D, 1.0D, 120.0D, 0.5D).group("particles")
                .label("xcore.opt.particles.speed.label").subItem(true).comment("xcore.opt.particles.speed.comment.0").build());
        builder.option(OptionSpec.intRange("particles.link_distance", 110, 20, 400).group("particles")
                .label("xcore.opt.particles.link_distance.label").subItem(true).comment("xcore.opt.particles.link_distance.comment.0").build());
        builder.option(OptionSpec.intRange("particles.mouse_radius", 130, 0, 600).group("particles")
                .label("xcore.opt.particles.mouse_radius.label").subItem(true).comment("xcore.opt.particles.mouse_radius.comment.0").build());
        builder.option(OptionSpec.bool("particles.mouse_influence", true).group("particles").label("xcore.opt.particles.mouse_influence.label")
                .subItem(true).comment("xcore.opt.particles.mouse_influence.comment.0").build());
        builder.option(OptionSpec.intRange("particles.line_opacity", 55, 0, 100).group("particles")
                .label("xcore.opt.particles.line_opacity.label").subItem(true).comment("xcore.opt.particles.line_opacity.comment.0").build());
        builder.option(OptionSpec.of("particles.line_color", OptionKind.COLOR).defaultColor(0xFFAADDFF)
                .group("particles").label("xcore.opt.particles.line_color.label").subItem(true).comment("xcore.opt.particles.line_color.comment.0").build());
        builder.option(OptionSpec.of("particles.particle_color", OptionKind.COLOR).defaultColor(0xFFDFF6FF)
                .group("particles").label("xcore.opt.particles.particle_color.label").subItem(true).comment("xcore.opt.particles.particle_color.comment.0").build());

        builder.option(OptionSpec.bool("highlight.enabled", false).group("highlight").label("xcore.opt.highlight.enabled.label").comment("xcore.opt.highlight.enabled.comment.0").build());
        builder.option(OptionSpec.bool("highlight.hide_self", true).group("highlight").label("xcore.opt.highlight.hide_self.label")
                .comment("xcore.opt.highlight.hide_self.comment.0").build());
        builder.option(OptionSpec.of("highlight.keybind", OptionKind.KEYBIND).defaultKeyBind("")
                .group("highlight").label("xcore.opt.highlight.keybind.label").comment("xcore.opt.highlight.keybind.comment.0").build());
        builder.option(OptionSpec.keybindSettings("highlight.trigger",
                KeybindSettings.defaults().withContext(KeybindSettings.Context.GUI))
                .group("highlight").label("xcore.opt.highlight.trigger.label").comment("xcore.opt.highlight.trigger.comment.0").build());
        builder.option(OptionSpec.of("highlight.color", OptionKind.COLOR).defaultColor(0xFF37D67A)
                .group("highlight").label("xcore.opt.highlight.color.label").comment("xcore.opt.highlight.color.comment.0").build());
        builder.option(OptionSpec.intRange("highlight.width", 2, 1, 6).group("highlight").label("xcore.opt.highlight.width.label")
                .comment("xcore.opt.highlight.width.comment.0").build());
        builder.option(OptionSpec.enumOf("highlight.block_shape_mode", 0, "BOX", "MODEL").group("highlight")
                .label("xcore.opt.highlight.block_shape_mode.label")
                .comment("xcore.opt.highlight.block_shape_mode.comment.0", "xcore.opt.highlight.block_shape_mode.comment.1").build());
        builder.option(OptionSpec.bool("highlight.through_walls", true).group("highlight").label("xcore.opt.highlight.through_walls.label")
                .comment("xcore.opt.highlight.through_walls.comment.0").build());
        builder.option(OptionSpec.intRange("highlight.fill_opacity", 22, 0, 100).group("highlight")
                .label("xcore.opt.highlight.fill_opacity.label").comment("xcore.opt.highlight.fill_opacity.comment.0").build());
        builder.option(OptionSpec.intRange("highlight.line_opacity", 100, 0, 100).group("highlight")
                .label("xcore.opt.highlight.line_opacity.label").comment("xcore.opt.highlight.line_opacity.comment.0").build());
        builder.option(OptionSpec.bool("highlight.connect", true).group("highlight").label("xcore.opt.highlight.connect.label")
                .comment("xcore.opt.highlight.connect.comment.0").build());
        builder.option(OptionSpec.intRange("highlight.range", 24, 4, 8172).group("highlight").label("xcore.opt.highlight.range.label")
                .comment("xcore.opt.highlight.range.comment.0")
                .detail("xcore.opt.highlight.range.detail.0").build());

        builder.option(OptionSpec.list("highlight.blocks", ListKind.BLOCK_TARGET,
                ListValue.of(ListValue.Mode.BLACKLIST, java.util.Collections.<String>emptyList()))
                .group("highlight").label("xcore.opt.highlight.blocks.label")
                .comment("xcore.opt.highlight.blocks.comment.0", "xcore.opt.highlight.blocks.comment.1", "xcore.opt.highlight.blocks.comment.2").build());
        builder.option(OptionSpec.list("highlight.entities", ListKind.ENTITY_TARGET,
                ListValue.of(ListValue.Mode.WHITELIST, java.util.Collections.<String>emptyList()))
                .group("highlight").label("xcore.opt.highlight.entities.label")
                .comment("xcore.opt.highlight.entities.comment.0", "xcore.opt.highlight.entities.comment.1").build());

        builder.option(OptionSpec.bool("highlight.label.enabled", false).group("highlight")
                .label("xcore.opt.highlight.label.enabled.label").comment("xcore.opt.highlight.label.enabled.comment.0").build());
        builder.option(OptionSpec.bool("highlight.label.show_icon", true).group("highlight")
                .label("xcore.opt.highlight.label.show_icon.label").comment("xcore.opt.highlight.label.show_icon.comment.0").build());
        builder.option(OptionSpec.bool("highlight.label.show_count", true).group("highlight")
                .label("xcore.opt.highlight.label.show_count.label").comment("xcore.opt.highlight.label.show_count.comment.0").build());
        builder.option(OptionSpec.bool("highlight.label.show_distance", true).group("highlight")
                .label("xcore.opt.highlight.label.show_distance.label").comment("xcore.opt.highlight.label.show_distance.comment.0").build());
        builder.option(OptionSpec.intRange("highlight.label.duration_ms", 3000, 500, 30000).group("highlight")
                .label("xcore.opt.highlight.label.duration_ms.label").comment("xcore.opt.highlight.label.duration_ms.comment.0").build());
        builder.option(OptionSpec.intRange("highlight.label.alpha", 220, 0, 255).group("highlight")
                .label("xcore.opt.highlight.label.alpha.label").comment("xcore.opt.highlight.label.alpha.comment.0").build());

        builder.option(OptionSpec.bool("path.parkour", false).group("path").label("xcore.opt.path.parkour.label")
                .comment("xcore.opt.path.parkour.comment.0", "xcore.opt.path.parkour.comment.1").build());
        builder.option(OptionSpec.bool("path.break_blocks", true).group("path").label("xcore.opt.path.break_blocks.label")
                .comment("xcore.opt.path.break_blocks.comment.0", "xcore.opt.path.break_blocks.comment.1").build());

        pathBool(builder, "path.prefer_no_break", "path", true);
        pathBool(builder, "path.allow_sprint", "path_move", true);
        pathBool(builder, "path.allow_jump", "path_move", true);

        builder.option(OptionSpec.bool("path.run_jump", true).group("path_move").subItem(true)
                .label("xcore.opt.path.run_jump.label")
                .comment("xcore.opt.path.run_jump.comment.0", "xcore.opt.path.run_jump.comment.1").build());
        builder.option(OptionSpec.bool("path.accelerate", false).group("path_move").subItem(true)
                .label("xcore.opt.path.accelerate.label")
                .comment("xcore.opt.path.accelerate.comment.0", "xcore.opt.path.accelerate.comment.1").build());
        pathBool(builder, "path.allow_sneak", "path_move", true);
        pathBool(builder, "path.allow_diagonal", "path_move", true);
        pathBool(builder, "path.allow_step_up", "path_move", true);
        pathBool(builder, "path.allow_fall", "path_move", true);
        pathInt(builder, "path.max_fall", "path_move", 3, 1, 16);
        pathInt(builder, "path.mine_radius", "path_mine", 24, 4, 64);
        pathInt(builder, "path.mine_limit", "path_mine", 64, 1, 256);
        pathDecimal(builder, "path.mining_penalty", "path_mine", 4.0D, 1.0D, 32.0D, 0.5D);
        pathInt(builder, "path.coarse_max_nodes", "path_plan", 12000, 1000, 200000);
        pathInt(builder, "path.coarse_timeout_ms", "path_plan", 2000, 200, 10000);
        pathInt(builder, "path.plan_budget_ms", "path_plan", 2, 0, 20);
        pathInt(builder, "path.precise_max_nodes", "path_plan", 30000, 1000, 200000);
        pathInt(builder, "path.precise_timeout_ms", "path_plan", 800, 100, 5000);
        pathDecimal(builder, "path.precise_heuristic", "path_plan", 1.8D, 1.0D, 3.0D, 0.1D);
        pathDecimal(builder, "path.precise_speed", "path_plan", 0.25D, 0.1D, 0.6D, 0.01D);
        pathInt(builder, "path.max_ticks", "path_plan", 4000, 100, 20000);
        pathInt(builder, "path.special_max_nodes", "path_special", 30000, 1000, 200000);
        pathInt(builder, "path.special_max_ticks", "path_special", 80, 10, 400);
        pathInt(builder, "path.special_timeout_ms", "path_special", 5000, 200, 20000);
        pathBool(builder, "path.route_display", "path_route", true);
        pathBool(builder, "path.break_highlight", "path_route", true);

        builder.option(OptionSpec.bool("demo.toggle", false).group("demo").label("xcore.opt.demo.toggle.label").comment("xcore.opt.demo.toggle.comment.0").build());
        builder.option(OptionSpec.bool("demo.segment_bool", true).group("demo")
                .label("xcore.opt.demo.segment_bool.label")
                .comment("xcore.opt.demo.segment_bool.comment.0")
                .build());
        builder.option(OptionSpec.intRange("demo.int", 5, 0, 10).group("demo").label("xcore.opt.demo.int.label").comment("xcore.opt.demo.int.comment.0").build());
        builder.option(OptionSpec.doubleRange("demo.decimal", 0.5D, 0.0D, 1.0D, 0.05D).group("demo")
                .label("xcore.opt.demo.decimal.label").comment("xcore.opt.demo.decimal.comment.0").build());
        builder.option(OptionSpec.enumOf("demo.mode", 0, "紧凑", "标准", "宽松").enumLabels("xcore.opt.demo.mode.enum.0", "xcore.opt.demo.mode.enum.1", "xcore.opt.demo.mode.enum.2").group("demo")
                .label("xcore.opt.demo.mode.label").comment("xcore.opt.demo.mode.comment.0").build());
        builder.option(OptionSpec.enumOf("demo.segment", 1, "compact", "standard", "wide")
                .enumLabels("xcore.opt.demo.mode.enum.0", "xcore.opt.demo.mode.enum.1", "xcore.opt.demo.mode.enum.2")
                .group("demo").label("xcore.opt.demo.segment.label")
                .comment("xcore.opt.demo.segment.comment.0")
                .build());
        builder.option(OptionSpec.of("demo.color", OptionKind.COLOR).defaultColor(0xFF8899FF)
                .group("demo").label("xcore.opt.demo.color.label").comment("xcore.opt.demo.color.comment.0").build());
        builder.option(OptionSpec.of("demo.text", OptionKind.STRING).defaultString("hello")
                .group("demo").label("xcore.opt.demo.text.label").comment("xcore.opt.demo.text.comment.0").build());
        builder.option(OptionSpec.of("demo.keybind", OptionKind.KEYBIND).defaultKeyBind("K")
                .group("demo").label("xcore.opt.demo.keybind.label")
                .comment("xcore.opt.demo.keybind.comment.0").build());
        builder.option(OptionSpec.keybindSettings("demo.trigger", KeybindSettings.defaults())
                .group("demo").label("xcore.opt.demo.trigger.label").comment("xcore.opt.demo.trigger.comment.0").build());
        builder.option(OptionSpec.of("demo.action", OptionKind.ACTION).defaultAction()
                .group("demo").label("xcore.opt.demo.action.label").actionLabel("xcore.opt.demo.action.action").comment("xcore.opt.demo.action.comment.0").build());
        builder.option(OptionSpec.boolKey("demo.boost", false, "demo.boost.hotkey").group("demo")
                .label("xcore.opt.demo.boost.label").comment("xcore.opt.demo.boost.comment.0").build());
        builder.option(OptionSpec.of("demo.boost.hotkey", OptionKind.KEYBIND).defaultKeyBind("B")
                .group("demo").label("xcore.opt.demo.boost.hotkey.label").comment("xcore.opt.demo.boost.hotkey.comment.0").build());
        builder.option(OptionSpec.stringList("demo.words", "alpha", "beta").group("demo_lists")
                .label("xcore.opt.demo.words.label").comment("xcore.opt.demo.words.comment.0").build());
        builder.option(OptionSpec.curve("demo.curve", "0.000,0.000;0.500,1.000;1.000,0.000")
                .group("demo").label("xcore.opt.demo.curve.label").comment("xcore.opt.demo.curve.comment.0").detail("xcore.opt.demo.curve.detail.0").build());
        builder.option(OptionSpec.bool("demo.dangerous", false).group("demo").label("xcore.opt.demo.dangerous.label")
                .comment("xcore.opt.demo.dangerous.comment.0").flags(OptionFlag.DANGEROUS).build());
        builder.option(OptionSpec.list("demo.items", ListKind.ITEM, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.items.label").comment("xcore.opt.demo.items.comment.0").build());
        builder.option(OptionSpec.list("demo.blocks", ListKind.BLOCK, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.blocks.label").comment("xcore.opt.demo.blocks.comment.0").build());
        builder.option(OptionSpec.list("demo.item_tags", ListKind.ITEM_TAG, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.item_tags.label").comment("xcore.opt.demo.item_tags.comment.0").build());
        builder.option(OptionSpec.list("demo.block_tags", ListKind.BLOCK_TAG, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.block_tags.label").comment("xcore.opt.demo.block_tags.comment.0").build());
        builder.option(OptionSpec.list("demo.entities", ListKind.ENTITY, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.entities.label").comment("xcore.opt.demo.entities.comment.0").build());
        builder.option(OptionSpec.list("demo.particles", ListKind.PARTICLE, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.particles.label").comment("xcore.opt.demo.particles.comment.0").build());
        builder.option(OptionSpec.list("demo.biomes", ListKind.BIOME, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.biomes.label").comment("xcore.opt.demo.biomes.comment.0").build());
        builder.option(OptionSpec.list("demo.structures", ListKind.STRUCTURE, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.structures.label").comment("xcore.opt.demo.structures.comment.0").build());
        builder.option(OptionSpec.list("demo.mob_effects", ListKind.MOB_EFFECT, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.mob_effects.label").comment("xcore.opt.demo.mob_effects.comment.0").build());
        builder.option(OptionSpec.list("demo.potions", ListKind.POTION, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.potions.label").comment("xcore.opt.demo.potions.comment.0").build());
        builder.option(OptionSpec.list("demo.enchantments", ListKind.ENCHANTMENT, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.enchantments.label").comment("xcore.opt.demo.enchantments.comment.0").build());
        builder.option(OptionSpec.list("demo.sounds", ListKind.SOUND_EVENT, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.sounds.label").comment("xcore.opt.demo.sounds.comment.0").build());
        builder.option(OptionSpec.list("demo.attributes", ListKind.ATTRIBUTE, ListValue.empty())
                .group("demo_lists").label("xcore.opt.demo.attributes.label").comment("xcore.opt.demo.attributes.comment.0").build());

        final ConfigSchema.Builder demoEntry = ConfigSchema.of("xcore_demo_entry")
                .group(ConfigGroup.of("basic", "xcore.opt.demo.structured.group.basic", 10)
                        .category("basic", "xcore.opt.demo.structured.group.basic"))
                .group(ConfigGroup.of("extra", "xcore.opt.demo.structured.group.extra", 20)
                        .category("extra", "xcore.opt.demo.structured.group.extra"));
        demoEntry.option(OptionSpec.of("name", OptionKind.STRING).defaultString("entry")
                .group("basic").label("xcore.opt.demo.structured.name.label").comment("xcore.opt.demo.structured.name.comment.0").build());
        demoEntry.option(OptionSpec.bool("enabled", true).group("basic")
                .label("xcore.opt.demo.structured.enabled.label").comment("xcore.opt.demo.structured.enabled.comment.0").build());
        demoEntry.option(OptionSpec.of("note", OptionKind.STRING).defaultString("")
                .group("basic").label("xcore.opt.demo.structured.note.label").comment("xcore.opt.demo.structured.note.comment.0").build());
        demoEntry.option(OptionSpec.list("tags", ListKind.BLOCK_TAG, ListValue.empty())
                .group("extra").label("xcore.opt.demo.structured.tags.label")
                .comment("xcore.opt.demo.structured.tags.comment.0")
                .listModeVisible(false).build());
        builder.option(OptionSpec.structuredList("demo.structured", demoEntry.build(), "name",
                        demoStructuredDefaults())
                .group("demo").label("xcore.opt.demo.structured.label")
                .comment("xcore.opt.demo.structured.comment.0")
                .newItemTitleKey("xcore.opt.demo.structured.new")
                .newItemHintKey("xcore.opt.demo.structured.hint")
                .build());

        builder.option(OptionSpec.bool("debug.verbose", false).group("debug").label("xcore.opt.debug.verbose.label")
                .flags(OptionFlag.DEBUG_ONLY).comment("xcore.opt.debug.verbose.comment.0").build());

        return builder.themeOption("ui.theme").build();
    }

    private static StructuredListValue demoStructuredDefaults()
    {
        return StructuredListValue.of(List.of(
                demoEntry("主矿", true, "常规连锁示例", List.of("c:ores")),
                demoEntry("装饰", false, "只作展示", List.of())));
    }

    private static StructuredListValue.Item demoEntry(String name, boolean enabled, String note, List<String> tags)
    {
        final Map<String, OptionValue> values = new LinkedHashMap<>();
        values.put("name", OptionValue.ofString(name));
        values.put("enabled", OptionValue.ofBoolean(enabled));
        values.put("note", OptionValue.ofString(note));
        values.put("tags", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST, tags)));
        return new StructuredListValue.Item(values);
    }

    private static void pathBool(ConfigSchema.Builder builder, String id, String group, boolean value)
    {
        builder.option(OptionSpec.bool(id, value).group(group).label("xcore.opt." + id + ".label")
                .comment("xcore.opt." + id + ".comment").build());
    }

    private static void pathInt(ConfigSchema.Builder builder, String id, String group, int value, int min, int max)
    {
        builder.option(OptionSpec.intRange(id, value, min, max).group(group).label("xcore.opt." + id + ".label")
                .comment("xcore.opt." + id + ".comment").build());
    }

    private static void pathDecimal(ConfigSchema.Builder builder, String id, String group, double value,
            double min, double max, double step)
    {
        builder.option(OptionSpec.doubleRange(id, value, min, max, step).group(group).label("xcore.opt." + id + ".label")
                .comment("xcore.opt." + id + ".comment").build());
    }
}
