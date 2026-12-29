package com.xiuming.xcore.client.script;

import java.util.function.Consumer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ScriptTextInputScreen extends Screen
{
    private final Screen parent;
    private final String prompt;
    private final String hint;
    private final String initial;
    private final Consumer<String> onOk;
    private EditBox box;

    public ScriptTextInputScreen(Screen parent, String prompt, String hint, String initial, Consumer<String> onOk)
    {
        super(Component.literal(prompt == null ? "" : prompt));
        this.parent = parent;
        this.prompt = prompt == null ? "" : prompt;
        this.hint = hint == null ? "" : hint;
        this.initial = initial == null ? "" : initial;
        this.onOk = onOk;
    }

    @Override
    protected void init()
    {
        this.box = new EditBox(this.font, this.width / 2 - 150, this.height / 2 - 8, 300, 20, Component.empty());
        this.box.setMaxLength(512);
        this.box.setValue(this.initial);
        this.box.setBordered(true);
        this.box.setFocused(true);
        this.addRenderableWidget(this.box);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        graphics.fill(0, 0, this.width, this.height, 0xC0000000);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.prompt, this.width / 2, this.height / 2 - 44, ScriptUi.TEXT);
        int y = this.height / 2 - 28;

        for (final String line : this.hint.split("\n"))
        {
            if (!line.isEmpty())
            {
                graphics.drawCenteredString(this.font, ScriptUi.clip(this.font, line, this.width - 40), this.width / 2, y, ScriptUi.DIM);
            }

            y += 10;
        }

        graphics.drawCenteredString(this.font, ScriptUi.tr("xcore.script.text.21785b31bf"), this.width / 2, this.height / 2 + 20, ScriptUi.DIM);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers)
    {
        if (keyCode == 257 || keyCode == 335)
        {
            this.submit();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void submit()
    {
        final String value = this.box == null ? "" : this.box.getValue();

        if (this.onOk != null)
        {
            this.onOk.accept(value);
        }

        if (this.minecraft != null && this.parent != null)
        {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public void onClose()
    {
        if (this.minecraft != null && this.parent != null)
        {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }
}
