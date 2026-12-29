package com.xiuming.xcore.layout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class LayoutJson
{
    private LayoutJson()
    {
    }

    public static String encode(ComponentLayout layout)
    {
        final StringBuilder sb = new StringBuilder(256);
        sb.append("{\n");
        sb.append("  \"version\": ").append(layout.version()).append(",\n");
        sb.append("  \"owner\": ").append(quote(layout.ownerId())).append(",\n");
        sb.append("  \"placements\": [");
        boolean first = true;

        for (final ComponentPlacement p : layout.placements().values())
        {
            sb.append(first ? "\n" : ",\n");
            first = false;
            sb.append("    { \"id\": ").append(quote(p.id()));
            sb.append(", \"region\": ").append(quote(p.region().id()));
            sb.append(", \"order\": ").append(p.order());
            sb.append(", \"span\": ").append(p.span());
            sb.append(", \"visible\": ").append(p.visible());
            sb.append(", \"pinned\": ").append(p.pinned());
            sb.append(", \"collapsed\": ").append(p.collapsed());

            if (p.hud() != null)
            {
                sb.append(", \"hud\": { \"anchor\": ").append(quote(p.hud().anchor().id()));
                sb.append(", \"offsetX\": ").append(p.hud().offsetX());
                sb.append(", \"offsetY\": ").append(p.hud().offsetY()).append(" }");
            }

            sb.append(", \"scale\": ").append(p.scale());
            sb.append(", \"layer\": ").append(p.layer());
            sb.append(" }");
        }

        sb.append(first ? "],\n" : "\n  ],\n");
        sb.append("  \"orphans\": [");

        for (int i = 0; i < layout.orphans().size(); i++)
        {
            if (i > 0)
            {
                sb.append(", ");
            }

            sb.append(quote(layout.orphans().get(i)));
        }

        sb.append("]\n}\n");
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    public static ComponentLayout decode(String text, String expectedOwner)
    {
        final Object root = new Parser(text).parseValue();

        if (!(root instanceof Map))
        {
            throw new IllegalArgumentException("布局文件顶层不是对象");
        }

        final Map<String, Object> obj = (Map<String, Object>) root;
        final int version = obj.get("version") instanceof Number ? ((Number) obj.get("version")).intValue() : 0;
        final String owner = obj.get("owner") == null ? expectedOwner : String.valueOf(obj.get("owner"));
        final Map<String, ComponentPlacement> placements = new LinkedHashMap<String, ComponentPlacement>();
        final Object rawPlacements = obj.get("placements");

        if (rawPlacements instanceof List)
        {
            for (final Object item : (List<Object>) rawPlacements)
            {
                if (!(item instanceof Map))
                {
                    continue;
                }

                final Map<String, Object> p = (Map<String, Object>) item;
                final String id = p.get("id") == null ? null : String.valueOf(p.get("id"));

                if (id == null || id.isEmpty())
                {
                    continue;
                }

                final LayoutRegion region = LayoutRegion.byId(String.valueOf(p.get("region")), LayoutRegion.LIST);
                final int order = intOf(p.get("order"), 0);
                final int span = intOf(p.get("span"), 1);
                final boolean visible = boolOf(p.get("visible"), true);
                final boolean pinned = boolOf(p.get("pinned"), false);
                final boolean collapsed = boolOf(p.get("collapsed"), false);
                final double scale = doubleOf(p.get("scale"), 1.0D);
                final int layer = intOf(p.get("layer"), 0);
                com.xiuming.xcore.hud.HudPlacement hud = null;

                if (p.get("hud") instanceof Map)
                {
                    final Map<String, Object> h = (Map<String, Object>) p.get("hud");
                    hud = new com.xiuming.xcore.hud.HudPlacement(
                            com.xiuming.xcore.hud.HudAnchor.byId(String.valueOf(h.get("anchor"))),
                            intOf(h.get("offsetX"), 0), intOf(h.get("offsetY"), 0));
                }

                placements.put(id, new ComponentPlacement(id, region, order, visible, pinned, collapsed, span, hud,
                        scale, layer));
            }
        }

        final List<String> orphans = new ArrayList<String>();

        if (obj.get("orphans") instanceof List)
        {
            for (final Object item : (List<Object>) obj.get("orphans"))
            {
                orphans.add(String.valueOf(item));
            }
        }

        return new ComponentLayout(owner, version, placements, orphans);
    }

    private static int intOf(Object value, int fallback)
    {
        return value instanceof Number ? ((Number) value).intValue() : fallback;
    }

    private static double doubleOf(Object value, double fallback)
    {
        return value instanceof Number ? ((Number) value).doubleValue() : fallback;
    }

    private static boolean boolOf(Object value, boolean fallback)
    {
        return value instanceof Boolean ? (Boolean) value : fallback;
    }

    private static String quote(String text)
    {
        final StringBuilder sb = new StringBuilder(text.length() + 2);
        sb.append('"');

        for (int i = 0; i < text.length(); i++)
        {
            final char c = text.charAt(i);

            switch (c)
            {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> sb.append(c);
            }
        }

        sb.append('"');
        return sb.toString();
    }

    private static final class Parser
    {
        private final String text;
        private int pos;

        Parser(String text)
        {
            this.text = text == null ? "" : text;
        }

        Object parseValue()
        {
            this.skipSpace();

            if (this.pos >= this.text.length())
            {
                throw new IllegalArgumentException("布局 JSON 意外结束");
            }

            final char c = this.text.charAt(this.pos);

            if (c == '{')
            {
                return this.parseObject();
            }

            if (c == '[')
            {
                return this.parseArray();
            }

            if (c == '"')
            {
                return this.parseString();
            }

            if (c == 't' || c == 'f')
            {
                return this.parseBoolean();
            }

            if (c == 'n')
            {
                this.pos += 4;
                return null;
            }

            return this.parseNumber();
        }

        private Map<String, Object> parseObject()
        {
            final Map<String, Object> map = new LinkedHashMap<String, Object>();
            this.pos++;
            this.skipSpace();

            if (this.peek() == '}')
            {
                this.pos++;
                return map;
            }

            while (true)
            {
                this.skipSpace();

                if (this.peek() != '"')
                {
                    throw new IllegalArgumentException("布局 JSON 缺少键名，位置 " + this.pos);
                }

                final String key = this.parseString();
                this.skipSpace();

                if (this.peek() != ':')
                {
                    throw new IllegalArgumentException("布局 JSON 缺少冒号，位置 " + this.pos);
                }

                this.pos++;
                map.put(key, this.parseValue());
                this.skipSpace();
                final char next = this.peek();

                if (next == ',')
                {
                    this.pos++;
                    continue;
                }

                if (next == '}')
                {
                    this.pos++;
                    return map;
                }

                throw new IllegalArgumentException("布局 JSON 对象未闭合，位置 " + this.pos);
            }
        }

        private List<Object> parseArray()
        {
            final List<Object> list = new ArrayList<Object>();
            this.pos++;
            this.skipSpace();

            if (this.peek() == ']')
            {
                this.pos++;
                return list;
            }

            while (true)
            {
                list.add(this.parseValue());
                this.skipSpace();
                final char next = this.peek();

                if (next == ',')
                {
                    this.pos++;
                    continue;
                }

                if (next == ']')
                {
                    this.pos++;
                    return list;
                }

                throw new IllegalArgumentException("布局 JSON 数组未闭合，位置 " + this.pos);
            }
        }

        private String parseString()
        {
            final StringBuilder sb = new StringBuilder();
            this.pos++;

            while (this.pos < this.text.length())
            {
                final char c = this.text.charAt(this.pos++);

                if (c == '"')
                {
                    return sb.toString();
                }

                if (c == '\\' && this.pos < this.text.length())
                {
                    final char e = this.text.charAt(this.pos++);

                    switch (e)
                    {
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (this.pos + 4 <= this.text.length())
                            {
                                sb.append((char) Integer.parseInt(this.text.substring(this.pos, this.pos + 4), 16));
                                this.pos += 4;
                            }
                        }
                        default -> sb.append(e);
                    }
                }
                else
                {
                    sb.append(c);
                }
            }

            throw new IllegalArgumentException("布局 JSON 字符串未闭合");
        }

        private Object parseBoolean()
        {
            if (this.text.startsWith("true", this.pos))
            {
                this.pos += 4;
                return Boolean.TRUE;
            }

            this.pos += 5;
            return Boolean.FALSE;
        }

        private Object parseNumber()
        {
            final int start = this.pos;

            while (this.pos < this.text.length())
            {
                final char c = this.text.charAt(this.pos);

                if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E')
                {
                    this.pos++;
                }
                else
                {
                    break;
                }
            }

            final String raw = this.text.substring(start, this.pos);

            if (raw.isEmpty())
            {
                throw new IllegalArgumentException("布局 JSON 数值无效，位置 " + start);
            }

            return raw.indexOf('.') >= 0 || raw.indexOf('e') >= 0 || raw.indexOf('E') >= 0
                    ? (Object) Double.valueOf(raw) : (Object) Long.valueOf(raw);
        }

        private char peek()
        {
            return this.pos < this.text.length() ? this.text.charAt(this.pos) : '\0';
        }

        private void skipSpace()
        {
            while (this.pos < this.text.length() && Character.isWhitespace(this.text.charAt(this.pos)))
            {
                this.pos++;
            }
        }
    }
}
