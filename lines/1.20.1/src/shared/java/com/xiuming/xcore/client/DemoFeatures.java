package com.xiuming.xcore.client;

import com.xiuming.xcore.XCore;
import com.xiuming.xcore.config.ConfigScreens;
import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.GeneralOptions;
import com.xiuming.xcore.config.KeybindSettings;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.keybind.KeyBindSpec;

import net.minecraft.client.Minecraft;

public final class DemoFeatures
{
    private static final String BIND_OPEN = "xcore.open_config";
    private static final String BIND_HIGHLIGHT = "xcore.highlight";
    private static final String BIND_PARTICLES = "xcore.particles";
    private static final String BIND_LABEL_DEMO = "xcore.label_demo";
    private static KeyBinds keyBinds;
    private static HighlightModule highlight;
    private static boolean registered;

    private DemoFeatures()
    {
    }

    public static KeyBinds install()
    {
        if (keyBinds == null)
        {
            keyBinds = new KeyBinds();
            keyBinds.setSettingsProvider(DemoFeatures::settingsOf);
            keyBinds.setChordProvider(DemoFeatures::chordOf);
            XCore.installKeyBinds(keyBinds);
        }

        if (highlight == null)
        {
            highlight = new HighlightModule(DemoConfig.store());
        }

        XCore.installHighlightLabels(HighlightLabels.INSTANCE);
        return keyBinds;
    }

    private static String chordOf(String bindId)
    {
        final ConfigStore store = DemoConfig.store();

        if (BIND_OPEN.equals(bindId))
        {
            return store.get("ui.open_config").asString();
        }

        final String generalModule = GeneralOptions.moduleIdFromBind(bindId);

        if (generalModule != null)
        {
            final ConfigScreens.Entry entry = ConfigScreens.find(generalModule);

            if (entry != null && entry.store().schema().find("ui.open_config") != null)
            {
                return entry.store().get("ui.open_config").asString();
            }

            return "";
        }

        if (BIND_HIGHLIGHT.equals(bindId))
        {
            return store.get("highlight.keybind").asString();
        }

        if (BIND_PARTICLES.equals(bindId))
        {
            return store.get("particles.keybind").asString();
        }

        if (BIND_LABEL_DEMO.equals(bindId))
        {
            return "J";
        }

        return store.get("demo.keybind").asString();
    }

    private static KeybindSettings settingsOf(String bindId)
    {
        final ConfigStore store = DemoConfig.store();

        if (BIND_OPEN.equals(bindId))
        {
            return KeybindSettings.defaults();
        }

        if (GeneralOptions.isOpenConfigBind(bindId))
        {
            return KeybindSettings.defaults();
        }

        if (BIND_HIGHLIGHT.equals(bindId))
        {
            return store.get("highlight.trigger").asKeybindSettings();
        }

        if (BIND_PARTICLES.equals(bindId))
        {
            return store.get("particles.trigger").asKeybindSettings();
        }

        return store.get("demo.trigger").asKeybindSettings();
    }

    public static void openConfigScreen()
    {
        final Minecraft minecraft = Minecraft.getInstance();

        if (minecraft != null && minecraft.screen == null)
        {
            XCore.configUi().open(DemoConfig.store(), "xcore.config.title");
        }
    }

    public static void registerBind()
    {
        if (registered)
        {
            return;
        }

        registered = true;
        final KeyBinds binds = install();

        binds.register(KeyBindSpec.of(BIND_OPEN, "xcore", "xcore.opt.general.open_config.label", "X+O").allowInGui(false),
                DemoFeatures::openConfigScreen);

        binds.register(KeyBindSpec.of(BIND_HIGHLIGHT, "xcore", "xcore.keybind.highlight", "H").allowInGui(false), () ->
        {
            final ConfigStore store = DemoConfig.store();
            store.set("highlight.enabled", OptionValue.ofBoolean(!store.get("highlight.enabled").asBoolean()));
            store.flush();
        });

        binds.register(KeyBindSpec.of(BIND_LABEL_DEMO, "xcore", "xcore.keybind.label_demo", "J").allowInGui(false),
                DemoFeatures::submitDemoLabel);

        binds.register(KeyBindSpec.of(BIND_PARTICLES, "xcore", "xcore.keybind.particles", "P").allowInGui(true), () ->
        {
            final ConfigStore store = DemoConfig.store();
            store.set("particles.enabled", OptionValue.ofBoolean(!store.get("particles.enabled").asBoolean()));
            store.flush();
        });

        registerGeneralBinds(binds);
    }

    private static void registerGeneralBinds(KeyBinds binds)
    {
        for (final ConfigScreens.Entry entry : ConfigScreens.all())
        {
            final String modId = entry.modId();

            if (modId == null || modId.isEmpty() || "xcore".equals(modId))
            {
                continue;
            }

            final String bindId = GeneralOptions.bindId(modId);

            if (binds.isRegistered(bindId))
            {
                continue;
            }

            binds.register(KeyBindSpec.of(bindId, modId, "xcore.opt.general.open_config.label", "").allowInGui(false), () ->
            {
                final ConfigScreens.Entry current = ConfigScreens.find(modId);

                if (current != null)
                {
                    XCore.configUi().open(current.store());
                }
            });
        }
    }

    static HighlightModule highlightForTest()
    {
        return highlight;
    }

    private static void submitDemoLabel()
    {
        final Minecraft minecraft = Minecraft.getInstance();

        if (minecraft == null || minecraft.player == null || minecraft.level == null
                || !(minecraft.hitResult instanceof net.minecraft.world.phys.BlockHitResult))
        {
            return;
        }

        final net.minecraft.core.BlockPos pos = ((net.minecraft.world.phys.BlockHitResult) minecraft.hitResult)
                .getBlockPos();
        HighlightLabels.INSTANCE.submit(com.xiuming.xcore.highlight.HighlightLabelSpec
                .label(pos.getX(), pos.getY(), pos.getZ()).icon("minecraft:chest").line("世界高亮标签演示")
                .count(64L).build());
        System.out.println("[XCORE-LABEL] demo submit pos=" + pos.getX() + "," + pos.getY() + "," + pos.getZ());
    }

    public static void tick(Minecraft minecraft)
    {
        if (minecraft == null)
        {
            return;
        }

        if (keyBinds != null)
        {
            registerGeneralBinds(keyBinds);
            keyBinds.tick(minecraft);
        }

        if (highlight != null)
        {
            highlight.tick(minecraft);
        }

        HighlightLabels.INSTANCE.tick(minecraft);
        LabelSelfTest.tick(minecraft);

        com.xiuming.xcore.client.path.PathCommandService.tick(minecraft);

        ChatSuggestionController.tick(minecraft);

        PathDevHarness.tick(minecraft);

        PathRouteOverlay.tick();

        ConfigDevHarness.tick(minecraft);
        MenuDevHarness.tick(minecraft);
        ConfigUiDevHarness.tick(minecraft);
    }
}
