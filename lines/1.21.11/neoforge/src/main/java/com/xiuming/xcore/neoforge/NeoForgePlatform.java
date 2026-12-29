package com.xiuming.xcore.neoforge;

import com.xiuming.xcore.platform.Platform;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;

public final class NeoForgePlatform implements Platform
{
    @Override
    public String name()
    {
        return "neoforge";
    }

    @Override
    public String minecraftVersion()
    {
        try
        {
            return net.neoforged.fml.loading.VersionInfo.class
                    .getMethod("mcVersion")
                    .invoke(net.neoforged.fml.loading.FMLLoader.versionInfo())
                    .toString();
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
            final net.neoforged.fml.ModContainer container = ModList.get().getModContainerById(modId).orElse(null);

            if (container == null)
            {
                return "";
            }

            final IModInfo info = container.getModInfo();
            return info == null ? "" : info.getVersion().toString();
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
            final net.neoforged.fml.ModContainer container = ModList.get().getModContainerById(modId).orElse(null);

            if (container != null)
            {
                final IModInfo info = container.getModInfo();

                if (info != null && info.getDisplayName() != null && !info.getDisplayName().isEmpty())
                {
                    return info.getDisplayName();
                }
            }
        }
        catch (Throwable ignored)
        {

        }

        return String.valueOf(modId);
    }
}
