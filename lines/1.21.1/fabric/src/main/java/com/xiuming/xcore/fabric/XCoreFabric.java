package com.xiuming.xcore.fabric;

import com.xiuming.xcore.XCore;
import com.xiuming.xcore.impl.Bootstrap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class XCoreFabric implements ModInitializer
{
    @Override
    public void onInitialize()
    {
        XCore.installPlatform(new FabricPlatform());
        Bootstrap.start("fabric", FabricLoader.getInstance().getGameDir());
    }
}
