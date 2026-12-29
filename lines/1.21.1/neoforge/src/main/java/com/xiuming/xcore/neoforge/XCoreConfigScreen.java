package com.xiuming.xcore.neoforge;

import com.xiuming.xcore.client.ConfigScreenBase;
import com.xiuming.xcore.config.ConfigScreens;
import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.gui.GuiTheme;
import net.minecraft.client.gui.screens.Screen;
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
    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        return this.handleClick(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY)
    {
        return this.handleDrag(mouseX, mouseY, button, dragX, dragY) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button)
    {
        return this.handleRelease(mouseX, mouseY, button) || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers)
    {
        return this.handleKey(keyCode) || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers)
    {
        return this.handleKeyRelease(keyCode) || super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char typed, int modifiers)
    {
        return this.handleChar(typed) || super.charTyped(typed, modifiers);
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
