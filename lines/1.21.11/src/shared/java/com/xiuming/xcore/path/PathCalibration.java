package com.xiuming.xcore.path;

import com.xiuming.xcore.config.ConfigStore;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class PathCalibration
{
    private static PlayerMotionProbe probe;

    private PathCalibration()
    {
    }

    public static void trigger(ConfigStore store)
    {
        final Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null)
        {
            return;
        }
        if (probe != null && probe.running())
        {
            notice(mc, "正在测量玩家移动数据...");
            return;
        }
        if (com.xiuming.xcore.client.path.PathCommandService.isActive())
        {
            notice(mc, "有寻路任务正在运行，请先 #stop 再测量");
            return;
        }
        probe = new PlayerMotionProbe();
        if (!probe.canStart(mc))
        {
            notice(mc, probe.message().isEmpty() ? "当前不能测量：需要站在安全平地" : probe.message());
            return;
        }
        if (mc.screen != null)
        {
            mc.setScreen(null);
        }
        if (!probe.start(mc))
        {
            notice(mc, probe.message());
            return;
        }
        notice(mc, "开始测量玩家移动数据（走/疾跑/跳）...");
    }

    public static void tick(Minecraft mc)
    {
        if (probe == null)
        {
            return;
        }
        if (probe.running())
        {
            probe.tick(mc);
            if (!probe.running())
            {
                notice(mc, probe.message());
            }
        }
    }

    public static boolean running()
    {
        return probe != null && probe.running();
    }

    public static boolean calibrated(Minecraft mc)
    {
        return probe != null && probe.isCurrent(mc);
    }

    public static MoveProfile profile()
    {
        return probe == null ? null : probe.profile();
    }

    public static String message()
    {
        return probe == null ? "" : probe.message();
    }

    public static void applyTo(MinecraftMoveSimulation simulation, Minecraft mc)
    {
        if (simulation != null && calibrated(mc))
        {
            simulation.setMeasuredProfile(probe.profile());
        }
    }

    public static void reset()
    {
        probe = null;
    }

    private static void notice(Minecraft mc, String text)
    {
        if (mc != null && mc.player != null)
        {
            mc.player.displayClientMessage(Component.literal(text == null ? "" : text), true);
        }
    }
}
