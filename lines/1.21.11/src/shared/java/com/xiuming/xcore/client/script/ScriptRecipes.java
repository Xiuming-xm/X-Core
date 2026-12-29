package com.xiuming.xcore.client.script;

import java.lang.reflect.Method;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;

public final class ScriptRecipes
{
    private ScriptRecipes()
    {
    }

    public static final class Result
    {
        public final double amount;
        public final String fluidId;
        public static final Result EMPTY = new Result(0.0D, "");

        public Result(double amount, String fluidId)
        {
            this.amount = amount;
            this.fluidId = fluidId == null ? "" : fluidId;
        }
    }

    public static Result lookup(Minecraft mc, String typeId, String itemId)
    {
        if (mc == null || mc.level == null || typeId == null || itemId == null)
        {
            return Result.EMPTY;
        }

        final Identifier typeRl = Identifier.tryParse(typeId);
        final Identifier itemRl = Identifier.tryParse(itemId);

        if (typeRl == null || itemRl == null)
        {
            return Result.EMPTY;
        }

        final Item item = BuiltInRegistries.ITEM.getValue(itemRl);

        if (item == null)
        {
            return Result.EMPTY;
        }

        final ItemStack stack = new ItemStack(item);

        final Object access = mc.level.recipeAccess();
        final Object recipes = invoke(access, "getRecipes");

        if (!(recipes instanceof Iterable))
        {
            return Result.EMPTY;
        }

        for (final Object entry : (Iterable<?>) recipes)
        {
            final Recipe<?> recipe = entry instanceof RecipeHolder ? ((RecipeHolder<?>) entry).value() : null;

            if (recipe == null)
            {
                continue;
            }

            final Identifier recipeType = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());

            if (!typeRl.equals(recipeType))
            {
                continue;
            }

            if (!matchesItem(recipe, itemId, stack))
            {
                continue;
            }

            final Result result = output(recipe);

            if (result.amount > 0.0D)
            {
                return result;
            }
        }

        return Result.EMPTY;
    }

    private static boolean matchesItem(Recipe<?> recipe, String itemId, ItemStack stack)
    {
        final Object ingredients = invoke(recipe, "getIngredients");

        if (ingredients instanceof Iterable)
        {
            boolean any = false;
            boolean all = true;

            for (final Object ingredient : (Iterable<?>) ingredients)
            {
                if (ingredient instanceof Ingredient)
                {
                    any = true;

                    if (!((Ingredient) ingredient).test(stack))
                    {
                        all = false;
                        break;
                    }
                }
            }

            if (any && all)
            {
                return true;
            }
        }

        final Object validItems = invoke(recipe, "getValidItems");

        if (validItems instanceof Iterable)
        {
            for (final Object value : (Iterable<?>) validItems)
            {
                if (value instanceof Item)
                {
                    final Identifier key = BuiltInRegistries.ITEM.getKey((Item) value);

                    if (key != null && itemId.equals(key.toString()))
                    {
                        return true;
                    }
                }
            }
        }

        final Object ingredient = invoke(recipe, "getIngredient");
        return ingredient instanceof Ingredient && ((Ingredient) ingredient).test(stack);
    }

    private static Result output(Recipe<?> recipe)
    {
        final String[] methods = {"getDisplayOutputFluid", "getOutputFluid", "getFluid"};

        for (final String name : methods)
        {
            final Object fluidStack = invoke(recipe, name);

            if (fluidStack == null)
            {
                continue;
            }

            final Integer amount = intValue(fluidStack, "getAmount", "amount");
            final Object fluid = value(fluidStack, "getFluid", "fluid");

            if (amount != null && amount.intValue() > 0 && fluid instanceof Fluid)
            {
                final Identifier key = BuiltInRegistries.FLUID.getKey((Fluid) fluid);
                return new Result(amount.intValue(), key == null ? "" : key.toString());
            }
        }

        return Result.EMPTY;
    }

    private static Integer intValue(Object target, String... names)
    {
        for (final String name : names)
        {
            final Object value = invoke(target, name);

            if (value instanceof Number)
            {
                return Integer.valueOf(((Number) value).intValue());
            }
        }

        return null;
    }

    private static Object value(Object target, String... names)
    {
        for (final String name : names)
        {
            final Object value = invoke(target, name);

            if (value != null)
            {
                return value;
            }
        }

        return null;
    }

    private static Object invoke(Object target, String name)
    {
        if (target == null)
        {
            return null;
        }

        try
        {
            final Method method = target.getClass().getMethod(name);
            return method.invoke(target);
        }
        catch (ReflectiveOperationException | RuntimeException ignored)
        {
            return null;
        }
    }
}
