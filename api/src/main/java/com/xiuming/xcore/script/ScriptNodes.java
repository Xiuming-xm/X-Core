package com.xiuming.xcore.script;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScriptNodes
{

    public static final String TEXT = "text";
    public static final String NUM = "num";
    public static final String BOOL = "bool";
    public static final String ENUM = "enum";
    public static final String EXPR = "expr";
    public static final String COND = "cond";
    public static final String POS = "pos";
    public static final String FILTER = "filter";
    public static final String VAR = "var";
    public static final String SLOTS = "slots";
    public static final String NODE = "node";
    public static final String STOCK = "stock";
    public static final String ITEM = "item";

    public enum OutputRole
    {

        MAIN,

        BRANCH,

        OPTIONAL,

        BODY,

        TERMINAL
    }

    private ScriptNodes()
    {
    }

    public static final class Param
    {
        private final String name;
        private final String kind;
        private final String defaultValue;
        private final String choices;

        private Param(String name, String kind, String defaultValue, String choices)
        {
            this.name = name;
            this.kind = kind;
            this.defaultValue = defaultValue == null ? "" : defaultValue;
            this.choices = choices == null ? "" : choices;
        }

        public String name()
        {
            return this.name;
        }

        public String kind()
        {
            return this.kind;
        }

        public String defaultValue()
        {
            return this.defaultValue;
        }

        public String choices()
        {
            return this.choices;
        }

        public String[] choiceList()
        {
            return this.choices.isEmpty() ? new String[0] : this.choices.split("\\|");
        }

        public boolean isEnum()
        {
            return ENUM.equals(this.kind) || BOOL.equals(this.kind);
        }

        public String labelKey(String nodeId)
        {
            return "xcore.script.node." + nodeId + ".p." + this.name;
        }
    }

    public static final class NodeType
    {
        private final String id;
        private final String group;
        private final String[] outputs;
        private final List<Param> params;
        private final Map<String, Param> byName;

        private NodeType(String id, String group, String[] outputs, List<Param> params)
        {
            this.id = id;
            this.group = group;
            this.outputs = outputs;
            this.params = Collections.unmodifiableList(params);
            final Map<String, Param> map = new LinkedHashMap<String, Param>();

            for (final Param param : params)
            {
                map.put(param.name(), param);
            }

            this.byName = Collections.unmodifiableMap(map);
        }

        public String id()
        {
            return this.id;
        }

        public String group()
        {
            return this.group;
        }

        public String labelKey()
        {
            return "xcore.script.node." + this.id;
        }

        public String[] outputs()
        {
            return this.outputs.clone();
        }

        public List<Param> params()
        {
            return this.params;
        }

        public Param param(String name)
        {
            return this.byName.get(name);
        }
    }

    private static final Map<String, NodeType> TYPES = new LinkedHashMap<String, NodeType>();
    private static final List<NodeType> ALL;
    private static final String[][] GROUPS = {
            {"flow", "xcore.script.group.flow"},
            {"player", "xcore.script.group.player"},
            {"container", "xcore.script.group.container"},
            {"stock", "xcore.script.group.stock"},
            {"world", "xcore.script.group.world"},
            {"show", "xcore.script.group.show"},
    };

    static
    {
        final List<NodeType> list = new ArrayList<NodeType>();
        list.add(type("start", "flow", new String[] {"next"}));
        list.add(type("stop", "flow", new String[] {}, new Param[] {
                        p("message", TEXT, ""),
                    }));
        list.add(type("if", "flow", new String[] {"true", "false"}, new Param[] {
                        p("cond", COND, ""),
                    }));
        list.add(type("switch", "flow", new String[] {"c0", "c1", "c2", "c3", "c4", "c5", "default"}, new Param[] {
                        p("value", EXPR, ""),
                        p("c0", EXPR, ""),
                        p("c1", EXPR, ""),
                        p("c2", EXPR, ""),
                        p("c3", EXPR, ""),
                        p("c4", EXPR, ""),
                        p("c5", EXPR, ""),
                    }));
        list.add(type("loop_count", "flow", new String[] {"body", "done"}, new Param[] {
                        p("count", EXPR, "3"),
                    }));
        list.add(type("loop_forever", "flow", new String[] {"body"}));
        list.add(type("loop_while", "flow", new String[] {"body", "done"}, new Param[] {
                        p("cond", COND, ""),
                    }));
        list.add(type("loop_foreach", "flow", new String[] {"body", "done"}, new Param[] {
                        p("list", VAR, "list"),
                        p("item", VAR, "item"),
                    }));
        list.add(type("wait_ticks", "flow", new String[] {"next"}, new Param[] {
                        p("ticks", EXPR, "20"),
                    }));
        list.add(type("wait_until", "flow", new String[] {"next", "timeout"}, new Param[] {
                        p("cond", COND, ""),
                        p("timeout", EXPR, "200"),
                    }));
        list.add(type("goto", "flow", new String[] {}, new Param[] {
                        p("target", NODE, ""),
                    }));
        list.add(type("set_var", "flow", new String[] {"next"}, new Param[] {
                        p("name", VAR, "value"),
                        p("value", EXPR, ""),
                    }));
        list.add(type("change_var", "flow", new String[] {"next"}, new Param[] {
                        p("name", VAR, "value"),
                        p("op", ENUM, "+", "+|-|*|/|%|min|max"),
                        p("value", EXPR, "1"),
                    }));
        list.add(type("rand_var", "flow", new String[] {"next"}, new Param[] {
                        p("name", VAR, "value"),
                        p("min", EXPR, "0"),
                        p("max", EXPR, "10"),
                    }));
        list.add(type("debug", "flow", new String[] {"next"}, new Param[] {
                        p("text", EXPR, ""),
                        p("channel", ENUM, "ACTIONBAR", "ACTIONBAR|CHAT|LOG"),
                    }));
        list.add(type("look_at", "player", new String[] {"next"}, new Param[] {
                        p("target", POS, ""),
                        p("mode", ENUM, "FAKE", "REAL|FAKE"),
                    }));
        list.add(type("click_block", "player", new String[] {"next"}, new Param[] {
                        p("target", POS, ""),
                        p("face", ENUM, "AUTO", "AUTO|UP|DOWN|NORTH|SOUTH|EAST|WEST"),
                        p("point", POS, ""),
                        p("button", ENUM, "RIGHT", "RIGHT|LEFT|MIDDLE"),
                        p("mode", ENUM, "FAKE", "REAL|FAKE"),
                        p("sneak", BOOL, "false"),
                        p("hold", EXPR, "0"),
                        p("rot", ENUM, "AUTO", "AUTO|NONE"),
                    }));
        list.add(type("use_item", "player", new String[] {"next"}, new Param[] {
                        p("target", POS, ""),
                        p("mode", ENUM, "FAKE", "REAL|FAKE"),
                        p("hold", EXPR, "0"),
                        p("sneak", BOOL, "false"),
                    }));
        list.add(type("attack_entity", "player", new String[] {"next"}, new Param[] {
                        p("selector", TEXT, ""),
                        p("mode", ENUM, "FAKE", "REAL|FAKE"),
                        p("hold", EXPR, "0"),
                    }));
        list.add(type("interact_entity", "player", new String[] {"next"}, new Param[] {
                        p("selector", TEXT, ""),
                        p("mode", ENUM, "FAKE", "REAL|FAKE"),
                        p("hold", EXPR, "0"),
                    }));
        list.add(type("switch_slot", "player", new String[] {"next"}, new Param[] {
                        p("slot", EXPR, ""),
                        p("filter", FILTER, ""),
                    }));
        list.add(type("equip_item", "player", new String[] {"next"}, new Param[] {
                        p("where", ENUM, "HOTBAR", "HOTBAR|OFFHAND"),
                        p("filter", FILTER, ""),
                    }));
        list.add(type("sneak", "player", new String[] {"next"}, new Param[] {
                        p("mode", ENUM, "TOGGLE", "ON|OFF|TOGGLE"),
                    }));
        list.add(type("sprint", "player", new String[] {"next"}, new Param[] {
                        p("mode", ENUM, "TOGGLE", "ON|OFF|TOGGLE"),
                    }));
        list.add(type("drop_item", "player", new String[] {"next"}, new Param[] {
                        p("what", ENUM, "HOTBAR", "HOTBAR|CURSOR"),
                    }));
        list.add(type("move_input", "player", new String[] {"next"}, new Param[] {
                        p("keys", TEXT, "forward"),
                        p("ticks", EXPR, "10"),
                    }));
        list.add(type("stop_action", "player", new String[] {"next"}, new Param[] {
                        p("what", ENUM, "ALL", "ALL|PATH|INPUT|USE"),
                    }));
        list.add(type("path_to", "player", new String[] {"next", "failed"}, new Param[] {
                        p("target", POS, ""),
                        p("radius", EXPR, "1.0"),
                        p("timeout", EXPR, "0"),
                    }));
        list.add(type("read_player", "player", new String[] {"next"}, new Param[] {
                        p("field", ENUM, "X", "X|Y|Z|YAW|PITCH|HEALTH|FOOD|SATURATION|AIR|ON_GROUND|IN_WATER|DIMENSION|GAMEMODE|HELD|OFFHAND|EYE_X|EYE_Y|EYE_Z|VELOCITY_X|VELOCITY_Y|VELOCITY_Z|SCREEN_OPEN|SNEAKING|SPRINTING"),
                        p("var", VAR, "value"),
                    }));
        list.add(type("open_container", "container", new String[] {"next"}, new Param[] {
                        p("target", POS, ""),
                        p("invisible", BOOL, "true"),
                        p("timeout", EXPR, "100"),
                    }));
        list.add(type("close_container", "container", new String[] {"next"}));
        list.add(type("click_slot", "container", new String[] {"next"}, new Param[] {
                        p("slot", EXPR, ""),
                        p("button", ENUM, "LEFT", "LEFT|RIGHT|MIDDLE"),
                        p("type", ENUM, "PICKUP", "PICKUP|QUICK_MOVE|SWAP|THROW|QUICK_CRAFT"),
                        p("wait", EXPR, "2"),
                    }));
        list.add(type("drag_split", "container", new String[] {"next"}, new Param[] {
                        p("from", SLOTS, ""),
                        p("to", SLOTS, ""),
                        p("button", ENUM, "LEFT", "LEFT|RIGHT"),
                        p("wait", EXPR, "2"),
                    }));
        list.add(type("click_outside", "container", new String[] {"next"}, new Param[] {
                        p("button", ENUM, "LEFT", "LEFT|RIGHT"),
                    }));
        list.add(type("move_slot_to_slot", "container", new String[] {"next"}, new Param[] {
                        p("from", EXPR, ""),
                        p("to", EXPR, ""),
                        p("count", EXPR, "64"),
                    }));
        list.add(type("slot_put", "container", new String[] {"next"}, new Param[] {
                        p("slot", EXPR, "0"),
                        p("filter", FILTER, ""),
                        p("count", EXPR, "1"),
                        p("gotVar", VAR, ""),
                    }));
        list.add(type("slot_take", "container", new String[] {"next"}, new Param[] {
                        p("slot", EXPR, "0"),
                        p("filter", FILTER, ""),
                        p("count", EXPR, "1"),
                        p("gotVar", VAR, ""),
                    }));
        list.add(type("read_slot", "container", new String[] {"next"}, new Param[] {
                        p("slot", EXPR, ""),
                        p("itemVar", VAR, "slot_item"),
                        p("countVar", VAR, "slot_count"),
                        p("nbtVar", VAR, ""),
                    }));
        list.add(type("read_container", "container", new String[] {"next"}, new Param[] {
                        p("listVar", VAR, "container"),
                    }));
        list.add(type("read_inventory", "container", new String[] {"next"}, new Param[] {
                        p("scope", ENUM, "ALL", "ALL|MAIN|HOTBAR|CRAFT"),
                        p("listVar", VAR, "inventory"),
                    }));
        list.add(type("inv_count", "container", new String[] {"next"}, new Param[] {
                        p("filter", FILTER, ""),
                        p("var", VAR, "inv_count"),
                    }));
        list.add(type("inv_find", "container", new String[] {"next"}, new Param[] {
                        p("filter", FILTER, ""),
                        p("var", VAR, "inv_slot"),
                    }));
        list.add(type("recipe_match", "container", new String[] {"next", "none"}, new Param[] {
                        p("type", TEXT, "minecraft:crafting"),
                        p("inputs", TEXT, ""),
                        p("resultVar", VAR, "recipe_result"),
                    }));
        list.add(type("craft", "container", new String[] {"next"}, new Param[] {
                        p("grid", ENUM, "2x2", "2x2|3x3"),
                        p("inputs", TEXT, ""),
                        p("wait", EXPR, "2"),
                    }));
        list.add(type("item_info", "container", new String[] {"next"}, new Param[] {
                        p("filter", FILTER, ""),
                        p("field", ENUM, "ID", "ID|COUNT|MAX_STACK|MAX_DAMAGE|DAMAGE|IS_TOOL|IS_FOOD|IS_BLOCK|TAGS|ENCHANTS"),
                        p("var", VAR, "item_info"),
                    }));
        list.add(type("stock_scan", "stock", new String[] {"next"}, new Param[] {
                        p("stock", STOCK, ""),
                        p("countVar", VAR, ""),
                    }));
        list.add(type("stock_take", "stock", new String[] {"next"}, new Param[] {
                        p("stock", STOCK, ""),
                        p("filter", FILTER, ""),
                        p("count", EXPR, "1"),
                        p("gotVar", VAR, ""),
                    }));
        list.add(type("stock_put", "stock", new String[] {"next"}, new Param[] {
                        p("stock", STOCK, ""),
                        p("filter", FILTER, ""),
                        p("count", EXPR, "1"),
                        p("gotVar", VAR, ""),
                    }));
        list.add(type("stock_count", "stock", new String[] {"next"}, new Param[] {
                        p("stock", STOCK, ""),
                        p("filter", FILTER, ""),
                        p("var", VAR, "stock_count"),
                    }));
        list.add(type("stock_has", "stock", new String[] {"true", "false"}, new Param[] {
                        p("stock", STOCK, ""),
                        p("filter", FILTER, ""),
                        p("min", EXPR, "1"),
                    }));
        list.add(type("stock_highlight", "stock", new String[] {"next"}, new Param[] {
                        p("stock", STOCK, ""),
                        p("on", BOOL, "true"),
                    }));
        list.add(type("find_blocks", "world", new String[] {"next", "empty"}, new Param[] {
                        p("radius", EXPR, "16"),
                        p("filter", FILTER, ""),
                        p("sort", ENUM, "NEAREST", "NEAREST|FIRST"),
                        p("limit", EXPR, "16"),
                        p("var", VAR, "blocks"),
                    }));
        list.add(type("find_entities", "world", new String[] {"next", "empty"}, new Param[] {
                        p("radius", EXPR, "16"),
                        p("selector", TEXT, ""),
                        p("sort", ENUM, "NEAREST", "NEAREST|FIRST"),
                        p("limit", EXPR, "16"),
                        p("var", VAR, "entities"),
                    }));
        list.add(type("read_block", "world", new String[] {"next"}, new Param[] {
                        p("pos", POS, ""),
                        p("prop", TEXT, ""),
                        p("var", VAR, "block_prop"),
                    }));
        list.add(type("read_block_nbt", "world", new String[] {"next"}, new Param[] {
                        p("pos", POS, ""),
                        p("path", TEXT, ""),
                        p("var", VAR, "block_nbt"),
                    }));
        list.add(type("distance", "world", new String[] {"next"}, new Param[] {
                        p("pos", POS, ""),
                        p("var", VAR, "distance"),
                    }));
        list.add(type("can_see", "world", new String[] {"next"}, new Param[] {
                        p("pos", POS, ""),
                        p("var", VAR, "can_see"),
                    }));
        list.add(type("read_world", "world", new String[] {"next"}, new Param[] {
                        p("field", ENUM, "DAY_TIME", "DIMENSION|TIME|DAY_TIME|DAY|RAIN|THUNDER|BIOME|LIGHT"),
                        p("var", VAR, "world"),
                    }));
        list.add(type("actionbar", "show", new String[] {"next"}, new Param[] {
                        p("text", EXPR, ""),
                    }));
        list.add(type("highlight_block", "show", new String[] {"next"}, new Param[] {
                        p("pos", POS, ""),
                        p("ticks", EXPR, "100"),
                    }));
        ALL = Collections.unmodifiableList(list);

        for (final NodeType type : list)
        {
            TYPES.put(type.id(), type);
        }
    }

    public static List<NodeType> all()
    {
        return ALL;
    }

    public static NodeType find(String id)
    {
        return id == null ? null : TYPES.get(id);
    }

    public static boolean isLoop(String type)
    {
        return type != null && type.startsWith("loop_") && TYPES.containsKey(type);
    }

    public static OutputRole outputRole(String type, String port)
    {
        final NodeType spec = find(type);

        if (spec == null || port == null)
        {
            return null;
        }

        boolean present = false;

        for (final String output : spec.outputs())
        {
            if (output.equals(port))
            {
                present = true;
                break;
            }
        }

        if (!present)
        {
            return null;
        }

        if ("next".equals(port) || "done".equals(port))
        {
            return OutputRole.MAIN;
        }

        if ("body".equals(port))
        {
            return OutputRole.BODY;
        }

        if ("failed".equals(port) || "timeout".equals(port) || "empty".equals(port) || "none".equals(port))
        {
            return OutputRole.OPTIONAL;
        }

        return OutputRole.BRANCH;
    }

    public static boolean isTerminal(String type)
    {
        final NodeType spec = find(type);
        return spec != null && spec.outputs().length == 0;
    }

    public static List<NodeType> inGroup(String group)
    {
        final List<NodeType> out = new ArrayList<NodeType>();

        for (final NodeType type : ALL)
        {
            if (type.group().equals(group))
            {
                out.add(type);
            }
        }

        return out;
    }

    public static String[][] groups()
    {
        final String[][] copy = new String[GROUPS.length][];

        for (int i = 0; i < GROUPS.length; i++)
        {
            copy[i] = GROUPS[i].clone();
        }

        return copy;
    }

    public static String groupLabelKey(String group)
    {
        for (final String[] entry : GROUPS)
        {
            if (entry[0].equals(group))
            {
                return entry[1];
            }
        }

        return "xcore.script.group.other";
    }

    public static Map<String, Object> defaultParams(String type)
    {
        final Map<String, Object> out = new LinkedHashMap<String, Object>();
        final NodeType spec = find(type);

        if (spec == null)
        {
            return out;
        }

        for (final Param param : spec.params())
        {
            out.put(param.name(), param.defaultValue());
        }

        return out;
    }

    private static Param p(String name, String kind, String defaultValue)
    {
        return new Param(name, kind, defaultValue, "");
    }

    private static Param p(String name, String kind, String defaultValue, String choices)
    {
        return new Param(name, kind, defaultValue, choices);
    }

    private static NodeType type(String id, String group, String[] outputs, Param... params)
    {
        final List<Param> list = new ArrayList<Param>();

        for (final Param param : params)
        {
            list.add(param);
        }

        return new NodeType(id, group, outputs, list);
    }
}
