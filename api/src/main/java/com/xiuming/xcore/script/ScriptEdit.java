package com.xiuming.xcore.script;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ScriptEdit
{
    private ScriptEdit()
    {
    }

    public static final class PasteResult
    {
        public final List<String> nodeIds;

        PasteResult(List<String> nodeIds)
        {
            this.nodeIds = nodeIds;
        }
    }

    public static ScriptDef copyFragment(ScriptDef source, Collection<String> selectedNodeIds)
    {
        if (source == null || selectedNodeIds == null || selectedNodeIds.isEmpty())
        {
            return new ScriptDef();
        }

        final Set<String> selected = new LinkedHashSet<String>(selectedNodeIds);
        final ScriptDef fragment = new ScriptDef();
        final Map<String, ScriptDef.Node> selectedNodes = new LinkedHashMap<String, ScriptDef.Node>();

        for (final ScriptDef.Node node : source.nodes())
        {
            if (selected.contains(node.id))
            {
                selectedNodes.put(node.id, node);
            }
        }

        final Set<String> copiedGroups = new LinkedHashSet<String>();

        for (final ScriptDef.Node node : selectedNodes.values())
        {
            if (node.group != null && !node.group.isEmpty() && source.group(node.group) != null)
            {
                copiedGroups.add(node.group);
            }
        }

        for (final ScriptDef.Group group : source.groups())
        {
            if (copiedGroups.contains(group.id))
            {
                final ScriptDef.Group copy = new ScriptDef.Group();
                copy.id = group.id;
                copy.title = group.title;
                copy.note = group.note;
                fragment.groups().add(copy);
            }
        }

        for (final ScriptDef.Node node : selectedNodes.values())
        {
            final ScriptDef.Node copy = new ScriptDef.Node();
            copy.id = node.id;
            copy.type = node.type;
            copy.title = node.title;
            copy.note = node.note;
            copy.group = copiedGroups.contains(node.group) ? node.group : "";
            copy.x = node.x;
            copy.y = node.y;
            copy.params.putAll(deepCopyMap(node.params));

            for (final Map.Entry<String, String> entry : node.outputs.entrySet())
            {
                final String target = entry.getValue();
                copy.outputs.put(entry.getKey(), target != null && selectedNodes.containsKey(target) ? target : "");
            }

            copy.failure.mode = node.failure.mode;
            copy.failure.retryCount = node.failure.retryCount;
            copy.failure.intervalTicks = node.failure.intervalTicks;
            copy.failure.gotoId = selectedNodes.containsKey(node.failure.gotoId) ? node.failure.gotoId : "";
            copy.failure.timeoutTicks = node.failure.timeoutTicks;

            if ("goto".equals(node.type))
            {
                final String target = node.param("target").trim();
                copy.setParam("target", selectedNodes.containsKey(target) ? target : "");
            }

            fragment.nodes().add(copy);
        }

        return fragment;
    }

    public static PasteResult paste(ScriptDef target, ScriptDef fragment, double dx, double dy)
    {
        if (target == null || fragment == null || fragment.nodes().isEmpty())
        {
            return new PasteResult(new ArrayList<String>());
        }

        final Map<String, String> nodeIds = new LinkedHashMap<String, String>();
        final Map<String, String> groupIds = new LinkedHashMap<String, String>();
        final Set<String> usedGroups = new HashSet<String>();

        for (final ScriptDef.Group group : target.groups())
        {
            usedGroups.add(group.id);
        }

        int groupNext = 1;

        for (final ScriptDef.Group group : fragment.groups())
        {
            while (usedGroups.contains("g" + groupNext))
            {
                groupNext++;
            }

            final String newGroupId = "g" + groupNext;
            groupNext++;
            groupIds.put(group.id, newGroupId);
            usedGroups.add(newGroupId);
            final ScriptDef.Group copy = new ScriptDef.Group();
            copy.id = newGroupId;
            copy.title = group.title;
            copy.note = group.note;
            target.groups().add(copy);
        }

        int idNext = 1;

        try
        {
            idNext = Integer.parseInt(target.nextNodeId().substring(1));
        }
        catch (RuntimeException ignored)
        {
            idNext = 1;
        }

        for (final ScriptDef.Node node : fragment.nodes())
        {
            nodeIds.put(node.id, "n" + idNext++);
        }

        final List<String> created = new ArrayList<String>();

        for (final ScriptDef.Node node : fragment.nodes())
        {
            final String newId = nodeIds.get(node.id);
            final ScriptDef.Node copy = new ScriptDef.Node();
            copy.id = newId;
            copy.type = node.type;
            copy.title = node.title;
            copy.note = node.note;
            copy.group = groupIds.containsKey(node.group) ? groupIds.get(node.group) : "";
            copy.x = node.x + dx;
            copy.y = node.y + dy;
            copy.params.putAll(deepCopyMap(node.params));

            for (final Map.Entry<String, String> entry : node.outputs.entrySet())
            {
                final String mapped = nodeIds.get(entry.getValue());
                copy.outputs.put(entry.getKey(), mapped == null ? "" : mapped);
            }

            copy.failure.mode = node.failure.mode;
            copy.failure.retryCount = node.failure.retryCount;
            copy.failure.intervalTicks = node.failure.intervalTicks;
            copy.failure.timeoutTicks = node.failure.timeoutTicks;
            final String mappedFailure = nodeIds.get(node.failure.gotoId);
            copy.failure.gotoId = mappedFailure == null ? "" : mappedFailure;

            if ("goto".equals(node.type))
            {
                final String targetId = node.param("target").trim();
                final String mapped = nodeIds.get(targetId);
                copy.setParam("target", mapped == null ? "" : mapped);
            }

            target.nodes().add(copy);
            created.add(newId);
        }

        return new PasteResult(created);
    }

    private static Map<String, Object> deepCopyMap(Map<String, Object> source)
    {
        final Map<String, Object> out = new LinkedHashMap<String, Object>();

        for (final Map.Entry<String, Object> entry : source.entrySet())
        {
            out.put(entry.getKey(), deepCopy(entry.getValue()));
        }

        return out;
    }

    private static Object deepCopy(Object value)
    {
        if (value instanceof Map)
        {
            final Map<?, ?> map = (Map<?, ?>) value;
            final Map<String, Object> out = new LinkedHashMap<String, Object>();

            for (final Map.Entry<?, ?> entry : map.entrySet())
            {
                out.put(String.valueOf(entry.getKey()), deepCopy(entry.getValue()));
            }

            return out;
        }

        if (value instanceof List)
        {
            final List<?> list = (List<?>) value;
            final List<Object> out = new ArrayList<Object>(list.size());

            for (final Object item : list)
            {
                out.add(deepCopy(item));
            }

            return out;
        }

        return value;
    }
}
