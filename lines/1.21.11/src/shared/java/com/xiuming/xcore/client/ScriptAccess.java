package com.xiuming.xcore.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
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

        if (required == null)
        {
            return true;
        }

        if (actual == null)
        {
            return false;
        }

        if (required instanceof CompoundTag)
        {
            if (!(actual instanceof CompoundTag))
            {
                return false;
            }

            final CompoundTag req = (CompoundTag) required;
            final CompoundTag act = (CompoundTag) actual;

            for (final String key : req.keySet())
            {
                if (!act.contains(key) || !nbtMatches(req.get(key), act.get(key)))
                {
                    return false;
                }
            }

            return true;
        }

        if (required instanceof ListTag)
        {
            if (!(actual instanceof ListTag))
            {
                return false;
            }

            final ListTag req = (ListTag) required;
            final ListTag act = (ListTag) actual;

            if (act.size() < req.size())
            {
                return false;
            }

            for (int i = 0; i < req.size(); i++)
            {
                if (!nbtMatches(req.get(i), act.get(i)))
                {
                    return false;
                }
            }

            return true;
        }

        return required.equals(actual);
    }

    public static CompoundTag parseSnbt(String text)
    {
        if (text == null || text.trim().isEmpty())
        {
            return null;
        }

        try
        {
            final Tag tag = TagParser.parseCompoundFully(text);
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
