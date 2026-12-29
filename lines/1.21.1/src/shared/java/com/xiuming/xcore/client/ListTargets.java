package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.xiuming.xcore.config.ListKind;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

final class ListTargets
{

    static final class StateOption
    {
        final String name;
        final List<String> values;

        StateOption(String name, List<String> values)
        {
            this.name = name;
            this.values = values;
        }
    }

    static final class Style
    {
        final int color;
        final boolean through;
        final int width;
        final int fillOpacity;
        final int lineOpacity;

        final boolean throughInherit;

        final boolean renderFaces;

        final boolean facesInherit;

        Style(int color, boolean through, int width, int fillOpacity, int lineOpacity)
        {
            this(color, through, width, fillOpacity, lineOpacity, false, true, true);
        }

        Style(int color, boolean through, int width, int fillOpacity, int lineOpacity, boolean throughInherit)
        {
            this(color, through, width, fillOpacity, lineOpacity, throughInherit, true, true);
        }

        Style(int color, boolean through, int width, int fillOpacity, int lineOpacity, boolean throughInherit,
                boolean renderFaces, boolean facesInherit)
        {
            this.color = color;
            this.through = through;
            this.width = width;
            this.fillOpacity = fillOpacity;
            this.lineOpacity = lineOpacity;
            this.throughInherit = throughInherit;
            this.renderFaces = renderFaces;
            this.facesInherit = facesInherit;
        }

        static Style of(int color, boolean through, int width, int fillOpacity, int lineOpacity)
        {
            return of(color, through, width, fillOpacity, lineOpacity, false, true, true);
        }

        static Style of(int color, boolean through, int width, int fillOpacity, int lineOpacity, boolean throughInherit)
        {
            return of(color, through, width, fillOpacity, lineOpacity, throughInherit, true, true);
        }

        static Style of(int color, boolean through, int width, int fillOpacity, int lineOpacity,
                boolean throughInherit, boolean renderFaces, boolean facesInherit)
        {
            return new Style(color, through, clamp(width, 1, 6), fillOpacity < 0 ? 0 : Math.min(100, fillOpacity),
                    lineOpacity < 0 ? 0 : Math.min(100, lineOpacity), throughInherit, renderFaces, facesInherit);
        }

        Style inheritThrough(Style global)
        {
            if (!this.throughInherit && !this.facesInherit)
            {
                return this;
            }

            return new Style(this.color, this.throughInherit ? global.through : this.through, this.width,
                    this.fillOpacity, this.lineOpacity, this.throughInherit,
                    this.facesInherit ? global.renderFaces : this.renderFaces, this.facesInherit);
        }

        String format()
        {
            final String base = String.format(java.util.Locale.ROOT, "#%08X,%d,%d,%d,%d",
                    Integer.valueOf(this.color), Integer.valueOf(this.through ? 1 : 0), Integer.valueOf(this.width),
                    Integer.valueOf(this.fillOpacity), Integer.valueOf(this.lineOpacity));

            if (!this.facesInherit)
            {
                return base + "," + (this.throughInherit ? "0" : "1") + "," + (this.renderFaces ? "1" : "0");
            }

            return this.throughInherit ? base : base + ",1";
        }

        @Override
        public boolean equals(Object other)
        {
            if (!(other instanceof Style))
            {
                return false;
            }

            final Style style = (Style) other;
            return this.color == style.color && this.through == style.through && this.width == style.width
                    && this.fillOpacity == style.fillOpacity && this.lineOpacity == style.lineOpacity
                    && this.throughInherit == style.throughInherit && this.renderFaces == style.renderFaces
                    && this.facesInherit == style.facesInherit;
        }

        @Override
        public int hashCode()
        {
            int result = this.color;
            result = 31 * result + (this.through ? 1 : 0);
            result = 31 * result + this.width;
            result = 31 * result + this.fillOpacity;
            result = 31 * result + this.lineOpacity;
            result = 31 * result + (this.throughInherit ? 1 : 0);
            result = 31 * result + (this.renderFaces ? 1 : 0);
            result = 31 * result + (this.facesInherit ? 1 : 0);
            return result;
        }

        private static int clamp(int value, int min, int max)
        {
            return Math.max(min, Math.min(max, value));
        }
    }

    private static final String STYLE_MARK = "|g=";

    private ListTargets()
    {
    }

    static String base(ListKind kind, String entry)
    {
        if (kind == null || !kind.supportsDetail() || entry == null)
        {
            return entry == null ? "" : entry;
        }

        final String core = core(entry);
        final int at = detailStart(core);
        return at < 0 ? core : core.substring(0, at);
    }

    static String detail(ListKind kind, String entry)
    {
        if (kind == null || !kind.supportsDetail() || entry == null)
        {
            return "";
        }

        final String core = core(entry);
        final int at = detailStart(core);
        return at < 0 ? "" : core.substring(at);
    }

    static String join(String base, String detail)
    {
        if (detail == null || detail.isEmpty())
        {
            return base == null ? "" : base;
        }

        return (base == null ? "" : base) + detail;
    }

