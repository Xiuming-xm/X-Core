package com.xiuming.xcore.client.script;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.xiuming.xcore.client.GuiDraw2D;
import com.xiuming.xcore.script.ScriptDef;
import com.xiuming.xcore.script.ScriptEdit;
import com.xiuming.xcore.script.ScriptNodes;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ScriptFlowScreen extends Screen
{
    private static final int NODE_W = 160;
    private static final int HEADER_H = 18;
    private static final int PORT_H = 13;
    private static final int TOP_H = 52;
    private static final int ROW1_Y = 5;
    private static final int ROW2_Y = 27;
    private static final int BTN_H = 18;
    private static final int BTN_W = 44;
    private static final double MIN_ZOOM = 0.08D;
    private static final double MAX_ZOOM = 2.0D;
    private static final int MAX_HISTORY = 50;
    private static final int MENU_W = 138;
    private static final int MENU_ROW_H = 17;

    private final Screen parent;
    private final ScriptDef def;
    private final ScriptUi.Hits hits = new ScriptUi.Hits();
    private final ScriptUi.Hits menuHits = new ScriptUi.Hits();
    private final List<NodeBox> boxes = new ArrayList<NodeBox>();
    private final Set<String> selected = new LinkedHashSet<String>();
    private final Deque<ScriptDef> undoStack = new ArrayDeque<ScriptDef>();
    private final Deque<ScriptDef> redoStack = new ArrayDeque<ScriptDef>();
    private final Map<String, double[]> dragOrigins = new LinkedHashMap<String, double[]>();
    private String selectedId = "";
    private String linkingNodeId;
    private String linkingPort;
    private String notice = "";
    private long noticeUntil;
    private double panX;
    private double panY;
    private double zoom = 1.0D;
    private String draggingNodeId;
    private double dragStartWorldX;
    private double dragStartWorldY;
    private ScriptDef dragUndoSnapshot;
    private boolean dragChanged;
    private boolean panning;
    private double lastMouseX;
    private double lastMouseY;
    private int mouseX;
    private int mouseY;
    private String hoveredNodeId = "";
    private String menuNodeId = "";
    private int menuX;
    private int menuY;
    private int menuRectX;
    private int menuRectY;
    private int menuRectW;
    private int menuRectH;
    private static ScriptDef clipboard;
    private static String clipboardScriptId = "";

    private static final class NodeBox
    {
        final ScriptDef.Node node;
        final int x;
        final int y;
        final int w;
        final int h;
        final String[] ports;

        NodeBox(ScriptDef.Node node, int x, int y, int w, int h, String[] ports)
        {
            this.node = node;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.ports = ports;
        }
    }

    public ScriptFlowScreen(Screen parent, ScriptDef def)
    {
        super(Component.literal(def.name()));
        this.parent = parent;
        this.def = def;
        this.panX = ScriptStore.uiNumber(def.id(), "panX", 0.0D);
        this.panY = ScriptStore.uiNumber(def.id(), "panY", 0.0D);
        this.zoom = clamp(ScriptStore.uiNumber(def.id(), "zoom", 1.0D), MIN_ZOOM, MAX_ZOOM);
        final ScriptDef.Node start = def.startNode();
        this.selectOnly(start == null ? "" : start.id);
    }

    private static double clamp(double value, double min, double max)
    {
        return Math.max(min, Math.min(max, value));
    }

    private void notice(String text)
    {
        this.notice = text == null ? "" : text;
        this.noticeUntil = System.currentTimeMillis() + 4500L;
    }

    private void save()
    {
        if (!ScriptStore.save(this.def))
        {
            this.notice(ScriptUi.tr("xcore.script.text.7b1be8c492") + ScriptStore.lastNotice());
        }
    }

    private void saveView()
    {
        ScriptStore.setUi(this.def.id(), "panX", Double.valueOf(this.panX));
        ScriptStore.setUi(this.def.id(), "panY", Double.valueOf(this.panY));
        ScriptStore.setUi(this.def.id(), "zoom", Double.valueOf(this.zoom));
    }

    private double worldX(double screenX)
    {
        return (screenX - this.panX) / this.zoom;
    }

    private double worldY(double screenY)
    {
        return (screenY - this.panY) / this.zoom;
    }

    private ScriptDef.Node selected()
    {
        if (!this.selectedId.isEmpty())
        {
            final ScriptDef.Node node = this.def.node(this.selectedId);

            if (node != null)
            {
                return node;
            }
        }

        for (final String id : this.selected)
        {
            final ScriptDef.Node node = this.def.node(id);

            if (node != null)
            {
                return node;
            }
        }

        return null;
    }

    private void selectOnly(String nodeId)
    {
        this.selected.clear();
        this.selectedId = "";

        if (nodeId != null && !nodeId.isEmpty() && this.def.node(nodeId) != null)
        {
            this.selected.add(nodeId);
            this.selectedId = nodeId;
        }
    }

    private void reconcileSelection()
    {
        this.selected.removeIf(id -> this.def.node(id) == null);

        if (!this.selected.contains(this.selectedId))
        {
            this.selectedId = this.selected.isEmpty() ? "" : this.selected.iterator().next();
        }
    }

    private static String[] portsOf(ScriptDef.Node node)
    {
        final ScriptNodes.NodeType spec = ScriptNodes.find(node.type);

        if (spec != null && spec.outputs().length > 0)
        {
            return spec.outputs();
        }

        if (!node.outputs.isEmpty())
        {
            return node.outputs.keySet().toArray(new String[0]);
        }

        return new String[] {"next"};
    }

    private static int groupColor(String type)
    {
        final ScriptNodes.NodeType spec = ScriptNodes.find(type);
        final String group = spec == null ? "" : spec.group();

        switch (group)
        {
            case "flow":
                return 0xFF2F5D8F;
            case "player":
                return 0xFF3F7A55;
            case "container":
                return 0xFF86613A;
            case "stock":
                return 0xFF644583;
            case "world":
                return 0xFF2F7280;
            case "show":
                return 0xFF80404E;
            default:
                return 0xFF44506A;
        }
    }

    private static int groupFrameColor(String groupId)
    {
        final int[] palette = {0xFF5C8DFF, 0xFF57C785, 0xFFE0A44A, 0xFFB07CFF, 0xFF4FC3D9, 0xFFE06B7A, 0xFF8FA8FF};
        return palette[Math.floorMod(groupId == null ? 0 : groupId.hashCode(), palette.length)];
    }

    private static int alpha(int color, int a)
    {
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private static int heightOf(ScriptDef.Node node)
    {
        final String[] ports = portsOf(node);
        return HEADER_H + ports.length * PORT_H + 6;
    }

    private NodeBox boxOf(String nodeId)
    {
        for (final NodeBox box : this.boxes)
        {
            if (box.node.id.equals(nodeId))
            {
                return box;
            }
        }

        return null;
    }

    private NodeBox nodeAt(double mouseX, double mouseY)
    {
        if (mouseY < TOP_H)
        {
            return null;
        }

        final double wx = this.worldX(mouseX);
        final double wy = this.worldY(mouseY);

        for (int i = this.boxes.size() - 1; i >= 0; i--)
        {
            final NodeBox box = this.boxes.get(i);

            if (wx >= box.x && wx < box.x + box.w && wy >= box.y && wy < box.y + box.h)
            {
                return box;
            }
        }

        return null;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        graphics.fill(0, 0, this.width, this.height, 0xFF0E131C);
        final GuiDraw2D draw = new GuiDraw2D(graphics);
        this.hits.clear();
        this.menuHits.clear();
        this.boxes.clear();

        double cell = 32.0D * this.zoom;

        while (cell < 9.0D)
        {
            cell *= 2.0D;
        }

        double gx = this.panX % cell;

        if (gx < 0.0D)
        {
            gx += cell;
        }

        double gy = this.panY % cell;

        if (gy < 0.0D)
        {
            gy += cell;
        }

        for (double x = gx; x < this.width; x += cell)
        {
            for (double y = gy; y < this.height; y += cell)
            {
                graphics.fill((int) Math.round(x), (int) Math.round(y), (int) Math.round(x) + 1,
                        (int) Math.round(y) + 1, 0x18FFFFFF);
            }
        }

        for (final ScriptDef.Node node : this.def.nodes())
        {
            this.boxes.add(new NodeBox(node, (int) Math.round(node.x), (int) Math.round(node.y), NODE_W,
                    heightOf(node), portsOf(node)));
        }

        final NodeBox hoverBox = this.nodeAt(mouseX, mouseY);
        this.hoveredNodeId = hoverBox == null ? "" : hoverBox.node.id;

        graphics.pose().pushMatrix();
        graphics.pose().translate((float) this.panX, (float) this.panY);
        graphics.pose().scale((float) this.zoom, (float) this.zoom);

        for (final ScriptDef.Group group : this.def.groups())
        {
            int minX = Integer.MAX_VALUE;
            int minY = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxY = Integer.MIN_VALUE;
            int count = 0;

            for (final NodeBox box : this.boxes)
            {
                if (!group.id.equals(box.node.group))
                {
                    continue;
                }

                minX = Math.min(minX, box.x);
                minY = Math.min(minY, box.y);
                maxX = Math.max(maxX, box.x + box.w);
                maxY = Math.max(maxY, box.y + box.h);
                count++;
            }

            if (count == 0)
            {
                continue;
            }

            final int color = groupFrameColor(group.id);
            final int left = minX - 18;
            final int top = minY - 32;
            final int fw = maxX - minX + 36;
            final int fh = maxY - minY + 50;
            draw.roundedRect(left, top, fw, fh, 10.0F, alpha(color, 0x16));
            draw.roundedOutline(left, top, fw, fh, 10.0F, 1.5F, alpha(color, 0x7A));
            final String title = ScriptUi.groupLabel(group) + " · " + count;
            graphics.drawString(this.font, ScriptUi.clip(this.font, title, Math.max(40, fw - 20)), left + 10, top + 7,
                    color, false);
        }

        for (final NodeBox box : this.boxes)
        {
            for (int i = 0; i < box.ports.length; i++)
            {
                final String next = box.node.output(box.ports[i]);

                if (next == null)
                {
                    continue;
                }

                final NodeBox target = this.boxOf(next);

                if (target == null)
                {
                    continue;
                }

                final int x1 = box.x + box.w;
                final int y1 = box.y + HEADER_H + i * PORT_H + PORT_H / 2;
                final int x2 = target.x;
                final int y2 = target.y + target.h / 2;
                final boolean active = this.selected.contains(box.node.id) || this.selected.contains(target.node.id);
                draw.line(x1, y1, x2, y2, 2.0F, active ? ScriptUi.ACCENT : 0xFF5C7FA8);
            }
        }

        for (final NodeBox box : this.boxes)
        {
            final boolean isSel = this.selected.contains(box.node.id);
            final boolean isLink = box.node.id.equals(this.linkingNodeId);
            final boolean isHover = box.node.id.equals(this.hoveredNodeId);
            final ScriptNodes.NodeType spec = ScriptNodes.find(box.node.type);
            draw.roundedRect(box.x, box.y, box.w, box.h, 5.0F, 0xFF1C2534);
            draw.roundedOutline(box.x, box.y, box.w, box.h, 5.0F, isSel || isLink ? 2.0F : 1.0F,
                    isLink ? ScriptUi.WARN : (isSel ? ScriptUi.ACCENT : (isHover ? 0xFF889AB8 : ScriptUi.BORDER)));
            draw.roundedRect(box.x, box.y, box.w, HEADER_H, 5.0F, groupColor(box.node.type));
            final String typeLabel = spec == null ? box.node.type : ScriptUi.translated(spec.labelKey());
            final String titleText = box.node.title == null ? "" : box.node.title.trim();
            final String header = titleText.isEmpty() ? box.node.id + " · " + typeLabel : titleText + " · " + box.node.id;
            final boolean hasNote = box.node.note != null && !box.node.note.isEmpty();
            graphics.drawString(this.font, ScriptUi.clip(this.font, header, box.w - (hasNote ? 20 : 10)), box.x + 6,
                    box.y + 5, 0xFFFFFFFF, false);

            if (hasNote)
            {
                draw.circle(box.x + box.w - 8, box.y + HEADER_H / 2, 2.0F, 0xFFF2F6FF);
            }

            for (int i = 0; i < box.ports.length; i++)
            {
                final String port = box.ports[i];
                final int py = box.y + HEADER_H + i * PORT_H;
                final boolean linked = box.node.output(port) != null;
                graphics.drawString(this.font, port, box.x + 8, py + 3, linked ? ScriptUi.TEXT : ScriptUi.DIM, false);
                final int cx = box.x + box.w;
                final int cy = py + PORT_H / 2;
                draw.circle(cx, cy, 4.5F, linked ? ScriptUi.OK : 0xFF7A879E);

                if (isLink && port.equals(this.linkingPort))
                {
                    draw.circle(cx, cy, 6.5F, ScriptUi.WARN);
                }

                final String nodeId = box.node.id;
                final int sx = (int) Math.round(cx * this.zoom + this.panX);
                final int sy = (int) Math.round(cy * this.zoom + this.panY);
                final int half = Math.max(8, (int) Math.round(8.0D * this.zoom));
                this.hits.add(sx - half, sy - half, half * 2, half * 2, () -> this.clickPort(nodeId, port));
            }

            draw.circle(box.x, box.y + box.h / 2, 3.5F, 0xFF7A879E);
        }

        if (this.linkingNodeId != null && this.linkingPort != null)
        {
            final NodeBox source = this.boxOf(this.linkingNodeId);

            if (source != null)
            {
                final int i = java.util.Arrays.asList(source.ports).indexOf(this.linkingPort);

                if (i >= 0)
                {
                    final int x1 = source.x + source.w;
                    final int y1 = source.y + HEADER_H + i * PORT_H + PORT_H / 2;
                    draw.line(x1, y1, (int) Math.round(this.worldX(mouseX)), (int) Math.round(this.worldY(mouseY)),
                            1.5F, ScriptUi.WARN);
                }
            }
        }

        graphics.pose().popMatrix();

        draw.roundedRect(0, 0, this.width, TOP_H, 0.0F, 0xF0141B28);
        graphics.fill(0, TOP_H - 1, this.width, TOP_H, 0xFF2A3448);
        graphics.fill(0, TOP_H - 27, this.width, TOP_H - 26, 0x402A3448);
        final ScriptDef.Node sel = this.selected();
        final boolean hasSel = sel != null;
        int bx = 6;
        bx = this.hits.button(graphics, this.font, draw, bx, ROW1_Y, BTN_W, BTN_H,
                ScriptUi.tr("xcore.script.editor.back"), 0, mouseX, mouseY, this::onClose) + 4;
        bx = this.hits.button(graphics, this.font, draw, bx, ROW1_Y, BTN_W, BTN_H,
                ScriptUi.tr("xcore.script.editor.add"), ScriptUi.ACCENT, mouseX, mouseY, this::openPalette) + 4;
        bx = this.hits.button(graphics, this.font, draw, bx, ROW1_Y, BTN_W, BTN_H,
                ScriptUi.tr("xcore.script.editor.params"), hasSel ? ScriptUi.OK : ScriptUi.DIM, mouseX, mouseY,
                () -> this.openParams(this.selectedId)) + 4;
        bx = this.hits.button(graphics, this.font, draw, bx, ROW1_Y, BTN_W, BTN_H,
                ScriptUi.tr("xcore.script.editor.info"), hasSel ? ScriptUi.OK : ScriptUi.DIM, mouseX, mouseY,
                () -> this.openNodeInfo(this.selectedId)) + 4;
        bx = this.hits.button(graphics, this.font, draw, bx, ROW1_Y, BTN_W, BTN_H,
                ScriptUi.tr("xcore.script.editor.copy"), hasSel ? 0 : ScriptUi.DIM, mouseX, mouseY,
                this::copySelection) + 4;
        bx = this.hits.button(graphics, this.font, draw, bx, ROW1_Y, BTN_W, BTN_H,
                ScriptUi.tr("xcore.script.editor.paste"), this.canPaste() ? 0 : ScriptUi.DIM, mouseX, mouseY,
                this::pasteClipboard) + 4;
        bx = this.hits.button(graphics, this.font, draw, bx, ROW1_Y, BTN_W, BTN_H,
                ScriptUi.tr("xcore.script.editor.delete"), hasSel ? ScriptUi.DANGER : ScriptUi.DIM, mouseX, mouseY,
                this::deleteSelected) + 4;

        if (this.width - bx > 40)
        {
            final String title = this.def.name() + " · " + this.def.nodes().size()
                    + ScriptUi.tr("xcore.script.text.ba7983367b");
            graphics.drawString(this.font, ScriptUi.clip(this.font, title, this.width - bx - 8), bx, 11,
                    ScriptUi.DIM, false);
        }

        int bx2 = 6;
        bx2 = this.hits.button(graphics, this.font, draw, bx2, ROW2_Y, BTN_W, BTN_H,
                ScriptUi.tr("xcore.script.editor.undo"), this.undoStack.isEmpty() ? ScriptUi.DIM : 0, mouseX, mouseY,
                this::undo) + 4;
        bx2 = this.hits.button(graphics, this.font, draw, bx2, ROW2_Y, BTN_W, BTN_H,
                ScriptUi.tr("xcore.script.editor.redo"), this.redoStack.isEmpty() ? ScriptUi.DIM : 0, mouseX, mouseY,
                this::redo) + 4;
        bx2 = this.hits.button(graphics, this.font, draw, bx2, ROW2_Y, BTN_W, BTN_H,
                ScriptUi.tr("xcore.script.editor.clear"), hasSel ? ScriptUi.WARN : ScriptUi.DIM, mouseX, mouseY,
                this::clearLinks) + 4;
        bx2 = this.hits.button(graphics, this.font, draw, bx2, ROW2_Y, BTN_W, BTN_H,
                ScriptUi.tr("xcore.script.editor.fit"), 0, mouseX, mouseY, this::fitView) + 4;
        bx2 = this.hits.button(graphics, this.font, draw, bx2, ROW2_Y, BTN_W, BTN_H,
                ScriptUi.tr("xcore.script.editor.outline"), ScriptUi.ACCENT, mouseX, mouseY, this::openOutline) + 4;
        bx2 = this.hits.button(graphics, this.font, draw, bx2, ROW2_Y, 52, BTN_H,
                Math.round(this.zoom * 100.0D) + "%", 0, mouseX, mouseY, this::resetZoom) + 4;

        this.drawContextMenu(graphics, draw, mouseX, mouseY);

        String tip;

        if (System.currentTimeMillis() < this.noticeUntil && !this.notice.isEmpty())
        {
            tip = this.notice;
        }
        else if (this.linkingNodeId != null)
        {
            tip = ScriptUi.tr("xcore.script.text.2f663a27dc") + this.linkingNodeId + "." + this.linkingPort
                    + ScriptUi.tr("xcore.script.text.22d88794c6");
        }
        else if (hoverBox != null && hoverBox.node.note != null && !hoverBox.node.note.isEmpty())
        {
            tip = hoverBox.node.note;
        }
        else
        {
            tip = ScriptUi.tr("xcore.script.editor.hint");
        }

        graphics.drawString(this.font, ScriptUi.clip(this.font, tip, this.width - 24), 12, this.height - 20,
                this.linkingNodeId != null || (System.currentTimeMillis() < this.noticeUntil && !this.notice.isEmpty())
                        ? ScriptUi.WARN : ScriptUi.DIM,
                false);
    }

    private void drawContextMenu(GuiGraphics graphics, GuiDraw2D draw, int mouseX, int mouseY)
    {
        if (this.menuNodeId == null || this.menuNodeId.isEmpty())
        {
            return;
        }

        final ScriptDef.Node node = this.def.node(this.menuNodeId);

        if (node == null)
        {
            this.menuNodeId = "";
            return;
        }

        final int rows = 4;
        this.menuRectW = MENU_W;
        this.menuRectH = 19 + rows * MENU_ROW_H + 4;
        this.menuRectX = Math.max(4, Math.min(this.menuX, this.width - MENU_W - 4));
        this.menuRectY = Math.max(TOP_H + 2, Math.min(this.menuY, this.height - this.menuRectH - 4));
        draw.roundedRect(this.menuRectX, this.menuRectY, MENU_W, this.menuRectH, 5.0F, 0xF0202A3C);
        draw.roundedOutline(this.menuRectX, this.menuRectY, MENU_W, this.menuRectH, 5.0F, 1.0F, ScriptUi.BORDER);
        graphics.drawString(this.font,
                ScriptUi.clip(this.font, node.title == null || node.title.isEmpty() ? node.id : node.title, MENU_W - 12),
                this.menuRectX + 6, this.menuRectY + 5, ScriptUi.ACCENT, false);
        graphics.fill(this.menuRectX + 4, this.menuRectY + 17, this.menuRectX + MENU_W - 4, this.menuRectY + 18,
                0xFF36425C);
        final String nodeId = node.id;
        int y = this.menuRectY + 20;
        y = this.menuItem(graphics, draw, y, mouseX, mouseY,
                ScriptUi.tr("xcore.script.editor.params"), () -> this.openParams(nodeId));
        y = this.menuItem(graphics, draw, y, mouseX, mouseY,
                ScriptUi.tr("xcore.script.editor.node_info"), () -> this.openNodeInfo(nodeId));
        y = this.menuItem(graphics, draw, y, mouseX, mouseY,
                ScriptUi.tr("xcore.script.editor.copy"), () ->
                {
                    this.closeMenu();
                    this.copySelection();
                });
        this.menuItem(graphics, draw, y, mouseX, mouseY,
                ScriptUi.tr("xcore.script.editor.delete"), ScriptUi.DANGER, () ->
                {
                    this.closeMenu();
                    this.deleteSelected();
                });
    }

    private int menuItem(GuiGraphics graphics, GuiDraw2D draw, int y, int mouseX, int mouseY, String label,
            Runnable action)
    {
        return this.menuItem(graphics, draw, y, mouseX, mouseY, label, 0xFFFFFFFF, action);
    }

    private int menuItem(GuiGraphics graphics, GuiDraw2D draw, int y, int mouseX, int mouseY, String label,
            int color, Runnable action)
    {
        final boolean hover = mouseX >= this.menuRectX && mouseX < this.menuRectX + MENU_W && mouseY >= y
                && mouseY < y + MENU_ROW_H;

        if (hover)
        {
            draw.roundedRect(this.menuRectX + 3, y, MENU_W - 6, MENU_ROW_H - 1, 3.0F, 0xFF2E3F5E);
        }

        graphics.drawString(this.font, ScriptUi.clip(this.font, label, MENU_W - 16), this.menuRectX + 9,
                y + (MENU_ROW_H - 8) / 2, color, false);
        this.menuHits.add(this.menuRectX + 2, y, MENU_W - 4, MENU_ROW_H, action);
        return y + MENU_ROW_H;
    }

    private void closeMenu()
    {
        this.menuNodeId = "";
    }

    private boolean controlDown()
    {
        final com.mojang.blaze3d.platform.Window window = this.minecraft.getWindow();
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_CONTROL);
    }

    private boolean shiftDown()
    {
        final com.mojang.blaze3d.platform.Window window = this.minecraft.getWindow();
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    private boolean insideMenu(double mouseX, double mouseY)
    {
        return this.menuNodeId != null && !this.menuNodeId.isEmpty() && mouseX >= this.menuRectX
                && mouseX < this.menuRectX + this.menuRectW && mouseY >= this.menuRectY
                && mouseY < this.menuRectY + this.menuRectH;
    }

    private void clickPort(String nodeId, String port)
    {
        if (nodeId.equals(this.linkingNodeId) && port.equals(this.linkingPort))
        {
            this.linkingNodeId = null;
            this.linkingPort = null;
            this.notice(ScriptUi.tr("xcore.script.text.f7c1514440"));
            return;
        }

        final ScriptDef.Node node = this.def.node(nodeId);

        if (node == null)
        {
            return;
        }

        if (node.output(port) != null && this.linkingNodeId == null)
        {
            this.pushUndo();
            node.setOutput(port, null);
            this.save();
            this.notice(ScriptUi.tr("xcore.script.text.ea1f50bfe2") + nodeId + "." + port);
            return;
        }

        this.linkingNodeId = nodeId;
        this.linkingPort = port;
    }

    private void openPalette()
    {
        this.minecraft.setScreen(new ScriptPaletteScreen(this, this.def, type ->
        {
            final ScriptDef.Node sel = this.selected();
            double x;
            double y;

            if (sel != null)
            {
                x = sel.x + NODE_W + 50.0D;
                y = sel.y;
            }
            else
            {
                x = this.worldX(this.width / 2.0D) - NODE_W / 2.0D;
                y = this.worldY((this.height + TOP_H) / 2.0D) - 20.0D;
            }

            this.pushUndo();
            final ScriptDef.Node added = ScriptDef.newNodeFor(this.def, type, x, y);

            if (sel != null && sel.group != null && !sel.group.isEmpty())
            {
                added.group = sel.group;
            }

            this.def.nodes().add(added);
            this.selectOnly(added.id);
            this.linkingNodeId = null;
            this.linkingPort = null;
            this.save();
            this.notice(ScriptUi.tr("xcore.script.text.a58469e235") + " " + added.id);
        }));
    }

    private void openParams(String nodeId)
    {
        final ScriptDef.Node node = nodeId == null ? null : this.def.node(nodeId);

        if (node == null)
        {
            this.notice(ScriptUi.tr("xcore.script.editor.no_node"));
            return;
        }

        this.closeMenu();
        this.selectOnly(node.id);
        this.pushUndo();
        this.minecraft.setScreen(new ScriptParamScreen(this, this.def, node.id));
    }

    private void openNodeInfo(String nodeId)
    {
        final ScriptDef.Node node = nodeId == null ? null : this.def.node(nodeId);

        if (node == null)
        {
            this.notice(ScriptUi.tr("xcore.script.editor.no_node"));
            return;
        }

        this.closeMenu();
        final ScriptDef.Group group = node.group == null || node.group.isEmpty() ? null : this.def.group(node.group);
        this.pushUndo();
        this.minecraft.setScreen(new ScriptNodeInfoScreen(this, this.def, node, group,
                (title, note, groupTitle, groupNote) -> this.applyNodeInfo(node, title, note, groupTitle, groupNote)));
    }

    private void applyNodeInfo(ScriptDef.Node node, String title, String note, String groupTitle, String groupNote)
    {
        node.title = title == null ? "" : title.trim();
        node.note = note == null ? "" : note.trim();
        final String wanted = groupTitle == null ? "" : groupTitle.trim();
        final String wantedNote = groupNote == null ? "" : groupNote.trim();

        if (wanted.isEmpty())
        {
            node.group = "";
        }
        else
        {
            ScriptDef.Group target = null;

            for (final ScriptDef.Group group : this.def.groups())
            {
                if (wanted.equals(group.title) || wanted.equals(group.id))
                {
                    target = group;
                    break;
                }
            }

            final String oldId = node.group == null ? "" : node.group;
            final ScriptDef.Group current = oldId.isEmpty() ? null : this.def.group(oldId);

            if (target == null && current != null)
            {
                current.title = wanted;
                current.note = wantedNote;
                target = current;
            }
            else if (target == null)
            {
                target = new ScriptDef.Group();
                target.id = this.nextGroupId();
                target.title = wanted;
                target.note = wantedNote;
                this.def.groups().add(target);
            }
            else
            {
                target.note = wantedNote;
            }

            node.group = target.id;
        }

        this.save();
        this.notice(ScriptUi.tr("xcore.script.editor.info_saved"));
    }

    private String nextGroupId()
    {
        int n = 1;

        while (this.def.group("g" + n) != null)
        {
            n++;
        }

        return "g" + n;
    }

    private void clearLinks()
    {
        if (this.selected.isEmpty())
        {
            this.notice(ScriptUi.tr("xcore.script.editor.no_node"));
            return;
        }

        this.pushUndo();
        final Set<String> ids = new LinkedHashSet<String>(this.selected);

        for (final ScriptDef.Node other : this.def.nodes())
        {
            for (final String port : new ArrayList<String>(other.outputs.keySet()))
            {
                final String target = other.output(port);

                if (ids.contains(target) || ids.contains(other.id))
                {
                    other.setOutput(port, null);
                }
            }
        }

        this.save();
        this.notice(ScriptUi.tr("xcore.script.editor.clear") + " " + ids.size());
    }

    private void deleteSelected()
    {
        if (this.selected.isEmpty())
        {
            this.notice(ScriptUi.tr("xcore.script.editor.no_node"));
            return;
        }

        final List<String> doomed = new ArrayList<String>();
        boolean hitStart = false;

        for (final String id : this.selected)
        {
            final ScriptDef.Node node = this.def.node(id);

            if (node == null)
            {
                continue;
            }

            if ("start".equals(node.type))
            {
                hitStart = true;
            }
            else
            {
                doomed.add(id);
            }
        }

        if (doomed.isEmpty())
        {
            this.notice(ScriptUi.tr("xcore.script.editor.start_locked"));
            return;
        }

        this.pushUndo();
        final Set<String> ids = new LinkedHashSet<String>(doomed);
        this.def.nodes().removeIf(node -> ids.contains(node.id));

        for (final ScriptDef.Node other : this.def.nodes())
        {
            for (final String port : new ArrayList<String>(other.outputs.keySet()))
            {
                if (ids.contains(other.output(port)))
                {
                    other.setOutput(port, null);
                }
            }

            if ("goto".equals(other.type) && ids.contains(other.param("target").trim()))
            {
                other.setParam("target", "");
            }

            if (other.failure != null && ids.contains(other.failure.gotoId))
            {
                other.failure.gotoId = "";
            }
        }

        this.selectOnly("");
        this.save();
        this.notice(ScriptUi.tr("xcore.script.editor.delete_done", doomed.size())
                + (hitStart ? " · " + ScriptUi.tr("xcore.script.editor.start_locked") : ""));
    }

    private boolean canPaste()
    {
        return clipboard != null && this.def.id().equals(clipboardScriptId) && !clipboard.nodes().isEmpty();
    }

    private void copySelection()
    {
        if (this.selected.isEmpty())
        {
            this.notice(ScriptUi.tr("xcore.script.editor.no_node"));
            return;
        }

        clipboard = ScriptEdit.copyFragment(this.def, this.selected);
        clipboardScriptId = this.def.id();
        this.notice(ScriptUi.tr("xcore.script.editor.copy_done", this.selected.size()));
    }

    private void pasteClipboard()
    {
        if (!this.canPaste())
        {
            this.notice(ScriptUi.tr("xcore.script.editor.clipboard_empty"));
            return;
        }

        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;

        for (final ScriptDef.Node node : clipboard.nodes())
        {
            minX = Math.min(minX, node.x);
            minY = Math.min(minY, node.y);
        }

        this.pushUndo();
        final ScriptEdit.PasteResult result = ScriptEdit.paste(this.def, clipboard,
                this.worldX(this.mouseX) - minX, this.worldY(this.mouseY) - minY);

        if (result.nodeIds.isEmpty())
        {
            this.notice(ScriptUi.tr("xcore.script.editor.clipboard_empty"));
            return;
        }

        this.selected.clear();
        this.selected.addAll(result.nodeIds);
        this.selectedId = result.nodeIds.get(0);
        this.save();
        this.notice(ScriptUi.tr("xcore.script.editor.paste_done", result.nodeIds.size()));
    }

    private void duplicateSelection()
    {
        if (this.selected.isEmpty())
        {
            this.notice(ScriptUi.tr("xcore.script.editor.no_node"));
            return;
        }

        clipboard = ScriptEdit.copyFragment(this.def, this.selected);
        clipboardScriptId = this.def.id();
        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;

        for (final ScriptDef.Node node : clipboard.nodes())
        {
            minX = Math.min(minX, node.x);
            minY = Math.min(minY, node.y);
        }

        this.pushUndo();
        final ScriptEdit.PasteResult result = ScriptEdit.paste(this.def, clipboard, 40.0D, 40.0D);

        if (!result.nodeIds.isEmpty())
        {
            this.selected.clear();
            this.selected.addAll(result.nodeIds);
            this.selectedId = result.nodeIds.get(0);
            this.save();
            this.notice(ScriptUi.tr("xcore.script.editor.paste_done", result.nodeIds.size()));
        }
    }

    private void selectAll()
    {
        this.selected.clear();

        for (final ScriptDef.Node node : this.def.nodes())
        {
            this.selected.add(node.id);
        }

        this.selectedId = this.selected.isEmpty() ? "" : this.selected.iterator().next();
    }

    private ScriptDef snapshot()
    {
        return ScriptDef.fromMap(this.def.toMap());
    }

    private void addUndoSnapshot(ScriptDef snapshot)
    {
        this.undoStack.push(snapshot);

        while (this.undoStack.size() > MAX_HISTORY)
        {
            this.undoStack.removeLast();
        }

        this.redoStack.clear();
    }

    private void pushUndo()
    {
        this.addUndoSnapshot(this.snapshot());
    }

    private void restore(ScriptDef snapshot)
    {
        this.def.nodes().clear();
        this.def.nodes().addAll(snapshot.nodes());
        this.def.groups().clear();
        this.def.groups().addAll(snapshot.groups());
        this.def.variables().clear();
        this.def.variables().addAll(snapshot.variables());
        this.linkingNodeId = null;
        this.linkingPort = null;
        this.draggingNodeId = null;
        this.closeMenu();
        this.reconcileSelection();
    }

    private void undo()
    {
        if (this.undoStack.isEmpty())
        {
            this.notice(ScriptUi.tr("xcore.script.editor.no_undo"));
            return;
        }

        this.redoStack.push(this.snapshot());

        if (this.redoStack.size() > MAX_HISTORY)
        {
            this.redoStack.removeLast();
        }

        this.restore(this.undoStack.pop());
        this.save();
        this.notice(ScriptUi.tr("xcore.script.editor.undo_done"));
    }

    private void redo()
    {
        if (this.redoStack.isEmpty())
        {
            this.notice(ScriptUi.tr("xcore.script.editor.no_redo"));
            return;
        }

        this.undoStack.push(this.snapshot());

        if (this.undoStack.size() > MAX_HISTORY)
        {
            this.undoStack.removeLast();
        }

        this.restore(this.redoStack.pop());
        this.save();
        this.notice(ScriptUi.tr("xcore.script.editor.redo_done"));
    }

    private void fitView()
    {
        if (this.def.nodes().isEmpty())
        {
            this.zoom = 1.0D;
            this.panX = 0.0D;
            this.panY = 0.0D;
            this.saveView();
            return;
        }

        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;

        for (final ScriptDef.Node node : this.def.nodes())
        {
            minX = Math.min(minX, node.x);
            minY = Math.min(minY, node.y);
            maxX = Math.max(maxX, node.x + NODE_W);
            maxY = Math.max(maxY, node.y + heightOf(node));
        }

        minX -= 24.0D;
        minY -= 40.0D;
        maxX += 24.0D;
        maxY += 24.0D;

        final double worldW = Math.max(1.0D, maxX - minX);
        final double worldH = Math.max(1.0D, maxY - minY);
        final double availW = Math.max(40.0D, this.width - 80.0D);
        final double availH = Math.max(40.0D, this.height - TOP_H - 70.0D);
        this.zoom = clamp(Math.min(availW / worldW, availH / worldH), MIN_ZOOM, MAX_ZOOM);
        this.panX = (this.width - worldW * this.zoom) / 2.0D - minX * this.zoom;
        this.panY = TOP_H + (this.height - TOP_H - worldH * this.zoom) / 2.0D - minY * this.zoom;
        this.saveView();
        this.notice(ScriptUi.tr("xcore.script.editor.fit") + " " + Math.round(this.zoom * 100.0D) + "%");
    }

    private void resetZoom()
    {
        final double centerWorldX = this.worldX(this.width / 2.0D);
        final double centerWorldY = this.worldY(TOP_H + (this.height - TOP_H) / 2.0D);
        this.zoom = 1.0D;
        this.panX = this.width / 2.0D - centerWorldX;
        this.panY = TOP_H + (this.height - TOP_H) / 2.0D - centerWorldY;
        this.saveView();
    }

    private void zoomAt(double mouseX, double mouseY, double delta)
    {
        if (mouseY < TOP_H || delta == 0.0D)
        {
            return;
        }

        final double oldZoom = this.zoom;
        final double newZoom = clamp(oldZoom * Math.exp(delta * 0.15D), MIN_ZOOM, MAX_ZOOM);

        if (Math.abs(newZoom - oldZoom) < 1.0E-5D)
        {
            return;
        }

        final double wx = this.worldX(mouseX);
        final double wy = this.worldY(mouseY);
        this.zoom = newZoom;
        this.panX = mouseX - wx * newZoom;
        this.panY = mouseY - wy * newZoom;
        this.saveView();
    }

    private void openOutline()
    {
        this.minecraft.setScreen(new ScriptOutlineScreen(this, this.def));
    }

    public void focusNode(String nodeId)
    {
        final ScriptDef.Node node = this.def.node(nodeId);

        if (node == null)
        {
            return;
        }

        this.selectOnly(node.id);
        this.zoom = Math.max(this.zoom, 0.7D);
        final double cx = node.x + NODE_W / 2.0D;
        final double cy = node.y + heightOf(node) / 2.0D;
        this.panX = this.width / 2.0D - cx * this.zoom;
        this.panY = TOP_H + (this.height - TOP_H) / 2.0D - cy * this.zoom;
        this.saveView();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        final double mouseX = event.x();
        final double mouseY = event.y();
        final int button = event.button();
        if (this.menuNodeId != null && !this.menuNodeId.isEmpty())
        {
            if (this.insideMenu(mouseX, mouseY))
            {
                this.menuHits.click(mouseX, mouseY);
            }
            else
            {
                this.closeMenu();
            }

            return true;
        }

        if (button == 0 && this.hits.click(mouseX, mouseY))
        {
            return true;
        }

        final NodeBox hitNode = this.nodeAt(mouseX, mouseY);

        if (button == 1)
        {
            if (hitNode != null)
            {
                if (!this.selected.contains(hitNode.node.id))
                {
                    this.selectOnly(hitNode.node.id);
                }

                this.selectedId = hitNode.node.id;
                this.menuNodeId = hitNode.node.id;
                this.menuX = (int) mouseX;
                this.menuY = (int) mouseY;
            }
            else
            {
                this.openPalette();
            }

            return true;
        }

        if (button != 0)
        {
            return super.mouseClicked(event, doubleClick);
        }

        if (this.linkingNodeId != null)
        {
            if (hitNode != null)
            {
                final ScriptDef.Node source = this.def.node(this.linkingNodeId);

                if (source != null)
                {
                    this.pushUndo();
                    source.setOutput(this.linkingPort, hitNode.node.id);
                    this.save();
                    this.notice(ScriptUi.tr("xcore.script.text.35afc44da7") + source.id + "." + this.linkingPort
                            + " → " + hitNode.node.id);
                }

                this.linkingNodeId = null;
                this.linkingPort = null;
                this.selectOnly(hitNode.node.id);
            }
            else
            {
                this.linkingNodeId = null;
                this.linkingPort = null;
            }

            return true;
        }

        if (hitNode != null)
        {
            final boolean multi = this.controlDown() || this.shiftDown();

            if (multi)
            {
                if (this.selected.contains(hitNode.node.id))
                {
                    this.selected.remove(hitNode.node.id);

                    if (this.selectedId.equals(hitNode.node.id))
                    {
                        this.selectedId = this.selected.isEmpty() ? "" : this.selected.iterator().next();
                    }
                }
                else
                {
                    this.selected.add(hitNode.node.id);
                    this.selectedId = hitNode.node.id;
                }

                return true;
            }

            if (!this.selected.contains(hitNode.node.id))
            {
                this.selectOnly(hitNode.node.id);
            }

            this.selectedId = hitNode.node.id;
            this.dragOrigins.clear();

            for (final String id : this.selected)
            {
                final ScriptDef.Node node = this.def.node(id);

                if (node != null)
                {
                    this.dragOrigins.put(id, new double[] {node.x, node.y});
                }
            }

            this.draggingNodeId = hitNode.node.id;
            this.dragStartWorldX = this.worldX(mouseX);
            this.dragStartWorldY = this.worldY(mouseY);
            this.dragUndoSnapshot = this.snapshot();
            this.dragChanged = false;
            return true;
        }

        this.panning = true;
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY)
    {
        final double mouseX = event.x();
        final double mouseY = event.y();
        if (this.draggingNodeId != null)
        {
            if (!this.dragChanged && this.dragUndoSnapshot != null)
            {
                this.addUndoSnapshot(this.dragUndoSnapshot);
                this.dragUndoSnapshot = null;
                this.dragChanged = true;
            }

            final double dx = this.worldX(mouseX) - this.dragStartWorldX;
            final double dy = this.worldY(mouseY) - this.dragStartWorldY;

            for (final Map.Entry<String, double[]> entry : this.dragOrigins.entrySet())
            {
                final ScriptDef.Node node = this.def.node(entry.getKey());

                if (node != null)
                {
                    node.x = Math.round(entry.getValue()[0] + dx);
                    node.y = Math.round(entry.getValue()[1] + dy);
                }
            }

            return true;
        }

        if (this.panning)
        {
            this.panX += mouseX - this.lastMouseX;
            this.panY += mouseY - this.lastMouseY;
            this.lastMouseX = mouseX;
            this.lastMouseY = mouseY;
            return true;
        }

        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        if (this.draggingNodeId != null)
        {
            this.draggingNodeId = null;
            this.dragOrigins.clear();
            this.dragUndoSnapshot = null;

            if (this.dragChanged)
            {
                this.dragChanged = false;
                this.save();
            }

            return true;
        }

        if (this.panning)
        {
            this.panning = false;
            this.saveView();
            return true;
        }

        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        this.zoomAt(mouseX, mouseY, scrollY);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        final int keyCode = event.key();
        final boolean ctrl = this.controlDown();

        if (ctrl && keyCode == 67)
        {
            this.copySelection();
            return true;
        }

        if (ctrl && keyCode == 86)
        {
            this.pasteClipboard();
            return true;
        }

        if (ctrl && keyCode == 90)
        {
            if (this.shiftDown())
            {
                this.redo();
            }
            else
            {
                this.undo();
            }

            return true;
        }

        if (ctrl && keyCode == 89)
        {
            this.redo();
            return true;
        }

        if (ctrl && keyCode == 68)
        {
            this.duplicateSelection();
            return true;
        }

        if (ctrl && keyCode == 65)
        {
            this.selectAll();
            return true;
        }

        if (keyCode == 261)
        {
            this.deleteSelected();
            return true;
        }

        return super.keyPressed(event);
    }

    @Override
    public void onClose()
    {
        this.saveView();

        if (this.minecraft != null && this.parent != null)
        {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }
}
