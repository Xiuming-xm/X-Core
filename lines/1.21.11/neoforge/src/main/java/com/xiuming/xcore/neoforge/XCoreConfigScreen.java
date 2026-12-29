package com.xiuming.xcore.neoforge;

import com.xiuming.xcore.client.ConfigScreenBase;
import com.xiuming.xcore.config.ConfigScreens;
import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.gui.GuiTheme;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class XCoreConfigScreen extends ConfigScreenBase
{
    public XCoreConfigScreen(ConfigStore store)
    {
        super(Component.literal(ConfigScreens.displayName(store)), store, null);
    }

    public XCoreConfigScreen(ConfigStore store, Screen parent)
    {
        super(Component.literal(ConfigScreens.displayName(store)), store, null, parent);
    }

    public XCoreConfigScreen(ConfigStore store, Screen parent, String titleKey)
    {
        super(titleKey == null || titleKey.isEmpty()
                ? Component.literal(ConfigScreens.displayName(store))
                : Component.translatable(titleKey), store, null, parent);
    }

    public XCoreConfigScreen(Component title, ConfigStore store, Screen parent, GuiTheme theme)
    {
        super(title, store, theme, parent);
    }

    @Override
    protected Screen createChildScreen(ConfigStore childStore, Component title, Screen parent, GuiTheme theme)
    {
        return new XCoreConfigScreen(title, childStore, parent, theme);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        return this.handleClick(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY)
    {
        return this.handleDrag(event.x(), event.y(), event.button(), dragX, dragY) || super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        return this.handleRelease(event.x(), event.y(), event.button()) || super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        return this.handleKey(event.key()) || super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event)
    {
        return this.handleKeyRelease(event.key()) || super.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event)
    {
        return this.handleChar((char) event.codepoint()) || super.charTyped(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY)
    {
        return this.handleScroll(mouseX, mouseY, deltaY);
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }
}
