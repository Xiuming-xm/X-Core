package com.xiuming.xcore.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.level.block.state.BlockState;

public final class ScriptAccess
{
    private ScriptAccess()
    {
    }

    public static boolean blockMatches(BlockState state, String entry)
    {
        try
        {
            return ListTargets.blockStateMatches(state, entry);
        }
        catch (RuntimeException error)
        {
            return false;
        }
    }

    public static boolean nbtMatches(Tag required, Tag actual)
    {
        return NbtMatcher.matches(required, actual);
    }

    public static CompoundTag parseSnbt(String text)
    {
        if (text == null || text.trim().isEmpty())
        {
            return null;
        }

        try
        {
            final Tag tag = TagParser.parseTag(text);
            return tag instanceof CompoundTag ? (CompoundTag) tag : null;
        }
        catch (RuntimeException error)
        {
            return null;
        }
        catch (Exception error)
        {
            return null;
        }
    }
}