    static boolean hasStyle(String entry)
    {
        return styleStart(entry) >= 0;
    }

    static String core(String entry)
    {
        if (entry == null)
        {
            return "";
        }

        final int at = styleStart(entry);
        return at < 0 ? entry : entry.substring(0, at);
    }

    static Style style(String entry)
    {
        final int at = styleStart(entry);

        if (at < 0)
        {
            return null;
        }

        return parseStyle(entry.substring(at + STYLE_MARK.length()));
    }

    static String withStyle(String entry, Style style)
    {
        final String core = core(entry);
        return style == null ? core : core + STYLE_MARK + style.format();
    }

    static String clearStyle(String entry)
    {
        return core(entry);
    }

    private static int styleStart(String entry)
    {
        if (entry == null || entry.isEmpty())
        {
            return -1;
        }

        final int markLength = STYLE_MARK.length();
        boolean quoted = false;
        int braces = 0;
        int brackets = 0;
        int found = -1;

        for (int i = 0; i < entry.length(); i++)
        {
            final char c = entry.charAt(i);

            if (quoted)
            {
                if (c == '\\' && i + 1 < entry.length())
                {
                    i++;
                }
                else if (c == '"')
                {
                    quoted = false;
                }

                continue;
            }

            if (c == '"')
            {
                quoted = true;
            }
            else if (c == '{')
            {
                braces++;
            }
            else if (c == '}')
            {
                braces--;
            }
            else if (c == '[')
            {
                brackets++;
            }
            else if (c == ']')
            {
                brackets--;
            }
            else if (braces == 0 && brackets == 0 && i + markLength <= entry.length()
                    && entry.startsWith(STYLE_MARK, i))
            {
                found = i;
            }
        }

        return found;
    }

    private static Style parseStyle(String encoded)
    {
        if (encoded == null)
        {
            return null;
        }

        final String[] parts = encoded.split(",", -1);

        if (parts.length != 5 && parts.length != 6 && parts.length != 7)
        {
            return null;
        }

        final String color = parts[0].trim();

        if (color.length() != 9 || color.charAt(0) != '#')
        {
            return null;
        }

        final String through = parts[1].trim();

        if (!"0".equals(through) && !"1".equals(through))
        {
            return null;
        }

        try
        {
            final long argb = Long.parseLong(color.substring(1), 16);
            final int width = Integer.parseInt(parts[2].trim());
            final int fill = Integer.parseInt(parts[3].trim());
            final int line = Integer.parseInt(parts[4].trim());
            boolean throughInherit = true;
            boolean renderFaces = true;
            boolean facesInherit = true;

            if (parts.length >= 6)
            {
                final String override = parts[5].trim();

                if (!"0".equals(override) && !"1".equals(override))
                {
                    return null;
                }

                throughInherit = "0".equals(override);
            }

            if (parts.length == 7)
            {
                final String faces = parts[6].trim();

                if (!"0".equals(faces) && !"1".equals(faces))
                {
                    return null;
                }

                renderFaces = "1".equals(faces);
                facesInherit = false;
            }

            if (argb < 0L || argb > 0xFFFFFFFFL || width < 1 || width > 6 || fill < 0 || fill > 100
                    || line < 0 || line > 100)
            {
                return null;
            }

            return new Style((int) argb, "1".equals(through), width, fill, line, throughInherit, renderFaces,
                    facesInherit);
        }
        catch (Throwable ignored)
        {
            return null;
        }
    }

    private static int detailStart(String entry)
    {
        final int bracket = entry.indexOf('[');
        final int brace = entry.indexOf('{');

        if (bracket < 0)
        {
            return brace;
        }

        return brace < 0 ? bracket : Math.min(bracket, brace);
    }

    static ResourceLocation parseId(String text)
    {
        try
        {
            return text.indexOf(':') < 0 ? ResourceLocation.withDefaultNamespace(text) : ResourceLocation.parse(text);
        }
        catch (Throwable ignored)
        {
            return null;
        }
    }

    static boolean valid(ListKind kind, String entry)
    {
        if (entry == null || entry.isEmpty())
        {
            return false;
        }

        if (styleStart(entry) >= 0 && style(entry) == null)
        {
            return false;
        }

        final String base = base(kind, entry);
        final String detail = detail(kind, entry);

        if (base.isEmpty())
        {
            return false;
        }

        if (base.startsWith("#"))
        {
            if (!kind.acceptsTags() || !detail.isEmpty())
            {
                return false;
            }

            return parseId(base.substring(1)) != null;
        }

        final ResourceLocation id = parseId(base);

        if (id == null)
        {
            return false;
        }

        if (kind == ListKind.BLOCK_TARGET)
        {
            if (!BuiltInRegistries.BLOCK.containsKey(id))
            {
                return false;
            }

            return detail.isEmpty() || validBlockDetail(id, detail);
        }

        if (kind == ListKind.ENTITY_TARGET)
        {
            if (!BuiltInRegistries.ENTITY_TYPE.containsKey(id))
            {
                return false;
            }

            return detail.isEmpty() || parseEntityNbt(detail) != null;
        }

        return true;
    }

