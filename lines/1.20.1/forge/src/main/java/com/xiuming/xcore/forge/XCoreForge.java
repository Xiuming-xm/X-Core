package com.xiuming.xcore.forge;

import com.xiuming.xcore.XCore;
import com.xiuming.xcore.impl.Bootstrap;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod("xcore")
public final class XCoreForge
{
    public XCoreForge()
    {
        XCore.installPlatform(new ForgePlatform());
        Bootstrap.start("forge", FMLPaths.GAMEDIR.get());

        if (isClient())
        {
            XCoreForgeClient.register(ModLoadingContext.get());
        }
    }

    private static boolean isClient()
    {
        try
        {
            return "CLIENT".equals(String.valueOf(FMLEnvironment.class.getField("dist").get(null)));
        }
        catch (ReflectiveOperationException absent)
        {
            return false;
        }
    }
}
