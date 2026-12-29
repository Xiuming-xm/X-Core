package com.xiuming.xcore.client;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

final class NbtMatcher
{
    private NbtMatcher()
    {
    }

    static boolean matches(Tag required, Tag actual)
    {
        if (required == null || actual == null)
        {
            return false;
        }

        if (required instanceof CompoundTag requiredCompound)
        {
            if (!(actual instanceof CompoundTag actualCompound))
            {
                return false;
            }

            for (final String key : requiredCompound.getAllKeys())
            {
                final Tag wanted = requiredCompound.get(key);
                final Tag found = actualCompound.get(key);

                if (found == null || !matches(wanted, found))
                {
                    return false;
                }
            }

            return true;
        }

        if (required instanceof ListTag requiredList)
        {
            if (!(actual instanceof ListTag actualList))
            {
                return false;
            }

            if (requiredList.isEmpty())
            {
                return actualList.isEmpty();
            }

            if (requiredList.size() > actualList.size())
            {
                return false;
            }

            return matchList(requiredList, actualList, 0, new boolean[actualList.size()]);
        }

        if (required instanceof NumericTag requiredNumber && actual instanceof NumericTag actualNumber)
        {
            return Double.compare(requiredNumber.getAsDouble(), actualNumber.getAsDouble()) == 0;
        }

        if (required instanceof StringTag requiredString && actual instanceof StringTag actualString)
        {
            final String wanted = requiredString.getAsString();

            if (wanted.startsWith("re:"))
            {
                try
                {
                    return Pattern.compile(wanted.substring(3)).matcher(actualString.getAsString()).find();
                }
                catch (PatternSyntaxException ignored)
                {
                    return false;
                }
            }
        }

        return required.equals(actual);
    }

    static boolean matchesSnbtForTest(String required, String actual)
    {
        try
        {
            return matches(net.minecraft.nbt.TagParser.parseTag(required),
                    net.minecraft.nbt.TagParser.parseTag(actual));
        }
        catch (Throwable ignored)
        {
            return false;
        }
    }

    private static boolean matchList(ListTag required, ListTag actual, int index, boolean[] used)
    {
        if (index >= required.size())
        {
            return true;
        }

        final Tag wanted = required.get(index);

        for (int i = 0; i < actual.size(); i++)
        {
            if (!used[i] && matches(wanted, actual.get(i)))
            {
                used[i] = true;

                if (matchList(required, actual, index + 1, used))
                {
                    return true;
                }

                used[i] = false;
            }
        }

        return false;
    }
}
