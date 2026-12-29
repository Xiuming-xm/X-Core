package com.xiuming.xcore.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

final class UiSounds
{
    private static final String NAMESPACE = "xcore";
    private static final java.util.Map<String, Integer> PLAYED = new java.util.HashMap<String, Integer>();

    private UiSounds()
    {
    }

    static void hover()
    {
        play("hover", 1.0F, 0.20F);
    }

    static void click()
    {
        play("click", 1.0F, 0.38F);
    }

    static void open()
    {
        play("open", 1.0F, 0.30F);
    }

    static void close()
    {
        play("close", 1.0F, 0.30F);
    }

    private static void play(String id, float pitch, float volume)
    {
        if (!ConfigUiSettings.uiSounds())
        {
            return;
        }

        final Minecraft minecraft = Minecraft.getInstance();

        if (minecraft == null || minecraft.getSoundManager() == null)
        {
            return;
        }

        try
        {
            final SoundEvent event = SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(NAMESPACE, "ui." + id));
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
            final String key = "ui." + id;
            final Integer previous = PLAYED.get(key);
            PLAYED.put(key, Integer.valueOf(previous == null ? 1 : previous.intValue() + 1));
        }
        catch (Throwable ignored)
        {

        }
    }

    static int countForTest(String id)
    {
        final Integer count = PLAYED.get("ui." + id);
        return count == null ? 0 : count.intValue();
    }

    static void resetCountsForTest()
    {
        PLAYED.clear();
    }
}
