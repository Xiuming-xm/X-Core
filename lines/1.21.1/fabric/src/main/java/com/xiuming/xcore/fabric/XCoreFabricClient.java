package com.xiuming.xcore.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.xiuming.xcore.XCore;
import com.xiuming.xcore.client.ClientConfigUi;
import com.xiuming.xcore.client.ConfigTextBridge;
import com.xiuming.xcore.client.DemoConfig;
import com.xiuming.xcore.client.DemoFeatures;
import com.xiuming.xcore.client.GradientDriver;
import com.xiuming.xcore.client.Highlights;
import com.xiuming.xcore.client.MenuDevHarness;
import com.xiuming.xcore.impl.Bootstrap;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

public final class XCoreFabricClient implements ClientModInitializer
{

    private static final boolean AUTO_OPEN = Boolean.getBoolean("xcore.demo.open");

    private static final boolean DEBUG = Boolean.getBoolean("xcore.demo.debug");

    private int ticks;
    private static int dbgTicks;

    @Override
    public void onInitializeClient()
    {
        System.out.println("[XCORE] client init autoOpen=" + AUTO_OPEN);
        ConfigTextBridge.install();
        DemoConfig.init(FabricLoader.getInstance().getGameDir());
        XCore.installConfigUi(new ClientConfigUi((store, titleKey) -> new XCoreConfigScreen(store, null, titleKey)));
        DemoFeatures.install();
        DemoFeatures.registerBind();
        MenuDevHarness.install("fabric");

        net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.ALLOW_CHAT.register(
                message -> !com.xiuming.xcore.client.path.PathCommandService.consumeChat(message));

        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) ->
        {
            if (!(screen instanceof net.minecraft.client.gui.screens.ChatScreen))
            {
                return;
            }
            net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((s, graphics, mouseX, mouseY, tickDelta) ->
                    com.xiuming.xcore.client.ChatSuggestionController.render(s, graphics, mouseX, mouseY));
            net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.allowKeyPress(screen).register((s, key, scancode, modifiers) ->
                    !com.xiuming.xcore.client.ChatSuggestionController.onKey(s, key,
                            (modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT) != 0));
        });

        ClientTickEvents.START_CLIENT_TICK.register(com.xiuming.xcore.path.MinecraftPathViewControl::beginTick);
        ClientTickEvents.END_CLIENT_TICK.register(client ->
        {
            DemoFeatures.tick(client);
            com.xiuming.xcore.path.MinecraftPathViewControl.finishTick(client);
            GradientDriver.tick(DemoConfig.store());

            if (DEBUG)
            {
                dbgTicks++;
                if (dbgTicks <= 3 || dbgTicks % 40 == 0)
                {
                    System.out.println("[XCORE-DEBUG] tick=" + dbgTicks + " screen="
                            + (client.screen == null ? "null" : client.screen.getClass().getSimpleName())
                            + " overlay=" + client.getOverlay());
                }
            }

            if (AUTO_OPEN && client.screen instanceof net.minecraft.client.gui.screens.TitleScreen
                    && client.getOverlay() == null && this.ticks < 120)
            {
                this.ticks++;

                if (this.ticks == 40)
                {
                    client.setScreen(new XCoreConfigScreen(DemoConfig.store()));
                }
            }
        });

        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((graphics, tracker) ->
                com.xiuming.xcore.client.HighlightLabelOverlay.INSTANCE.render(graphics));

        WorldRenderEvents.LAST.register(context ->
        {
            final Vec3 camera = context.camera().getPosition();
            final PoseStack pose = context.matrixStack();
            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);
            Highlights.INSTANCE.renderVisibleAfterEntities(pose, context.consumers());
            Highlights.INSTANCE.renderThrough(pose, context.consumers());
            pose.popPose();
        });

        Runtime.getRuntime().addShutdownHook(new Thread(Bootstrap::shutdown, "xcore-log-flush"));
    }
}
