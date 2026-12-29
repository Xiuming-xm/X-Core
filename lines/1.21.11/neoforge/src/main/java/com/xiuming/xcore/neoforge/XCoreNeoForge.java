package com.xiuming.xcore.neoforge;

import com.xiuming.xcore.XCore;
import com.xiuming.xcore.impl.Bootstrap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;

@Mod("xcore")
public final class XCoreNeoForge
{
    public XCoreNeoForge(IEventBus modBus, ModContainer modContainer)
    {
        XCore.installPlatform(new NeoForgePlatform());
        Bootstrap.start("neoforge", FMLPaths.GAMEDIR.get());

        if (isClient())
        {
            XCoreNeoForgeClient.register(modBus, modContainer);
        }
    }

    private static boolean isClient()
    {
        try
        {

            final Class<?> env = Class.forName("net.neoforged.fml.loading.FMLEnvironment");
            try
            {
                return "CLIENT".equals(String.valueOf(env.getMethod("getDist").invoke(null)));
            }
            catch (NoSuchMethodException older)
            {
                return "CLIENT".equals(String.valueOf(env.getField("dist").get(null)));
            }
        }
        catch (ReflectiveOperationException absent)
        {
            return false;
        }
    }
}
