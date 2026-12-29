package com.xiuming.xcore.client.hud;

import java.util.Arrays;
import java.util.List;

import com.xiuming.xcore.hud.HudAnchor;
import com.xiuming.xcore.hud.HudPlacement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public interface HudEditorTarget
{

    int[] measure(Minecraft minecraft);

    void renderPreview(GuiGraphics graphics, Minecraft minecraft, int x, int y);

    HudPlacement placement();

    void apply(HudPlacement placement);

    default List<HudAnchor> anchors()
    {
        return Arrays.asList(HudAnchor.values());
    }

    default HudPlacement defaultPlacement()
    {
        return null;
    }
}
