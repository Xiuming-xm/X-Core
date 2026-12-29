package com.xiuming.xcore.client.script;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.xiuming.xcore.client.GuiDraw2D;
import com.xiuming.xcore.script.ScriptDef;
import com.xiuming.xcore.script.ScriptFlow;
import com.xiuming.xcore.script.ScriptNodes;
import com.xiuming.xcore.script.ScriptValues;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ScriptFormScreen extends Screen
{
    private static final int TOP_H = 52;
    private static final int BOTTOM_H = 28;
    private static final int HEADER_ROW_H = 26;
    private static final int ROW_H = 22;
    private static final int ROOT_ADD_H = 24;
    private static final int DEPTH_INDENT = 20;
    private static final int MAX_HISTORY = 50;

    private static final int ROW_HEADER = 1;
    private static final int ROW_NOTE = 2;
    private static final int ROW_PARAM = 3;
    private static final int ROW_FAIL_MODE = 4;
    private static final int ROW_FAIL_NUM = 5;
    private static final int ROW_BRANCH = 6;
    private static final int ROW_ROOT_ADD = 7;

    private static final int EDIT_TITLE = 1;
    private static final int EDIT_NOTE = 2;
    private static final int EDIT_PARAM = 3;
    private static final int EDIT_FAIL = 4;
    private static final int EDIT_PICKER = 5;

    private static final List<ScriptFlow.Stmt> CLIPBOARD = new ArrayList<ScriptFlow.Stmt>();

    private final Screen parent;
    private final ScriptDef def;
    private final ScriptUi.Hits hits = new ScriptUi.Hits();
    private final ScriptUi.Hits pickerHits = new ScriptUi.Hits();
    private final List<Row> rows = new ArrayList<Row>();
    private final Set<ScriptFlow.Stmt> collapsed = Collections.newSetFromMap(
            new IdentityHashMap<ScriptFlow.Stmt, Boolean>());
    private final Deque<ScriptFlow> undoStack = new ArrayDeque<ScriptFlow>();
    private final Deque<ScriptFlow> redoStack = new ArrayDeque<ScriptFlow>();

    private EditBox box;
    private EditState edit;
    private ScriptFlow.Stmt selected;
    private ScriptFlow.Stmt pendingScroll;
    private int scroll;
    private int contentHeight;
    private int viewportY;
    private int viewportBottom;
    private int panelX;
    private int panelW;
    private int panelY;
    private int panelBottom;
    private int mouseX;
    private int mouseY;
    private String notice = "";
    private long noticeUntil;
    private boolean needsCompile;
    private boolean dirty;

    private boolean pickerOpen;
    private boolean pickerSearchMode;
    private List<ScriptFlow.Stmt> pickerTarget;
    private int pickerIndex;
    private boolean pickerInLoop;
    private int pickerScroll;
    private String pickerQuery = "";
    private List<PickerEntry> pickerEntries = new ArrayList<PickerEntry>();

    private static final class EditState
    {
        final int kind;
        final ScriptFlow.Stmt stmt;
        final ScriptNodes.Param param;
        final String key;
        final ScriptFlow snapshot;
        final boolean picker;
        int x;
        int y;
        int w;
        int h;
        String last;
        boolean undoPushed;

        EditState(int kind, ScriptFlow.Stmt stmt, ScriptNodes.Param param, String key, ScriptFlow snapshot,
                boolean picker)
        {
            this.kind = kind;
            this.stmt = stmt;
            this.param = param;
            this.key = key;
            this.snapshot = snapshot;
            this.picker = picker;
        }
    }

    private static final class Row
    {
        final int kind;
        final ScriptFlow.Stmt stmt;
        final List<ScriptFlow.Stmt> parent;
        final int index;
        final int depth;
        final boolean inLoop;
        final ScriptNodes.Param param;
        final String key;
        final String port;
        final List<ScriptFlow.Stmt> children;
        final boolean childInLoop;
        final int y;
        final int h;

        Row(int kind, ScriptFlow.Stmt stmt, List<ScriptFlow.Stmt> parent, int index, int depth, boolean inLoop,
                ScriptNodes.Param param, String key, String port, List<ScriptFlow.Stmt> children,
                boolean childInLoop, int y, int h)
        {
            this.kind = kind;
            this.stmt = stmt;
            this.parent = parent;
            this.index = index;
            this.depth = depth;
            this.inLoop = inLoop;
            this.param = param;
            this.key = key;
            this.port = port;
            this.children = children;
            this.childInLoop = childInLoop;
            this.y = y;
            this.h = h;
        }
    }

    private static final class PickerEntry
    {
        final boolean header;
        final String type;
        final String label;
        final ScriptFlow.Stmt stmt;
        final int depth;

        PickerEntry(boolean header, String type, String label, ScriptFlow.Stmt stmt, int depth)
        {
            this.header = header;
            this.type = type;
            this.label = label;
            this.stmt = stmt;
            this.depth = depth;
        }
    }

    public ScriptFormScreen(Screen parent, ScriptDef def)
    {
        super(Component.literal(def.name()));
        this.parent = parent;
        this.def = def;
        this.collapseRootSections();
    }

    private void collapseRootSections()
    {
        if (this.def.flow() == null)
        {
            return;
        }

        for (final ScriptFlow.Stmt stmt : this.def.flow().body())
        {
            if (stmt.isSection() && hasContent(stmt))
            {
                this.collapsed.add(stmt);
            }
        }
    }

    private static boolean hasContent(ScriptFlow.Stmt stmt)
    {
        for (final List<ScriptFlow.Stmt> list : stmt.branches.values())
        {
            for (final ScriptFlow.Stmt child : list)
            {
                if (child != null)
                {
                    return true;
                }
            }
        }

        return !stmt.params.isEmpty();
    }

    private static String tr(String key)
    {
        final String value = ScriptUi.tr(key);
        return value == null ? "" : value;
    }

    private void setNotice(String text)
    {
        this.notice = text == null ? "" : text;
        this.noticeUntil = System.currentTimeMillis() + 5000L;
    }

    private static String safe(String value)
    {
        return value == null ? "" : value;
    }

    @Override
    protected void init()
    {
        super.init();
        this.box = new EditBox(this.font, 0, 0, 200, 18, Component.empty());
        this.box.setMaxLength(1024);
        this.box.setBordered(true);
        this.box.setVisible(false);
        this.addRenderableWidget(this.box);
        this.edit = null;
        this.pickerOpen = false;
        this.pickerHits.clear();
        this.pickerEntries.clear();
    }

    private void hideBox()
    {
        if (this.box != null)
        {
            this.box.setVisible(false);
            this.box.setFocused(false);
        }
    }

    private void syncEdit()
    {
        if (this.edit == null || this.box == null)
        {
            return;
        }

        final String value = this.box.getValue() == null ? "" : this.box.getValue();

        if (value.equals(this.edit.last))
        {
            return;
        }

        this.edit.last = value;

        if (this.edit.picker)
        {
            if (!value.equals(this.pickerQuery))
            {
                this.pickerScroll = 0;
            }

            this.pickerQuery = value;
            return;
        }

        if (!this.edit.undoPushed)
        {
            this.pushUndoSnapshot(this.edit.snapshot);
            this.edit.undoPushed = true;
        }

        this.applyEdit(this.edit, value);
        this.needsCompile = true;
        this.dirty = true;
    }

    private void applyEdit(EditState state, String value)
    {
        switch (state.kind)
        {
            case EDIT_TITLE:
                if (state.stmt != null)
                {
                    state.stmt.title = value;
                }
                break;
            case EDIT_NOTE:
                if (state.stmt != null)
                {
                    state.stmt.note = value;
                }
                break;
            case EDIT_PARAM:
                if (state.stmt != null && state.param != null)
                {
                    state.stmt.params.put(state.param.name(), value);
                }
                break;
            case EDIT_FAIL:
                if (state.stmt != null)
                {
                    final int number = parseInt(value);

                    if ("retryCount".equals(state.key))
                    {
                        state.stmt.failure.retryCount = number;
                    }
                    else if ("interval".equals(state.key))
                    {
                        state.stmt.failure.intervalTicks = number;
                    }
                    else if ("timeout".equals(state.key))
                    {
                        state.stmt.failure.timeoutTicks = number;
                    }
                }
                break;
            default:
                break;
        }
    }

    private static int parseInt(String value)
    {
        if (value == null || value.trim().isEmpty())
        {
            return 0;
        }

        try
        {
            return Math.max(0, Integer.parseInt(value.trim()));
        }
        catch (NumberFormatException error)
        {
            return 0;
        }
    }

    private void beginEdit(int kind, ScriptFlow.Stmt stmt, ScriptNodes.Param param, String key, String value,
            int maxLength, String hint, int x, int y, int w, int h)
    {
        if (this.edit != null)
        {
            final boolean changed = this.finishEdit();

            if (changed)
            {
                this.saveFlowOnly();
            }
        }

        final EditState state = new EditState(kind, stmt, param, key, this.def.flow().copy(), false);
        state.x = x;
        state.y = y;
        state.w = w;
        state.h = h;
        state.last = value == null ? "" : value;
        this.edit = state;
        this.box.setMaxLength(maxLength);
        this.box.setValue(state.last);
        this.box.setHint(Component.literal(hint == null ? "" : hint));
        this.box.setX(x);
        this.box.setY(y);
        this.box.setWidth(w);
        this.box.setVisible(true);
        this.box.setFocused(true);
        this.box.setCursorPosition(state.last.length());
        this.box.setHighlightPos(0);
    }

    private boolean finishEdit()
    {
        if (this.edit == null)
        {
            return false;
        }

        if (this.edit.picker)
        {
            this.syncEdit();
            return false;
        }

        this.syncEdit();
        final boolean changed = this.edit.undoPushed;
        this.hideBox();
        this.edit = null;

        if (changed)
        {
            this.def.recompileFlow();
            this.needsCompile = false;
            this.dirty = true;
        }

        return changed;
    }

    private void saveFlowOnly()
    {
        if (this.needsCompile)
        {
            this.def.recompileFlow();
            this.needsCompile = false;
        }

        if (ScriptStore.save(this.def))
        {
            this.dirty = false;
        }
        else
        {
            this.setNotice(tr("xcore.script.text.7b1be8c492") + ScriptStore.lastNotice());
        }
    }

    private void saveNow(boolean inform)
    {
        final boolean changed = this.finishEdit();

        if (changed)
        {
            this.saveFlowOnly();
        }
        else if (this.needsCompile)
        {
            this.def.recompileFlow();
            this.needsCompile = false;
        }

        if (this.dirty)
        {
            this.saveFlowOnly();
        }

        if (inform)
        {
            this.setNotice(tr("xcore.script.form.saved"));
        }
    }

    private void pushUndo()
    {
        this.pushUndoSnapshot(this.def.flow().copy());
    }

    private void pushUndoSnapshot(ScriptFlow snapshot)
    {
        if (snapshot == null)
        {
            return;
        }

        this.undoStack.push(snapshot);

        while (this.undoStack.size() > MAX_HISTORY)
        {
            this.undoStack.removeLast();
        }

        this.redoStack.clear();
    }

    private void undo()
    {
        this.finishEdit();

        if (this.undoStack.isEmpty())
        {
            this.setNotice(tr("xcore.script.editor.no_undo"));
            return;
        }

        this.redoStack.push(this.def.flow().copy());
        this.def.setFlow(this.undoStack.pop());
        this.selected = null;
        this.collapsed.clear();
        this.needsCompile = false;
        this.dirty = true;
        this.saveFlowOnly();
        this.setNotice(tr("xcore.script.editor.undo_done"));
    }

    private void redo()
    {
        this.finishEdit();

        if (this.redoStack.isEmpty())
        {
            this.setNotice(tr("xcore.script.editor.no_redo"));
            return;
        }

        this.undoStack.push(this.def.flow().copy());
        this.def.setFlow(this.redoStack.pop());
        this.selected = null;
        this.collapsed.clear();
        this.needsCompile = false;
        this.dirty = true;
        this.saveFlowOnly();
        this.setNotice(tr("xcore.script.editor.redo_done"));
    }

    private void afterMutation()
    {
        this.def.recompileFlow();
        this.needsCompile = false;
        this.dirty = true;
        this.saveFlowOnly();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.syncEdit();
        this.buildRows();
        this.layoutViewport();
        this.hits.clear();

        graphics.fill(0, 0, this.width, this.height, 0xFF0E131C);
        final GuiDraw2D draw = new GuiDraw2D(graphics);
        this.drawHeader(graphics, draw, mouseX, mouseY);
        ScriptUi.panel(draw, this.panelX, this.panelY, this.panelW, this.panelBottom - this.panelY);
        this.drawRows(graphics, draw, mouseX, mouseY);
        this.drawFooter(graphics, draw);

        if (this.pickerOpen)
        {
            this.drawPicker(graphics, draw, mouseX, mouseY);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void buildRows()
    {
        this.rows.clear();
        this.contentHeight = 0;

        if (this.def.flow() == null)
        {
            return;
        }

        final int[] y = {0};
        this.emitSeq(this.def.flow().body(), 0, false, y);
        this.rows.add(new Row(ROW_ROOT_ADD, null, this.def.flow().body(), this.def.flow().body().size(), 0, false,
                null, null, null, null, false, y[0], ROOT_ADD_H));
        this.contentHeight = y[0] + ROOT_ADD_H + 8;
    }

    private void layoutViewport()
    {
        this.panelX = 6;
        this.panelY = TOP_H;
        this.panelW = this.width - 12;
        this.panelBottom = this.height - BOTTOM_H;
        this.viewportY = this.panelY + 4;
        this.viewportBottom = this.panelBottom - 4;
        final int viewH = Math.max(10, this.viewportBottom - this.viewportY);
        final int maxScroll = Math.max(0, this.contentHeight - viewH);

        if (this.pendingScroll != null)
        {
            for (final Row row : this.rows)
            {
                if (row.kind == ROW_HEADER && row.stmt == this.pendingScroll)
                {
                    if (row.y < this.scroll)
                    {
                        this.scroll = row.y;
                    }
                    else if (row.y + row.h > this.scroll + viewH)
                    {
                        this.scroll = row.y + row.h - viewH;
                    }

                    break;
                }
            }

            this.pendingScroll = null;
        }

        this.scroll = Math.max(0, Math.min(this.scroll, maxScroll));
    }

    private void drawHeader(GuiGraphics graphics, GuiDraw2D draw, int mouseX, int mouseY)
    {
        graphics.fill(0, 0, this.width, TOP_H, 0xFF0E131C);
        graphics.drawString(this.font, tr("xcore.script.form.title"), 12, 8, ScriptUi.ACCENT, false);
        graphics.drawString(this.font, ScriptUi.clip(this.font, this.def.name() + "  (" + this.def.id() + ")",
                Math.max(40, this.width - 260)), 92, 9, ScriptUi.DIM, false);
        int right = this.width - 12;
        right = this.hits.button(graphics, this.font, draw, right - 52, 6, 52, 18,
                tr("xcore.script.editor.back"), 0, mouseX, mouseY, this::onClose) - 4;
        right = this.hits.button(graphics, this.font, draw, right - 46, 6, 46, 18,
                tr("xcore.script.editor.save"), ScriptUi.ACCENT, mouseX, mouseY, () -> this.saveNow(true)) - 4;
        this.hits.button(graphics, this.font, draw, right - 64, 6, 64, 18,
                tr("xcore.script.text.06e7c7e2ad"), 0, mouseX, mouseY, this::openData);

        int x = 12;
        x = this.hits.button(graphics, this.font, draw, x, 28, 42, 18,
                tr("xcore.script.editor.undo"), this.undoStack.isEmpty() ? ScriptUi.DIM : 0, mouseX, mouseY,
                this::undo) + 4;
        x = this.hits.button(graphics, this.font, draw, x, 28, 42, 18,
                tr("xcore.script.editor.redo"), this.redoStack.isEmpty() ? ScriptUi.DIM : 0, mouseX, mouseY,
                this::redo) + 4;
        x = this.hits.button(graphics, this.font, draw, x, 28, 42, 18,
                tr("xcore.script.form.cut"), this.selected == null ? ScriptUi.DIM : 0, mouseX, mouseY,
                this::cutSelected) + 4;
        x = this.hits.button(graphics, this.font, draw, x, 28, 42, 18,
                tr("xcore.script.editor.copy"), this.selected == null ? ScriptUi.DIM : 0, mouseX, mouseY,
                this::copySelected) + 4;
        x = this.hits.button(graphics, this.font, draw, x, 28, 42, 18,
                tr("xcore.script.editor.paste"), CLIPBOARD.isEmpty() ? ScriptUi.DIM : 0, mouseX, mouseY,
                this::pasteAfterSelected) + 4;
        x = this.hits.button(graphics, this.font, draw, x, 28, 48, 18,
                tr("xcore.script.form.search"), 0, mouseX, mouseY, this::openSearch) + 4;
        this.hits.button(graphics, this.font, draw, x, 28, 52, 18,
                tr("xcore.script.form.validate"), 0, mouseX, mouseY, this::validateNow);
    }

    private void drawRows(GuiGraphics graphics, GuiDraw2D draw, int mouseX, int mouseY)
    {
        graphics.enableScissor(this.panelX + 1, this.viewportY, this.panelX + this.panelW - 1,
                this.viewportBottom);

        for (final Row row : this.rows)
        {
            final int ry = this.viewportY + row.y - this.scroll;

            if (ry + row.h <= this.viewportY || ry >= this.viewportBottom)
            {
                continue;
            }

            final boolean interactive = ry >= this.viewportY && ry + row.h <= this.viewportBottom;
            this.drawRow(graphics, draw, row, ry, mouseX, mouseY, interactive);
        }

        graphics.disableScissor();

        final int viewH = Math.max(1, this.viewportBottom - this.viewportY);

        if (this.contentHeight > viewH)
        {
            final int barX = this.panelX + this.panelW - 5;
            final int barH = Math.max(18, viewH * viewH / Math.max(1, this.contentHeight));
            final int barY = this.viewportY + (int) ((long) (viewH - barH) * this.scroll
                    / Math.max(1, this.contentHeight - viewH));
            draw.roundedRect(barX, this.viewportY, 3, viewH, 1.0F, 0x552A3448);
            draw.roundedRect(barX, barY, 3, barH, 1.0F, 0xFF5CC8FF);
        }
    }

    private void drawFooter(GuiGraphics graphics, GuiDraw2D draw)
    {
        final String message;
        final int color;

        if (!this.notice.isEmpty() && System.currentTimeMillis() < this.noticeUntil)
        {
            message = this.notice;
            color = ScriptUi.ACCENT;
        }
        else if (this.selected != null && this.def.flowErrorsByStmt().containsKey(this.selected))
        {
            message = tr("xcore.script.form.error") + first(this.def.flowErrorsByStmt().get(this.selected));
            color = ScriptUi.DANGER;
        }
        else if (!this.def.flowErrors().isEmpty())
        {
            message = tr("xcore.script.form.error") + this.def.flowErrors().get(0);
            color = ScriptUi.DANGER;
        }
        else if (this.selected != null && this.def.flowWarningsByStmt().containsKey(this.selected))
        {
            message = tr("xcore.script.form.warning") + first(this.def.flowWarningsByStmt().get(this.selected));
            color = ScriptUi.WARN;
        }
        else if (!this.def.flowWarnings().isEmpty())
        {
            message = tr("xcore.script.form.warning") + this.def.flowWarnings().get(0);
            color = ScriptUi.WARN;
        }
        else
        {
            message = tr("xcore.script.form.hint");
            color = ScriptUi.DIM;
        }

        final int errors = this.def.flowErrors().size();
        final int warnings = this.def.flowWarnings().size();

        if (errors > 0 || warnings > 0)
        {
            final String counts = tr("xcore.script.form.error") + errors + "  "
                    + tr("xcore.script.form.warning") + warnings;
            final int cw = this.font.width(counts);
            graphics.drawString(this.font, counts, this.width - cw - 12, this.panelBottom + 8, ScriptUi.DIM, false);
        }

        graphics.drawString(this.font, ScriptUi.clip(this.font, message, Math.max(80, this.width - 130)),
                12, this.panelBottom + 8, color, false);
        draw.line(6, this.panelBottom, this.width - 6, this.panelBottom, 1.0F, ScriptUi.BORDER);
    }

    private static String first(List<String> list)
    {
        return list == null || list.isEmpty() ? "" : list.get(0);
    }

    private void drawRow(GuiGraphics graphics, GuiDraw2D draw, Row row, int ry, int mouseX, int mouseY,
            boolean interactive)
    {
        final int left = this.panelX + 10 + row.depth * DEPTH_INDENT;
        final int right = this.panelX + this.panelW - 12;

        switch (row.kind)
        {
            case ROW_HEADER:
                this.drawHeaderRow(graphics, draw, row, ry, left, right, mouseX, mouseY, interactive);
                break;
            case ROW_NOTE:
                this.drawNoteRow(graphics, draw, row, ry, left, right, mouseX, mouseY, interactive);
                break;
            case ROW_PARAM:
                this.drawParamRow(graphics, draw, row, ry, left, right, mouseX, mouseY, interactive);
                break;
            case ROW_FAIL_MODE:
                this.drawFailModeRow(graphics, draw, row, ry, left, right, mouseX, mouseY, interactive);
                break;
            case ROW_FAIL_NUM:
                this.drawFailNumRow(graphics, draw, row, ry, left, right, mouseX, mouseY, interactive);
                break;
            case ROW_BRANCH:
                this.drawBranchRow(graphics, draw, row, ry, left, right, mouseX, mouseY, interactive);
                break;
            case ROW_ROOT_ADD:
                this.drawRootAdd(graphics, draw, row, ry, mouseX, mouseY, interactive);
                break;
            default:
                break;
        }
    }

    private void drawHeaderRow(GuiGraphics graphics, GuiDraw2D draw, Row row, int ry, int left, int right,
            int mouseX, int mouseY, boolean interactive)
    {
        final ScriptFlow.Stmt stmt = row.stmt;
        final ScriptNodes.NodeType spec = ScriptNodes.find(stmt.type);
        final String typeLabel = this.stmtTypeLabel(stmt);
        draw.roundedRect(left - 2, ry, right - left + 4, row.h - 2, 4.0F, 0xFF1C2534);

        if (interactive)
        {
            this.hits.add(left, ry, right - left, row.h, () -> this.select(stmt));
        }

        int x = left;

        if (this.hasBranches(stmt))
        {
            final boolean collapsedHere = this.collapsed.contains(stmt);
            final int toggleColor = collapsedHere ? ScriptUi.DIM : ScriptUi.ACCENT;
            graphics.drawString(this.font, collapsedHere ? "+" : "-", x, ry + (row.h - 8) / 2, toggleColor, false);

            if (interactive)
            {
                this.hits.add(x - 2, ry, 16, row.h, () -> this.toggleCollapse(stmt));
            }

            x += 14;
        }

        final int buttonW = 20;
        final int buttonGap = 2;
        final int buttonsW = buttonW * 4 + buttonGap * 3;
        final int buttonsX = right - buttonsW;
        final int chipW = 64;
        final int chipX = buttonsX - 6 - chipW;
        final boolean hasError = this.def.flowErrorsByStmt().containsKey(stmt);
        final boolean hasWarning = this.def.flowWarningsByStmt().containsKey(stmt);
        final int chipColor = hasError ? 0xFF9B3948 : (hasWarning ? 0xFF8A6A2E
                : this.groupColor(stmt.type));
        draw.roundedRect(chipX, ry + 2, chipW, row.h - 6, 3.0F, chipColor);
        graphics.drawString(this.font,
                ScriptUi.clip(this.font, typeLabel, chipW - 6),
                chipX + Math.max(2, (chipW - this.font.width(ScriptUi.clip(this.font, typeLabel, chipW - 6))) / 2),
                ry + (row.h - 8) / 2, 0xFFFFFFFF, false);

        final int titleX = x;
        final int titleW = Math.max(32, chipX - 4 - titleX);
        final String title = safe(stmt.title);

        if (!this.isEditing(EDIT_TITLE, stmt, null, null))
        {
            this.drawField(graphics, draw, titleX, ry + 2, titleW, row.h - 6, title, typeLabel, ScriptUi.TEXT);

            if (interactive)
            {
                this.hits.add(titleX, ry + 2, titleW, row.h - 6, () -> this.editTitle(stmt, titleX, ry + 2, titleW,
                        row.h - 6));
            }
        }

        if (interactive)
        {
            final int idx = row.index;
            final List<ScriptFlow.Stmt> parent = row.parent;
            this.smallButton(graphics, draw, buttonsX, ry + 2, buttonW, row.h - 6, "上",
                    idx > 0 ? 0 : ScriptUi.DIM, mouseX, mouseY, idx > 0, () -> this.move(parent, idx, -1));
            this.smallButton(graphics, draw, buttonsX + buttonW + buttonGap, ry + 2, buttonW, row.h - 6, "下",
                    idx + 1 < parent.size() ? 0 : ScriptUi.DIM, mouseX, mouseY, idx + 1 < parent.size(),
                    () -> this.move(parent, idx, 1));
            final Runnable add = () -> this.openPicker(parent, idx + 1, row.inLoop);
            this.smallButton(graphics, draw, buttonsX + (buttonW + buttonGap) * 2, ry + 2, buttonW, row.h - 6, "+",
                    ScriptUi.ACCENT, mouseX, mouseY, true, add);
            final Runnable del = () -> this.deleteAt(parent, idx);
            this.smallButton(graphics, draw, buttonsX + (buttonW + buttonGap) * 3, ry + 2, buttonW, row.h - 6, "x",
                    ScriptUi.DANGER, mouseX, mouseY, true, del);
        }
    }

    private void drawNoteRow(GuiGraphics graphics, GuiDraw2D draw, Row row, int ry, int left, int right,
            int mouseX, int mouseY, boolean interactive)
    {
        final ScriptFlow.Stmt stmt = row.stmt;
        final int labelX = this.fieldLabelX(row.depth);
        final int fieldX = this.fieldX(row.depth);
        final int fieldW = Math.max(40, right - fieldX);
        final String note = safe(stmt.note);

        if (interactive)
        {
            this.hits.add(left, ry, right - left, row.h, () -> this.select(stmt));
        }

        graphics.drawString(this.font, ScriptUi.clip(this.font, tr("xcore.script.form.note"), this.fieldLabelW(row.depth)),
                labelX, ry + (row.h - 8) / 2, ScriptUi.DIM, false);

        if (!this.isEditing(EDIT_NOTE, stmt, null, null))
        {
            this.drawField(graphics, draw, fieldX, ry + 2, fieldW, row.h - 4, note,
                    tr("xcore.script.form.note_hint"), ScriptUi.TEXT);

            if (interactive)
            {
                this.hits.add(fieldX, ry + 2, fieldW, row.h - 4, () -> this.editNote(stmt, fieldX, ry + 2, fieldW,
                        row.h - 4));
            }
        }
    }

    private void drawParamRow(GuiGraphics graphics, GuiDraw2D draw, Row row, int ry, int left, int right,
            int mouseX, int mouseY, boolean interactive)
    {
        final ScriptFlow.Stmt stmt = row.stmt;
        final ScriptNodes.Param param = row.param;
        final int labelX = this.fieldLabelX(row.depth);
        final int fieldX = this.fieldX(row.depth);
        final int fieldW = Math.max(40, right - fieldX);
        final String label = ScriptUi.translated(param.labelKey(stmt.type));
        final String value = this.paramText(stmt, param.name());

        if (interactive)
        {
            this.hits.add(left, ry, right - left, row.h, () -> this.select(stmt));
        }

        graphics.drawString(this.font, ScriptUi.clip(this.font, label, this.fieldLabelW(row.depth)), labelX,
                ry + (row.h - 8) / 2, ScriptUi.DIM, false);

        if (ScriptNodes.BOOL.equals(param.kind()) || param.isEnum())
        {
            final String shown = ScriptNodes.BOOL.equals(param.kind())
                    ? (isTrue(value) ? tr("xcore.script.text.0ad45f3ce9") : tr("xcore.script.text.d478238295"))
                    : (value.isEmpty() ? tr("xcore.script.text.c6db273746") : value);
            draw.roundedRect(fieldX, ry + 2, fieldW, row.h - 4, 3.0F, 0xFF202A3C);
            draw.roundedOutline(fieldX, ry + 2, fieldW, row.h - 4, 3.0F, 1.0F, ScriptUi.BORDER);
            graphics.drawString(this.font, ScriptUi.clip(this.font, shown, fieldW - 8), fieldX + 4,
                    ry + (row.h - 8) / 2, ScriptUi.ACCENT, false);

            if (interactive)
            {
                this.hits.add(fieldX, ry + 2, fieldW, row.h - 4, () -> this.cycleParam(stmt, param));
            }
        }
        else if (!this.isEditing(EDIT_PARAM, stmt, param, null))
        {
            this.drawField(graphics, draw, fieldX, ry + 2, fieldW, row.h - 4, value,
                    tr("xcore.script.text.c6db273746"), ScriptUi.TEXT);

            if (interactive)
            {
                this.hits.add(fieldX, ry + 2, fieldW, row.h - 4, () -> this.editParam(stmt, param, fieldX, ry + 2,
                        fieldW, row.h - 4));
            }
        }
    }

    private void drawFailModeRow(GuiGraphics graphics, GuiDraw2D draw, Row row, int ry, int left, int right,
            int mouseX, int mouseY, boolean interactive)
    {
        final ScriptFlow.Stmt stmt = row.stmt;
        final int labelX = this.fieldLabelX(row.depth);
        final int fieldX = this.fieldX(row.depth);
        final int fieldW = Math.max(40, right - fieldX);
        final String mode = safe(stmt.failure.mode);
        final String shown = this.failureLabel(mode);

        if (interactive)
        {
            this.hits.add(left, ry, right - left, row.h, () -> this.select(stmt));
        }

        graphics.drawString(this.font, ScriptUi.clip(this.font, tr("xcore.script.form.failure"), this.fieldLabelW(row.depth)),
                labelX, ry + (row.h - 8) / 2, ScriptUi.WARN, false);
        draw.roundedRect(fieldX, ry + 2, fieldW, row.h - 4, 3.0F, 0xFF202A3C);
        draw.roundedOutline(fieldX, ry + 2, fieldW, row.h - 4, 3.0F, 1.0F, ScriptUi.BORDER);
        graphics.drawString(this.font, ScriptUi.clip(this.font, shown, fieldW - 8), fieldX + 4,
                ry + (row.h - 8) / 2, ScriptUi.ACCENT, false);

        if (interactive)
        {
            this.hits.add(fieldX, ry + 2, fieldW, row.h - 4, () -> this.cycleFailure(stmt));
        }
    }

    private void drawFailNumRow(GuiGraphics graphics, GuiDraw2D draw, Row row, int ry, int left, int right,
            int mouseX, int mouseY, boolean interactive)
    {
        final ScriptFlow.Stmt stmt = row.stmt;
        final int labelX = this.fieldLabelX(row.depth);
        final int fieldX = this.fieldX(row.depth);
        final int fieldW = Math.max(40, right - fieldX);
        final String label;
        final String value;

        if ("retryCount".equals(row.key))
        {
            label = tr("xcore.script.form.retry_count");
            value = String.valueOf(stmt.failure.retryCount);
        }
        else if ("interval".equals(row.key))
        {
            label = tr("xcore.script.form.retry_interval");
            value = String.valueOf(stmt.failure.intervalTicks);
        }
        else
        {
            label = tr("xcore.script.form.wait_timeout");
            value = String.valueOf(stmt.failure.timeoutTicks);
        }

        if (interactive)
        {
            this.hits.add(left, ry, right - left, row.h, () -> this.select(stmt));
        }

        graphics.drawString(this.font, ScriptUi.clip(this.font, label, this.fieldLabelW(row.depth)), labelX,
                ry + (row.h - 8) / 2, ScriptUi.DIM, false);

        if (!this.isEditing(EDIT_FAIL, stmt, null, row.key))
        {
            this.drawField(graphics, draw, fieldX, ry + 2, fieldW, row.h - 4, value, "", ScriptUi.TEXT);

            if (interactive)
            {
                final String key = row.key;
                this.hits.add(fieldX, ry + 2, fieldW, row.h - 4, () -> this.editFailure(stmt, key, fieldX, ry + 2,
                        fieldW, row.h - 4));
            }
        }
    }

    private void drawBranchRow(GuiGraphics graphics, GuiDraw2D draw, Row row, int ry, int left, int right,
            int mouseX, int mouseY, boolean interactive)
    {
        final ScriptFlow.Stmt stmt = row.stmt;
        final int buttonW = 40;
        final int gap = 4;
        final boolean hasPaste = !CLIPBOARD.isEmpty();
        final int buttonsW = buttonW * (hasPaste ? 2 : 1) + (hasPaste ? gap : 0);
        final int buttonsX = right - buttonsW;
        final String label = this.portLabel(stmt, row.port);
        final int count = row.children == null ? 0 : row.children.size();

        if (interactive)
        {
            this.hits.add(left, ry, right - left, row.h, () -> this.select(stmt));
        }

        draw.roundedRect(left - 2, ry + 1, right - left + 4, row.h - 2, 3.0F, 0x33202A3C);
        graphics.drawString(this.font, ScriptUi.clip(this.font, label, Math.max(40, buttonsX - left - 8)), left + 4,
                ry + (row.h - 8) / 2, ScriptUi.ACCENT, false);

        if (count == 0)
        {
            graphics.drawString(this.font, tr("xcore.script.form.empty_branch"), left + 8 + this.font.width(label),
                    ry + (row.h - 8) / 2, ScriptUi.DIM, false);
        }

        if (interactive)
        {
            final String port = row.port;
            final List<ScriptFlow.Stmt> target = stmt.branch(port);
            final int at = target.size();
            this.smallButton(graphics, draw, buttonsX, ry + 2, buttonW, row.h - 4,
                    tr("xcore.script.form.add_short"), ScriptUi.ACCENT, mouseX, mouseY, true,
                    () -> this.openPicker(target, at, row.childInLoop));

            if (hasPaste)
            {
                this.smallButton(graphics, draw, buttonsX + buttonW + gap, ry + 2, buttonW, row.h - 4,
                        tr("xcore.script.form.paste_short"), 0, mouseX, mouseY, true,
                        () -> this.pasteInto(target, row.childInLoop));
            }
        }
    }

    private void drawRootAdd(GuiGraphics graphics, GuiDraw2D draw, Row row, int ry, int mouseX, int mouseY,
            boolean interactive)
    {
        if (interactive)
        {
            final List<ScriptFlow.Stmt> target = this.def.flow().body();
            this.hits.button(graphics, this.font, draw, this.panelX + 10, ry + 2, 110, ROOT_ADD_H - 4,
                    tr("xcore.script.form.add_step"), ScriptUi.ACCENT, mouseX, mouseY,
                    () -> this.openPicker(target, target.size(), false));
        }
    }

    private void drawField(GuiGraphics graphics, GuiDraw2D draw, int x, int y, int w, int h, String value,
            String hint, int color)
    {
        draw.roundedRect(x, y, w, h, 3.0F, 0xFF121A27);
        draw.roundedOutline(x, y, w, h, 3.0F, 1.0F, ScriptUi.BORDER);
        final String text = value == null ? "" : value;

        if (text.isEmpty())
        {
            graphics.drawString(this.font, ScriptUi.clip(this.font, hint == null ? "" : hint, w - 8), x + 4,
                    y + (h - 8) / 2, ScriptUi.DIM, false);
        }
        else
        {
            graphics.drawString(this.font, ScriptUi.clip(this.font, text, w - 8), x + 4, y + (h - 8) / 2, color,
                    false);
        }
    }

    private void smallButton(GuiGraphics graphics, GuiDraw2D draw, int x, int y, int w, int h, String label,
            int color, int mouseX, int mouseY, boolean enabled, Runnable action)
    {
        if (enabled)
        {
            this.hits.button(graphics, this.font, draw, x, y, w, h, label, color, mouseX, mouseY, action);
        }
        else
        {
            draw.roundedRect(x, y, w, h, 3.0F, ScriptUi.BTN);
            draw.roundedOutline(x, y, w, h, 3.0F, 1.0F, ScriptUi.BORDER);
            graphics.drawString(this.font, label, x + Math.max(2, (w - this.font.width(label)) / 2),
                    y + (h - 8) / 2, ScriptUi.DIM, false);
        }
    }

    private boolean isEditing(int kind, ScriptFlow.Stmt stmt, ScriptNodes.Param param, String key)
    {
        final EditState state = this.edit;
        return state != null && !state.picker && state.kind == kind && state.stmt == stmt
                && (kind != EDIT_PARAM || state.param == param)
                && (kind != EDIT_FAIL || (key == null || key.equals(state.key)));
    }

    private int fieldLabelX(int depth)
    {
        return this.panelX + 22 + depth * DEPTH_INDENT;
    }

    private int fieldLabelW(int depth)
    {
        return Math.max(24, this.fieldX(depth) - this.fieldLabelX(depth) - 10);
    }

    private int fieldX(int depth)
    {
        final int labelX = this.panelX + 22 + depth * DEPTH_INDENT;
        return Math.max(labelX + 100, this.panelX + this.panelW / 2);
    }

    private void emitSeq(List<ScriptFlow.Stmt> list, int depth, boolean inLoop, int[] y)
    {
        if (list == null)
        {
            return;
        }

        for (int i = 0; i < list.size(); i++)
        {
            this.emitStmt(list.get(i), list, i, depth, inLoop, y);
        }
    }

    private void emitStmt(ScriptFlow.Stmt stmt, List<ScriptFlow.Stmt> parent, int index, int depth, boolean inLoop,
            int[] y)
    {
        if (stmt == null)
        {
            return;
        }

        this.rows.add(new Row(ROW_HEADER, stmt, parent, index, depth, inLoop, null, null, null, null, false, y[0],
                HEADER_ROW_H));
        y[0] += HEADER_ROW_H;

        if (this.collapsed.contains(stmt))
        {
            return;
        }

        if (stmt.note != null && !stmt.note.isEmpty() || stmt == this.selected)
        {
            this.rows.add(new Row(ROW_NOTE, stmt, null, 0, depth, inLoop, null, null, null, null, false, y[0],
                    ROW_H));
            y[0] += ROW_H;
        }

        if (!stmt.isPseudo())
        {
            final ScriptNodes.NodeType spec = ScriptNodes.find(stmt.type);

            if (spec != null)
            {
                for (final ScriptNodes.Param param : spec.params())
                {
                    this.rows.add(new Row(ROW_PARAM, stmt, null, 0, depth, inLoop, param, null, null, null, false,
                            y[0], ROW_H));
                    y[0] += ROW_H;
                }
            }

            this.rows.add(new Row(ROW_FAIL_MODE, stmt, null, 0, depth, inLoop, null, null, null, null, false, y[0],
                    ROW_H));
            y[0] += ROW_H;

            if ("retry".equals(stmt.failure.mode))
            {
                this.rows.add(new Row(ROW_FAIL_NUM, stmt, null, 0, depth, inLoop, null, "retryCount", null, null,
                        false, y[0], ROW_H));
                y[0] += ROW_H;
                this.rows.add(new Row(ROW_FAIL_NUM, stmt, null, 0, depth, inLoop, null, "interval", null, null,
                        false, y[0], ROW_H));
                y[0] += ROW_H;
            }
            else if ("wait".equals(stmt.failure.mode))
            {
                this.rows.add(new Row(ROW_FAIL_NUM, stmt, null, 0, depth, inLoop, null, "timeout", null, null,
                        false, y[0], ROW_H));
                y[0] += ROW_H;
                this.rows.add(new Row(ROW_FAIL_NUM, stmt, null, 0, depth, inLoop, null, "interval", null, null,
                        false, y[0], ROW_H));
                y[0] += ROW_H;
            }
        }

        if (stmt.isSection())
        {
            this.emitBranch(stmt, "body", depth, inLoop, y);
        }
        else
        {
            final ScriptNodes.NodeType spec = ScriptNodes.find(stmt.type);

            if (spec != null)
            {
                for (final String port : spec.outputs())
                {
                    final ScriptNodes.OutputRole role = ScriptNodes.outputRole(stmt.type, port);

                    if (role != null && role != ScriptNodes.OutputRole.MAIN)
                    {
                        this.emitBranch(stmt, port, depth, inLoop, y);
                    }
                }
            }
        }
    }

    private void emitBranch(ScriptFlow.Stmt stmt, String port, int depth, boolean inLoop, int[] y)
    {
        final List<ScriptFlow.Stmt> children = stmt.branches.get(port);
        final int childDepth = depth + 1;
        final boolean childLoop = inLoop || (ScriptNodes.isLoop(stmt.type) && "body".equals(port));
        this.rows.add(new Row(ROW_BRANCH, stmt, null, 0, childDepth, inLoop, null, null, port, children, childLoop,
                y[0], ROW_H));
        y[0] += ROW_H;
        this.emitSeq(children, childDepth, childLoop, y);
    }

    private boolean hasBranches(ScriptFlow.Stmt stmt)
    {
        if (stmt.isSection())
        {
            return true;
        }

        if (stmt.isPseudo())
        {
            return false;
        }

        final ScriptNodes.NodeType spec = ScriptNodes.find(stmt.type);

        if (spec == null)
        {
            return false;
        }

        for (final String port : spec.outputs())
        {
            final ScriptNodes.OutputRole role = ScriptNodes.outputRole(stmt.type, port);

            if (role != null && role != ScriptNodes.OutputRole.MAIN)
            {
                return true;
            }
        }

        return false;
    }

    private void select(ScriptFlow.Stmt stmt)
    {
        this.selected = stmt;
    }

    private void editTitle(ScriptFlow.Stmt stmt, int x, int y, int w, int h)
    {
        this.select(stmt);
        this.beginEdit(EDIT_TITLE, stmt, null, null, safe(stmt.title), 160, this.stmtTypeLabel(stmt), x, y, w, h);
    }

    private void editNote(ScriptFlow.Stmt stmt, int x, int y, int w, int h)
    {
        this.select(stmt);
        this.beginEdit(EDIT_NOTE, stmt, null, null, safe(stmt.note), 512, tr("xcore.script.form.note_hint"), x, y, w,
                h);
    }

    private void editParam(ScriptFlow.Stmt stmt, ScriptNodes.Param param, int x, int y, int w, int h)
    {
        this.select(stmt);
        this.beginEdit(EDIT_PARAM, stmt, param, param.name(), this.paramText(stmt, param.name()), 1024, "",
                x, y, w, h);
    }

    private void editFailure(ScriptFlow.Stmt stmt, String key, int x, int y, int w, int h)
    {
        this.select(stmt);
        final String hint = "retryCount".equals(key) ? tr("xcore.script.form.retry_count")
                : ("interval".equals(key) ? tr("xcore.script.form.retry_interval")
                        : tr("xcore.script.form.wait_timeout"));
        final String value = "retryCount".equals(key) ? String.valueOf(stmt.failure.retryCount)
                : ("interval".equals(key) ? String.valueOf(stmt.failure.intervalTicks)
                        : String.valueOf(stmt.failure.timeoutTicks));
        this.beginEdit(EDIT_FAIL, stmt, null, key, value, 12, hint, x, y, w, h);
    }

    private void cycleParam(ScriptFlow.Stmt stmt, ScriptNodes.Param param)
    {
        this.select(stmt);

        if (ScriptNodes.BOOL.equals(param.kind()))
        {
            this.pushUndo();
            stmt.params.put(param.name(), Boolean.valueOf(!isTrue(this.paramText(stmt, param.name()))));
            this.afterMutation();
            return;
        }

        final String[] choices = param.choiceList();

        if (choices.length == 0)
        {
            return;
        }

        final String value = this.paramText(stmt, param.name());
        int current = 0;

        for (int i = 0; i < choices.length; i++)
        {
            if (choices[i].equals(value))
            {
                current = i;
                break;
            }
        }

        this.pushUndo();
        stmt.params.put(param.name(), choices[(current + 1) % choices.length]);
        this.afterMutation();
    }

    private void cycleFailure(ScriptFlow.Stmt stmt)
    {
        this.select(stmt);
        final String[] modes = {"skip", "retry", "stop", "wait"};
        int current = 0;

        for (int i = 0; i < modes.length; i++)
        {
            if (modes[i].equals(stmt.failure.mode))
            {
                current = i;
                break;
            }
        }

        this.pushUndo();
        stmt.failure.mode = modes[(current + 1) % modes.length];
        this.afterMutation();
    }

    private void toggleCollapse(ScriptFlow.Stmt stmt)
    {
        if (!this.collapsed.remove(stmt))
        {
            this.collapsed.add(stmt);
        }
    }

    private void move(List<ScriptFlow.Stmt> parent, int index, int delta)
    {
        final int target = index + delta;

        if (parent == null || target < 0 || target >= parent.size())
        {
            return;
        }

        this.pushUndo();
        final ScriptFlow.Stmt stmt = parent.get(index);
        parent.set(index, parent.get(target));
        parent.set(target, stmt);
        this.selected = stmt;
        this.pendingScroll = stmt;
        this.afterMutation();
    }

    private void deleteAt(List<ScriptFlow.Stmt> parent, int index)
    {
        if (parent == null || index < 0 || index >= parent.size())
        {
            return;
        }

        this.pushUndo();
        parent.remove(index);
        this.selected = null;
        this.afterMutation();
    }

    private void deleteSelected()
    {
        final Ref ref = this.refOf(this.selected);

        if (ref == null)
        {
            return;
        }

        this.pushUndo();
        ref.parent.remove(ref.index);
        this.selected = null;
        this.afterMutation();
    }

    private void copySelected()
    {
        if (this.selected == null)
        {
            this.setNotice(tr("xcore.script.editor.no_node"));
            return;
        }

        CLIPBOARD.clear();
        CLIPBOARD.add(this.selected.copy());
        this.setNotice(tr("xcore.script.editor.copy_done"));
    }

    private void cutSelected()
    {
        if (this.selected == null)
        {
            this.setNotice(tr("xcore.script.editor.no_node"));
            return;
        }

        final Ref ref = this.refOf(this.selected);

        if (ref == null)
        {
            return;
        }

        CLIPBOARD.clear();
        CLIPBOARD.add(this.selected.copy());
        this.pushUndo();
        ref.parent.remove(ref.index);
        this.selected = null;
        this.afterMutation();
        this.setNotice(tr("xcore.script.form.cut_done"));
    }

    private void pasteAfterSelected()
    {
        if (CLIPBOARD.isEmpty())
        {
            this.setNotice(tr("xcore.script.editor.clipboard_empty"));
            return;
        }

        final Ref ref = this.refOf(this.selected);

        if (ref != null)
        {
            this.pushUndo();
            final List<ScriptFlow.Stmt> parent = ref.parent;
            int at = ref.index + 1;

            for (final ScriptFlow.Stmt item : CLIPBOARD)
            {
                parent.add(at++, item.copy());
            }

            this.selected = parent.get(ref.index + 1);
            this.pendingScroll = this.selected;
            this.afterMutation();
            return;
        }

        this.pasteInto(this.def.flow().body(), false);
    }

    private void pasteInto(List<ScriptFlow.Stmt> target, boolean inLoop)
    {
        if (CLIPBOARD.isEmpty())
        {
            this.setNotice(tr("xcore.script.editor.clipboard_empty"));
            return;
        }

        this.pushUndo();
        final int first = target.size();

        for (final ScriptFlow.Stmt item : CLIPBOARD)
        {
            target.add(item.copy());
        }

        if (target.size() > first)
        {
            this.selected = target.get(first);
            this.pendingScroll = this.selected;
        }

        this.afterMutation();
    }

    private static final class Ref
    {
        final List<ScriptFlow.Stmt> parent;
        final int index;

        Ref(List<ScriptFlow.Stmt> parent, int index)
        {
            this.parent = parent;
            this.index = index;
        }
    }

    private Ref refOf(ScriptFlow.Stmt target)
    {
        if (target == null || this.def.flow() == null)
        {
            return null;
        }

        return refOf(this.def.flow().body(), target);
    }

    private static Ref refOf(List<ScriptFlow.Stmt> list, ScriptFlow.Stmt target)
    {
        if (list == null)
        {
            return null;
        }

        for (int i = 0; i < list.size(); i++)
        {
            final ScriptFlow.Stmt stmt = list.get(i);

            if (stmt == target)
            {
                return new Ref(list, i);
            }

            if (stmt == null)
            {
                continue;
            }

            for (final List<ScriptFlow.Stmt> branch : stmt.branches.values())
            {
                final Ref found = refOf(branch, target);

                if (found != null)
                {
                    return found;
                }
            }
        }

        return null;
    }

    private boolean isTrue(String value)
    {
        return "true".equalsIgnoreCase(value) || "1".equals(value) || "yes".equalsIgnoreCase(value)
                || "on".equalsIgnoreCase(value);
    }

    private String paramText(ScriptFlow.Stmt stmt, String name)
    {
        return ScriptValues.text(stmt.params.get(name));
    }

    private String stmtTypeLabel(ScriptFlow.Stmt stmt)
    {
        if (stmt == null)
        {
            return "";
        }

        if (stmt.isSection())
        {
            return tr("xcore.script.node.section");
        }

        if (stmt.isBreak())
        {
            return tr("xcore.script.node.break");
        }

        if (stmt.isContinue())
        {
            return tr("xcore.script.node.continue");
        }

        final ScriptNodes.NodeType spec = ScriptNodes.find(stmt.type);
        return spec == null ? stmt.type : ScriptUi.translated(spec.labelKey());
    }

    private String failureLabel(String mode)
    {
        final String key = "xcore.script.failure." + mode;
        final String value = tr(key);
        return value.equals(key) ? mode : value;
    }

    private String portLabel(ScriptFlow.Stmt stmt, String port)
    {
        if (stmt.isSection())
        {
            return tr("xcore.script.form.section_body");
        }

        final String key = "xcore.script.port." + port;
        final String value = tr(key);
        return value.equals(key) ? port : value;
    }

    private int groupColor(String type)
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

    private void validateNow()
    {
        final boolean changed = this.finishEdit();

        if (changed || this.needsCompile)
        {
            this.def.recompileFlow();
            this.needsCompile = false;
        }

        if (this.dirty)
        {
            this.saveFlowOnly();
        }

        final List<String> errors = this.def.validate();

        if (!errors.isEmpty())
        {
            this.setNotice(tr("xcore.script.form.invalid") + errors.size() + " · " + errors.get(0));
        }
        else if (!this.def.flowWarnings().isEmpty())
        {
            this.setNotice(tr("xcore.script.form.valid_warn") + this.def.flowWarnings().size());
        }
        else
        {
            this.setNotice(tr("xcore.script.form.valid"));
        }
    }

    private void openData()
    {
        this.saveNow(false);

        if (this.minecraft != null)
        {
            this.minecraft.setScreen(new ScriptDataScreen(this, this.def));
        }
    }

    private void openPicker(List<ScriptFlow.Stmt> target, int index, boolean inLoop)
    {
        if (target != null)
        {
            this.openPickerOverlay(false, target, index, inLoop);
        }
    }

    private void openSearch()
    {
        this.openPickerOverlay(true, null, 0, false);
    }

    private void openPickerOverlay(boolean search, List<ScriptFlow.Stmt> target, int index, boolean inLoop)
    {
        if (this.edit != null)
        {
            final boolean changed = this.finishEdit();

            if (changed)
            {
                this.saveFlowOnly();
            }
        }

        if (this.pickerOpen)
        {
            this.closePicker();
        }

        this.pickerOpen = true;
        this.pickerSearchMode = search;
        this.pickerTarget = target;
        this.pickerIndex = target == null ? 0 : Math.max(0, Math.min(index, target.size()));
        this.pickerInLoop = inLoop;
        this.pickerScroll = 0;
        this.pickerQuery = "";
        this.pickerHits.clear();
        final int[] rect = this.pickerSearchRect();
        final EditState state = new EditState(EDIT_PICKER, null, null, null, null, true);
        state.x = rect[0];
        state.y = rect[1];
        state.w = rect[2];
        state.h = rect[3];
        state.last = "";
        this.edit = state;
        this.box.setMaxLength(80);
        this.box.setValue("");
        this.box.setHint(Component.literal(tr(search ? "xcore.script.form.search_hint"
                : "xcore.script.form.picker_search")));
        this.box.setX(rect[0]);
        this.box.setY(rect[1]);
        this.box.setWidth(rect[2]);
        this.box.setVisible(true);
        this.box.setFocused(true);
        this.box.setCursorPosition(0);
        this.box.setHighlightPos(0);
    }

    private void closePicker()
    {
        if (this.edit != null && this.edit.picker)
        {
            this.hideBox();
            this.edit = null;
        }

        this.pickerOpen = false;
        this.pickerSearchMode = false;
        this.pickerTarget = null;
        this.pickerEntries.clear();
        this.pickerHits.clear();
    }

    private int[] pickerSearchRect()
    {
        final int[] panel = this.pickerPanelRect();
        return new int[] {panel[0] + 10, panel[1] + 28, panel[2] - 20, 18};
    }

    private int[] pickerPanelRect()
    {
        final int w = Math.min(430, Math.max(220, this.width - 40));
        final int h = Math.max(180, Math.min(430, this.height - 70));
        final int x = (this.width - w) / 2;
        final int y = Math.max(16, (this.height - h) / 2);
        return new int[] {x, y, w, h};
    }

    private List<PickerEntry> buildPickerEntries()
    {
        final List<PickerEntry> out = new ArrayList<PickerEntry>();
        final String query = this.pickerQuery == null ? "" : this.pickerQuery.trim().toLowerCase(Locale.ROOT);

        if (this.pickerSearchMode)
        {
            this.collectSearchEntries(this.def.flow().body(), 0, query, out);
            return out;
        }

        final List<String> structure = new ArrayList<String>();
        structure.add(ScriptFlow.SECTION);

        if (this.pickerInLoop)
        {
            structure.add(ScriptFlow.BREAK);
            structure.add(ScriptFlow.CONTINUE);
        }

        this.addPickerGroup(out, tr("xcore.script.group.structure"), structure, query, true);

        for (final String[] group : ScriptNodes.groups())
        {
            final List<String> types = new ArrayList<String>();

            for (final ScriptNodes.NodeType type : ScriptNodes.inGroup(group[0]))
            {
                if ("start".equals(type.id()) || "goto".equals(type.id()))
                {
                    continue;
                }

                types.add(type.id());
            }

            this.addPickerGroup(out, tr(group[1]), types, query, false);
        }

        return out;
    }

    private void collectSearchEntries(List<ScriptFlow.Stmt> list, int depth, String query, List<PickerEntry> out)
    {
        if (list == null)
        {
            return;
        }

        for (final ScriptFlow.Stmt stmt : list)
        {
            if (stmt == null)
            {
                continue;
            }

            final String typeLabel = this.stmtTypeLabel(stmt);
            final String title = safe(stmt.title);
            final String label = title.isEmpty() ? typeLabel : title + " · " + typeLabel;
            final String hay = (label + " " + stmt.type + " " + safe(stmt.note)).toLowerCase(Locale.ROOT);

            if (query.isEmpty() || hay.contains(query))
            {
                out.add(new PickerEntry(false, null, label, stmt, depth));
            }

            for (final List<ScriptFlow.Stmt> branch : stmt.branches.values())
            {
                this.collectSearchEntries(branch, depth + 1, query, out);
            }
        }
    }

    private void jumpToStmt(ScriptFlow.Stmt target)
    {
        if (target == null || this.def.flow() == null)
        {
            return;
        }

        final List<ScriptFlow.Stmt> ancestors = new ArrayList<ScriptFlow.Stmt>();

        if (!expandPath(this.def.flow().body(), target, ancestors))
        {
            return;
        }

        for (final ScriptFlow.Stmt ancestor : ancestors)
        {
            this.collapsed.remove(ancestor);
        }

        this.selected = target;
        this.pendingScroll = target;
        this.closePicker();
    }

    private static boolean expandPath(List<ScriptFlow.Stmt> list, ScriptFlow.Stmt target,
            List<ScriptFlow.Stmt> ancestors)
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

            if (stmt == target)
            {
                return true;
            }

            ancestors.add(stmt);

            for (final List<ScriptFlow.Stmt> branch : stmt.branches.values())
            {
                if (expandPath(branch, target, ancestors))
                {
                    return true;
                }
            }

            ancestors.remove(ancestors.size() - 1);
        }

        return false;
    }

    private void addPickerGroup(List<PickerEntry> out, String groupLabel, List<String> types, String query,
            boolean structure)
    {
        final List<PickerEntry> matched = new ArrayList<PickerEntry>();
        final String gl = groupLabel == null ? "" : groupLabel.toLowerCase(Locale.ROOT);

        for (final String type : types)
        {
            final String label = structure ? this.pseudoLabel(type) : this.nodeLabel(type);
            final String hay = type + " " + label + " " + gl;

            if (query.isEmpty() || hay.toLowerCase(Locale.ROOT).contains(query))
            {
                matched.add(new PickerEntry(false, type, label, null, 0));
            }
        }

        if (!matched.isEmpty())
        {
            out.add(new PickerEntry(true, null, groupLabel, null, 0));
            out.addAll(matched);
        }
    }

    private String pseudoLabel(String type)
    {
        return tr("xcore.script.node." + type);
    }

    private String nodeLabel(String type)
    {
        final ScriptNodes.NodeType spec = ScriptNodes.find(type);
        return spec == null ? type : ScriptUi.translated(spec.labelKey());
    }

    private void drawPicker(GuiGraphics graphics, GuiDraw2D draw, int mouseX, int mouseY)
    {
        this.pickerHits.clear();
        this.pickerEntries = this.buildPickerEntries();
        final int[] panel = this.pickerPanelRect();
        final int px = panel[0];
        final int py = panel[1];
        final int pw = panel[2];
        final int ph = panel[3];
        graphics.fill(0, 0, this.width, this.height, 0x99000000);
        ScriptUi.panel(draw, px, py, pw, ph);
        graphics.drawString(this.font,
                tr(this.pickerSearchMode ? "xcore.script.form.search_title" : "xcore.script.form.picker_title"),
                px + 12, py + 10, ScriptUi.ACCENT, false);

        final int listTop = py + 52;
        final int listBottom = py + ph - 10;
        final int listH = Math.max(10, listBottom - listTop);
        int content = 0;

        for (final PickerEntry entry : this.pickerEntries)
        {
            content += entry.header ? 18 : 20;
        }

        final int maxScroll = Math.max(0, content - listH);
        this.pickerScroll = Math.max(0, Math.min(this.pickerScroll, maxScroll));
        graphics.enableScissor(px + 8, listTop, px + pw - 8, listBottom);
        int y = listTop - this.pickerScroll;

        for (int i = 0; i < this.pickerEntries.size(); i++)
        {
            final PickerEntry entry = this.pickerEntries.get(i);
            final int rowH = entry.header ? 18 : 20;

            if (y + rowH > listTop && y < listBottom && entry.header)
            {
                graphics.drawString(this.font, ScriptUi.clip(this.font, entry.label, pw - 24), px + 12,
                        y + 5, ScriptUi.DIM, false);
            }
            else if (y + rowH > listTop && y < listBottom)
            {
                final boolean hover = mouseX >= px + 10 && mouseX < px + pw - 10 && mouseY >= Math.max(y, listTop)
                        && mouseY < Math.min(y + rowH, listBottom);
                final boolean fully = y >= listTop && y + rowH <= listBottom;

                if (hover)
                {
                    draw.roundedRect(px + 10, y, pw - 20, rowH - 2, 3.0F, 0xFF2A3A57);
                }

                final int labelX = px + 16 + Math.min(entry.depth, 8) * 10;
                graphics.drawString(this.font, ScriptUi.clip(this.font, entry.label, pw - (labelX - px) - 50), labelX,
                        y + 5, entry.stmt != null && entry.stmt == this.selected ? ScriptUi.ACCENT : ScriptUi.TEXT, false);

                if (entry.type != null)
                {
                    graphics.drawString(this.font, ScriptUi.clip(this.font, entry.type, 36), px + pw - 40,
                            y + 5, ScriptUi.DIM, false);
                }

                if (fully)
                {
                    if (this.pickerSearchMode)
                    {
                        final ScriptFlow.Stmt targetStmt = entry.stmt;
                        this.pickerHits.add(px + 10, y, pw - 20, rowH - 2, () -> this.jumpToStmt(targetStmt));
                    }
                    else
                    {
                        final String type = entry.type;
                        this.pickerHits.add(px + 10, y, pw - 20, rowH - 2, () -> this.insertPicked(type));
                    }
                }
            }

            y += rowH;
        }

        graphics.disableScissor();

        if (this.pickerEntries.isEmpty())
        {
            graphics.drawString(this.font, tr("xcore.script.form.picker_empty"), px + 12, listTop + 6,
                    ScriptUi.DIM, false);
        }

        if (content > listH)
        {
            final int barH = Math.max(18, listH * listH / Math.max(1, content));
            final int barY = listTop + (int) ((long) (listH - barH) * this.pickerScroll / Math.max(1, content - listH));
            draw.roundedRect(px + pw - 7, listTop, 3, listH, 1.0F, 0x552A3448);
            draw.roundedRect(px + pw - 7, barY, 3, barH, 1.0F, 0xFF5CC8FF);
        }
    }

    private void insertPicked(String type)
    {
        if (!this.pickerOpen || this.pickerTarget == null)
        {
            return;
        }

        this.syncEdit();
        final ScriptFlow.Stmt stmt = ScriptFlow.newStmt(type);
        final List<ScriptFlow.Stmt> target = this.pickerTarget;
        final int index = Math.max(0, Math.min(this.pickerIndex, target.size()));
        this.pushUndo();
        target.add(index, stmt);
        this.selected = stmt;
        this.pendingScroll = stmt;
        this.collapsed.remove(stmt);
        this.closePicker();
        this.afterMutation();
    }

    private void pickFirst()
    {
        this.syncEdit();
        this.pickerEntries = this.buildPickerEntries();

        for (final PickerEntry entry : this.pickerEntries)
        {
            if (!entry.header)
            {
                if (this.pickerSearchMode)
                {
                    this.jumpToStmt(entry.stmt);
                }
                else
                {
                    this.insertPicked(entry.type);
                }

                return;
            }
        }
    }

    private boolean handleClick(double mx, double my, int button)
    {
        this.syncEdit();

        if (button != 0)
        {
            return false;
        }

        if (this.pickerOpen)
        {
            if (this.edit != null && this.edit.picker && inside(mx, my, this.edit.x, this.edit.y, this.edit.w, this.edit.h))
            {
                return false;
            }

            final int[] panel = this.pickerPanelRect();

            if (inside(mx, my, panel[0], panel[1], panel[2], panel[3]))
            {
                this.pickerHits.click(mx, my);
                return true;
            }

            this.closePicker();
            return true;
        }

        if (this.edit != null && inside(mx, my, this.edit.x, this.edit.y, this.edit.w, this.edit.h))
        {
            return false;
        }

        final boolean changed = this.finishEdit();

        if (changed)
        {
            this.saveFlowOnly();
        }

        if (my >= this.viewportY && my < this.viewportBottom)
        {
            if (this.hits.click(mx, my))
            {
                return true;
            }
        }
        else if (this.hits.click(mx, my))
        {
            return true;
        }

        return false;
    }

    private boolean handleKey(int keyCode)
    {
        this.syncEdit();

        if (this.edit != null && this.edit.picker)
        {
            if (keyCode == 256)
            {
                this.closePicker();
                return true;
            }

            if (keyCode == 257 || keyCode == 335)
            {
                this.pickFirst();
                return true;
            }

            return false;
        }

        if (this.edit != null)
        {
            if (keyCode == 256 || keyCode == 257 || keyCode == 335)
            {
                final boolean changed = this.finishEdit();

                if (changed)
                {
                    this.saveFlowOnly();
                }

                return true;
            }
        }

        return false;
    }

    private boolean handleScroll(double scrollY)
    {
        final int step = (int) Math.round(-scrollY * 30.0D);

        if (this.pickerOpen)
        {
            this.pickerScroll = Math.max(0, this.pickerScroll + step);
            return true;
        }

        if (this.edit != null)
        {
            final boolean changed = this.finishEdit();

            if (changed)
            {
                this.saveFlowOnly();
            }
        }

        this.scroll = Math.max(0, this.scroll + step);
        return true;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h)
    {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if (this.handleKey(event.key()))
        {
            return true;
        }

        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (this.handleClick(event.x(), event.y(), event.button()))
        {
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (this.handleScroll(scrollY))
        {
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose()
    {
        if (this.pickerOpen)
        {
            this.closePicker();
        }

        final boolean changed = this.finishEdit();

        if (changed || this.needsCompile)
        {
            this.def.recompileFlow();
            this.needsCompile = false;
            this.dirty = true;
        }

        if (this.dirty)
        {
            this.saveFlowOnly();
        }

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
