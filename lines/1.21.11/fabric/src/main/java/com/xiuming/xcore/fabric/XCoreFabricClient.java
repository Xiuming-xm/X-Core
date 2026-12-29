package com.xiuming.xcore.fabric;

import com.xiuming.xcore.XCore;
import com.xiuming.xcore.client.ClientConfigUi;
import com.xiuming.xcore.client.ConfigTextBridge;
import com.xiuming.xcore.client.DemoConfig;
import com.xiuming.xcore.client.DemoFeatures;
import com.xiuming.xcore.client.GradientDriver;
import com.xiuming.xcore.impl.Bootstrap;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;

public final class XCoreFabricClient implements ClientModInitializer
{
    @Override
    public void onInitializeClient()
    {

        com.xiuming.xcore.client.Highlights.registerPipelinesFabric();

        com.xiuming.xcore.client.sdf.SdfPipelines.registerFabric();
        ConfigTextBridge.install();
        DemoConfig.init(FabricLoader.getInstance().getGameDir());
        XCore.installConfigUi(new ClientConfigUi((store, titleKey) -> new XCoreConfigScreen(store, null, titleKey)));
        DemoFeatures.install();
        DemoFeatures.registerBind();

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
            net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) ->
                    !com.xiuming.xcore.client.ChatSuggestionController.onKey(s, event.key(),
                            (event.modifiers() & org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT) != 0));
        });

        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((graphics, tracker) ->
                com.xiuming.xcore.client.HighlightLabelOverlay.INSTANCE.render(graphics));

        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(context ->
                com.xiuming.xcore.client.Highlights.INSTANCE.renderVisibleAfterEntities(context.matrices(), context.consumers()));
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.END_MAIN.register(context ->
                com.xiuming.xcore.client.Highlights.INSTANCE.renderThrough(context.matrices(), context.consumers()));

        ClientTickEvents.START_CLIENT_TICK.register(com.xiuming.xcore.path.MinecraftPathViewControl::beginTick);
        ClientTickEvents.END_CLIENT_TICK.register(client ->
        {
            DemoFeatures.tick(client);
            com.xiuming.xcore.path.MinecraftPathViewControl.finishTick(client);
            GradientDriver.tick(DemoConfig.store());
        });

        Runtime.getRuntime().addShutdownHook(new Thread(Bootstrap::shutdown, "xcore-log-flush"));
    }
}
