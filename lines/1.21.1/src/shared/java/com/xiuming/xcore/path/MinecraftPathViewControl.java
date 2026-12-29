package com.xiuming.xcore.path;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public final class MinecraftPathViewControl
{
    private static boolean active;
    private static boolean inTick;
    private static float viewYaw;
    private static float viewPitch;
    private static float controlYaw;
    private static float controlPitch;

    private MinecraftPathViewControl()
    {
    }

    public static boolean active()
    {
        return active;
    }

    public static void activate(Minecraft mc)
    {
        if (active || mc == null || mc.player == null)
        {
            return;
        }
        viewYaw = mc.player.getYRot();
        viewPitch = mc.player.getXRot();
        controlYaw = viewYaw;
        controlPitch = viewPitch;
        inTick = false;
        active = true;
    }

    public static void deactivate(Minecraft mc)
    {
        if (!active)
        {
            return;
        }
        active = false;
        final boolean restoreNow = inTick;
        inTick = false;
        if (mc != null && mc.player != null && restoreNow)
        {
            restoreView(mc.player);
        }
    }

    public static void setControlYaw(float yaw)
    {
        if (active)
        {
            controlYaw = yaw;
        }
    }

    public static void setControlPitch(float pitch)
    {
        if (active)
        {
            controlPitch = pitch;
        }
    }

    public static float controlYaw()
    {
        return controlYaw;
    }

    public static void beginTick(Minecraft mc)
    {
        if (!active || mc == null || mc.player == null)
        {
            return;
        }
        viewYaw = mc.player.getYRot();
        viewPitch = mc.player.getXRot();
        mc.player.setYRot(controlYaw);
        mc.player.setXRot(controlPitch);
        inTick = true;
    }

    public static void finishTick(Minecraft mc)
    {
        if (!inTick)
        {
            return;
        }
        inTick = false;
        if (mc == null || mc.player == null)
        {
            return;
        }
        restoreView(mc.player);
    }

    private static void restoreView(LocalPlayer player)
    {
        player.setYRot(viewYaw);
        player.setXRot(viewPitch);
        player.yRotO = viewYaw;
        player.xRotO = viewPitch;
        player.setYHeadRot(viewYaw);
        player.yHeadRotO = viewYaw;
    }
}
