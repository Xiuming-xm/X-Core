package com.xiuming.xcore.forge;

import com.xiuming.xcore.XCore;
import com.xiuming.xcore.client.ClientConfigUi;
import com.xiuming.xcore.client.ConfigTextBridge;
import com.xiuming.xcore.client.DemoConfig;
import com.xiuming.xcore.client.DemoFeatures;
import com.xiuming.xcore.client.GradientDriver;
import com.xiuming.xcore.client.Highlights;
import com.xiuming.xcore.client.MenuDevHarness;
import com.xiuming.xcore.config.ConfigScreens;
import com.xiuming.xcore.impl.Bootstrap;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;

final class XCoreForgeClient
{

    private static int autoOpenTicks;

    private XCoreForgeClient()
    {
    }

    static void register(ModLoadingContext context)
    {
        ConfigTextBridge.install();
        DemoConfig.init(FMLPaths.GAMEDIR.get());
        XCore.installConfigUi(new ClientConfigUi((store, titleKey) -> new XCoreConfigScreen(store, null, titleKey)));

        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(
                        (mc, parent) -> new XCoreConfigScreen(DemoConfig.store(), parent)));
        FMLJavaModLoadingContext.get().getModEventBus().addListener(XCoreForgeClient::registerModScreens);
        DemoFeatures.install();
        DemoFeatures.registerBind();
        MenuDevHarness.install("forge");

        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.ClientChatEvent event) ->
        {
            if (com.xiuming.xcore.client.path.PathCommandService.consumeChat(event.getMessage()))
            {
                event.setCanceled(true);
            }
        });

        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.ScreenEvent.Render.Post event) ->
        {
            if (event.getScreen() instanceof net.minecraft.client.gui.screens.ChatScreen)
            {
                com.xiuming.xcore.client.ChatSuggestionController.render(event.getScreen(), event.getGuiGraphics(),
                        event.getMouseX(), event.getMouseY());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.ScreenEvent.KeyPressed.Pre event) ->
        {
            if (event.getScreen() instanceof net.minecraft.client.gui.screens.ChatScreen
                    && com.xiuming.xcore.client.ChatSuggestionController.onKey(event.getScreen(), event.getKeyCode(),
                            (event.getModifiers() & org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT) != 0))
            {
                event.setCanceled(true);
            }
        });

        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) ->
        {
            if (event.phase == TickEvent.Phase.START)
            {
                com.xiuming.xcore.path.MinecraftPathViewControl.beginTick(Minecraft.getInstance());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) ->
        {
            if (event.phase != TickEvent.Phase.END)
            {
                return;
            }

            final Minecraft minecraft = Minecraft.getInstance();
            DemoFeatures.tick(minecraft);
            com.xiuming.xcore.path.MinecraftPathViewControl.finishTick(minecraft);
            GradientDriver.track(DemoConfig.store());
            GradientDriver.tickAll();

            final boolean allowWorld = Boolean.getBoolean("xcore.demo.open_in_world");
            if (Boolean.getBoolean("xcore.demo.open") && minecraft.getOverlay() == null && autoOpenTicks < 120
                    && (allowWorld || minecraft.screen instanceof net.minecraft.client.gui.screens.TitleScreen))
            {
                autoOpenTicks++;

                if (autoOpenTicks == 40)
                {
                    minecraft.setScreen(new XCoreConfigScreen(DemoConfig.store(), null));
                }
            }
        });

        MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent event) ->
        {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS)
            {
                return;
            }

            final Vec3 camera = event.getCamera().getPosition();
            final com.mojang.blaze3d.vertex.PoseStack pose = event.getPoseStack();
            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);
            Highlights.INSTANCE.renderVisibleAfterEntities(pose, Minecraft.getInstance().renderBuffers().bufferSource());
            Highlights.INSTANCE.renderThrough(pose, Minecraft.getInstance().renderBuffers().bufferSource());
            pose.popPose();
        });

        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderGuiEvent.Post event) ->
                com.xiuming.xcore.client.HighlightLabelOverlay.INSTANCE.render(event.getGuiGraphics()));

        Runtime.getRuntime().addShutdownHook(new Thread(Bootstrap::shutdown, "xcore-log-flush"));
    }

    private static void registerModScreens(FMLLoadCompleteEvent event)
    {
        ModList.get().forEachModContainer((modId, container) ->
        {
            if (modId == null || "xcore".equals(modId))
            {
                return;
            }

            final ConfigScreens.Entry entry = ConfigScreens.find(modId);

            if (entry == null || ConfigScreenHandler.getScreenFactoryFor(container.getModInfo()).isPresent())
            {
                return;
            }

            container.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                    () -> new ConfigScreenHandler.ConfigScreenFactory(
                            (mc, parent) -> new XCoreConfigScreen(entry.store(), parent)));
        });
    }
}
