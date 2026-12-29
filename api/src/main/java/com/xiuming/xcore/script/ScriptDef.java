package com.xiuming.xcore.script;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ScriptDef
{

    public static final int FORMAT = 2;
    public static final String[] FAIL_MODES = {"skip", "retry", "stop", "goto", "wait"};

    private int format = 1;
    private String id = "";
    private String name = "";
    private String description = "";
    private boolean enabled = false;
    private boolean showStatus = true;
    private String triggerKey = "O";

    private String triggerSettings = "";
    private String stopKey = "P";
    private final List<Stock> stocks = new ArrayList<Stock>();
    private final List<Machine> machines = new ArrayList<Machine>();
    private final List<Group> groups = new ArrayList<Group>();
    private final List<Var> variables = new ArrayList<Var>();
    private final List<Node> nodes = new ArrayList<Node>();

    private ScriptFlow flow;
    private final List<String> flowErrors = new ArrayList<String>();
    private final List<String> flowWarnings = new ArrayList<String>();
    private final java.util.IdentityHashMap<ScriptFlow.Stmt, List<String>> flowErrorsByStmt = new java.util.IdentityHashMap<ScriptFlow.Stmt, List<String>>();
    private final java.util.IdentityHashMap<ScriptFlow.Stmt, List<String>> flowWarningsByStmt = new java.util.IdentityHashMap<ScriptFlow.Stmt, List<String>>();

    public static final class Stock
    {
        public String name = "";
        public String signText = "";

        public String match = "exact";
        public int radius = 16;
        public boolean readBack = false;
    }

    public static final class Point
    {
        public String name = "";

        public String face = "up";
        public double x = 0.5D;
        public double y = 0.5D;
        public double z = 0.5D;
    }

    public static final class Machine
    {
        public String name = "";

        public String target = "";

        public String facing = "auto";
        public final List<Point> points = new ArrayList<Point>();
    }

    public static final class Group
    {
        public String id = "";
        public String title = "";
        public String note = "";
    }

    public static final class Var
    {
        public String name = "";
        public Object initial = "";
        public String label = "";
        public String note = "";
    }

    public static final class Failure
    {

        public String mode = "skip";
        public int retryCount = 3;
        public int intervalTicks = 10;
        public String gotoId = "";
        public int timeoutTicks = 200;
    }

    public static final class Node
    {
        public String id = "";
        public String type = "";

        public String title = "";
        public String note = "";

        public String group = "";
        public double x;
        public double y;
        public final Map<String, Object> params = new LinkedHashMap<String, Object>();

        public final Map<String, String> outputs = new LinkedHashMap<String, String>();
        public final Failure failure = new Failure();

        public String param(String key)
        {
            final Object value = this.params.get(key);
            return value == null ? "" : ScriptValues.text(value);
        }

        public String param(String key, String fallback)
        {
            final Object value = this.params.get(key);
            return value == null || ScriptValues.text(value).isEmpty() ? fallback : ScriptValues.text(value);
        }

        public void setParam(String key, Object value)
        {
            if (value == null)
            {
                this.params.remove(key);
            }
            else
            {
                this.params.put(key, value);
            }
        }

        public String output(String port)
        {
            final String next = this.outputs.get(port);
            return next == null || next.trim().isEmpty() ? null : next.trim();
        }

        public void setOutput(String port, String target)
        {
            if (target == null || target.trim().isEmpty())
            {
                this.outputs.remove(port);
            }
            else
            {
                this.outputs.put(port, target.trim());
            }
        }
    }

    public int format()
    {
        return this.format;
    }

    public void setFormat(int value)
    {
        this.format = value;
    }

    public String id()
    {
        return this.id;
    }

    public void setId(String value)
    {
        this.id = value == null ? "" : value;
    }

    public String name()
    {
        return this.name == null ? "" : this.name;
    }

    public void setName(String value)
    {
        this.name = value == null ? "" : value;
    }

    public String description()
    {
        return this.description == null ? "" : this.description;
    }

    public void setDescription(String value)
    {
        this.description = value == null ? "" : value;
    }

    public boolean enabled()
    {
        return this.enabled;
    }

    public void setEnabled(boolean value)
    {
        this.enabled = value;
    }

    public boolean showStatus()
    {
        return this.showStatus;
    }

    public void setShowStatus(boolean value)
    {
        this.showStatus = value;
    }

    public String triggerKey()
    {
        return this.triggerKey == null ? "" : this.triggerKey;
    }

    public void setTriggerKey(String value)
    {
        this.triggerKey = value == null ? "" : value;
    }

    public String triggerSettings()
    {
        return this.triggerSettings == null ? "" : this.triggerSettings;
    }

    public void setTriggerSettings(String value)
    {
        this.triggerSettings = value == null ? "" : value;
    }

    public String stopKey()
    {
        return this.stopKey == null ? "" : this.stopKey;
    }

    public void setStopKey(String value)
    {
        this.stopKey = value == null ? "" : value;
    }

    public List<Stock> stocks()
    {
        return this.stocks;
    }

    public List<Machine> machines()
    {
        return this.machines;
    }

    public List<Group> groups()
    {
        return this.groups;
    }

    public Group group(String groupId)
    {
        for (final Group group : this.groups)
        {
            if (group.id.equals(groupId))
            {
                return group;
            }
        }

        return null;
    }

    public List<Var> variables()
    {
        return this.variables;
    }

    public List<Node> nodes()
    {
        return this.nodes;
    }

    public ScriptFlow flow()
    {
        return this.flow;
    }

    public boolean structured()
    {
        return this.flow != null;
    }

    public List<String> flowErrors()
    {
        return new ArrayList<String>(this.flowErrors);
    }

    public List<String> flowWarnings()
    {
        return new ArrayList<String>(this.flowWarnings);
    }

    public java.util.IdentityHashMap<ScriptFlow.Stmt, List<String>> flowErrorsByStmt()
    {
        return this.flowErrorsByStmt;
    }

    public java.util.IdentityHashMap<ScriptFlow.Stmt, List<String>> flowWarningsByStmt()
    {
        return this.flowWarningsByStmt;
    }

    public void setFlow(ScriptFlow value)
    {
        this.flow = value;
        this.format = 2;
        this.recompileFlow();
    }

    public void recompileFlow()
    {
        this.flowErrors.clear();
        this.flowWarnings.clear();
        this.flowErrorsByStmt.clear();
        this.flowWarningsByStmt.clear();

        if (this.flow == null)
        {
            return;
        }

        final ScriptCompiler.Result result = ScriptCompiler.compile(this, this.flow);
        this.flowErrors.addAll(result.errors);
        this.flowWarnings.addAll(result.warnings);
        this.flowErrorsByStmt.putAll(result.errorsByStmt);
        this.flowWarningsByStmt.putAll(result.warningsByStmt);
    }

    public Node node(String nodeId)
    {
        for (final Node node : this.nodes)
        {
            if (node.id.equals(nodeId))
            {
                return node;
            }
        }

        return null;
    }

    public Node startNode()
    {
        for (final Node node : this.nodes)
        {
            if ("start".equals(node.type))
            {
                return node;
            }
        }

        return null;
    }

    public Stock stock(String stockName)
    {
        for (final Stock stock : this.stocks)
        {
            if (stock.name.equals(stockName))
            {
                return stock;
            }
        }

        return null;
    }

    public Machine machine(String machineName)
    {
        for (final Machine machine : this.machines)
        {
            if (machine.name.equals(machineName))
            {
                return machine;
            }
        }

        return null;
    }

    public static ScriptDef create(String id, String name)
    {
        final ScriptDef def = new ScriptDef();
        def.id = id;
        def.name = name == null || name.trim().isEmpty() ? id : name;
        def.nodes.add(newNodeFor(def, "start", 60.0D, 60.0D));
        return def;
    }

    public static ScriptDef createFlow(String id, String name)
    {
        final ScriptDef def = new ScriptDef();
        def.id = id;
        def.name = name == null || name.trim().isEmpty() ? id : name;
        def.setFlow(ScriptFlow.empty());
        return def;
    }

    public static Node newNodeFor(ScriptDef def, String type, double x, double y)
    {
        final ScriptNodes.NodeType spec = ScriptNodes.find(type);
        final Node node = new Node();
        node.type = type;
        node.x = x;
        node.y = y;
        node.id = def.nextNodeId();
        node.params.putAll(ScriptNodes.defaultParams(type));

        if (spec != null)
        {
            for (final String port : spec.outputs())
            {
                node.outputs.put(port, "");
            }
        }

        return node;
    }

    public String nextNodeId()
    {
        int best = 0;

        for (final Node node : this.nodes)
        {
            if (node.id.startsWith("n"))
            {
                try
                {
                    final int n = Integer.parseInt(node.id.substring(1));
                    best = Math.max(best, n);
                }
                catch (NumberFormatException ignored)
                {

                }
            }
        }

        return "n" + (best + 1);
    }

    public static boolean validId(String id)
    {
        return id != null && id.matches("[a-z0-9][a-z0-9_-]{0,47}");
    }

    public static boolean validVarName(String name)
    {
        return name != null && name.matches("[A-Za-z_][A-Za-z0-9_]{0,31}");
    }

    public static ScriptDef fromMap(Map<String, Object> root)
    {
        final ScriptDef def = new ScriptDef();

        if (root == null)
        {
            return def;
        }

        def.format = (int) dbl(root.get("format"), 1.0D);
        def.id = str(root.get("id"), "");
        def.name = str(root.get("name"), "");
        def.description = str(root.get("description"), "");
        def.enabled = bool(root.get("enabled"), false);
        def.showStatus = bool(root.get("status"), true);

        final Map<String, Object> trigger = map(root.get("trigger"));
        def.triggerKey = str(trigger.get("key"), "O");
        def.triggerSettings = str(trigger.get("settings"), "");
        def.stopKey = str(trigger.get("stopKey"), "P");

        final Object stocksRaw = root.get("stocks");

        if (stocksRaw instanceof List)
        {
            for (final Object item : (List<?>) stocksRaw)
            {
                final Map<String, Object> m = map(item);
                final Stock stock = new Stock();
                stock.name = str(m.get("name"), "");
                stock.signText = str(m.get("signText"), "");
                stock.match = str(m.get("match"), "exact");
                stock.radius = (int) dbl(m.get("radius"), 16.0D);
                stock.readBack = bool(m.get("readBack"), false);
                def.stocks.add(stock);
            }
        }

        final Object machinesRaw = root.get("machines");

        if (machinesRaw instanceof List)
        {
            for (final Object item : (List<?>) machinesRaw)
            {
                final Map<String, Object> m = map(item);
                final Machine machine = new Machine();
                machine.name = str(m.get("name"), "");
                machine.target = str(m.get("target"), "");
                machine.facing = str(m.get("facing"), "auto");
                final Object pointsRaw = m.get("points");

                if (pointsRaw instanceof List)
                {
                    for (final Object pItem : (List<?>) pointsRaw)
                    {
                        final Map<String, Object> pm = map(pItem);
                        final Point point = new Point();
                        point.name = str(pm.get("name"), "");
                        point.face = str(pm.get("face"), "up");
                        point.x = dbl(pm.get("x"), 0.5D);
                        point.y = dbl(pm.get("y"), 0.5D);
                        point.z = dbl(pm.get("z"), 0.5D);
                        machine.points.add(point);
                    }
                }

                def.machines.add(machine);
            }
        }

        final Object groupsRaw = root.get("groups");

        if (groupsRaw instanceof List)
        {
            for (final Object item : (List<?>) groupsRaw)
            {
                final Map<String, Object> m = map(item);
                final Group group = new Group();
                group.id = str(m.get("id"), "");
                group.title = str(m.get("title"), "");
                group.note = str(m.get("note"), "");
                def.groups.add(group);
            }
        }

        final Object varsRaw = root.get("variables");

        if (varsRaw instanceof List)
        {
            for (final Object item : (List<?>) varsRaw)
            {
                final Map<String, Object> m = map(item);
                final Var var = new Var();
                var.name = str(m.get("name"), "");
                final Object initial = m.get("initial");
                var.initial = initial == null ? "" : deepCopy(initial);
                var.label = str(m.get("label"), "");
                var.note = str(m.get("note"), "");
                def.variables.add(var);
            }
        }

        if (def.format >= 2)
        {
            final Object flowRaw = root.get("flow");
            def.flow = flowRaw == null ? ScriptFlow.empty() : ScriptFlow.fromMap(flowRaw);
            def.recompileFlow();

            if (flowRaw == null)
            {
                def.flowErrors.add("format 2 缺少 flow 流程树");
            }

            return def;
        }

        final Object nodesRaw = root.get("nodes");

        if (nodesRaw instanceof List)
        {
            for (final Object item : (List<?>) nodesRaw)
            {
                final Map<String, Object> m = map(item);
                final Node node = new Node();
                node.id = str(m.get("id"), "");
                node.type = str(m.get("type"), "");
                node.title = str(m.get("title"), "");
                node.note = str(m.get("note"), "");
                node.group = str(m.get("group"), "");
                node.x = dbl(m.get("x"), 0.0D);
                node.y = dbl(m.get("y"), 0.0D);

                final Map<String, Object> params = map(m.get("params"));

                for (final Map.Entry<String, Object> e : params.entrySet())
                {
                    node.params.put(e.getKey(), deepCopy(e.getValue()));
                }

                final Map<String, Object> outputs = map(m.get("outputs"));

                for (final Map.Entry<String, Object> e : outputs.entrySet())
                {
                    final String target = str(e.getValue(), "");

                    if (!target.isEmpty())
                    {
                        node.outputs.put(e.getKey(), target);
                    }
                }

                final Map<String, Object> failure = map(m.get("failure"));
                node.failure.mode = str(failure.get("mode"), "skip");
                node.failure.retryCount = (int) dbl(failure.get("retryCount"), 3.0D);
                node.failure.intervalTicks = (int) dbl(failure.get("interval"), 10.0D);
                node.failure.gotoId = str(failure.get("goto"), "");
                node.failure.timeoutTicks = (int) dbl(failure.get("timeout"), 200.0D);
                def.nodes.add(node);
            }
        }

        return def;
    }

    public Map<String, Object> toMap()
    {
        final Map<String, Object> root = new LinkedHashMap<String, Object>();
        final boolean flowMode = this.flow != null;
        root.put("format", Integer.valueOf(flowMode ? 2 : this.format));
        root.put("id", this.id);
        root.put("name", this.name);
        root.put("description", this.description);
        root.put("enabled", Boolean.valueOf(this.enabled));
        root.put("status", Boolean.valueOf(this.showStatus));

        final Map<String, Object> trigger = new LinkedHashMap<String, Object>();
        trigger.put("key", this.triggerKey);
        trigger.put("settings", this.triggerSettings);
        trigger.put("stopKey", this.stopKey);
        root.put("trigger", trigger);

        final List<Object> stockList = new ArrayList<Object>();

        for (final Stock stock : this.stocks)
        {
            final Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("name", stock.name);
            m.put("signText", stock.signText);
            m.put("match", stock.match);
            m.put("radius", Integer.valueOf(stock.radius));
            m.put("readBack", Boolean.valueOf(stock.readBack));
            stockList.add(m);
        }

        root.put("stocks", stockList);

        final List<Object> machineList = new ArrayList<Object>();

        for (final Machine machine : this.machines)
        {
            final Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("name", machine.name);
            m.put("target", machine.target);
            m.put("facing", machine.facing);
            final List<Object> pointList = new ArrayList<Object>();

            for (final Point point : machine.points)
            {
                final Map<String, Object> pm = new LinkedHashMap<String, Object>();
                pm.put("name", point.name);
                pm.put("face", point.face);
                pm.put("x", Double.valueOf(point.x));
                pm.put("y", Double.valueOf(point.y));
                pm.put("z", Double.valueOf(point.z));
                pointList.add(pm);
            }

            m.put("points", pointList);
            machineList.add(m);
        }

        root.put("machines", machineList);

        if (!flowMode)
        {
            final List<Object> groupList = new ArrayList<Object>();

            for (final Group group : this.groups)
            {
                final Map<String, Object> m = new LinkedHashMap<String, Object>();
                m.put("id", group.id);
                m.put("title", group.title);
                m.put("note", group.note);
                groupList.add(m);
            }

            root.put("groups", groupList);
        }

        final List<Object> varList = new ArrayList<Object>();

        for (final Var var : this.variables)
        {
            final Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("name", var.name);
            m.put("initial", var.initial);
            m.put("label", var.label);
            m.put("note", var.note);
            varList.add(m);
        }

        root.put("variables", varList);

        if (flowMode)
        {
            root.put("flow", this.flow.toMap());
            return root;
        }

        final List<Object> nodeList = new ArrayList<Object>();

        for (final Node node : this.nodes)
        {
            final Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("id", node.id);
            m.put("type", node.type);
            m.put("title", node.title);
            m.put("note", node.note);
            m.put("group", node.group);
            m.put("x", Double.valueOf(node.x));
            m.put("y", Double.valueOf(node.y));
            final Map<String, Object> params = new LinkedHashMap<String, Object>();

            for (final Map.Entry<String, Object> e : node.params.entrySet())
            {
                if (e.getValue() != null)
                {
                    params.put(e.getKey(), e.getValue());
                }
            }

            m.put("params", params);
            final Map<String, Object> outputs = new LinkedHashMap<String, Object>();

            for (final Map.Entry<String, String> e : node.outputs.entrySet())
            {
                if (e.getValue() != null && !e.getValue().isEmpty())
                {
                    outputs.put(e.getKey(), e.getValue());
                }
            }

            m.put("outputs", outputs);
            final Map<String, Object> failure = new LinkedHashMap<String, Object>();
            failure.put("mode", node.failure.mode);
            failure.put("retryCount", Integer.valueOf(node.failure.retryCount));
            failure.put("interval", Integer.valueOf(node.failure.intervalTicks));
            failure.put("goto", node.failure.gotoId);
            failure.put("timeout", Integer.valueOf(node.failure.timeoutTicks));
            m.put("failure", failure);
            nodeList.add(m);
        }

        root.put("nodes", nodeList);
        return root;
    }

    public List<String> validate()
    {
        final List<String> errors = new ArrayList<String>();

        if (this.flow != null)
        {
            errors.addAll(this.flowErrors);
        }

        if (!validId(this.id))
        {
            errors.add("脚本 id 只能用小写字母、数字、下划线和连字符");
        }

        if (this.nodes.isEmpty())
        {
            errors.add("脚本没有任何节点");
            return errors;
        }

        int starts = 0;
        final Map<String, Node> byId = new LinkedHashMap<String, Node>();

        for (final Node node : this.nodes)
        {
            if (node.id.trim().isEmpty())
            {
                errors.add("有节点缺少 id");
                continue;
            }

            if (byId.put(node.id, node) != null)
            {
                errors.add("节点 id 重复: " + node.id);
            }

            if ("start".equals(node.type))
            {
                starts++;
            }
        }

        if (starts != 1)
        {
            errors.add("开始节点必须恰好一个（当前 " + starts + " 个）");
        }

        for (final Node node : this.nodes)
        {
            final ScriptNodes.NodeType spec = ScriptNodes.find(node.type);

            if (spec == null)
            {
                errors.add("节点 " + node.id + " 的类型未知: " + node.type);
                continue;
            }

            for (final String port : spec.outputs())
            {
                final String target = node.output(port);

                if (target != null && !byId.containsKey(target))
                {
                    errors.add("节点 " + node.id + " 的出口 " + port + " 指向不存在的节点: " + target);
                }
            }

            if ("goto".equals(node.type))
            {
                final String target = node.param("target").trim();

                if (target.isEmpty())
                {
                    errors.add("节点 " + node.id + "（跳转）没有填目标节点");
                }
                else if (!byId.containsKey(target))
                {
                    errors.add("节点 " + node.id + "（跳转）目标不存在: " + target);
                }
            }

            if (!java.util.Arrays.asList(FAIL_MODES).contains(node.failure.mode))
            {
                errors.add("节点 " + node.id + " 的失败策略未知: " + node.failure.mode);
            }

            if ("goto".equals(node.failure.mode) && !byId.containsKey(node.failure.gotoId))
            {
                errors.add("节点 " + node.id + " 的失败跳转目标不存在: " + node.failure.gotoId);
            }
        }

        final List<String> names = new ArrayList<String>();

        for (final Var var : this.variables)
        {
            if (!validVarName(var.name))
            {
                errors.add("变量名不合法（字母数字下划线，字母开头）: " + var.name);
            }
            else if (names.contains(var.name))
            {
                errors.add("变量名重复: " + var.name);
            }

            names.add(var.name);
        }

        final List<String> stockNames = new ArrayList<String>();

        for (final Stock stock : this.stocks)
        {
            if (stock.name.trim().isEmpty())
            {
                errors.add("有库存缺少名称");
            }
            else if (stockNames.contains(stock.name))
            {
                errors.add("库存名重复: " + stock.name);
            }

            stockNames.add(stock.name);

            if (stock.radius < 1 || stock.radius > 128)
            {
                errors.add("库存 " + stock.name + " 的半径要在 1..128 之间");
            }
        }

        final List<String> machineNames = new ArrayList<String>();

        for (final Machine machine : this.machines)
        {
            if (machine.name.trim().isEmpty())
            {
                errors.add("有机器缺少名称");
            }
            else if (machineNames.contains(machine.name))
            {
                errors.add("机器名重复: " + machine.name);
            }

            machineNames.add(machine.name);

            for (final Point point : machine.points)
            {
                if (point.x < -0.001D || point.x > 1.001D || point.y < -0.001D || point.y > 1.001D || point.z < -0.001D || point.z > 1.001D)
                {
                    errors.add("机器 " + machine.name + " 的点 " + point.name + " 坐标超出 0..1");
                }
            }
        }

        return errors;
    }

    private static String str(Object value, String fallback)
    {
        return value == null ? fallback : ScriptValues.text(value);
    }

    private static boolean bool(Object value, boolean fallback)
    {
        return value == null ? fallback : ScriptValues.truthy(value);
    }

    private static double dbl(Object value, double fallback)
    {
        if (value == null)
        {
            return fallback;
        }

        try
        {
            return ScriptValues.number(value);
        }
        catch (RuntimeException ignored)
        {
            return fallback;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value)
    {
        return value instanceof Map ? (Map<String, Object>) value : new LinkedHashMap<String, Object>();
    }

    private static Object deepCopy(Object value)
    {
        if (value instanceof Map)
        {
            final Map<?, ?> source = (Map<?, ?>) value;
            final Map<String, Object> out = new LinkedHashMap<String, Object>();

            for (final Map.Entry<?, ?> entry : source.entrySet())
            {
                out.put(String.valueOf(entry.getKey()), deepCopy(entry.getValue()));
            }

            return out;
        }

        if (value instanceof List)
        {
            final List<?> source = (List<?>) value;
            final List<Object> out = new ArrayList<Object>(source.size());

            for (final Object item : source)
            {
                out.add(deepCopy(item));
            }

            return out;
        }

        return value;
    }

    public String displayName()
    {
        return this.name().trim().isEmpty() ? this.id : this.name();
    }
}
