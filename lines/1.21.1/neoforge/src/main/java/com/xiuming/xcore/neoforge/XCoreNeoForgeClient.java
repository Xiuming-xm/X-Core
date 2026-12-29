package com.xiuming.xcore.neoforge;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4fStack;

final class XCoreNeoForgeClient
{

    private static final boolean AUTO_OPEN = Boolean.getBoolean("xcore.demo.open");
    private static int autoTicks;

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
        DemoFeatures.install();
        DemoFeatures.registerBind();
        MenuDevHarness.install("neoforge");

        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientChatEvent event) ->
        {
            if (com.xiuming.xcore.client.path.PathCommandService.consumeChat(event.getMessage()))
            {
                event.setCanceled(true);
            }
        });
        if (Boolean.getBoolean("xcore.selftest.pathcmd"))
        {
            PathCommandDevHarness.install();
        }
        if (Boolean.getBoolean("xcore.selftest.standardworld"))
        {
            StandardWorldPathHarness.install();
        }

        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.Render.Post event) ->
                com.xiuming.xcore.client.ChatSuggestionController.render(event.getScreen(), event.getGuiGraphics(),
                        event.getMouseX(), event.getMouseY()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.KeyPressed.Pre event) ->
        {
            if (com.xiuming.xcore.client.ChatSuggestionController.onKey(event.getScreen(), event.getKeyCode(),
                    (event.getModifiers() & org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT) != 0))
            {
                event.setCanceled(true);
            }
        });

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) ->
                com.xiuming.xcore.path.MinecraftPathViewControl.beginTick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) ->
        {
            final Minecraft minecraft = Minecraft.getInstance();
            DemoFeatures.tick(minecraft);
            com.xiuming.xcore.path.MinecraftPathViewControl.finishTick(minecraft);
            GradientDriver.tick(DemoConfig.store());

            if (AUTO_OPEN && minecraft.screen instanceof net.minecraft.client.gui.screens.TitleScreen
                    && minecraft.getOverlay() == null && autoTicks < 120)
            {
                autoTicks++;

                if (autoTicks == 40)
                {
                    minecraft.setScreen(new XCoreConfigScreen(DemoConfig.store()));
                }
            }
        });

        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent event) ->
        {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL)
            {
                return;
            }

            final Vec3 camera = event.getCamera().getPosition();
            final PoseStack pose = event.getPoseStack();
            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);

            final Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
            modelViewStack.pushMatrix();
            modelViewStack.identity();
            modelViewStack.mul(event.getModelViewMatrix());
            RenderSystem.applyModelViewMatrix();

            try
            {
                Highlights.INSTANCE.renderVisibleAfterEntities(pose, Minecraft.getInstance().renderBuffers().bufferSource());
                Highlights.INSTANCE.renderThrough(pose, Minecraft.getInstance().renderBuffers().bufferSource());
            }
            finally
            {
                modelViewStack.popMatrix();
                RenderSystem.applyModelViewMatrix();
                pose.popPose();
            }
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
