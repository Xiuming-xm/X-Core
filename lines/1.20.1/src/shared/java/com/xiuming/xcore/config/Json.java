package com.xiuming.xcore.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Json
{
    private Json()
    {
    }

    public static Object parse(String text)
    {
        final Parser parser = new Parser(text);
        final Object value = parser.value();
        parser.skipSpace();

        if (!parser.done())
        {
            throw new IllegalArgumentException("JSON 尾部有多余内容 @" + parser.pos);
        }

        return value;
    }

    public static String write(Object value)
    {
        final StringBuilder out = new StringBuilder(256);
        writeValue(out, value, 0);
        return out.toString();
    }

    @SuppressWarnings("unchecked")
    private static void writeValue(StringBuilder out, Object value, int depth)
    {
        if (value == null)
        {
            out.append("null");
            return;
        }

        if (value instanceof String)
        {
            writeString(out, (String) value);
            return;
        }

        if (value instanceof Boolean)
        {
            out.append(value.toString());
            return;
        }

        if (value instanceof Number)
        {
            final double d = ((Number) value).doubleValue();

            if (d == Math.rint(d) && Math.abs(d) < 1.0E15D)
            {
                out.append((long) d);
            }
            else
            {
                out.append(d);
            }

            return;
        }

        if (value instanceof Map)
        {
            final Map<String, Object> map = (Map<String, Object>) value;
            out.append('{');
            boolean first = true;

            for (final Map.Entry<String, Object> entry : map.entrySet())
            {
                if (!first)
                {
                    out.append(',');
                }

                first = false;
                writeString(out, entry.getKey());
                out.append(':');
                writeValue(out, entry.getValue(), depth + 1);
            }

            out.append('}');
            return;
        }

        if (value instanceof List)
        {
            final List<Object> list = (List<Object>) value;
            out.append('[');

            for (int i = 0; i < list.size(); i++)
            {
                if (i > 0)
                {
                    out.append(',');
                }

                writeValue(out, list.get(i), depth + 1);
            }

            out.append(']');
            return;
        }

        writeString(out, String.valueOf(value));
    }

    private static void writeString(StringBuilder out, String text)
    {
        out.append('"');

        for (int i = 0; i < text.length(); i++)
        {
            final char c = text.charAt(i);

            switch (c)
            {
                case '"':
                    out.append("\\\"");
                    break;
                case '\\':
                    out.append("\\\\");
                    break;
                case '\n':
                    out.append("\\n");
                    break;
                case '\r':
                    out.append("\\r");
                    break;
                case '\t':
                    out.append("\\t");
                    break;
                default:
                    if (c < 0x20)
                    {
                        out.append(String.format("\\u%04x", (int) c));
                    }
                    else
                    {
                        out.append(c);
                    }
            }
        }

        out.append('"');
    }

    private static final class Parser
    {
        private final String text;
        private int pos;

        private Parser(String text)
        {
            this.text = text == null ? "" : text;
        }

        private boolean done()
        {
            return this.pos >= this.text.length();
        }

        private char peek()
        {
            if (this.done())
            {
                throw new IllegalArgumentException("JSON 意外结束");
            }

            return this.text.charAt(this.pos);
        }

        private void skipSpace()
        {
            while (!this.done())
            {
                final char c = this.text.charAt(this.pos);

                if (c == ' ' || c == '\n' || c == '\r' || c == '\t')
                {
                    this.pos++;
                }
                else
                {
                    break;
                }
            }
        }

        private Object value()
        {
            this.skipSpace();
            final char c = this.peek();

            if (c == '{')
            {
                return this.object();
            }

            if (c == '[')
            {
                return this.array();
            }

            if (c == '"')
            {
                return this.string();
            }

            if (c == 't' && this.text.startsWith("true", this.pos))
            {
                this.pos += 4;
                return Boolean.TRUE;
            }

            if (c == 'f' && this.text.startsWith("false", this.pos))
            {
                this.pos += 5;
                return Boolean.FALSE;
            }

            if (c == 'n' && this.text.startsWith("null", this.pos))
            {
                this.pos += 4;
                return null;
            }

            return this.number();
        }

        private Map<String, Object> object()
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
                final String key = this.string();
                this.skipSpace();

                if (this.peek() != ':')
                {
                    throw new IllegalArgumentException("缺少 ':' @" + this.pos);
                }

                this.pos++;
                map.put(key, this.value());
                this.skipSpace();
                final char c = this.peek();
                this.pos++;

                if (c == '}')
                {
                    return map;
                }

                if (c != ',')
                {
                    throw new IllegalArgumentException("object 里缺少 ',' @" + (this.pos - 1));
                }
            }
        }

        private List<Object> array()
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
                list.add(this.value());
                this.skipSpace();
                final char c = this.peek();
                this.pos++;

                if (c == ']')
                {
                    return list;
                }

                if (c != ',')
                {
                    throw new IllegalArgumentException("array 里缺少 ',' @" + (this.pos - 1));
                }
            }
        }

        private String string()
        {
            if (this.peek() != '"')
            {
                throw new IllegalArgumentException("期望字符串 @" + this.pos);
            }

            this.pos++;
            final StringBuilder out = new StringBuilder();

            while (true)
            {
                if (this.done())
                {
                    throw new IllegalArgumentException("字符串未闭合");
                }

                final char c = this.text.charAt(this.pos++);

                if (c == '"')
                {
                    return out.toString();
                }

                if (c != '\\')
                {
                    out.append(c);
                    continue;
                }

                if (this.done())
                {
                    throw new IllegalArgumentException("转义未完成");
                }

                final char esc = this.text.charAt(this.pos++);

                switch (esc)
                {
                    case 'n':
                        out.append('\n');
                        break;
                    case 'r':
                        out.append('\r');
                        break;
                    case 't':
                        out.append('\t');
                        break;
                    case 'b':
                        out.append('\b');
                        break;
                    case 'f':
                        out.append('\f');
                        break;
                    case 'u':
                        if (this.pos + 4 > this.text.length())
                        {
                            throw new IllegalArgumentException("\\u 转义不完整");
                        }

                        out.append((char) Integer.parseInt(this.text.substring(this.pos, this.pos + 4), 16));
                        this.pos += 4;
                        break;
                    default:
                        out.append(esc);
                }
            }
        }

        private Double number()
        {
            final int start = this.pos;

            while (!this.done())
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

            if (start == this.pos)
            {
                throw new IllegalArgumentException("不是 JSON 值 @" + start);
            }

            return Double.valueOf(Double.parseDouble(this.text.substring(start, this.pos)));
        }
    }
}
