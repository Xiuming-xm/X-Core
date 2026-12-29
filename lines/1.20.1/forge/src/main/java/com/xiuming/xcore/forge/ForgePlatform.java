package com.xiuming.xcore.forge;

import com.xiuming.xcore.platform.Platform;
import net.minecraftforge.fml.ModList;

public final class ForgePlatform implements Platform
{
    @Override
    public String name()
    {
        return "forge";
    }

    @Override
    public String minecraftVersion()
    {
        try
        {

            final Object version = Class.forName("net.minecraftforge.fml.loading.FMLLoader")
                    .getMethod("versionInfo").invoke(null);
            final Object mc = version.getClass().getMethod("mcVersion").invoke(version);
            return String.valueOf(mc);
        }
        catch (Throwable ignored)
        {
            return "unknown";
        }
    }

    @Override
    public boolean isModLoaded(String modId)
    {
        try
        {
            return ModList.get().isLoaded(modId);
        }
        catch (Throwable ignored)
        {
            return false;
        }
    }

    @Override
    public String modVersion(String modId)
    {
        try
        {
            return ModList.get().getModContainerById(modId)
                    .map(c -> c.getModInfo().getVersion().toString()).orElse("");
        }
        catch (Throwable ignored)
        {
            return "";
        }
    }

    @Override
    public String modName(String modId)
    {
        try
        {
            return ModList.get().getModContainerById(modId)
                    .map(container -> container.getModInfo().getDisplayName())
                    .filter(name -> name != null && !name.isEmpty())
                    .orElse(String.valueOf(modId));
        }
        catch (Throwable ignored)
        {
            return String.valueOf(modId);
        }
    }
}
