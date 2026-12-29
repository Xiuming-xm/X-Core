package com.xiuming.xcore.client.script;

import java.util.ArrayList;
import java.util.List;

import com.xiuming.xcore.client.ScriptAccess;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class ScriptFilters
{
    private ScriptFilters()
    {
    }

    public static List<String> lines(String text)
    {
        final List<String> out = new ArrayList<String>();

        if (text == null)
        {
            return out;
        }

        for (final String line : text.split("\\r?\\n"))
        {
            final String trimmed = line.trim();

            if (!trimmed.isEmpty())
            {
                out.add(trimmed);
            }
        }

        return out;
    }

    public static String itemId(ItemStack stack)
    {
        if (stack == null || stack.isEmpty())
        {
            return "";
        }

        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static String blockId(BlockState state)
    {
        return state == null ? "" : BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    public static CompoundTag stackTag(ItemStack stack)
    {
        if (stack == null || stack.isEmpty())
        {
            return null;
        }

        final CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : data.copyTag();
    }

    public static String stackTagText(ItemStack stack)
    {
        final CompoundTag tag = stackTag(stack);
        return tag == null || tag.isEmpty() ? "" : tag.toString();
    }

    public static boolean itemMatches(ItemStack stack, String filter)
    {
        if (stack == null || stack.isEmpty() || filter == null || filter.trim().isEmpty())
        {
            return false;
        }

        for (final String raw : filter.split("\\|"))
        {
            if (itemMatchesOne(stack, raw.trim()))
            {
                return true;
            }
        }

        return false;
    }

    private static boolean itemMatchesOne(ItemStack stack, String alternative)
    {
        if (alternative.isEmpty())
        {
            return false;
        }

        String base = alternative;
        String nbt = null;
        final int brace = alternative.indexOf('{');

        if (brace >= 0)
        {
            base = alternative.substring(0, brace).trim();
            nbt = alternative.substring(brace);
        }

        boolean ok;

        if ("*".equals(base))
        {
            ok = true;
        }
        else if (base.startsWith("#"))
        {
            final ResourceLocation rl = ResourceLocation.tryParse(base.substring(1));
            ok = rl != null && stack.is(TagKey.create(net.minecraft.core.registries.Registries.ITEM, rl));
        }
        else
        {
            final ResourceLocation rl = ResourceLocation.tryParse(base);
            ok = rl != null && rl.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        }

        if (!ok || nbt == null)
        {
            return ok;
        }

        final CompoundTag required = ScriptAccess.parseSnbt(nbt);

        if (required == null)
        {
            return false;
        }

        final CompoundTag actual = stackTag(stack);
        return actual != null && ScriptAccess.nbtMatches(required, actual);
    }

    public static boolean blockMatches(BlockState state, String filter)
    {
        if (state == null || filter == null || filter.trim().isEmpty())
        {
            return false;
        }

        for (final String line : lines(filter))
        {
            for (final String alt : line.split("\\|"))
            {
                if (ScriptAccess.blockMatches(state, alt.trim()))
                {
                    return true;
                }
            }
        }

        return false;
    }

    public static boolean entityMatches(Entity entity, String selector)
    {
        if (entity == null || selector == null || selector.trim().isEmpty())
        {
            return false;
        }

        for (final String line : lines(selector))
        {
            for (final String raw : line.split("\\|"))
            {
                if (entityMatchesOne(entity, raw.trim()))
                {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean entityMatchesOne(Entity entity, String alternative)
    {
        if (alternative.isEmpty())
        {
            return false;
        }

        if (alternative.startsWith("!"))
        {
            return !entityMatchesOne(entity, alternative.substring(1).trim());
        }

        if ("*".equals(alternative))
        {
            return true;
        }

        if (alternative.startsWith("name:"))
        {
            return entity.getName().getString().contains(alternative.substring(5));
        }

        if (alternative.startsWith("#"))
        {
            final ResourceLocation rl = ResourceLocation.tryParse(alternative.substring(1));
            return rl != null && entity.getType().is(TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, rl));
        }

        final ResourceLocation rl = ResourceLocation.tryParse(alternative);
        return rl != null && rl.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }
}
