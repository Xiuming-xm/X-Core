package com.xiuming.xcore.script;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class ScriptCompiler
{
    public static final class Result
    {
        public final List<String> errors = new ArrayList<String>();
        public final List<String> warnings = new ArrayList<String>();
        public final IdentityHashMap<ScriptFlow.Stmt, List<String>> errorsByStmt = new IdentityHashMap<ScriptFlow.Stmt, List<String>>();
        public final IdentityHashMap<ScriptFlow.Stmt, List<String>> warningsByStmt = new IdentityHashMap<ScriptFlow.Stmt, List<String>>();

        public boolean ok()
        {
            return this.errors.isEmpty();
        }
    }

    private static final class Loop
    {
        final String after;
        final String head;

        Loop(String after, String head)
        {
            this.after = after;
            this.head = head;
        }
    }

    private static final class Compiler
    {
        final ScriptDef def;
        final Result result = new Result();
        final IdentityHashMap<ScriptFlow.Stmt, String> ids = new IdentityHashMap<ScriptFlow.Stmt, String>();
        int nextId = 1;

        Compiler(ScriptDef def)
        {
            this.def = def;
        }

        Result run(ScriptFlow flow)
        {
            this.def.nodes().clear();
            final ScriptDef.Node start = new ScriptDef.Node();
            start.id = "start";
            start.type = "start";
            this.def.nodes().add(start);
            this.allocateSeq(flow.body());
            final String entry = this.wireSeq(flow.body(), null, null, true);
            start.setOutput("next", entry);
            return this.result;
        }

        void allocateSeq(List<ScriptFlow.Stmt> list)
        {
            for (final ScriptFlow.Stmt stmt : list)
            {
                this.allocate(stmt);
            }
        }

        void allocate(ScriptFlow.Stmt stmt)
        {
            if (stmt == null)
            {
                return;
            }

            if (stmt.isBreak() || stmt.isContinue())
            {
                if (!stmt.branches.isEmpty())
                {
                    this.error(stmt, "break/continue 不能带子步骤");
                }

                return;
            }

            if (stmt.isSection())
            {
                this.allocateBranches(stmt);
                return;
            }

            if ("start".equals(stmt.type))
            {
                this.error(stmt, "start 是系统步骤，不能出现在脚本树中");
                return;
            }

            if ("goto".equals(stmt.type))
            {
                this.error(stmt, "format 2 不允许 goto；请用条件、循环和 break/continue 组织结构");
                return;
            }

            final ScriptNodes.NodeType spec = ScriptNodes.find(stmt.type);

            if (spec == null)
            {
                this.error(stmt, "未知步骤类型: " + stmt.type);
                return;
            }

            final ScriptDef.Node node = new ScriptDef.Node();
            node.id = "n" + (this.nextId++);
            node.type = stmt.type;
            node.title = stmt.title == null ? "" : stmt.title;
            node.note = stmt.note == null ? "" : stmt.note;

            for (final Map.Entry<String, Object> e : ScriptNodes.defaultParams(stmt.type).entrySet())
            {
                node.params.put(e.getKey(), ScriptFlow.copyValue(e.getValue()));
            }

            for (final Map.Entry<String, Object> e : stmt.params.entrySet())
            {
                if (e.getValue() != null)
                {
                    node.params.put(e.getKey(), ScriptFlow.copyValue(e.getValue()));
                }
            }

            ScriptFlow.copyFailure(node.failure, stmt.failure);
            this.def.nodes().add(node);
            this.ids.put(stmt, node.id);
            this.allocateBranches(stmt);
        }

        void allocateBranches(ScriptFlow.Stmt stmt)
        {
            for (final List<ScriptFlow.Stmt> list : stmt.branches.values())
            {
                this.allocateSeq(list);
            }
        }

        String wireSeq(List<ScriptFlow.Stmt> list, String after, Loop loop, boolean reachable)
        {
            if (reachable)
            {
                this.warnUnreachableSeq(list);
            }

            String target = after;

            for (int i = list.size() - 1; i >= 0; i--)
            {
                target = this.wireStmt(list.get(i), target, loop);
            }

            return target;
        }

        void warnUnreachableSeq(List<ScriptFlow.Stmt> list)
        {
            boolean live = true;

            for (final ScriptFlow.Stmt stmt : list)
            {
                if (!live)
                {
                    this.warn(stmt, "步骤位于不可达代码中（前面已经结束、跳出或无法继续）");
                }

                if (live && !this.canFallThrough(stmt))
                {
                    live = false;
                }
            }
        }

        String wireStmt(ScriptFlow.Stmt stmt, String after, Loop loop)
        {
            if (stmt == null)
            {
                return after;
            }

            if (stmt.isBreak())
            {
                if (loop == null)
                {
                    this.error(stmt, "break 只能在循环内使用");
                    return after;
                }

                return loop.after;
            }

            if (stmt.isContinue())
            {
                if (loop == null)
                {
                    this.error(stmt, "continue 只能在循环内使用");
                    return after;
                }

                return loop.head;
            }

            if (stmt.isSection())
            {
                for (final String port : stmt.branches.keySet())
                {
                    if (!"body".equals(port))
                    {
                        this.error(stmt, "分组只有 body 子块，不能有出口: " + port);
                    }
                }

                final List<ScriptFlow.Stmt> body = stmt.branches.get("body");
                return body == null || body.isEmpty() ? after : this.wireSeq(body, after, loop, true);
            }

            final ScriptNodes.NodeType spec = ScriptNodes.find(stmt.type);
            final String id = this.ids.get(stmt);

            if (spec == null || id == null)
            {
                return after;
            }

            final ScriptDef.Node node = this.def.node(id);

            if (node == null)
            {
                return after;
            }

            if ("goto".equals(stmt.failure.mode))
            {
                this.error(stmt, "format 2 不允许失败策略 goto；请用条件分支处理失败结果");
            }
            else if (!java.util.Arrays.asList(ScriptDef.FAIL_MODES).contains(stmt.failure.mode))
            {
                this.error(stmt, "失败策略未知: " + stmt.failure.mode);
            }

            final boolean isLoop = ScriptNodes.isLoop(stmt.type);

            for (final Map.Entry<String, List<ScriptFlow.Stmt>> e : stmt.branches.entrySet())
            {
                final String port = e.getKey();
                final ScriptNodes.OutputRole role = ScriptNodes.outputRole(stmt.type, port);

                if (role == null)
                {
                    if (stmt.isSection())
                    {
                        continue;
                    }

                    this.error(stmt, "步骤 " + stmt.type + " 没有出口: " + port);
                    continue;
                }

                if (role == ScriptNodes.OutputRole.MAIN)
                {
                    this.error(stmt, "出口 " + port + " 由顺序自动连接，不能在 branches 中手写");
                    continue;
                }

                if (role == ScriptNodes.OutputRole.BODY && !isLoop)
                {
                    this.error(stmt, "只有循环步骤可以有 body 子块: " + stmt.type);
                    continue;
                }

                if (role == ScriptNodes.OutputRole.BODY && isLoop)
                {
                    final boolean bodyEffective = hasEffectiveStatements(e.getValue());

                    if (!bodyEffective)
                    {
                        this.error(stmt, "循环体不能为空");
                    }
                    else
                    {
                        final String child = this.wireSeq(e.getValue(), id, new Loop(after, id), true);
                        node.setOutput(port, child);
                    }

                    continue;
                }

                final boolean effective = hasEffectiveStatements(e.getValue());

                if (!effective)
                {
                    if (role == ScriptNodes.OutputRole.BODY)
                    {
                        this.error(stmt, "循环体不能为空");
                    }

                    continue;
                }

                final String childAfter;
                final Loop childLoop;

                if (role == ScriptNodes.OutputRole.BODY)
                {
                    childAfter = id;
                    childLoop = new Loop(after, id);
                }
                else
                {
                    childAfter = after;
                    childLoop = loop;
                }

                final String child = this.wireSeq(e.getValue(), childAfter, childLoop, true);
                node.setOutput(port, child);
            }

            if (isLoop)
            {
                final List<ScriptFlow.Stmt> body = stmt.branches.get("body");

                if (!hasEffectiveStatements(body))
                {
                    if (!stmt.branches.containsKey("body"))
                    {
                        this.error(stmt, "循环体不能为空");
                    }

                    node.setOutput("body", id);
                }

                if ("loop_forever".equals(stmt.type) && !hasBreakAtThisLevel(body))
                {
                    this.warn(stmt, "永久循环没有 break 出口；只能靠手动停止或异常结束");
                }
            }

            for (final String port : spec.outputs())
            {
                if (stmt.branches.containsKey(port))
                {
                    continue;
                }

                final ScriptNodes.OutputRole role = ScriptNodes.outputRole(stmt.type, port);

                if (role == ScriptNodes.OutputRole.MAIN)
                {
                    node.setOutput(port, after);
                }
                else if (role == ScriptNodes.OutputRole.BRANCH)
                {
                    node.setOutput(port, after);
                }
            }

            return id;
        }

        boolean canFallThrough(ScriptFlow.Stmt stmt)
        {
            if (stmt == null)
            {
                return true;
            }

            if (stmt.isBreak() || stmt.isContinue())
            {
                return false;
            }

            if (stmt.isSection())
            {
                final List<ScriptFlow.Stmt> body = stmt.branches.get("body");
                return body == null || this.canFallThroughSeq(body);
            }

            if ("stop".equals(stmt.type))
            {
                return false;
            }

            if ("if".equals(stmt.type))
            {
                final List<ScriptFlow.Stmt> yes = stmt.branches.get("true");
                final List<ScriptFlow.Stmt> no = stmt.branches.get("false");

                if (!hasEffectiveStatements(yes) || !hasEffectiveStatements(no))
                {
                    return true;
                }

                return this.canFallThroughSeq(yes) || this.canFallThroughSeq(no);
            }

            if ("switch".equals(stmt.type))
            {
                final ScriptNodes.NodeType spec = ScriptNodes.find("switch");

                for (final String port : spec.outputs())
                {
                    final List<ScriptFlow.Stmt> branch = stmt.branches.get(port);

                    if (!hasEffectiveStatements(branch) || this.canFallThroughSeq(branch))
                    {
                        return true;
                    }
                }

                return false;
            }

            if ("loop_forever".equals(stmt.type))
            {
                return hasBreakAtThisLevel(stmt.branches.get("body"));
            }

            return true;
        }

        boolean canFallThroughSeq(List<ScriptFlow.Stmt> list)
        {
            for (final ScriptFlow.Stmt stmt : list)
            {
                if (!this.canFallThrough(stmt))
                {
                    return false;
                }
            }

            return true;
        }

        boolean hasBreakAtThisLevel(List<ScriptFlow.Stmt> list)
        {
            if (list == null)
            {
                return false;
            }

            for (final ScriptFlow.Stmt stmt : list)
            {
                if (stmt.isBreak())
                {
                    return true;
                }

                if (stmt.isSection())
                {
                    if (this.hasBreakAtThisLevel(stmt.branches.get("body")))
                    {
                        return true;
                    }

                    continue;
                }

                if (ScriptNodes.isLoop(stmt.type))
                {

                    continue;
                }

                for (final List<ScriptFlow.Stmt> branch : stmt.branches.values())
                {
                    if (this.hasBreakAtThisLevel(branch))
                    {
                        return true;
                    }
                }
            }

            return false;
        }

        void error(ScriptFlow.Stmt stmt, String message)
        {
            this.result.errors.add(where(stmt) + message);
            List<String> list = this.result.errorsByStmt.get(stmt);

            if (list == null)
            {
                list = new ArrayList<String>();
                this.result.errorsByStmt.put(stmt, list);
            }

            list.add(message);
        }

        void warn(ScriptFlow.Stmt stmt, String message)
        {
            this.result.warnings.add(where(stmt) + message);
            List<String> list = this.result.warningsByStmt.get(stmt);

            if (list == null)
            {
                list = new ArrayList<String>();
                this.result.warningsByStmt.put(stmt, list);
            }

            list.add(message);
        }

        static String where(ScriptFlow.Stmt stmt)
        {
            final String label = stmt.title != null && !stmt.title.trim().isEmpty() ? stmt.title : stmt.type;
            return "[" + label + "] ";
        }
    }

    private ScriptCompiler()
    {
    }

    public static Result compile(ScriptDef def, ScriptFlow flow)
    {
        return new Compiler(def).run(flow);
    }

    static boolean hasEffectiveStatements(List<ScriptFlow.Stmt> list)
    {
        if (list == null)
        {
            return false;
        }

        for (final ScriptFlow.Stmt stmt : list)
        {
            if (stmt == null)
            {
                continue;
            }

            if (stmt.isBreak() || stmt.isContinue())
            {
                return true;
            }

            if (stmt.isSection())
            {
                if (hasEffectiveStatements(stmt.branches.get("body")))
                {
                    return true;
                }

                continue;
            }

            return true;
        }

        return false;
    }
}
