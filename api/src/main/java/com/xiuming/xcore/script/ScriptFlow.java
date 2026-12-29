package com.xiuming.xcore.script;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScriptFlow
{

    public static final String SECTION = "section";

    public static final String BREAK = "break";

    public static final String CONTINUE = "continue";

    public static final class Stmt
    {
        public String type = "";

        public String title = "";
        public String note = "";
        public final Map<String, Object> params = new LinkedHashMap<String, Object>();

        public final Map<String, List<Stmt>> branches = new LinkedHashMap<String, List<Stmt>>();
        public final ScriptDef.Failure failure = new ScriptDef.Failure();

        public boolean isSection()
        {
            return SECTION.equals(this.type);
        }

        public boolean isBreak()
        {
            return BREAK.equals(this.type);
        }

        public boolean isContinue()
        {
            return CONTINUE.equals(this.type);
        }

        public boolean isPseudo()
        {
            return this.isSection() || this.isBreak() || this.isContinue();
        }

        public List<Stmt> branch(String name)
        {
            List<Stmt> list = this.branches.get(name);

            if (list == null)
            {
                list = new ArrayList<Stmt>();
                this.branches.put(name, list);
            }

            return list;
        }

        public Stmt copy()
        {
            final Stmt out = new Stmt();
            out.type = this.type;
            out.title = this.title;
            out.note = this.note;

            for (final Map.Entry<String, Object> e : this.params.entrySet())
            {
                out.params.put(e.getKey(), copyValue(e.getValue()));
            }

            for (final Map.Entry<String, List<Stmt>> e : this.branches.entrySet())
            {
                final List<Stmt> list = new ArrayList<Stmt>();

                for (final Stmt child : e.getValue())
                {
                    list.add(child.copy());
                }

                out.branches.put(e.getKey(), list);
            }

            copyFailure(out.failure, this.failure);
            return out;
        }
    }

    private final List<Stmt> body = new ArrayList<Stmt>();

    public List<Stmt> body()
    {
        return this.body;
    }

    public static ScriptFlow empty()
    {
        return new ScriptFlow();
    }

    public static Stmt newStmt(String type)
    {
        final Stmt stmt = new Stmt();
        stmt.type = type == null ? "" : type;

        if (!stmt.isPseudo())
        {
            for (final Map.Entry<String, Object> e : ScriptNodes.defaultParams(stmt.type).entrySet())
            {
                stmt.params.put(e.getKey(), copyValue(e.getValue()));
            }
        }

        return stmt;
    }

    public ScriptFlow copy()
    {
        final ScriptFlow out = new ScriptFlow();

        for (final Stmt stmt : this.body)
        {
            out.body.add(stmt.copy());
        }

        return out;
    }

    public void clear()
    {
        this.body.clear();
    }

    public static ScriptFlow fromMap(Object raw)
    {
        final ScriptFlow out = new ScriptFlow();
        final Object listRaw;

        if (raw instanceof Map)
        {
            listRaw = ((Map<?, ?>) raw).get("body");
        }
        else
        {
            listRaw = raw;
        }

        if (listRaw instanceof List)
        {
            for (final Object item : (List<?>) listRaw)
            {
                final Stmt stmt = stmtFromMap(item);

                if (stmt != null)
                {
                    out.body.add(stmt);
                }
            }
        }

        return out;
    }

    public List<Object> toMap()
    {
        final List<Object> list = new ArrayList<Object>();

        for (final Stmt stmt : this.body)
        {
            list.add(stmtToMap(stmt));
        }

        return list;
    }

    private static Stmt stmtFromMap(Object raw)
    {
        if (!(raw instanceof Map))
        {
            return null;
        }

        final Map<?, ?> m = (Map<?, ?>) raw;
        final Stmt stmt = new Stmt();
        stmt.type = text(m.get("type"));
        stmt.title = text(m.get("title"));
        stmt.note = text(m.get("note"));

        if (m.get("params") instanceof Map)
        {
            for (final Map.Entry<?, ?> e : ((Map<?, ?>) m.get("params")).entrySet())
            {
                stmt.params.put(String.valueOf(e.getKey()), copyValue(e.getValue()));
            }
        }

        if (m.get("branches") instanceof Map)
        {
            for (final Map.Entry<?, ?> e : ((Map<?, ?>) m.get("branches")).entrySet())
            {
                final List<Stmt> list = new ArrayList<Stmt>();

                if (e.getValue() instanceof List)
                {
                    for (final Object childRaw : (List<?>) e.getValue())
                    {
                        final Stmt child = stmtFromMap(childRaw);

                        if (child != null)
                        {
                            list.add(child);
                        }
                    }
                }

                stmt.branches.put(String.valueOf(e.getKey()), list);
            }
        }

        if (m.get("failure") instanceof Map)
        {
            final Map<?, ?> f = (Map<?, ?>) m.get("failure");
            stmt.failure.mode = fallback(text(f.get("mode")), "skip");
            stmt.failure.retryCount = (int) num(f.get("retryCount"), 3.0D);
            stmt.failure.intervalTicks = (int) num(f.get("interval"), 10.0D);
            stmt.failure.gotoId = text(f.get("goto"));
            stmt.failure.timeoutTicks = (int) num(f.get("timeout"), 200.0D);
        }

        return stmt;
    }

    private static Map<String, Object> stmtToMap(Stmt stmt)
    {
        final Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("type", stmt.type);

        if (!stmt.title.isEmpty())
        {
            m.put("title", stmt.title);
        }

        if (!stmt.note.isEmpty())
        {
            m.put("note", stmt.note);
        }

        if (!stmt.params.isEmpty())
        {
            final Map<String, Object> params = new LinkedHashMap<String, Object>();

            for (final Map.Entry<String, Object> e : stmt.params.entrySet())
            {
                if (e.getValue() != null)
                {
                    params.put(e.getKey(), copyValue(e.getValue()));
                }
            }

            if (!params.isEmpty())
            {
                m.put("params", params);
            }
        }

        if (!stmt.isPseudo())
        {
            final Map<String, Object> failure = new LinkedHashMap<String, Object>();
            failure.put("mode", stmt.failure.mode);
            failure.put("retryCount", Integer.valueOf(stmt.failure.retryCount));
            failure.put("interval", Integer.valueOf(stmt.failure.intervalTicks));
            failure.put("timeout", Integer.valueOf(stmt.failure.timeoutTicks));
            m.put("failure", failure);
        }

        if (!stmt.branches.isEmpty())
        {
            final Map<String, Object> branches = new LinkedHashMap<String, Object>();

            for (final Map.Entry<String, List<Stmt>> e : stmt.branches.entrySet())
            {
                if (e.getValue().isEmpty())
                {
                    continue;
                }

                final List<Object> list = new ArrayList<Object>();

                for (final Stmt child : e.getValue())
                {
                    list.add(stmtToMap(child));
                }

                branches.put(e.getKey(), list);
            }

            if (!branches.isEmpty())
            {
                m.put("branches", branches);
            }
        }

        return m;
    }

    public static void copyFailure(ScriptDef.Failure to, ScriptDef.Failure from)
    {
        to.mode = from.mode;
        to.retryCount = from.retryCount;
        to.intervalTicks = from.intervalTicks;
        to.gotoId = from.gotoId;
        to.timeoutTicks = from.timeoutTicks;
    }

    public static Object copyValue(Object value)
    {
        if (value instanceof Map)
        {
            final Map<String, Object> out = new LinkedHashMap<String, Object>();

            for (final Map.Entry<?, ?> e : ((Map<?, ?>) value).entrySet())
            {
                out.put(String.valueOf(e.getKey()), copyValue(e.getValue()));
            }

            return out;
        }

        if (value instanceof List)
        {
            final List<Object> out = new ArrayList<Object>();

            for (final Object item : (List<?>) value)
            {
                out.add(copyValue(item));
            }

            return out;
        }

        return value;
    }

    private static String text(Object value)
    {
        return value == null ? "" : String.valueOf(value);
    }

    private static String fallback(String value, String fallback)
    {
        return value == null || value.isEmpty() ? fallback : value;
    }

    private static double num(Object value, double fallback)
    {
        if (value instanceof Number)
        {
            return ((Number) value).doubleValue();
        }

        if (value instanceof String)
        {
            try
            {
                return Double.parseDouble(((String) value).trim());
            }
            catch (NumberFormatException ignored)
            {
                return fallback;
            }
        }

        return fallback;
    }
}
