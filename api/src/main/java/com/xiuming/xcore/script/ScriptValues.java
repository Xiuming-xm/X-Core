package com.xiuming.xcore.script;

import java.util.List;
import java.util.Map;

public final class ScriptValues
{
    private ScriptValues()
    {
    }

    public static boolean truthy(Object value)
    {
        if (value == null)
        {
            return false;
        }

        if (value instanceof Boolean)
        {
            return ((Boolean) value).booleanValue();
        }

        if (value instanceof Number)
        {
            return ((Number) value).doubleValue() != 0.0D;
        }

        if (value instanceof String)
        {
            final String s = ((String) value).trim();
            return !s.isEmpty() && !"false".equalsIgnoreCase(s) && !"0".equals(s);
        }

        if (value instanceof List)
        {
            return !((List<?>) value).isEmpty();
        }

        if (value instanceof Map)
        {
            return !((Map<?, ?>) value).isEmpty();
        }

        return true;
    }

    public static double number(Object value)
    {
        if (value instanceof Number)
        {
            return ((Number) value).doubleValue();
        }

        if (value instanceof Boolean)
        {
            return ((Boolean) value).booleanValue() ? 1.0D : 0.0D;
        }

        if (value instanceof String)
        {
            final String s = ((String) value).trim();

            if (!s.isEmpty())
            {
                try
                {
                    return Double.parseDouble(s);
                }
                catch (NumberFormatException ignored)
                {

                }
            }
        }

        throw new Expr.ExprError("需要数字，得到: " + text(value));
    }

    public static int integer(Object value)
    {
        return (int) Math.floor(number(value) + 1.0E-9D);
    }

    public static String text(Object value)
    {
        if (value == null)
        {
            return "";
        }

        if (value instanceof String)
        {
            return (String) value;
        }

        if (value instanceof Boolean)
        {
            return ((Boolean) value).booleanValue() ? "true" : "false";
        }

        if (value instanceof Double || value instanceof Float)
        {
            final double d = ((Number) value).doubleValue();

            if (d == Math.rint(d) && Math.abs(d) < 9.0E15D)
            {
                return Long.toString((long) d);
            }

            String s = Double.toString(d);

            if (s.endsWith(".0"))
            {
                s = s.substring(0, s.length() - 2);
            }

            return s;
        }

        return String.valueOf(value);
    }

    public static boolean equal(Object a, Object b)
    {
        if (a == null || b == null)
        {
            return a == b;
        }

        if (a instanceof Number || b instanceof Number)
        {
            try
            {
                return number(a) == number(b);
            }
            catch (RuntimeException ignored)
            {
                return false;
            }
        }

        if (a instanceof Boolean || b instanceof Boolean)
        {
            return truthy(a) == truthy(b);
        }

        return text(a).equals(text(b));
    }

    public static int compare(Object a, Object b)
    {
        try
        {
            final double x = number(a);
            final double y = number(b);
            return Double.compare(x, y);
        }
        catch (RuntimeException ignored)
        {
            return text(a).compareTo(text(b));
        }
    }

    public static boolean isNumeric(Object value)
    {
        if (value instanceof Number)
        {
            return true;
        }

        if (value instanceof String)
        {
            try
            {
                Double.parseDouble(((String) value).trim());
                return true;
            }
            catch (NumberFormatException ignored)
            {
                return false;
            }
        }

        return false;
    }
}
