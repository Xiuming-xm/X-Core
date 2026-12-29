package com.xiuming.xcore.fabric;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import com.xiuming.xcore.client.DemoConfig;
import com.xiuming.xcore.config.ConfigScreens;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.client.gui.screens.Screen;

public final class XCoreModMenu implements ModMenuApi
{
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory()
    {
        return (Screen parent) -> new XCoreConfigScreen(DemoConfig.store(), parent);
    }

    @Override
    public Map<String, ConfigScreenFactory<?>> getProvidedConfigScreenFactories()
    {
        final Map<String, ConfigScreenFactory<?>> factories = new LinkedHashMap<>();
        final Set<String> ownMenu = new HashSet<>();

        for (final EntrypointContainer<Object> entry : FabricLoader.getInstance()
                .getEntrypointContainers("modmenu", Object.class))
        {
            ownMenu.add(entry.getProvider().getMetadata().getId());
        }

        for (final ConfigScreens.Entry entry : ConfigScreens.all())
        {
            final String modId = entry.modId();

            if (modId == null || modId.isEmpty() || "xcore".equals(modId) || ownMenu.contains(modId))
            {
                continue;
            }

            final ModContainer container = FabricLoader.getInstance().getModContainer(modId).orElse(null);

            if (container == null)
            {
                continue;
            }

            factories.put(modId, (Screen parent) -> new XCoreConfigScreen(entry.store(), parent));
        }

        return factories;
    }
}
