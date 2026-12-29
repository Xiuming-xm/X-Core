package com.xiuming.xcore.fabric;

import com.xiuming.xcore.platform.Platform;
import net.fabricmc.loader.api.FabricLoader;

public final class FabricPlatform implements Platform
{
    @Override
    public String name()
    {
        return "fabric";
    }

    @Override
    public String minecraftVersion()
    {
        try
        {
            return FabricLoader.getInstance()
                    .getModContainer("minecraft")
                    .map(c -> c.getMetadata().getVersion().getFriendlyString())
                    .orElse("unknown");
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
            return FabricLoader.getInstance().isModLoaded(modId);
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
            return FabricLoader.getInstance()
                    .getModContainer(modId)
                    .map(c -> c.getMetadata().getVersion().getFriendlyString())
                    .orElse("");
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
            return FabricLoader.getInstance()
                    .getModContainer(modId)
                    .map(c -> c.getMetadata().getName())
                    .orElse(String.valueOf(modId));
        }
        catch (Throwable ignored)
        {
            return String.valueOf(modId);
        }
    }
}