    static boolean validBlockDetail(ResourceLocation id, String detail)
    {

        if (detail.startsWith("{"))
        {
            return parseEntityNbt(detail) != null;
        }

        final List<String[]> conditions = blockConditions(detail);

        if (conditions == null)
        {
            return false;
        }

        final Block block = BuiltInRegistries.BLOCK.get(id);

        if (block == null)
        {
            return false;
        }

        for (final String[] pair : conditions)
        {
            final Property<?> property = block.getStateDefinition().getProperty(pair[0]);

            if (property == null || propertyValue(property, pair[1]) == null)
            {
                return false;
            }
        }

        return true;
    }

    static List<String[]> blockConditions(String detail)
    {
        final List<String[]> out = new ArrayList<String[]>();

        if (detail == null || detail.isEmpty())
        {
            return out;
        }

        if (detail.charAt(0) != '[' || detail.charAt(detail.length() - 1) != ']')
        {
            return null;
        }

        final String body = detail.substring(1, detail.length() - 1).trim();

        if (body.isEmpty())
        {
            return out;
        }

        for (final String part : body.split(","))
        {
            final String item = part.trim();
            final int eq = item.indexOf('=');

            if (eq <= 0 || eq == item.length() - 1)
            {
                return null;
            }

            final String name = item.substring(0, eq).trim();
            final String value = item.substring(eq + 1).trim();

            if (name.isEmpty() || value.isEmpty())
            {
                return null;
            }

            out.add(new String[]{name, value});
        }

        return out;
    }

    static String formatBlockDetail(List<String[]> pairs)
    {
        if (pairs == null || pairs.isEmpty())
        {
            return "";
        }

        final StringBuilder out = new StringBuilder("[");

        for (int i = 0; i < pairs.size(); i++)
        {
            if (i > 0)
            {
                out.append(',');
            }

            out.append(pairs.get(i)[0]).append('=').append(pairs.get(i)[1]);
        }

        return out.append(']').toString();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Comparable<?> propertyValue(Property property, String text)
    {
        try
        {
            final Optional<?> parsed = property.getValue(text);
            return parsed.isPresent() ? (Comparable<?>) parsed.get() : null;
        }
        catch (Throwable ignored)
        {
            return null;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static List<StateOption> blockProperties(String base)
    {
        final List<StateOption> out = new ArrayList<StateOption>();
        final ResourceLocation id = base == null || base.startsWith("#") ? null : parseId(base);

        if (id == null)
        {
            return out;
        }

        final Block block = BuiltInRegistries.BLOCK.get(id);

        if (block == null)
        {
            return out;
        }

        for (final Property<?> raw : block.getStateDefinition().getProperties())
        {
            final Property property = raw;
            final List<String> values = new ArrayList<String>();
            final java.util.Collection<?> possible = property.getPossibleValues();

            for (final Object value : possible)
            {
                values.add(String.valueOf(property.getName((Comparable) value)));
            }

            out.add(new StateOption(property.getName(), values));
        }

        return out;
    }

    static CompoundTag parseEntityNbt(String detail)
    {
        if (detail == null || detail.isEmpty())
        {
            return null;
        }

        try
        {
            return TagParser.parseTag(detail);
        }
        catch (Throwable ignored)
        {
            return null;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static boolean blockConditionsMatch(BlockState state, List<String[]> conditions)
    {
        if (conditions == null)
        {
            return false;
        }

        for (final String[] pair : conditions)
        {
            final Property property = state.getBlock().getStateDefinition().getProperty(pair[0]);

            if (property == null)
            {
                return false;
            }

            final Comparable<?> expected = propertyValue(property, pair[1]);

            if (expected == null || !expected.equals(state.getValue(property)))
            {
                return false;
            }
        }

        return true;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static boolean blockStateMatches(BlockState state, String entry)
    {
        final String base = base(ListKind.BLOCK_TARGET, entry);
        final String detail = detail(ListKind.BLOCK_TARGET, entry);

        if (base.startsWith("#"))
        {
            final ResourceLocation tagId = parseId(base.substring(1));

            if (tagId == null)
            {
                return false;
            }

            return state.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, tagId));
        }

        final ResourceLocation id = parseId(base);

        if (id == null || !id.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock())))
        {
            return false;
        }

        final List<String[]> conditions = blockConditions(detail);

        if (conditions == null)
        {
            return false;
        }

        for (final String[] pair : conditions)
        {
            final Property property = state.getBlock().getStateDefinition().getProperty(pair[0]);

            if (property == null)
            {
                return false;
            }

            final Comparable<?> expected = propertyValue(property, pair[1]);

            if (expected == null || !expected.equals(state.getValue(property)))
            {
                return false;
            }
        }

        return true;
    }
}
