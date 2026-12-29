package com.xiuming.xcore.path;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;

public final class MinecraftPathBreakRules
{
    private MinecraftPathBreakRules()
    {
    }

    public static boolean isProtected(BlockState state)
    {
        return state != null && state.hasBlockEntity();
    }

    public static boolean canBreakNow(Player player)
    {
        if (player == null || !player.isAlive() || player.isSpectator() || !player.mayBuild())
        {
            return false;
        }

        final Minecraft mc = Minecraft.getInstance();
        return mc == null || mc.gameMode == null || mc.gameMode.getPlayerMode() != GameType.ADVENTURE;
    }
}
