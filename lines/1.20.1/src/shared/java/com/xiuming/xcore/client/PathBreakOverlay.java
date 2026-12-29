package com.xiuming.xcore.client;

import java.util.List;

import com.xiuming.xcore.highlight.HighlightSpec;

import net.minecraft.core.BlockPos;

public final class PathBreakOverlay
{
    private static final String SCOPE = "xcore.path.break";
    private static final int CURRENT = 0xFFFF6A3D;
    private static final int PENDING = 0xFFFFD24A;
    private static final int MAX_PENDING = 32;

    private PathBreakOverlay()
    {
    }

    public static void clear()
    {
        Highlights.INSTANCE.clearScope(SCOPE);
    }

    public static void show(BlockPos current, List<BlockPos> pending)
    {
        Highlights.INSTANCE.clearScope(SCOPE);
        if (!PathOptions.breakHighlight())
        {
            return;
        }
        if (current != null)
        {
            thisSubmit(current, CURRENT, true);
        }
        if (pending == null)
        {
            return;
        }
        int count = 0;
        for (int i = 0; i < pending.size() && count < MAX_PENDING; i++)
        {
            final BlockPos pos = pending.get(i);
            if (pos == null || pos.equals(current))
            {
                continue;
            }
            thisSubmit(pos, PENDING, false);
            count++;
        }
    }

    private static void thisSubmit(BlockPos pos, int color, boolean active)
    {
        Highlights.INSTANCE.submit(HighlightSpec.box(pos.getX(), pos.getY(), pos.getZ(), 1.0F, 1.0F, 1.0F)
                .scope(SCOPE)
                .color(color)
                .lineWidth(active ? 3.0F : 2.0F)
                .throughWalls(true)
                .depthWrite(false)
                .pulse(active ? 0.35F : 0.0F)
                .fill(active ? 0.16F : 0.0F)
                .lineOpacity(active ? 1.0F : 0.85F)
                .build());
    }
}
