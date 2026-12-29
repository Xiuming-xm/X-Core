package com.xiuming.xcore.neoforge;

import com.xiuming.xcore.XCore;
import com.xiuming.xcore.client.ClientConfigUi;
import com.xiuming.xcore.client.ConfigTextBridge;
import com.xiuming.xcore.client.DemoConfig;
import com.xiuming.xcore.client.DemoFeatures;
import com.xiuming.xcore.client.GradientDriver;
import com.xiuming.xcore.config.ConfigScreens;
import com.xiuming.xcore.impl.Bootstrap;

import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

final class XCoreNeoForgeClient
{
    private XCoreNeoForgeClient()
    {
    }

    static void register(IEventBus modBus, ModContainer modContainer)
    {
        ConfigTextBridge.install();
        DemoConfig.init(FMLPaths.GAMEDIR.get());
        XCore.installConfigUi(new ClientConfigUi((store, titleKey) -> new XCoreConfigScreen(store, null, titleKey)));

        modContainer.registerExtensionPoint(IConfigScreenFactory.class,
                (container, parent) -> new XCoreConfigScreen(DemoConfig.store(), parent));
        modBus.addListener(FMLLoadCompleteEvent.class, event -> registerModScreens());

        modBus.addListener(net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent.class,
                event -> com.xiuming.xcore.client.Highlights.registerPipelines(event::registerPipeline));
        modBus.addListener(net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent.class,
                event -> com.xiuming.xcore.client.sdf.SdfPipelines.register(event::registerPipeline));
        DemoFeatures.install();
        DemoFeatures.registerBind();

        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientChatEvent event) ->
        {
            if (com.xiuming.xcore.client.path.PathCommandService.consumeChat(event.getMessage()))
            {
                event.setCanceled(true);
            }
        });

        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.Render.Post event) ->
        {
            if (event.getScreen() instanceof net.minecraft.client.gui.screens.ChatScreen)
            {
                com.xiuming.xcore.client.ChatSuggestionController.render(event.getScreen(), event.getGuiGraphics(),
                        event.getMouseX(), event.getMouseY());
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.KeyPressed.Pre event) ->
        {
            if (event.getScreen() instanceof net.minecraft.client.gui.screens.ChatScreen
                    && com.xiuming.xcore.client.ChatSuggestionController.onKey(event.getScreen(), event.getKeyCode(),
                            (event.getModifiers() & org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT) != 0))
            {
                event.setCanceled(true);
            }
        });

        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterTranslucentBlocks event) ->
                com.xiuming.xcore.client.Highlights.INSTANCE.renderVisibleAfterEntities(event.getPoseStack(), null));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterLevel event) ->
                com.xiuming.xcore.client.Highlights.INSTANCE.renderThrough(event.getPoseStack(), null));

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) ->
                com.xiuming.xcore.path.MinecraftPathViewControl.beginTick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) ->
        {
            final Minecraft minecraft = Minecraft.getInstance();
            DemoFeatures.tick(minecraft);
            com.xiuming.xcore.path.MinecraftPathViewControl.finishTick(minecraft);
            GradientDriver.tick(DemoConfig.store());
        });

        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) ->
                com.xiuming.xcore.client.HighlightLabelOverlay.INSTANCE.render(event.getGuiGraphics()));

        Runtime.getRuntime().addShutdownHook(new Thread(Bootstrap::shutdown, "xcore-log-flush"));
    }

    private static void registerModScreens()
    {
        ModList.get().forEachModContainer((modId, container) ->
        {
            if (modId == null || "xcore".equals(modId))
            {
                return;
            }

            final ConfigScreens.Entry entry = ConfigScreens.find(modId);

            if (entry == null || IConfigScreenFactory.getForMod(container.getModInfo()).isPresent())
            {
                return;
            }

            container.registerExtensionPoint(IConfigScreenFactory.class,
                    (owner, parent) -> new XCoreConfigScreen(entry.store(), parent));
        });
    }
}
