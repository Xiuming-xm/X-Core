package com.xiuming.xcore.client;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;

public final class ClientShaders
{
    private ClientShaders()
    {
    }

    public static ShaderInstance create(String name, VertexFormat format) throws java.io.IOException
    {
        return new ShaderInstance(Minecraft.getInstance().getResourceManager(),
                new ResourceLocation("xcore", name), format);
    }
}
