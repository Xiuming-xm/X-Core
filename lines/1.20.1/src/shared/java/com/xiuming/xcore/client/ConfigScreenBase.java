package com.xiuming.xcore.client;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.xiuming.xcore.config.ConfigGroup;
import com.xiuming.xcore.client.sdf.SdfRectRenderer;
import com.xiuming.xcore.config.ConfigSchema;
import com.xiuming.xcore.config.ConfigScreens;
import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.ConfigText;
import com.xiuming.xcore.config.KeybindSettings;
import com.xiuming.xcore.config.ListKind;
import com.xiuming.xcore.config.ListValue;
import com.xiuming.xcore.config.OptionFlag;
import com.xiuming.xcore.config.OptionKind;
import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.config.StructuredListValue;
import com.xiuming.xcore.gui.GuiTheme;
import com.xiuming.xcore.gui.HoldToConfirm;
import com.xiuming.xcore.gui.UiMetrics;
import com.xiuming.xcore.layout.ComponentPlacement;
import com.xiuming.xcore.layout.ComponentSpec;
import com.xiuming.xcore.layout.LayoutRegion;
import com.xiuming.xcore.layout.LayoutStore;
import com.xiuming.xcore.layout.Layouts;
import com.xiuming.xcore.layout.ResolvedLayout;
import com.xiuming.xcore.text.SearchText;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public abstract class ConfigScreenBase extends Screen
{

    static final int HEADER_H = 44;
    static final int BOTTOM_H = 30;
    static final int ROW_H = 26;
    static final int LIST_ROW_H = 30;
    static final int FEATURE_H = 30;
    static final int GROUP_H = 24;
    static final int CATEGORY_H = 30;
    static final int ENTRY_H = 20;
    static final int SCROLLBAR_W = 6;
    static final int EDGE = 12;

    static final int NEST_INDENT = 24;

    static final int FEATURE_OPTION_INDENT = 18;

    static final int SUB_ITEM_INDENT = 14;

    static int groupRowIndent(int depth)
    {
        return Math.max(0, depth) * NEST_INDENT;
    }

    static int optionRowIndent(boolean feature, boolean subItem, int depth)
    {
        return groupRowIndent(depth) + (feature ? FEATURE_OPTION_INDENT : (subItem ? SUB_ITEM_INDENT : 0));
    }

    private static final int FEATURE_RESET_W = 44;
    private static final int FEATURE_TRIGGER_W = 62;
    private static final int FEATURE_KEYBIND_W = 88;
    private static final int FEATURE_TOGGLE_W = 30;
    private static final int FEATURE_CHEV_W = 18;
    private static final int FEATURE_GAP = 6;
    private static final int LIST_MODE_W = 44;
    private static final int LIST_ADD_W = 38;
    private static final int LIST_CHEV_W = 16;

    private static final String PROFILE_EDIT_PREFIX = "xcore.instance.name::";

    private static final String DEBUG_EDIT_PREFIX = "xcore.debug.code::";

    private static final int ACTION_W = 30;
    private static final int ACTION_H = 18;
    private static final int ACTION_GAP = 4;
    static final int ACTION_GUTTER = ACTION_W * 2 + ACTION_GAP + 8;
    private static final int NUM_TOGGLE_W = 32;

    private static final int SEGMENT_GAP = 3;

    private static final int DEBUG_BTN_H = 18;

    private static final int BG_OPACITY = 0;

    private static final String CATEGORY_COLLAPSE_PREFIX = "@cat:";

    private static final String GROUP_EXPANDED_PREFIX = "!g:";

    final ConfigStore store;
    final ConfigSchema schema;
    private LayoutStore componentLayout;
    private boolean componentLayoutLoaded;
    final List<Row> rows = new ArrayList<Row>();
    final Set<String> collapsed = new HashSet<String>();
    final Set<String> expanded = new HashSet<String>();
    final Map<String, Float> groupAnim = new HashMap<String, Float>();
    final Map<String, Float> toggleAnim = new HashMap<String, Float>();
    final Map<String, Float> shownRatio = new HashMap<String, Float>();

    final Map<String, Float> listAnim = new HashMap<String, Float>();

    final Map<String, OptionValue> dragPreview = new HashMap<String, OptionValue>();

    GuiTheme theme;
    private GuiTheme themeFrom;
    private GuiTheme themeTarget;
    private float themeT = 1.0F;
    private float lightMix = 0.0F;
    private boolean lightTheme = false;
    private long lastFrameNanos;

    private final Map<String, ArrayDeque<UndoEntry>> undoStacks = new HashMap<String, ArrayDeque<UndoEntry>>();
    private long undoSeq;
    private boolean undoApplying;
    private String coalesceKey;
    private boolean coalesceActive;

    private final Map<String, Boolean> inputModes = new HashMap<String, Boolean>();
    private ConfigStore.ChangeListener storeListener;

    int contentHeight;

    private final ArrayDeque<int[]> clipRects = new ArrayDeque<int[]>();
    float scroll;
    float scrollTarget;
    float sidebarScroll;
    float sidebarScrollTarget;
    boolean scrollbarDrag;
    float scrollbarGrab;
    boolean contentDrag;
    float contentDragFromY;
    float contentDragFromScroll;

    float fadeAlpha = 1.0F;
    boolean closing;
    private boolean introSoundPlayed;
    private long lastHoverSoundAt;
    static final float OPEN_FADE_SECONDS = 0.28F;
    static final float CLOSE_FADE_SECONDS = 0.22F;

    boolean rowClickPending;
    double rowClickX;
    double rowClickY;
    int rowClickButton;
    float rowClickScroll;
    static final float ROW_CLICK_SLOP = 4.0F;

    String keyboardFocusKey;

    String search = "";
    boolean searchFocused;
    int searchCursor;
    int searchX;
    int searchY;
    static final int SEARCH_W = 150;

    boolean switcherOpen;
    int switcherScroll;

    String selectedGroup;

    String selectedComponentId;

    final Map<String, Float> detailScrollByComponent = new HashMap<String, Float>();

    UiMetrics.Mode uiMode = UiMetrics.Mode.SPLIT;

    boolean detailOpen;
    boolean layoutEditing;
    boolean hiddenComponentsExpanded;
    float componentScroll;
    float componentScrollTarget;
    int componentContentHeight;
    List<ComponentRow> componentRows = new ArrayList<ComponentRow>();
    boolean componentScrollbarDrag;
    float componentScrollbarGrab;
    boolean componentContentDrag;
    float componentContentDragFromY;
    float componentContentDragFromScroll;
    String componentDragId;
    float componentDragStartY;
    double componentDragStartX;
    boolean componentDragActive;
    int componentDropIndex = -1;
    int componentDropY = -1;
    String holdButtonId;
    boolean holdTriggered;
    final HoldToConfirm holdToConfirm = new HoldToConfirm();
    Runnable layoutListener;
    int backButtonX;
    int backButtonY;
    int backButtonW;
    int backButtonH;
    int resetAllButtonX;
    int resetAllButtonY;
    int resetAllButtonW;
    boolean uiStateLoaded;

    List<Row> pageOldRows = new ArrayList<Row>();
    float pageOldScroll;
    float pageT = 1.0F;
    int pageDir = 1;
    float sidebarPillY = -1.0F;
    float sidebarPillTargetY = -1.0F;
    String hint = "";
    int optionCount;
    boolean showDebug;

    boolean colorGradient;
    float colorGradientSpeed = 1.0F;

    String colorGradientTarget = "";

    private int controlLeftX;

    private int labelColumnW;

    private int controlColumnW;

    float dropAnim;
    boolean dropClosing;

    float popupDim;

    Boolean testShiftDown;

    int tooltipWindowCount;
    int tooltipLineCount;

    String dropId;
    String colorId;

    String colorEditKind;
    String colorEditBuffer = "";
    int colorEditCursor;

    int colorDragMode;

    float colorHue;
    String captureId;

    String captureStartChord = "";
    private final KeyChordCapture capture = new KeyChordCapture();

    double captureMinX;
    double captureMinY;
    double captureMaxX;
    double captureMaxY;

    private final Set<Integer> downKeyCodes = new HashSet<Integer>();
    String dragId;
    String editId;
    String editBuffer;
    int editCursor;

    private EditBox imeBox;

    private boolean imeSyncing;

    private final Map<String, TextFieldBounds> textFields = new HashMap<String, TextFieldBounds>();
    private String textDragKey;
    private int textDragAnchor;

    private int imeHighlight;
    private boolean textSelecting;

    private final List<Notice> notices = new ArrayList<Notice>();
    String captureSettingsId;

    float popupOffsetX;
    float popupOffsetY;
    float popupFromX;
    float popupFromY;
    float popupBaseX;
    float popupBaseY;
    boolean popupDragging;

    private boolean gradientDrag;

    private final ParticleBackground particles = new ParticleBackground();
    private final ListEditorPopup listEditor = new ListEditorPopup(this);
    private final ListProfilePopup profilePopup = new ListProfilePopup(this);
    private final TargetEditorPopup targetEditor = new TargetEditorPopup(this);
    private final CurveEditorPopup curveEditor = new CurveEditorPopup(this);
    private final TriggerPopup triggerPopup = new TriggerPopup(this);
    private final DebugCodePopup debugPopup = new DebugCodePopup(this);

    String hoverId;
    long hoverSince;

    String tooltipForceId;

    String tooltipForceGroup;

    static final int TOOLTIP_BG_ALPHA = 0xB4;

    static final float TOOLTIP_MOVE_SPEED = 16.0F;
    private float tooltipDrawX;
    private float tooltipDrawY;
    private boolean tooltipSmoothReady;
    private String tooltipSmoothId;
    private long tooltipMoveNanos;
    int tooltipLastX;
    int tooltipLastY;
    int tooltipLastW;
    int tooltipLastH;

    private String listClickId;
    private int listClickIndex = -1;
    private long listClickAt;
    private int layoutTicks;

    private Screen returnScreen;

    private boolean compactModal;

    private boolean compactDragging;
    private float compactDragFromX;
    private float compactDragFromY;
    private int compactUserOffsetX = -1;
    private int compactUserOffsetY = -1;
    private int compactFitW;
    private int compactFitH;

    private String brandVersion = com.xiuming.xcore.impl.Version.VERSION;

    protected ConfigScreenBase(Component title, ConfigStore store, GuiTheme theme)
    {
        this(title, store, theme, null);
    }

    protected ConfigScreenBase(Component title, ConfigStore store, GuiTheme theme, Screen returnScreen)
    {
        super(title);
        this.returnScreen = returnScreen != null
                ? returnScreen
                : (Minecraft.getInstance() == null ? null : Minecraft.getInstance().screen);
        this.store = store;
        this.schema = store.schema();

        if (theme != null)
        {

            this.lightTheme = !this.readDarkOption();
            this.applyTheme(theme);
            this.lightMix = this.lightTheme ? 1.0F : 0.0F;
        }
        else
        {
            this.lightTheme = !this.readDarkOption();
            this.applyTheme(this.lightTheme ? GuiTheme.terminalLight() : GuiTheme.terminalDark());

            this.lightMix = this.lightTheme ? 1.0F : 0.0F;
        }

        this.attachStore();
    }

    private void attachStore()
    {
        if (this.storeListener == null)
        {
            this.storeListener = (id, oldValue, newValue) -> this.onStoreChanged(id, oldValue, newValue);
            this.store.addListener(this.storeListener);
        }
    }

    protected abstract Screen createChildScreen(ConfigStore childStore, Component title, Screen parent, GuiTheme theme);

    void becomeSwitchTarget(ConfigScreenBase previous)
    {
        if (previous == null)
        {
            return;
        }

        this.returnScreen = previous.returnScreen;
        this.fadeAlpha = 1.0F;
        this.closing = false;
        this.introSoundPlayed = true;
        this.lightTheme = previous.lightTheme;
        this.lightMix = previous.lightMix;
        this.theme = previous.theme;
        this.themeFrom = previous.themeFrom;
        this.themeTarget = previous.themeTarget;
        this.themeT = previous.themeT;
        this.setBrandVersion(previous.brandVersion);
    }

    Screen returnScreenForTest()
    {
        return this.returnScreen;
    }

    private static final class UndoEntry
    {
        final OptionValue value;
        final long seq;

        UndoEntry(OptionValue value, long seq)
        {
            this.value = value;
            this.seq = seq;
        }
    }

    private void onStoreChanged(String id, OptionValue oldValue, OptionValue newValue)
    {
        if (!this.undoApplying)
        {
            this.recordUndo(id, oldValue, newValue);
        }

        final String themeId = this.themeOptionId();

        if (themeId != null ? themeId.equals(id) : "ui.dark".equals(id))
        {
            if (ConfigUiSettings.initialized())
            {
                if (themeId != null)
                {
                    final OptionSpec spec = this.schema.find(themeId);

                    if (spec != null)
                    {
                        ConfigUiSettings.setDark(spec.kind() == OptionKind.BOOLEAN
                                ? newValue.asBoolean() : newValue.asEnumIndex() == 0);
                    }
                }
                else
                {
                    ConfigUiSettings.setDark(newValue.asBoolean());
                }
            }

            this.syncTheme();
        }

        if ("display.scale".equals(id) && ConfigUiSettings.initialized())
        {
            ConfigUiSettings.setUiScale(newValue.asDouble());
        }

        if ("display.text_size".equals(id) && ConfigUiSettings.initialized())
        {
            ConfigUiSettings.setTextSize(newValue.asInt());
        }

        if ("ui.sounds".equals(id) && ConfigUiSettings.initialized())
        {
            ConfigUiSettings.setUiSounds(newValue.asBoolean());
        }

        if ("ui.keyboard".equals(id) && ConfigUiSettings.initialized())
        {
            ConfigUiSettings.setKeyboardNavigation(newValue.asBoolean());
            this.keyboardFocusKey = null;
        }

        if ("display.text_size".equals(id) || "display.scale".equals(id))
        {
            this.rebuild();
        }
    }

    private String themeOptionId()
    {
        return this.schema == null ? null : this.schema.themeOptionId();
    }

    private void recordUndo(String id, OptionValue oldValue, OptionValue newValue)
    {
        if (id == null || oldValue == null || newValue == null || oldValue.equals(newValue) || this.schema == null
                || this.schema.find(id) == null)
        {
            return;
        }

        if (this.coalesceKey != null && this.coalesceKey.equals(id))
        {
            if (this.coalesceActive)
            {
                return;
            }

            this.coalesceActive = true;
        }

        final ArrayDeque<UndoEntry> stack = this.undoStacks.computeIfAbsent(id,
                key -> new ArrayDeque<UndoEntry>());
        stack.push(new UndoEntry(oldValue, ++this.undoSeq));

        while (stack.size() > 32)
        {
            stack.removeLast();
        }
    }

    private UndoEntry validUndo(String id)
    {
        final ArrayDeque<UndoEntry> stack = this.undoStacks.get(id);

        if (stack == null || stack.isEmpty())
        {
            return null;
        }

        final OptionValue current = this.store.get(id);

        for (final UndoEntry entry : stack)
        {
            if (!entry.value.equals(current))
            {
                return entry;
            }
        }

        return null;
    }

    private boolean hasUndo(String id)
    {
        return this.validUndo(id) != null;
    }

    private boolean undoOption(String id)
    {
        final ArrayDeque<UndoEntry> stack = this.undoStacks.get(id);

        if (stack == null || stack.isEmpty())
        {
            return false;
        }

        while (!stack.isEmpty())
        {
            final UndoEntry entry = stack.pop();

            if (entry.value.equals(this.store.get(id)))
            {
                continue;
            }

            this.undoApplying = true;
            this.store.set(id, entry.value);
            this.undoApplying = false;
            this.store.flush();
            this.hint = this.tr("xcore.ui.undo_done");
            return true;
        }

        return false;
    }

    private void resetOption(String id)
    {
        final OptionSpec spec = this.specById(id);

        if (spec == null)
        {
            return;
        }

        this.store.reset(id);
        this.store.flush();
        this.rebuild();
        this.hint = this.tr("xcore.ui.reset_done", this.labelOf(spec));
    }

    private void undoOneOfGroup(ConfigGroup group)
    {
        String bestId = null;
        long bestSeq = -1L;

        for (final OptionSpec spec : this.schema.optionsOf(group.id()))
        {
            final UndoEntry entry = this.validUndo(spec.id());

            if (entry != null && entry.seq > bestSeq)
            {
                bestSeq = entry.seq;
                bestId = spec.id();
            }
        }

        if (bestId != null)
        {
            this.undoOption(bestId);
            this.rebuild();
        }
    }

    protected ConfigStore store()
    {
        return this.store;
    }

    private boolean hasOption(String id)
    {
        return this.schema.find(id) != null;
    }

    private boolean readDarkOption()
    {
        if (ConfigUiSettings.initialized())
        {

            return ConfigUiSettings.isDark();
        }

        final String themeId = this.themeOptionId();

        if (themeId != null)
        {
            final OptionSpec spec = this.schema.find(themeId);

            if (spec != null)
            {
                if (spec.kind() == OptionKind.BOOLEAN)
                {
                    return this.store.get(themeId).asBoolean();
                }

                if (spec.kind() == OptionKind.ENUM)
                {
                    return this.store.get(themeId).asEnumIndex() == 0;
                }
            }
        }

        if (this.hasOption("ui.dark"))
        {
            return this.store.get("ui.dark").asBoolean();
        }

        return true;
    }

    private void persistDark(boolean dark)
    {
        final String themeId = this.themeOptionId();

        if (ConfigUiSettings.initialized())
        {
            ConfigUiSettings.setDark(dark);

            if (themeId != null)
            {
                final OptionSpec spec = this.schema.find(themeId);

                if (spec != null)
                {
                    if (spec.kind() == OptionKind.BOOLEAN)
                    {
                        this.store.set(themeId, OptionValue.ofBoolean(dark));
                    }
                    else if (spec.kind() == OptionKind.ENUM)
                    {
                        this.store.set(themeId, OptionValue.ofEnum(dark ? 0 : 1));
                    }

                    this.store.flush();
                }
            }
            else if (this.hasOption("ui.dark"))
            {
                this.store.set("ui.dark", OptionValue.ofBoolean(dark));
                this.store.flush();
            }

            this.syncTheme();
            return;
        }

        if (themeId != null)
        {
            final OptionSpec spec = this.schema.find(themeId);

            if (spec != null)
            {
                if (spec.kind() == OptionKind.BOOLEAN)
                {
                    this.store.set(themeId, OptionValue.ofBoolean(dark));
                }
                else if (spec.kind() == OptionKind.ENUM)
                {
                    this.store.set(themeId, OptionValue.ofEnum(dark ? 0 : 1));
                }

                this.store.flush();
                this.syncTheme();
                return;
            }
        }

        if (this.hasOption("ui.dark"))
        {
            this.store.set("ui.dark", OptionValue.ofBoolean(dark));
            this.store.flush();
            this.syncTheme();
            return;
        }

        this.lightTheme = !dark;
        this.applyTheme(this.lightTheme ? GuiTheme.terminalLight() : GuiTheme.terminalDark());
    }

    private void syncTheme()
    {
        final boolean light = !this.readDarkOption();

        if (this.lightTheme != light)
        {
            this.lightTheme = light;
            this.applyTheme(light ? GuiTheme.terminalLight() : GuiTheme.terminalDark());
        }
    }

    private void applyTheme(GuiTheme target)
    {
        this.themeFrom = this.theme == null ? target : this.theme;
        this.themeTarget = target;
        this.theme = target;
        this.themeT = this.themeFrom == target ? 1.0F : 0.0F;
    }

    private void toggleTheme()
    {
        this.persistDark(this.lightTheme);
    }

    private boolean boolOption(String id, boolean fallback)
    {
        return this.hasOption(id) ? this.store.get(id).asBoolean() : fallback;
    }

    private int intOption(String id, int fallback)
    {
        return this.hasOption(id) ? this.store.get(id).asInt() : fallback;
    }

    private double doubleOption(String id, double fallback)
    {
        return this.hasOption(id) ? this.store.get(id).asDouble() : fallback;
    }

    private int colorOption(String id, int fallback)
    {
        return this.hasOption(id) ? this.store.get(id).asColor() : fallback;
    }

    boolean particleOn()
    {
        return !this.hasOption("particles.enabled") || this.store.get("particles.enabled").asBoolean();
    }

    int panelX()
    {
        return 0;
    }

    int panelY()
    {
        return 0;
    }

    int panelW()
    {
        return this.compactModal ? this.compactWidth() : this.uiWidth();
    }

    int panelH()
    {
        return this.compactModal ? this.compactHeight() : this.uiHeight();
    }

    public boolean compactModal()
    {
        return this.compactModal;
    }

    public void setBrandVersion(String version)
    {
        if (version != null && !version.trim().isEmpty())
        {
            this.brandVersion = version.trim();
        }
    }

    void setCompactModal(boolean compact)
    {
        this.compactModal = compact;
    }

    private int compactWidth()
    {
        if (this.compactFitW > 0)
        {
            return Math.min(this.compactFitW, Math.max(220, this.uiWidth() - 24));
        }
        final int available = Math.max(200, this.uiWidth() - 64);
        final int target = Math.max(360, Math.round(this.uiWidth() * 0.58F));
        return Math.min(620, Math.min(available, target));
    }

    private int compactHeight()
    {
        if (this.compactFitH > 0)
        {
            return Math.min(this.compactFitH, Math.max(140, this.uiHeight() - 24));
        }
        final int available = Math.max(180, this.uiHeight() - 64);
        final int target = Math.max(280, Math.round(this.uiHeight() * 0.78F));
        return Math.min(540, Math.min(available, target));
    }

    private void fitCompactSize()
    {
        if (!this.compactModal)
        {
            return;
        }
        final int availW = Math.max(240, this.uiWidth() - 24);
        final int availH = Math.max(140, this.uiHeight() - 24);
        final int content = Math.max(0, this.contentHeight);
        final int targetH = Math.max(150, Math.min(Math.min(availH, 560), HEADER_H + content + BOTTOM_H + 10));
        final int targetW = Math.min(availW, Math.max(320, Math.min(560, Math.round(this.uiWidth() * 0.48F))));
        if (targetW == this.compactFitW && targetH == this.compactFitH)
        {
            return;
        }
        this.compactFitW = targetW;
        this.compactFitH = targetH;
        this.compactUserOffsetX = -1;
        this.compactUserOffsetY = -1;
        this.layout();
    }

    int compactOffsetX()
    {
        final int max = Math.max(4, this.uiWidth() - this.panelW() - 4);
        final int base = this.compactUserOffsetX >= 0 ? this.compactUserOffsetX : (this.uiWidth() - this.panelW()) / 2;
        return Math.max(4, Math.min(max, base));
    }

    int compactOffsetY()
    {
        final int max = Math.max(4, this.uiHeight() - this.panelH() - 4);
        final int base = this.compactUserOffsetY >= 0 ? this.compactUserOffsetY : (this.uiHeight() - this.panelH()) / 2;
        return Math.max(4, Math.min(max, base));
    }

    float uiScale()
    {
        if (ConfigUiSettings.initialized())
        {
            return (float) Math.max(0.5D, Math.min(2.0D, ConfigUiSettings.uiScale()));
        }

        if (!this.hasOption("display.scale"))
        {
            return 1.0F;
        }

        return (float) Math.max(0.5D, Math.min(2.0D, this.store.get("display.scale").asDouble()));
    }

    int uiWidth()
    {
        return (int) Math.round(this.width / this.renderScale());
    }

    int uiHeight()
    {
        return (int) Math.round(this.height / this.renderScale());
    }

    float designScale()
    {
        final float baseW = this.width / Math.max(0.25F, this.uiScale());
        final float baseH = this.height / Math.max(0.25F, this.uiScale());
        final float fit = Math.min(baseW / 1080.0F, baseH / 675.0F);
        return Math.max(0.55F, Math.min(1.35F, fit));
    }

    float renderScale()
    {
        return this.uiScale() * this.designScale();
    }

    float textScale()
    {
        final float base = 1.35F;

        if (ConfigUiSettings.initialized())
        {
            return Math.max(1.0F, Math.min(2.0F, base * ConfigUiSettings.textSize() / 100.0F));
        }

        if (!this.hasOption("display.text_size"))
        {
            return base;
        }

        return Math.max(1.0F, Math.min(2.0F, base * this.store.get("display.text_size").asInt() / 100.0F));
    }

    float density()
    {
        return 0.8F * this.textScale();
    }

    int h(int base)
    {
        return Math.max(8, Math.round(base * this.density()));
    }

    int entryH()
    {
        return 28;
    }

    int actionW()
    {
        return 20;
    }

    int resetX()
    {
        return this.listRight() - 20;
    }

    int undoX()
    {
        return this.resetX();
    }

    int rowRight(OptionSpec spec)
    {
        return this.controlRight();
    }

    int rowRight(ConfigGroup group)
    {
        return this.controlRight();
    }

    int numToggleW()
    {
        return 44;
    }

    int listModeW()
    {
        return Math.max(LIST_MODE_W, Math.max(this.textW(this.tr("xcore.list.mode.whitelist")),
                this.textW(this.tr("xcore.list.mode.blacklist"))) + 12);
    }

    int listAddW()
    {
        return Math.max(LIST_ADD_W, this.textW(this.tr("xcore.ui.add")) + 12);
    }

    int featureKeybindW()
    {
        return Math.max(FEATURE_KEYBIND_W, Math.max(this.textW(this.tr("xcore.ui.keybind_unset")),
                this.textW(this.tr("xcore.ui.keybind_capturing"))) + 14);
    }

    String triggerText(KeybindSettings settings)
    {
        return this.tr(settings.activateOn().labelKey()) + "·" + this.tr(settings.context().labelKey());
    }

    int featureTriggerW(String settingsId)
    {
        String text = "";

        if (settingsId != null && this.schema != null && this.schema.find(settingsId) != null)
        {
            text = this.triggerText(this.store.get(settingsId).asKeybindSettings());
        }

        return Math.max(FEATURE_TRIGGER_W, this.textW(text) + 14);
    }

    int contentRight()
    {
        return this.listRight() - 8;
    }

    int sidebarW()
    {
        if (this.compactModal)
        {
            return 0;
        }

        switch (this.uiMode)
        {
            case DRAWER:
                return UiMetrics.RAIL_W;
            case FULLSCREEN:
                return 0;
            default:
                return UiMetrics.SIDEBAR_W;
        }
    }

    int controlX()
    {
        return this.controlLeftX > 0 ? this.controlLeftX : this.computeControlLeft();
    }

    private int labelColumnNaturalW()
    {
        int maxEnd = 0;

        for (final Row row : this.rows)
        {
            if (row.header)
            {
                if (row.group != null && row.group.feature())
                {
                    final int nameStart = this.listLeft() + 4 + FEATURE_CHEV_W + 6 + 13;
                    maxEnd = Math.max(maxEnd, nameStart + this.textW(this.groupLabelOf(row.group)));
                }

                continue;
            }

            if (row.spec == null)
            {
                continue;
            }

            final int indent = optionRowIndent(row.group.feature(), row.spec.subItem(), row.depth);
            final boolean listKind = row.spec.kind() == OptionKind.LIST || row.spec.kind() == OptionKind.STRING_LIST
                    || row.spec.kind() == OptionKind.STRUCTURED_LIST;
            final int labelExtra = listKind ? LIST_CHEV_W + 2 : 0;
            maxEnd = Math.max(maxEnd, this.listLeft() + indent + 2 + labelExtra + this.textW(this.labelOf(row.spec)));
        }

        return Math.max(96, maxEnd - this.listLeft() + 12);
    }

    private int computeControlLeft()
    {
        final int labelW = this.labelColumnW > 0 ? this.labelColumnW : this.computeLabelColumnW();
        return this.listLeft() + labelW;
    }

    private int computeLabelColumnW()
    {
        return Math.min(this.labelColumnNaturalW(), Math.max(48, this.layoutContentW() / 2));
    }

    private int layoutContentW()
    {
        return Math.max(120, this.listRight() - this.listLeft() - 16);
    }

    private void computeColumnWidths()
    {
        final int contentW = this.layoutContentW();
        final int naturalControl = this.computeControlColumnW();
        int labelW = this.computeLabelColumnW();
        int controlW = Math.min(naturalControl, Math.max(60, contentW - labelW - 8 - this.actionW()));

        if (labelW + controlW + 8 + this.actionW() > contentW)
        {
            controlW = 60;
            labelW = Math.max(0, contentW - controlW - 8 - this.actionW());
        }

        this.labelColumnW = labelW;
        this.controlColumnW = Math.max(60, controlW);
        this.controlLeftX = this.listLeft() + labelW;
    }

    private int computeControlColumnW()
    {
        int max = 60;

        for (final Row row : this.rows)
        {
            if (row.header || row.spec == null)
            {
                continue;
            }

            max = Math.max(max, this.intrinsicControlW(row.spec));
        }

        for (final Row row : this.rows)
        {
            if (row.header && row.group != null && row.group.feature())
            {
                max = Math.max(max, FEATURE_TOGGLE_W + FEATURE_GAP + this.featureKeybindW()
                        + FEATURE_GAP + this.featureTriggerW(row.group.settingsId()));
            }
        }

        return Math.min(360, max);
    }

    private int intrinsicControlW(OptionSpec spec)
    {
        switch (spec.kind())
        {
            case BOOLEAN:
            {
                return 28;
            }
            case BOOLEAN_KEY:
            {
                final String bindId = spec.hotkeyId();
                final boolean has = bindId != null && this.schema.find(bindId) != null;
                final String chord = has ? this.store.get(bindId).asString() : "";
                final String text = !has ? this.tr("xcore.ui.keybind_missing")
                        : (chord.isEmpty() ? this.tr("xcore.ui.keybind_unset") : chord);
                final int bindW = Math.max(60, this.textW(text) + 14);
                return bindW + 8 + 30;
            }
            case INT:
            case DOUBLE:
            {
                return 202;
            }
            case ENUM:
            {
                int textW = 0;

                for (int i = 0; i < spec.enumNames().size(); i++)
                {
                    textW = Math.max(textW, this.textW(this.tr(spec.enumLabel(i))));
                }

                return Math.max(110, Math.min(170, textW + 34));
            }
            case COLOR:
                return 122;
            case STRING:
            {
                final int textW = this.textW(this.store.get(spec.id()).asString());
                return Math.max(100, Math.min(220, textW + 20));
            }
            case KEYBIND:
            {
                final String chord = this.store.get(spec.id()).asString();
                final String text = chord.isEmpty() ? this.tr("xcore.ui.keybind_unset") : chord;
                return Math.max(100, Math.min(220, this.textW(text) + 20));
            }
            case KEYBIND_SETTINGS:
                return Math.max(120, Math.min(240, this.textW(this.triggerText(this.store.get(spec.id()).asKeybindSettings())) + 20));
            case ACTION:
            {
                final String text = spec.actionLabel() == null ? this.tr("xcore.ui.execute")
                        : this.tr(spec.actionLabel());
                return Math.max(80, this.textW(text) + 24);
            }
            case CURVE:
                return Math.max(100, this.curveEditW() + 6 + 50);
            case LIST:
            case STRING_LIST:
            case STRUCTURED_LIST:
            {
                final int leadingW = this.listLeadingW(spec);
                final int inputW = Math.max(90, this.textW(this.listPlaceholder(spec)) + 24);
                final int modeW = spec.kind() == OptionKind.LIST && spec.listModeVisible() ? this.listModeW() + 6 : 0;
                return leadingW + 4 + inputW + 6 + modeW + this.listAddW();
            }
            default:
                return 60;
        }
    }

    int controlRight()
    {
        return this.resetX() - 8;
    }

    int controlW(OptionSpec spec)
    {
        return Math.max(60, this.controlRight() - this.controlX());
    }

    int controlW()
    {
        return Math.max(60, this.controlRight() - this.controlX());
    }

    int listControlX()
    {
        return this.controlX();
    }

    int listAddX(OptionSpec spec)
    {
        return this.controlRight() - this.listAddW();
    }

    int listAddX()
    {
        return this.controlRight() - this.listAddW();
    }

    int listModeX(OptionSpec spec)
    {
        final int addX = this.listAddX(spec);
        return spec.kind() == OptionKind.LIST && spec.listModeVisible() ? addX - 6 - this.listModeW() : addX;
    }

    int listInputX(OptionSpec spec)
    {
        return this.listControlX() + this.listLeadingW(spec) + 4;
    }

    int listInputW(OptionSpec spec)
    {
        return Math.max(36, this.listModeX(spec) - 6 - this.listInputX(spec));
    }

    List<String> listEntries(OptionSpec spec)
    {
        return spec.kind() == OptionKind.LIST
                ? this.store.get(spec.id()).asListValue().entries()
                : this.store.get(spec.id()).asList();
    }

    int listEntryCount(OptionSpec spec)
    {
        if (spec.kind() == OptionKind.STRUCTURED_LIST)
        {
            return this.store.get(spec.id()).asStructuredList().size();
        }

        return this.listEntries(spec).size();
    }

    private List<StructuredListValue.Item> structuredItems(OptionSpec spec)
    {
        return this.store.get(spec.id()).asStructuredList().items();
    }

    private String structuredTitle(OptionSpec spec, StructuredListValue.Item item)
    {
        final OptionSpec title = spec.itemSchema() == null ? null : spec.itemSchema().find(spec.titleFieldId());
        final OptionValue value = item == null ? null : item.get(spec.titleFieldId());
        final OptionValue resolved = value == null && title != null ? title.defaultValue() : value;
        return resolved == null ? "" : resolved.asString().trim();
    }

    private String structuredSummary(OptionSpec spec, StructuredListValue.Item item)
    {
        final StringBuilder out = new StringBuilder();

        if (spec.itemSchema() != null)
        {
            for (final OptionSpec field : spec.itemSchema().options())
            {
                if (field.kind() != OptionKind.BOOLEAN || field.has(OptionFlag.HIDDEN))
                {
                    continue;
                }

                final OptionValue value = item.get(field.id());
                final boolean on = value == null ? field.defaultValue().asBoolean() : value.asBoolean();

                if (on)
                {
                    if (out.length() > 0)
                    {
                        out.append(" · ");
                    }

                    out.append(this.labelOf(field));
                }
            }
        }

        return out.toString();
    }

    private boolean hasEntryEdit(OptionSpec spec)
    {
        return spec.kind() == OptionKind.STRUCTURED_LIST
                || (spec.kind() == OptionKind.LIST && spec.listKind() != null && spec.listKind().supportsDetail());
    }

    private String listPlaceholder(OptionSpec spec)
    {
        if (spec.kind() == OptionKind.LIST)
        {
            return this.tr("xcore.ui.list_placeholder_id");
        }

        if (spec.kind() == OptionKind.STRING_LIST)
        {
            return this.tr("xcore.ui.list_placeholder_text");
        }

        final String key = spec.newItemHintKey() == null || spec.newItemHintKey().isEmpty()
                ? "xcore.ui.list_placeholder_item" : spec.newItemHintKey();
        return this.tr(key);
    }

    private String newItemTitle(OptionSpec spec, int number)
    {
        final String key = spec.newItemTitleKey() == null || spec.newItemTitleKey().isEmpty()
                ? "xcore.ui.new_item_name" : spec.newItemTitleKey();
        final String pattern = this.tr(key);

        try
        {
            return pattern.contains("%s") || pattern.contains("%d")
                    ? String.format(pattern, Integer.valueOf(number)) : pattern + " " + number;
        }
        catch (Throwable ignored)
        {
            return pattern + " " + number;
        }
    }

    private String nextNewItemTitle(OptionSpec spec)
    {
        for (int n = 1; n < 100000; n++)
        {
            final String candidate = this.newItemTitle(spec, n);
            boolean used = false;

            for (final StructuredListValue.Item item : this.structuredItems(spec))
            {
                if (candidate.equals(this.structuredTitle(spec, item)))
                {
                    used = true;
                    break;
                }
            }

            if (!used)
            {
                return candidate;
            }
        }

        return this.newItemTitle(spec, 100000);
    }

    int listFullHeight(OptionSpec spec)
    {
        return this.listEntryCount(spec) * this.entryH() + 6;
    }

    int listLeft()
    {
        return this.detailPaneLeft() + (this.uiMode == UiMetrics.Mode.FULLSCREEN ? 16 : 20);
    }

    int listRight()
    {
        return this.panelX() + this.panelW() - (this.uiMode == UiMetrics.Mode.FULLSCREEN ? 16 : 20);
    }

    int detailPaneLeft()
    {
        final int base = this.panelX();

        switch (this.uiMode)
        {
            case SPLIT:
                return base + this.sidebarW() + this.listPaneW();
            case DRAWER:
                return base + this.panelW() - this.drawerW();
            default:
                return base;
        }
    }

    int listTop()
    {
        return this.panelY() + HEADER_H + 10;
    }

    int listBottom()
    {
        return this.panelY() + this.panelH() - BOTTOM_H - 42;
    }

    int scrollbarX()
    {
        return this.panelX() + this.panelW() - 10 - SCROLLBAR_W;
    }

    private static int mixColor(int x, int y, float t)
    {
        final int ca = (x >>> 24) & 0xFF;
        final int cr = (x >>> 16) & 0xFF;
        final int cg = (x >>> 8) & 0xFF;
        final int cb = x & 0xFF;
        final int da = (y >>> 24) & 0xFF;
        final int dr = (y >>> 16) & 0xFF;
        final int dg = (y >>> 8) & 0xFF;
        final int db = y & 0xFF;
        final int na = Math.round(ca + (da - ca) * t);
        final int nr = Math.round(cr + (dr - cr) * t);
        final int ng = Math.round(cg + (dg - cg) * t);
        final int nb = Math.round(cb + (db - cb) * t);
        return (na << 24) | (nr << 16) | (ng << 8) | nb;
    }

    static int tint(int argb, int alpha)
    {
        return (argb & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    static final class Row
    {
        final ConfigGroup group;
        final OptionSpec spec;
        final boolean header;

        final boolean categoryHeader;
        final String categoryId;

        boolean suppressHeader;

        int depth;

        boolean clipped;
        int y;
        int h;

        int fullH;

        int clipTop;
        int clipBottom;

        boolean detailHeader;

        Row(ConfigGroup group, OptionSpec spec, boolean header)
        {
            this.group = group;
            this.spec = spec;
            this.header = header;
            this.categoryHeader = false;
            this.categoryId = null;
        }

        Row(String categoryId)
        {
            this.group = null;
            this.spec = null;
            this.header = true;
            this.categoryHeader = true;
            this.categoryId = categoryId;
        }
    }

    int rowY(Row row)
    {
        return (int) (this.listTop() + row.y - this.scroll);
    }

    int baseHeight(OptionSpec spec)
    {
        if (spec.kind() == OptionKind.LIST || spec.kind() == OptionKind.STRING_LIST
                || spec.kind() == OptionKind.STRUCTURED_LIST)
        {
            return 44;
        }

        return 40;
    }

    private int extraHeight(OptionSpec spec)
    {
        final float progress = this.listAnimOf(spec.id());

        if (progress <= 0.0F)
        {
            return 0;
        }

        if (spec.kind() == OptionKind.LIST)
        {
            return Math.round((this.store.get(spec.id()).asListValue().entries().size() * this.entryH() + 6) * progress);
        }

        if (spec.kind() == OptionKind.STRING_LIST)
        {
            return Math.round((this.store.get(spec.id()).asList().size() * this.entryH() + 6) * progress);
        }

        if (spec.kind() == OptionKind.STRUCTURED_LIST)
        {
            return Math.round((this.store.get(spec.id()).asStructuredList().size() * this.entryH() + 6) * progress);
        }

        return 0;
    }

    boolean isFeatureControl(ConfigGroup group, String optionId)
    {
        return group.feature()
                && (optionId.equals(group.enabledId()) || optionId.equals(group.keybindId())
                        || optionId.equals(group.settingsId()));
    }

    @Override
    protected void init()
    {
        this.attachStore();

        if (!this.uiStateLoaded)
        {
            final ConfigUiState.State state = ConfigUiState.load(this.store);

            for (final String id : state.collapsed)
            {

                if (this.isCollapsibleGroup(id) || isCategoryCollapsedKey(id)
                        || id.startsWith(GROUP_EXPANDED_PREFIX))
                {
                    this.collapsed.add(id);
                }
            }

            for (final ConfigGroup group : this.schema.groups())
            {
                if (group.collapsedByDefault() && (group.feature() || group.section())
                        && !this.collapsed.contains(group.id())
                        && !this.collapsed.contains(GROUP_EXPANDED_PREFIX + group.id()))
                {
                    this.collapsed.add(group.id());
                }
            }

            this.showDebug = state.debug;
            this.colorGradient = state.gradient;
            this.colorGradientSpeed = state.gradientSpeed;
            this.colorGradientTarget = state.gradientTarget == null ? "" : state.gradientTarget;
            this.selectedComponentId = state.selected == null || state.selected.isEmpty() ? null : state.selected;
            this.detailScrollByComponent.clear();
            this.detailScrollByComponent.putAll(state.detailScroll);
            this.uiStateLoaded = true;
        }

        GradientDriver.track(this.store);
        this.rebuild();
        this.attachLayoutListener();
        this.initImeBox();
        com.xiuming.xcore.client.blur.ScreenBlur.invalidate();
    }

    private void initImeBox()
    {
        this.imeBox = new EditBox(this.font, 0, 0, 1, 1, Component.empty());
        this.imeBox.setResponder(this::onImeBoxChanged);
        this.imeBox.setVisible(false);
        this.addWidget(this.imeBox);

        if (this.editId != null)
        {
            this.focusImeBox(this.editBuffer, this.editCursor, 96);
        }
        else if (this.listEditor.searchFocusedForTest())
        {
            this.focusImeBox(this.listEditor.searchForTest(), this.listEditor.searchForTest().length(), 32);
        }
        else if (this.searchFocused)
        {
            this.focusImeBox(this.search, this.searchCursor, 32);
        }
    }

    private void onImeBoxChanged(String value)
    {
        if (!this.imeSyncing)
        {
            this.syncImeBox();
        }
    }

    private void syncImeBox()
    {
        if (this.imeBox == null || !this.imeBox.isFocused())
        {
            return;
        }

        final String value = this.imeBox.getValue() == null ? "" : this.imeBox.getValue();

        if (this.editId != null)
        {
            this.editBuffer = value;
            this.editCursor = this.imeBox.getCursorPosition();
        }
        else if (this.listEditor.searchFocusedForTest())
        {

            this.listEditor.setSearch(value);
        }
        else if (this.searchFocused)
        {
            this.searchCursor = this.imeBox.getCursorPosition();

            if (!this.search.equals(value))
            {
                this.search = value;
                this.rebuild();
            }
        }
    }

    private void focusImeBox(String value, int cursor, int maxLength)
    {
        if (this.imeBox == null)
        {
            return;
        }

        final String text = value == null ? "" : value;
        this.imeSyncing = true;
        try
        {
            this.imeBox.setVisible(true);
            this.imeBox.setMaxLength(maxLength);
            this.imeBox.setValue(text);
            final int safeCursor = Math.max(0, Math.min(cursor, text.length()));
            this.imeBox.setCursorPosition(safeCursor);
            this.imeBox.setHighlightPos(safeCursor);
            this.imeHighlight = safeCursor;
        }
        finally
        {
            this.imeSyncing = false;
        }

        this.setFocused(this.imeBox);
    }

    void focusListEditorSearch(ListEditorPopup popup)
    {
        if (popup == null || !popup.isOpen())
        {
            return;
        }

        this.searchFocused = false;
        final String text = popup.searchForTest();
        this.focusImeBox(text, text.length(), 32);
    }

    void blurListEditorSearch()
    {
        this.blurImeBox();
    }

    private void blurImeBox()
    {
        if (this.imeBox == null)
        {
            return;
        }

        if (this.getFocused() == this.imeBox)
        {

            this.setFocused(null);
        }

        this.imeBox.setVisible(false);
    }

    private static final class TextFieldBounds
    {
        final String text;
        final int x;
        final int y;
        final int maxWidth;
        final int maxLength;

        TextFieldBounds(String text, int x, int y, int maxWidth, int maxLength)
        {
            this.text = text == null ? "" : text;
            this.x = x;
            this.y = y;
            this.maxWidth = maxWidth;
            this.maxLength = maxLength;
        }
    }

    private static final class Notice
    {
        final String text;
        final long born;
        final boolean warning;

        Notice(String text, boolean warning)
        {
            this.text = text;
            this.born = System.currentTimeMillis();
            this.warning = warning;
        }
    }

    public void showNotice(String text)
    {
        this.notifyUser(text, false);
    }

    public void showNotice(String text, boolean warning)
    {
        this.notifyUser(text, warning);
    }

    private void notifyUser(String text, boolean warning)
    {
        if (text == null)
        {
            return;
        }

        final String clean = text.replace('\n', ' ').replace('\r', ' ').trim();

        if (clean.isEmpty())
        {
            return;
        }

        this.notices.add(new Notice(clean, warning));

        while (this.notices.size() > 3)
        {
            this.notices.remove(0);
        }
    }

    private void drawNotices(GuiGraphics graphics, GuiDraw2D d)
    {
        final long now = System.currentTimeMillis();

        for (int i = this.notices.size() - 1; i >= 0; i--)
        {
            if (now - this.notices.get(i).born > 3000L)
            {
                this.notices.remove(i);
            }
        }

        final int maxW = Math.min(380, Math.max(150, this.panelW() / 2));
        int y = HEADER_H + 8;
        int shown = 0;

        for (int i = this.notices.size() - 1; i >= 0 && shown < 3; i--)
        {
            final Notice notice = this.notices.get(i);
            final float life = (now - notice.born) / 1000.0F;
            final float fadeIn = Math.min(1.0F, life / 0.12F);
            final float fadeOut = Math.max(0.0F, Math.min(1.0F, (3.0F - life) / 0.3F));
            final float alpha = Math.max(0.0F, Math.min(1.0F, fadeIn * fadeOut));
            final String text = this.trimTo(notice.text, maxW - 20);

            if (text.isEmpty())
            {
                continue;
            }

            final int w = Math.min(maxW, this.textW(text) + 20);
            final int x = this.panelW() - 16 - w + Math.round((1.0F - alpha) * 14.0F);
            final int a = Math.round(255.0F * alpha);
            final int border = this.tint(notice.warning ? this.theme.danger() : this.theme.accent(), a);
            final int fill = this.tint(this.theme.panelAlt(), Math.round(0xE8 * alpha));
            this.box(d, x, y, w, 24.0F, 6.0F, fill, border);
            this.drawText(graphics, text, x + 10, y + 7, this.tint(this.theme.text(), a), false);
            y += 28;
            shown++;
        }
    }

    void recordTextField(String key, String text, int x, int y, int maxWidth, int maxLength)
    {
        this.textFields.put(key, new TextFieldBounds(text, x, y, maxWidth, maxLength));
    }

    private String activeTextFieldKey()
    {
        if (this.editId != null)
        {
            return this.editId;
        }

        if (this.listEditor.searchFocusedForTest())
        {
            return "list_search";
        }

        return this.searchFocused ? "search" : null;
    }

    private TextFieldBounds activeTextFieldBounds()
    {
        final String key = this.activeTextFieldKey();
        return key == null ? null : this.textFields.get(key);
    }

    void drawTextSelection(GuiGraphics graphics, GuiDraw2D d, String key, String text, int x, int y, int maxWidth)
    {
        if (!key.equals(this.activeTextFieldKey()) || this.imeBox == null || !this.imeBox.isFocused()
                || text == null || !text.equals(this.imeBox.getValue()))
        {
            return;
        }

        final int length = text.length();
        final int cursor = Math.max(0, Math.min(this.imeBox.getCursorPosition(), length));
        final int highlight = Math.max(0, Math.min(this.imeHighlight, length));
        final int start = Math.min(cursor, highlight);
        final int end = Math.max(cursor, highlight);

        if (start == end)
        {
            return;
        }

        final int x1 = Math.max(x, Math.min(x + maxWidth, x + this.textW(text.substring(0, start))));
        final int x2 = Math.max(x, Math.min(x + maxWidth, x + this.textW(text.substring(0, end))));

        if (x2 > x1)
        {
            d.rect(x1, y - 1.0F, x2 - x1, this.textLineH() + 2.0F, this.tint(this.theme.accent(), 0x66));
        }
    }

    private int textIndexAt(String text, int textX, double mouseX)
    {
        final int rel = (int) Math.round(mouseX - textX);
        int best = 0;

        for (int i = 1; i <= text.length(); i++)
        {
            if (this.textW(text.substring(0, i)) <= rel)
            {
                best = i;
            }
            else
            {
                break;
            }
        }

        return best;
    }

    boolean beginTextFieldDrag(String key, double mouseX)
    {
        if (this.imeBox == null || !this.imeBox.isFocused())
        {
            return false;
        }

        final TextFieldBounds bounds = this.textFields.get(key);

        if (bounds == null)
        {
            return false;
        }

        final String text = this.imeBox.getValue() == null ? "" : this.imeBox.getValue();
        final int index = this.textIndexAt(text, bounds.x, mouseX);
        this.imeBox.setCursorPosition(Math.min(index, text.length()));
        this.imeBox.setHighlightPos(Math.min(index, text.length()));
        this.syncImeBox();
        this.imeHighlight = index;
        this.textDragKey = key;
        this.textDragAnchor = index;
        this.textSelecting = true;
        return true;
    }

    boolean handleTextFieldClick(double mouseX, double mouseY)
    {
        final String key = this.activeTextFieldKey();
        final TextFieldBounds bounds = this.activeTextFieldBounds();

        if (key == null || bounds == null)
        {
            return false;
        }

        if (mouseX < bounds.x - 2 || mouseX > bounds.x + bounds.maxWidth + 2
                || mouseY < bounds.y - 8 || mouseY > bounds.y + this.textLineH() + 6)
        {
            return false;
        }

        return this.beginTextFieldDrag(key, mouseX);
    }

    private boolean updateTextFieldDrag(double mouseX)
    {
        if (!this.textSelecting || this.textDragKey == null || this.imeBox == null || !this.imeBox.isFocused())
        {
            return false;
        }

        final TextFieldBounds bounds = this.textFields.get(this.textDragKey);

        if (bounds == null)
        {
            return false;
        }

        final String text = this.imeBox.getValue() == null ? "" : this.imeBox.getValue();
        final int index = this.textIndexAt(text, bounds.x, mouseX);
        this.imeBox.setCursorPosition(Math.min(index, text.length()));
        this.imeBox.setHighlightPos(Math.min(this.textDragAnchor, text.length()));
        this.imeHighlight = this.textDragAnchor;
        this.syncImeBox();
        return true;
    }

    private void clearTextFieldDrag()
    {
        this.textSelecting = false;
        this.textDragKey = null;
    }

    private void setImeValue(String value, int cursor)
    {
        final String text = value == null ? "" : value;
        final int safeCursor = Math.max(0, Math.min(cursor, text.length()));
        this.imeSyncing = true;

        try
        {
            this.imeBox.setValue(text);
            this.imeBox.setCursorPosition(safeCursor);
            this.imeBox.setHighlightPos(safeCursor);
            this.imeHighlight = safeCursor;
        }
        finally
        {
            this.imeSyncing = false;
        }

        this.syncImeBox();
    }

    private boolean handleTextShortcut(int keyCode)
    {
        if (!Screen.hasControlDown() || this.imeBox == null || !this.imeBox.isFocused())
        {
            return false;
        }

        final String key = this.activeTextFieldKey();

        if (key == null)
        {
            return false;
        }

        if (keyCode != 65 && keyCode != 67 && keyCode != 86 && keyCode != 88)
        {
            return false;
        }

        final String value = this.imeBox.getValue() == null ? "" : this.imeBox.getValue();
        int cursor = Math.max(0, Math.min(this.imeBox.getCursorPosition(), value.length()));
        int highlight = Math.max(0, Math.min(this.imeHighlight, value.length()));
        final int start = Math.min(cursor, highlight);
        final int end = Math.max(cursor, highlight);

        if (keyCode == 65)
        {
            this.imeBox.setCursorPosition(value.length());
            this.imeBox.setHighlightPos(0);
            this.imeHighlight = 0;
            this.syncImeBox();
            this.showNotice(this.tr("xcore.ui.notice.select_all"));
            return true;
        }

        if (keyCode == 67)
        {
            if (start == end)
            {
                this.showNotice(this.tr("xcore.ui.notice.copy_empty"));
                return true;
            }

            final String selected = value.substring(start, end);
            Minecraft.getInstance().keyboardHandler.setClipboard(selected);
            this.showNotice(this.tr("xcore.ui.notice.copied", selected));
            return true;
        }

        if (keyCode == 88)
        {
            if (start == end)
            {
                this.showNotice(this.tr("xcore.ui.notice.copy_empty"));
                return true;
            }

            final String selected = value.substring(start, end);
            Minecraft.getInstance().keyboardHandler.setClipboard(selected);
            this.setImeValue(value.substring(0, start) + value.substring(end), start);
            this.showNotice(this.tr("xcore.ui.notice.cut", selected));
            return true;
        }

        String clipboard = Minecraft.getInstance().keyboardHandler.getClipboard();

        if (clipboard == null)
        {
            clipboard = "";
        }

        clipboard = clipboard.replace('\n', ' ').replace('\r', ' ');
        final TextFieldBounds bounds = this.textFields.get(key);
        final int maxLength = bounds == null ? 0 : bounds.maxLength;
        final String before = value.substring(0, start);
        final String after = value.substring(end);
        int room = maxLength > 0 ? maxLength - before.length() - after.length() : clipboard.length();
        room = Math.max(0, room);
        final String insert = clipboard.length() > room ? clipboard.substring(0, room) : clipboard;

        if (insert.isEmpty())
        {
            this.showNotice(this.tr("xcore.ui.notice.paste_empty"));
            return true;
        }

        this.setImeValue(before + insert + after, before.length() + insert.length());
        this.showNotice(this.tr("xcore.ui.notice.pasted", insert));
        return true;
    }

    static final class ComponentRow
    {
        static final int GROUP = 0;
        static final int CATEGORY = 1;
        static final int PINNED = 2;
        static final int HIDDEN_HEADER = 3;
        static final int HIDDEN_GROUP = 4;
        final int kind;
        final ConfigGroup group;
        final String categoryId;
        int hiddenCount;
        int y;
        int h;

        private ComponentRow(int kind, ConfigGroup group, String categoryId)
        {
            this.kind = kind;
            this.group = group;
            this.categoryId = categoryId;
        }

        static ComponentRow group(ConfigGroup group, int kind)
        {
            return new ComponentRow(kind, group, null);
        }

        static ComponentRow header(int kind, String categoryId)
        {
            return new ComponentRow(kind, null, categoryId);
        }
    }

    private void updateUiMode()
    {
        final int contentW = Math.max(0, this.panelW() - (this.compactModal ? 0 : UiMetrics.SIDEBAR_W));
        this.uiMode = UiMetrics.modeFor(contentW, this.compactModal);
    }

    int componentPaneLeft()
    {
        return this.listPaneLeft() + 8;
    }

    int componentPaneRight()
    {
        return this.listPaneRight() - 8;
    }

    int componentPaneTop()
    {
        return this.panelY() + HEADER_H;
    }

    int componentPaneBottom()
    {
        return this.panelY() + this.panelH() - BOTTOM_H;
    }

    private boolean inComponentPane(double mouseX, double mouseY)
    {
        if (this.uiMode != UiMetrics.Mode.SPLIT && this.detailOpen)
        {
            return false;
        }

        return mouseX >= this.componentPaneLeft() && mouseX <= this.componentPaneRight()
                && mouseY >= this.componentPaneTop() && mouseY <= this.componentPaneBottom();
    }

    private int componentScrollbarX()
    {
        return this.componentPaneRight() - 4;
    }

    private void layoutComponentRows()
    {
        int y = this.layoutEditing ? 74 : 38;

        for (final ComponentRow row : this.componentRows)
        {
            row.y = y;
            row.h = this.componentRowH(row);
            y += row.h;
        }

        this.componentContentHeight = y + 8;
        this.clampComponentScroll();
    }

    private int componentRowH(ComponentRow row)
    {
        switch (row.kind)
        {
            case ComponentRow.CATEGORY:
            case ComponentRow.PINNED:
                return 26;
            case ComponentRow.HIDDEN_HEADER:
                return 28;
            default:
                return 50;
        }
    }

    private float maxComponentScroll()
    {
        return Math.max(0.0F, this.componentContentHeight
                - (this.componentPaneBottom() - this.componentPaneTop()));
    }

    private void clampComponentScroll()
    {
        final float max = this.maxComponentScroll();
        this.componentScrollTarget = Math.max(0.0F, Math.min(max, this.componentScrollTarget));
        this.componentScroll = Math.max(0.0F, Math.min(max, this.componentScroll));
    }

    private void componentScrollbarTo(float mouseY)
    {
        final int top = this.componentPaneTop();
        final int trackH = this.componentPaneBottom() - top;
        final int thumbH = Math.max(18, trackH * trackH / Math.max(1, this.componentContentHeight));
        final int travel = Math.max(1, trackH - thumbH);
        final int maxScroll = Math.max(1, this.componentContentHeight - trackH);
        final float at = Math.max(0.0F, Math.min(travel, mouseY - top - this.componentScrollbarGrab));
        this.componentScrollTarget = Math.max(0.0F, Math.min(maxScroll, maxScroll * at / travel));
        this.componentScroll = this.componentScrollTarget;
    }

    private void drawComponentList(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        final int left = this.componentPaneLeft();
        final int right = this.componentPaneRight();
        final int top = this.componentPaneTop();
        final int bottom = this.componentPaneBottom();
        this.clampComponentScroll();
        this.pushClip(graphics, left, top, right, bottom);

        if (this.componentRows.isEmpty())
        {
            this.drawText(graphics, this.tr("xcore.ui.empty_components"), left + 8, top + 12,
                    this.theme.textMuted(), false);
        }

        for (final ComponentRow row : this.componentRows)
        {
            final int y = (int) (top + row.y - this.componentScroll);

            if (y + row.h < top || y > bottom)
            {
                continue;
            }

            if (row.kind == ComponentRow.CATEGORY)
            {
                this.drawText(graphics, this.categoryLabel("#" + row.categoryId), left + 4, y + row.h / 2 - 4,
                        this.theme.textMuted(), false);
                continue;
            }

            if (row.kind == ComponentRow.PINNED)
            {
                this.drawText(graphics, this.tr("xcore.ui.pinned"), left + 4, y + row.h / 2 - 4,
                        this.theme.textMuted(), false);
                continue;
            }

            if (row.kind == ComponentRow.HIDDEN_HEADER)
            {
                final boolean hover = mouseX >= left && mouseX <= right && mouseY >= y && mouseY <= y + row.h;

                if (hover)
                {
                    d.rect(left, y, right - left, row.h, tint(this.theme.surfaceRaised(), 0x88));
                }

                final int cy = y + row.h / 2;

                if (this.hiddenComponentsExpanded)
                {
                    this.chevronDown(d, left + 7.0F, cy, this.theme.textMuted());
                }
                else
                {
                    this.chevronRight(d, left + 7.0F, cy, this.theme.textMuted());
                }

                this.drawText(graphics, this.tr("xcore.ui.hidden_components", row.hiddenCount), left + 16,
                        cy - 4, this.theme.textMuted(), false);
                continue;
            }

            this.drawComponentRow(graphics, d, row, y, left, right, mouseX, mouseY);
        }

        if (this.componentDragActive && this.componentDropY >= 0)
        {
            d.rect(left, this.componentDropY - 1.0F, right - left, 2.0F, this.theme.accent());
        }

        this.popClip(graphics);

        if (this.componentContentHeight > bottom - top)
        {
            final int x = this.componentScrollbarX();
            final int trackH = bottom - top;
            final int thumbH = Math.max(18, trackH * trackH / this.componentContentHeight);
            final int maxScroll = Math.max(1, this.componentContentHeight - trackH);
            final int thumbY = top + (int) ((trackH - thumbH) * this.componentScroll / maxScroll);
            d.roundedRect(x, top, SCROLLBAR_W, trackH, 2.0F, tint(this.theme.surfaceRaised(), 0x88));
            d.roundedRect(x, thumbY, SCROLLBAR_W, thumbH, 2.0F, this.theme.textMuted());
        }
    }

    private void drawComponentRow(GuiGraphics graphics, GuiDraw2D d, ComponentRow row, int y, int left, int right,
            int mouseX, int mouseY)
    {
        final ConfigGroup group = row.group;
        final int h = row.h;
        final boolean hidden = row.kind == ComponentRow.HIDDEN_GROUP;
        final String componentId = "group:" + group.id();
        final boolean feature = group.feature();
        final boolean enabled = !feature || this.store.get(group.enabledId()).asBoolean();
        final boolean selected = componentId.equals(this.selectedComponentId) && !hidden;
        final boolean dragging = this.componentDragActive && group.id().equals(this.componentDragId);
        final boolean hover = !this.popupOpen() && mouseX >= left && mouseX <= right
                && mouseY >= y && mouseY <= y + h;
        final int cy = y + h / 2;

        if (selected)
        {
            d.rect(left, y + 2.0F, right - left, h - 4.0F, this.theme.accentSoft());
            d.rect(left, y + 2.0F, 2.0F, h - 4.0F, this.theme.accent());
        }
        else if (hover || dragging)
        {
            d.rect(left, y + 2.0F, right - left, h - 4.0F,
                    tint(this.theme.surfaceRaised(), dragging ? 0xEE : 0x99));
        }

        int nameX = left + (this.layoutEditing ? 22 : 8);

        if (this.layoutEditing && !hidden)
        {
            final int hx = left + 6;

            for (int i = 0; i < 3; i++)
            {
                d.rect(hx, cy - 6 + i * 4.0F, 8.0F, 2.0F, this.theme.textMuted());
            }
        }

        d.circle(nameX + 3.0F, y + h / 2 - 5.0F, 2.4F,
                hidden || (feature && !enabled) ? this.theme.textMuted() : this.theme.accent());

        final int controlsW = this.layoutEditing ? (hidden ? 0 : 66)
                : (feature ? this.compFeatureControlsW(group) : 0);
        final int nameMax = Math.max(24, right - 8 - controlsW - nameX - 10);
        this.drawText(graphics, this.trimTo(this.groupLabelOf(group), nameMax), nameX + 10, y + h / 2 - 11,
                hidden || (feature && !enabled) ? this.theme.textMuted() : this.theme.text(), false);

        final String summary;

        if (hidden)
        {
            summary = this.tr("xcore.ui.hidden_restore_hint");
        }
        else
        {
            summary = this.tr("xcore.ui.summary_modified", this.schema.optionsOf(group.id()).size(),
                    this.countModified(group));
        }

        this.drawText(graphics, this.trimTo(summary, nameMax), nameX + 10, y + h / 2 + 1,
                this.theme.textMuted(), false);

        if (this.layoutEditing && !hidden)
        {
            final int spanX = right - 54;
            final int pinX = right - 36;
            final int hideX = right - 18;
            final int span = this.componentSpan(group);
            this.box(d, spanX, cy - 8.0F, 14.0F, 16.0F, 4.0F,
                    span >= 2 ? this.theme.accentSoft() : this.theme.surfaceRaised(), this.theme.divider());
            this.drawText(graphics, span >= 2 ? "2" : "1", spanX + 5, cy - 4, this.theme.text(), false);
            final boolean pinned = this.componentPinned(group);
            this.box(d, pinX, cy - 8.0F, 14.0F, 16.0F, 4.0F, pinned ? this.theme.accentSoft() : this.theme.surfaceRaised(),
                    this.theme.divider());
            this.drawText(graphics, "P", pinX + 5, cy - 4, pinned ? this.theme.accent() : this.theme.textMuted(), false);
            this.box(d, hideX, cy - 8.0F, 14.0F, 16.0F, 4.0F, this.theme.surfaceRaised(), this.theme.divider());
            this.drawText(graphics, "H", hideX + 5, cy - 4, this.theme.textMuted(), false);
        }
        else if (feature && !hidden && !this.layoutEditing)
        {
            final int toggleX = right - 34;
            final float anim = this.toggleShown(group.enabledId(), enabled);
            d.roundedRect(toggleX, cy - 7.0F, 28.0F, 14.0F, 7.0F,
                    mixColor(this.theme.surfaceRaised(), enabled ? this.theme.accent() : this.theme.textMuted(), anim));
            d.circle(toggleX + 7.0F + 14.0F * anim, cy, 4.4F, 0xFFFFFFFF);
            final String bind = this.store.get(group.keybindId()).asString();

            if (!bind.isEmpty())
            {
                final String bindText = this.trimTo(bind, 64);
                final int bw = Math.min(70, this.textW(bindText) + 10);
                this.box(d, toggleX - 6 - bw, cy - 8.0F, bw, 16.0F, 4.0F, this.theme.surfaceRaised(), this.theme.divider());
                this.drawText(graphics, bindText, toggleX - 6 - bw + 5, cy - 4, this.theme.textMuted(), false);
            }
        }
    }

    private int compFeatureControlsW(ConfigGroup group)
    {
        final String bind = this.store.get(group.keybindId()).asString();
        return 34 + (bind.isEmpty() ? 0 : Math.min(70, this.textW(bind) + 10) + 6);
    }

    private int countModified(ConfigGroup group)
    {
        int modified = 0;

        for (final OptionSpec spec : this.schema.optionsOf(group.id()))
        {
            if (this.store.isModified(spec.id()))
            {
                modified++;
            }
        }

        return modified;
    }

    private int modifiedCount()
    {
        int modified = 0;

        for (final ConfigGroup group : this.schema.groups())
        {
            modified += this.countModified(group);
        }

        return modified;
    }

    int componentSpan(ConfigGroup group)
    {
        final LayoutStore ls = this.layoutStore();
        final ComponentPlacement placement = ls == null ? null : ls.resolved().placementOf("group:" + group.id());
        return placement == null ? 1 : placement.span();
    }

    int componentMaxSpan(ConfigGroup group)
    {
        final LayoutStore ls = this.layoutStore();
        final ComponentSpec spec = ls == null ? null : ls.resolved().specOf("group:" + group.id());
        return spec == null ? 2 : Math.max(1, spec.maxSpan());
    }

    boolean componentPinned(ConfigGroup group)
    {
        final LayoutStore ls = this.layoutStore();
        final ComponentPlacement placement = ls == null ? null : ls.resolved().placementOf("group:" + group.id());
        return placement != null && placement.pinned();
    }

    private void toggleComponentPin(ConfigGroup group)
    {
        final LayoutStore ls = this.layoutStore();

        if (ls == null)
        {
            return;
        }

        final String id = "group:" + group.id();
        final boolean pinned = this.componentPinned(group);

        if (!pinned)
        {
            int count = 0;

            for (final ComponentSpec spec : ls.resolved().pinned())
            {
                if (!spec.id().equals(id))
                {
                    count++;
                }
            }

            if (count >= 3)
            {
                this.showNotice(this.tr("xcore.ui.pin_limit"));
                return;
            }
        }

        ls.setPinned(id, !pinned);
    }

    private List<ConfigGroup> visibleComponentOrder()
    {
        final List<ConfigGroup> out = new ArrayList<ConfigGroup>();

        for (final ComponentRow row : this.componentRows)
        {
            if (row.kind == ComponentRow.GROUP && row.group != null)
            {
                out.add(row.group);
            }
        }

        return out;
    }

    void selectComponent(ConfigGroup group)
    {
        if (group == null)
        {
            return;
        }

        final String id = "group:" + group.id();

        if (!id.equals(this.selectedComponentId))
        {
            if (this.selectedComponentId != null)
            {
                this.detailScrollByComponent.put(this.selectedComponentId, Float.valueOf(this.scrollTarget));
            }

            this.selectedComponentId = id;
            final Float saved = this.detailScrollByComponent.get(id);
            this.scroll = saved == null ? 0.0F : saved.floatValue();
            this.scrollTarget = this.scroll;
            this.pageOldRows.clear();
            this.pageT = 1.0F;
            this.rebuild();
        }

        if (this.uiMode != UiMetrics.Mode.SPLIT)
        {
            this.detailOpen = true;
        }

        this.saveSelectionState();
    }

    private void selectAdjacentComponent(int direction)
    {
        final List<ConfigGroup> order = this.visibleComponentOrder();

        if (order.isEmpty())
        {
            return;
        }

        final ConfigGroup current = this.selectedComponentGroup();
        int index = current == null ? -1 : order.indexOf(current);
        index = Math.max(0, Math.min(order.size() - 1, index + (index < 0 ? 0 : direction)));
        this.selectComponent(order.get(index));
    }

    private void moveSelectedComponent(int direction)
    {
        final ConfigGroup current = this.selectedComponentGroup();
        final LayoutStore ls = this.layoutStore();

        if (current == null || ls == null)
        {
            return;
        }

        final List<ConfigGroup> order = this.visibleComponentOrder();
        final int index = order.indexOf(current);
        final int target = index + direction;

        if (index < 0 || target < 0 || target >= order.size())
        {
            return;
        }

        final String beforeId = direction < 0 ? "group:" + order.get(target).id()
                : (target + 1 < order.size() ? "group:" + order.get(target + 1).id() : null);
        ls.move("group:" + current.id(), beforeId);
    }

    private void toggleSelectedPin()
    {
        final ConfigGroup current = this.selectedComponentGroup();

        if (current != null)
        {
            this.toggleComponentPin(current);
        }
    }

    private void hideSelectedComponent()
    {
        final ConfigGroup current = this.selectedComponentGroup();
        final LayoutStore ls = this.layoutStore();

        if (current == null || ls == null)
        {
            return;
        }

        ls.setVisible("group:" + current.id(), false);
        this.selectedComponentId = null;
    }

    private void saveSelectionState()
    {
        if (this.store == null)
        {
            return;
        }

        if (this.selectedComponentId != null)
        {
            this.detailScrollByComponent.put(this.selectedComponentId, Float.valueOf(this.scrollTarget));
        }

        ConfigUiState.saveSelection(this.store, this.selectedComponentId == null ? "" : this.selectedComponentId,
                this.detailScrollByComponent);
    }

    private void onComponentLayoutChanged()
    {
        if (this.closing)
        {
            return;
        }

        this.rebuild();
    }

    private void attachLayoutListener()
    {
        final LayoutStore ls = this.layoutStore();

        if (ls != null && this.layoutListener == null)
        {
            this.layoutListener = this::onComponentLayoutChanged;
            ls.addListener(this.layoutListener);
        }
    }

    private void detachLayoutListener()
    {
        final LayoutStore ls = this.layoutStore();

        if (ls != null && this.layoutListener != null)
        {
            ls.removeListener(this.layoutListener);
        }

        this.layoutListener = null;
    }

    private int componentDropIndexAt(double mouseY)
    {
        final int top = this.componentPaneTop();
        int index = 0;
        int lineY = -1;

        for (final ComponentRow row : this.componentRows)
        {
            if (row.kind != ComponentRow.GROUP)
            {
                continue;
            }

            final int y = (int) (top + row.y - this.componentScroll);

            if (mouseY >= y + row.h / 2.0D)
            {
                index++;
                lineY = y + row.h;
            }
            else if (lineY < 0)
            {
                lineY = y;
            }
        }

        this.componentDropY = Math.max(top, lineY);
        return index;
    }

    private void finishComponentDrag()
    {
        final String moved = this.componentDragId;
        final boolean active = this.componentDragActive;
        final int drop = this.componentDropIndex;
        this.componentDragId = null;
        this.componentDragActive = false;
        this.componentDropIndex = -1;
        this.componentDropY = -1;
        final LayoutStore ls = this.layoutStore();

        if (!active || moved == null || ls == null)
        {
            return;
        }

        final List<ConfigGroup> order = this.visibleComponentOrder();
        final List<String> rest = new ArrayList<String>();
        int from = -1;

        for (int i = 0; i < order.size(); i++)
        {
            if (order.get(i).id().equals(moved))
            {
                from = i;
            }
            else
            {
                rest.add(order.get(i).id());
            }
        }

        if (from < 0)
        {
            return;
        }

        int insert = Math.max(0, Math.min(order.size(), drop));

        if (from < insert)
        {
            insert--;
        }

        insert = Math.max(0, Math.min(rest.size(), insert));
        final String beforeId = insert < rest.size() ? "group:" + rest.get(insert) : null;
        final String movedId = "group:" + moved;

        if (beforeId == null ? this.isLastComponent(movedId) : beforeId.equals(this.nextComponentId(movedId)))
        {
            return;
        }

        ls.move(movedId, beforeId);
    }

    private boolean isLastComponent(String componentId)
    {
        final List<ConfigGroup> order = this.visibleComponentOrder();
        return !order.isEmpty() && ("group:" + order.get(order.size() - 1).id()).equals(componentId);
    }

    private String nextComponentId(String componentId)
    {
        final List<ConfigGroup> order = this.visibleComponentOrder();

        for (int i = 0; i + 1 < order.size(); i++)
        {
            if (("group:" + order.get(i).id()).equals(componentId))
            {
                return "group:" + order.get(i + 1).id();
            }
        }

        return null;
    }

    private boolean componentClick(double mouseX, double mouseY, int button)
    {
        if (!this.inComponentPane(mouseX, mouseY))
        {
            return false;
        }

        final int left = this.componentPaneLeft();
        final int right = this.componentPaneRight();
        final int top = this.componentPaneTop();

        if (this.componentContentHeight > this.componentPaneBottom() - top)
        {
            final int sbX = this.componentScrollbarX();

            if (mouseX >= sbX - 4 && mouseX <= sbX + SCROLLBAR_W + 4
                    && mouseY >= top && mouseY <= this.componentPaneBottom())
            {
                final int trackH = this.componentPaneBottom() - top;
                final int thumbH = Math.max(18, trackH * trackH / Math.max(1, this.componentContentHeight));
                final int maxScroll = Math.max(1, this.componentContentHeight - trackH);
                final int thumbY = top + (int) ((trackH - thumbH) * this.componentScroll / maxScroll);
                final boolean onThumb = mouseY >= thumbY && mouseY <= thumbY + thumbH;
                this.componentScrollbarGrab = onThumb ? (float) mouseY - thumbY : thumbH / 2.0F;
                this.componentScrollbarDrag = true;

                if (!onThumb)
                {
                    this.componentScrollbarTo((float) mouseY);
                }

                return true;
            }
        }

        ComponentRow hit = null;
        int hitY = 0;

        for (final ComponentRow row : this.componentRows)
        {
            final int y = (int) (top + row.y - this.componentScroll);

            if (mouseY >= y && mouseY <= y + row.h)
            {
                hit = row;
                hitY = y;
                break;
            }
        }

        if (hit == null)
        {
            if (button == 0)
            {
                this.componentContentDrag = true;
                this.componentContentDragFromY = (float) mouseY;
                this.componentContentDragFromScroll = this.componentScroll;
                this.componentScrollTarget = this.componentScroll;
            }

            return true;
        }

        if (hit.kind == ComponentRow.CATEGORY || hit.kind == ComponentRow.PINNED)
        {
            return true;
        }

        if (hit.kind == ComponentRow.HIDDEN_HEADER)
        {
            if (button == 0)
            {
                this.hiddenComponentsExpanded = !this.hiddenComponentsExpanded;
                this.rebuild();
            }

            return true;
        }

        final ConfigGroup group = hit.group;

        if (hit.kind == ComponentRow.HIDDEN_GROUP)
        {
            if (button == 0 && this.layoutStore() != null)
            {
                this.layoutStore().setVisible("group:" + group.id(), true);
                this.selectComponent(group);
            }

            return true;
        }

        if (button != 0)
        {
            return true;
        }

        if (this.layoutEditing)
        {
            if (mouseX >= left && mouseX <= left + 20)
            {
                this.componentDragId = group.id();
                this.componentDragStartY = (float) mouseY;
                this.componentDragStartX = mouseX;
                this.componentDragActive = false;
                this.componentDropIndex = -1;
                this.componentDropY = -1;
                return true;
            }

            if (mouseX >= right - 58 && mouseX <= right - 38)
            {
                final LayoutStore ls = this.layoutStore();

                if (ls != null)
                {
                    final int max = this.componentMaxSpan(group);
                    final int span = this.componentSpan(group);
                    ls.setSpan("group:" + group.id(), span >= max ? 1 : span + 1);
                }

                return true;
            }

            if (mouseX >= right - 40 && mouseX <= right - 22)
            {
                this.toggleComponentPin(group);
                return true;
            }

            if (mouseX >= right - 22 && mouseX <= right - 4)
            {
                final LayoutStore ls = this.layoutStore();

                if (ls != null)
                {
                    ls.setVisible("group:" + group.id(), false);

                    if (("group:" + group.id()).equals(this.selectedComponentId))
                    {
                        this.selectedComponentId = null;
                    }
                }

                return true;
            }

            this.selectComponent(group);
            return true;
        }

        if (group.feature())
        {
            final int toggleX = right - 34;
            final int cy = hitY + hit.h / 2;

            if (mouseX >= toggleX && mouseX <= toggleX + 28 && mouseY >= cy - 10 && mouseY <= cy + 10)
            {
                this.setBooleanOption(group.enabledId(), !this.store.get(group.enabledId()).asBoolean(),
                        this.groupLabelOf(group));
                return true;
            }
        }

        this.selectComponent(group);
        return true;
    }

    private void drawContentArea(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        switch (this.uiMode)
        {
            case SPLIT:
                this.drawComponentList(graphics, d, mouseX, mouseY);
                this.content(graphics, d, mouseX, mouseY);
                break;
            case DRAWER:
                this.drawComponentList(graphics, d, mouseX, mouseY);

                if (this.detailOpen)
                {
                    this.drawDetailSurface(graphics, d);
                    this.content(graphics, d, mouseX, mouseY);
                }

                break;
            default:
                if (this.detailOpen)
                {
                    this.content(graphics, d, mouseX, mouseY);
                }
                else
                {
                    this.drawComponentList(graphics, d, mouseX, mouseY);
                }

                break;
        }
    }

    private void drawDetailSurface(GuiGraphics graphics, GuiDraw2D d)
    {
        final int x = this.detailPaneLeft() - 4;
        final int y = HEADER_H;
        final int w = this.panelW() - x - 4;
        final int h = this.panelH() - HEADER_H - BOTTOM_H;
        d.rect(x - 4.0F, y, 1.0F, h, this.theme.divider());
        d.rect(x, y, w, h, tint(this.theme.surface(), 0xF2));
    }

    private boolean contentShowsDetail()
    {
        return this.uiMode == UiMetrics.Mode.SPLIT || this.detailOpen;
    }

    private void detailHeader(GuiGraphics graphics, GuiDraw2D d, Row row, int y, int left, int right,
            int mouseX, int mouseY)
    {
        if (this.layoutEditing)
        {
            this.layoutInspector(graphics, d, row, y, left, right, mouseX, mouseY);
            return;
        }

        if (row.group.feature())
        {
            this.featureHeader(graphics, d, row, y, left, right, mouseX, mouseY);
            return;
        }

        final int hh = row.h;
        final String title = this.groupLabelOf(row.group);
        final int titleY = y + 8;
        final String badge = this.tr("xcore.ui.badge_section");
        final int bw = this.textW(badge) + 12;
        this.drawText(graphics, this.trimTo(title, right - left - bw - 16), left + 2, titleY, this.theme.text(), false);
        this.box(d, right - bw, titleY - 3.0F, bw, 16.0F, 4.0F, this.theme.surfaceRaised(), this.theme.divider());
        this.drawText(graphics, badge, right - bw + 6, titleY + 1, this.theme.textMuted(), false);
        this.drawText(graphics, this.trimTo(this.tr("xcore.ui.detail_footer_hint"), right - left - 8), left + 2,
                titleY + 14, this.theme.textMuted(), false);
        final int aw = this.actionW();
        final int resetX = right - aw;
        final int btnY = y + hh - ACTION_H - 4;
        final boolean hover = mouseX >= resetX && mouseX <= resetX + aw && mouseY >= btnY && mouseY <= btnY + ACTION_H;
        this.actionButton(graphics, d, resetX, btnY, this.tr("xcore.ui.reset_group"), true, hover);
        this.drawHoldProgress(d, resetX, btnY, aw, ACTION_H, "group_reset:" + row.group.id());
        d.rect(left, y + hh - 1.0F, right - left, 1.0F, this.theme.divider());
    }

    private void layoutInspector(GuiGraphics graphics, GuiDraw2D d, Row row, int y, int left, int right,
            int mouseX, int mouseY)
    {
        final ConfigGroup group = row.group;
        final List<ConfigGroup> order = this.visibleComponentOrder();
        final int position = order.indexOf(group) + 1;
        final int span = this.componentSpan(group);
        final boolean pinned = this.componentPinned(group);
        final String info = this.tr("xcore.ui.inspector_info", this.groupLabelOf(group), position,
                this.tr(span >= 2 ? "xcore.ui.span_wide" : "xcore.ui.span_narrow"),
                this.tr(pinned ? "xcore.ui.yes" : "xcore.ui.no"));
        this.drawText(graphics, this.trimTo(info, right - left - 8), left + 2, y + 6, this.theme.text(), false);
        final int aw = this.actionW();
        final int resetX = left + 2;
        final int resetAllX = resetX + aw + 8;
        final int by = y + row.h - ACTION_H - 4;
        final boolean h1 = mouseX >= resetX && mouseX <= resetX + aw && mouseY >= by && mouseY <= by + ACTION_H;
        final boolean h2 = mouseX >= resetAllX && mouseX <= resetAllX + aw && mouseY >= by && mouseY <= by + ACTION_H;
        this.actionButton(graphics, d, resetX, by, this.tr("xcore.ui.inspector_reset"), true, h1);
        this.actionButton(graphics, d, resetAllX, by, this.tr("xcore.ui.reset_all"), true, h2);
        this.drawHoldProgress(d, resetX, by, aw, ACTION_H, "layout_reset:group:" + group.id());
        this.drawHoldProgress(d, resetAllX, by, aw, ACTION_H, "layout_reset_all");
        d.rect(left, y + row.h - 1.0F, right - left, 1.0F, this.theme.divider());
    }

    private void beginHold(String key)
    {
        this.holdButtonId = key;
        this.holdTriggered = false;
        this.holdToConfirm.press(System.currentTimeMillis());
    }

    private float holdProgress(String key)
    {
        return key.equals(this.holdButtonId) ? this.holdToConfirm.progress(System.currentTimeMillis()) : 0.0F;
    }

    private void drawHoldProgress(GuiDraw2D d, float x, float y, float w, float h, String key)
    {
        final float p = this.holdProgress(key);

        if (p > 0.0F)
        {
            d.rect(x, y + h - 2.0F, w * Math.max(0.0F, Math.min(1.0F, p)), 2.0F, this.theme.dangerMuted());
        }
    }

    private void updateHold()
    {
        if (this.holdButtonId == null || this.holdTriggered)
        {
            return;
        }

        if (this.holdToConfirm.reached(System.currentTimeMillis()))
        {
            this.holdTriggered = true;
            final String key = this.holdButtonId;
            this.holdButtonId = null;
            this.completeHold(key);
        }
    }

    private void completeHold(String key)
    {
        if ("reset_all".equals(key))
        {
            this.resetAll();
        }
        else if (key.startsWith("group_reset:"))
        {
            final ConfigGroup group = this.schema.findGroup(key.substring(12));

            if (group != null)
            {
                this.resetGroup(group);
            }
        }
        else if ("layout_reset_all".equals(key))
        {
            final LayoutStore ls = this.layoutStore();

            if (ls != null)
            {
                ls.resetAll();
            }

            this.resetAll();
        }
        else if (key.startsWith("layout_reset:"))
        {
            final LayoutStore ls = this.layoutStore();

            if (ls != null)
            {
                ls.reset(key.substring(13));
            }
        }
    }

    LayoutStore layoutStore()
    {
        if (!this.componentLayoutLoaded)
        {
            this.componentLayoutLoaded = true;
            final Path ui = ConfigUiState.uiFileForTest(this.store);

            if (ui != null && this.schema != null)
            {
                final Path file = ui.resolveSibling("layout").resolve(this.schema.ownerId() + ".json");
                this.componentLayout = Layouts.of(file, this.schema);
            }
        }

        return this.componentLayout;
    }

    private List<ConfigGroup> orderedGroups()
    {
        final LayoutStore ls = this.layoutStore();

        if (ls == null)
        {
            return this.schema.groups();
        }

        final List<ConfigGroup> out = new ArrayList<ConfigGroup>();
        final ResolvedLayout resolved = ls.resolved();

        for (final ComponentSpec spec : resolved.components(LayoutRegion.LIST))
        {
            final String id = spec.id();

            if (id.startsWith("group:"))
            {
                final ConfigGroup group = this.schema.findGroup(id.substring(6));

                if (group != null && out.indexOf(group) < 0)
                {
                    out.add(group);
                }
            }
        }

        return out;
    }

    void rebuild()
    {
        this.rows.clear();
        this.optionCount = 0;
        this.componentRows.clear();
        this.updateUiMode();

        if (this.schema == null)
        {
            this.layout();
            return;
        }

        if (this.selectedGroup != null && !this.selectedGroup.startsWith("#"))
        {
            final ConfigGroup focus = this.schema.findGroup(this.selectedGroup);

            if (focus != null)
            {
                this.selectedComponentId = "group:" + focus.id();
            }

            this.selectedGroup = null;
        }

        if (this.selectedGroup != null && !this.categoryKeys().contains(this.selectedGroup))
        {
            this.selectedGroup = null;
        }

        this.buildComponentRows();
        ConfigGroup selected = this.selectedComponentGroup();

        if (selected == null)
        {
            final String first = this.firstVisibleComponent();

            if (first != null)
            {
                this.selectedComponentId = first;
            }

            selected = this.selectedComponentGroup();
        }

        if (selected != null)
        {
            final Row headerRow = new Row(selected, null, true);
            headerRow.detailHeader = true;
            this.rows.add(headerRow);

            for (final OptionSpec spec : this.visibleOptions(selected.id()))
            {
                if (this.isFeatureControl(selected, spec.id()))
                {
                    continue;
                }

                this.rows.add(new Row(selected, spec, false));
                this.optionCount++;
            }
        }

        this.layout();
        this.layoutComponentRows();
        this.fitCompactSize();
    }

    private void buildComponentRows()
    {
        final LayoutStore ls = this.layoutStore();
        final List<ConfigGroup> ordered = new ArrayList<ConfigGroup>();

        if (ls == null)
        {
            ordered.addAll(this.schema.groups());
        }
        else
        {
            for (final ComponentSpec spec : ls.resolved().components(LayoutRegion.LIST))
            {
                if (spec.id().startsWith("group:"))
                {
                    final ConfigGroup group = this.schema.findGroup(spec.id().substring(6));

                    if (group != null && !ordered.contains(group))
                    {
                        ordered.add(group);
                    }
                }
            }
        }

        final boolean searching = this.isSearching();
        final List<ConfigGroup> visible = new ArrayList<ConfigGroup>();

        for (final ConfigGroup group : ordered)
        {
            if (group.debugOnly() && !this.showDebug)
            {
                continue;
            }

            if (this.selectedGroup != null && this.selectedGroup.startsWith("#")
                    && !this.selectedGroup.substring(1).equals(group.categoryId()))
            {
                continue;
            }

            if (searching && !this.componentMatchesSearch(group))
            {
                continue;
            }

            visible.add(group);
        }

        final Set<ConfigGroup> pinnedSet = new HashSet<ConfigGroup>();
        final List<ConfigGroup> pinned = new ArrayList<ConfigGroup>();

        if (ls != null && this.selectedGroup == null && !searching)
        {
            for (final ComponentSpec spec : ls.resolved().pinned())
            {
                if (spec.id().startsWith("group:"))
                {
                    final ConfigGroup group = this.schema.findGroup(spec.id().substring(6));

                    if (group != null && visible.contains(group) && !pinnedSet.contains(group))
                    {
                        pinned.add(group);
                        pinnedSet.add(group);
                    }
                }
            }
        }

        if (!pinned.isEmpty())
        {
            this.componentRows.add(ComponentRow.header(ComponentRow.PINNED, null));

            for (final ConfigGroup group : pinned)
            {
                this.componentRows.add(ComponentRow.group(group, ComponentRow.GROUP));
            }
        }

        if (this.selectedGroup == null && !searching)
        {
            final Map<String, List<ConfigGroup>> buckets = new LinkedHashMap<String, List<ConfigGroup>>();
            final List<ConfigGroup> uncategorized = new ArrayList<ConfigGroup>();

            for (final ConfigGroup group : visible)
            {
                if (pinnedSet.contains(group))
                {
                    continue;
                }

                if (group.categoryId() == null)
                {
                    uncategorized.add(group);
                }
                else
                {
                    buckets.computeIfAbsent(group.categoryId(), k -> new ArrayList<ConfigGroup>()).add(group);
                }
            }

            for (final Map.Entry<String, List<ConfigGroup>> entry : buckets.entrySet())
            {
                this.componentRows.add(ComponentRow.header(ComponentRow.CATEGORY, entry.getKey()));

                for (final ConfigGroup group : entry.getValue())
                {
                    this.componentRows.add(ComponentRow.group(group, ComponentRow.GROUP));
                }
            }

            for (final ConfigGroup group : uncategorized)
            {
                this.componentRows.add(ComponentRow.group(group, ComponentRow.GROUP));
            }
        }
        else
        {
            for (final ConfigGroup group : visible)
            {
                if (!pinnedSet.contains(group))
                {
                    this.componentRows.add(ComponentRow.group(group, ComponentRow.GROUP));
                }
            }
        }

        final List<ConfigGroup> hidden = new ArrayList<ConfigGroup>();

        if (ls != null)
        {
            for (final ComponentPlacement placement : ls.resolved().placements().values())
            {
                if (placement.region() != LayoutRegion.HIDDEN || !placement.id().startsWith("group:"))
                {
                    continue;
                }

                final ConfigGroup group = this.schema.findGroup(placement.id().substring(6));

                if (group == null || (group.debugOnly() && !this.showDebug))
                {
                    continue;
                }

                if (this.selectedGroup != null && this.selectedGroup.startsWith("#")
                        && !this.selectedGroup.substring(1).equals(group.categoryId()))
                {
                    continue;
                }

                hidden.add(group);
            }
        }

        if (!hidden.isEmpty())
        {
            final ComponentRow header = ComponentRow.header(ComponentRow.HIDDEN_HEADER, null);
            header.hiddenCount = hidden.size();
            this.componentRows.add(header);

            if (this.hiddenComponentsExpanded)
            {
                for (final ConfigGroup group : hidden)
                {
                    this.componentRows.add(ComponentRow.group(group, ComponentRow.HIDDEN_GROUP));
                }
            }
        }
    }

    private boolean componentMatchesSearch(ConfigGroup group)
    {
        final String needle = this.search.toLowerCase().trim();

        if (needle.isEmpty())
        {
            return true;
        }

        return SearchText.matchesAny(needle, group.id(), group.labelKey() == null ? "" : this.tr(group.labelKey()))
                || !this.visibleOptions(group.id()).isEmpty();
    }

    private ConfigGroup selectedComponentGroup()
    {
        final String id = this.selectedComponentId;

        if (id == null || !id.startsWith("group:"))
        {
            return null;
        }

        final ConfigGroup group = this.schema.findGroup(id.substring(6));

        if (group == null || (group.debugOnly() && !this.showDebug))
        {
            return null;
        }

        for (final ComponentRow row : this.componentRows)
        {
            if (row.kind == ComponentRow.GROUP && row.group == group)
            {
                return group;
            }
        }

        return null;
    }

    private String firstVisibleComponent()
    {
        for (final ComponentRow row : this.componentRows)
        {
            if (row.kind == ComponentRow.GROUP && row.group != null)
            {
                return "group:" + row.group.id();
            }
        }

        return null;
    }

    private void rebuildAllCategories()
    {
        final boolean searching = this.isSearching();
        final Map<String, List<ConfigGroup>> categories = new LinkedHashMap<String, List<ConfigGroup>>();
        final List<ConfigGroup> uncategorized = new ArrayList<ConfigGroup>();

        for (final ConfigGroup group : this.orderedGroups())
        {
            if (group.debugOnly() && !this.showDebug)
            {
                continue;
            }

            if (group.categoryId() == null)
            {
                uncategorized.add(group);
                continue;
            }

            List<ConfigGroup> bucket = categories.get(group.categoryId());

            if (bucket == null)
            {
                bucket = new ArrayList<ConfigGroup>();
                categories.put(group.categoryId(), bucket);
            }

            bucket.add(group);
        }

        for (final Map.Entry<String, List<ConfigGroup>> entry : categories.entrySet())
        {
            boolean any = false;

            for (final ConfigGroup group : entry.getValue())
            {
                if (this.groupHasRows(group))
                {
                    any = true;
                    break;
                }
            }

            if (!any)
            {
                continue;
            }

            final String categoryId = entry.getKey();
            final String categoryLabel = this.categoryLabel("#" + categoryId);
            final List<ConfigGroup> visible = new ArrayList<ConfigGroup>();

            for (final ConfigGroup group : entry.getValue())
            {
                if (this.groupHasRows(group))
                {
                    visible.add(group);
                }
            }

            final boolean singleSame = visible.size() == 1
                    && categoryLabel.equals(this.groupLabelOf(visible.get(0)));

            if (!singleSame)
            {
                this.rows.add(new Row(categoryId));
            }

            if (singleSame || searching || !this.collapsed.contains(categoryCollapsedKey(categoryId)))
            {
                for (final ConfigGroup group : visible)
                {
                    final boolean suppress = !singleSame && categoryLabel.equals(this.groupLabelOf(group));
                    this.addGroupRows(group, suppress);
                }
            }
        }

        for (final ConfigGroup group : uncategorized)
        {
            if (!this.groupHasRows(group))
            {
                continue;
            }

            this.addGroupRows(group);
        }
    }

    private boolean groupHasRows(ConfigGroup group)
    {
        return group.feature() || !this.visibleOptions(group.id()).isEmpty();
    }

    private void addGroupRows(ConfigGroup group)
    {
        this.addGroupRows(group, false);
    }

    private void addGroupRows(ConfigGroup group, boolean suppressHeader)
    {
        final List<OptionSpec> options = this.visibleOptions(group.id());

        if (options.isEmpty() && !group.feature())
        {
            return;
        }

        final Row headerRow = new Row(group, null, true);
        headerRow.suppressHeader = suppressHeader;
        this.rows.add(headerRow);

        final boolean open = suppressHeader || !this.isCollapsibleGroup(group.id())
                || !this.collapsed.contains(group.id());

        for (final OptionSpec spec : options)
        {
            if (this.isFeatureControl(group, spec.id()))
            {
                continue;
            }

            this.rows.add(new Row(group, spec, false));

            if (open)
            {
                this.optionCount++;
            }
        }
    }

    void layout()
    {
        this.updateUiMode();
        this.computeColumnWidths();
        int y = 4;
        String previousGroup = null;

        for (int i = 0; i < this.rows.size(); i++)
        {
            final Row header = this.rows.get(i);

            if (!header.header)
            {
                continue;
            }

            if (header.categoryHeader)
            {
                if (previousGroup != null)
                {
                    y += Math.round(this.h(6) * this.animOf(previousGroup));
                }

                header.y = y;
                header.h = this.h(CATEGORY_H);
                header.fullH = header.h;
                header.clipTop = y;
                header.clipBottom = y + header.h;
                y += header.h;
                previousGroup = null;
                continue;
            }

            final boolean collapsible = !header.suppressHeader && !header.detailHeader
                    && this.isCollapsibleGroup(header.group.id());

            if (previousGroup != null && collapsible)
            {
                y += Math.round(this.h(6) * this.animOf(previousGroup));
            }

            header.y = y;
            header.h = header.suppressHeader ? 0
                    : header.detailHeader
                            ? (this.layoutEditing ? 470 : (header.group.feature() ? 112 : 84))
                    : (header.group.feature() ? this.h(FEATURE_H)
                    : (header.group.section() ? this.h(GROUP_H) : 0));
            header.fullH = header.h;
            header.clipTop = y;
            header.clipBottom = y + header.h;
            y += header.h;

            final String groupId = header.group.id();
            final int fullContent = this.fullGroupContent(i);
            final int viewport = collapsible
                    ? Math.max(0, Math.round(fullContent * this.animOf(groupId))) : fullContent;
            final int shift = fullContent - viewport;
            final int groupTop = y;
            int offset = 0;

            for (int j = i + 1; j < this.rows.size(); j++)
            {
                final Row child = this.rows.get(j);

                if (child.header)
                {
                    break;
                }

                child.fullH = this.baseHeight(child.spec) + this.extraHeight(child.spec);
                child.y = groupTop + offset - shift;
                child.h = child.fullH;
                child.clipTop = groupTop;
                child.clipBottom = groupTop + viewport;
                offset += child.fullH;
            }

            y = groupTop + viewport;
            previousGroup = groupId;
        }

        this.contentHeight = y + 8;
        this.clampScroll();
    }

    private int fullGroupContent(int headerIndex)
    {
        int total = 0;

        for (int j = headerIndex + 1; j < this.rows.size(); j++)
        {
            final Row child = this.rows.get(j);

            if (child.header)
            {
                break;
            }

            total += this.baseHeight(child.spec) + this.extraHeight(child.spec);
        }

        return total;
    }

    private static final class GroupLayout
    {
        final String groupId;
        final int depth;
        final int viewportH;
        final int delta;
        int contentStart;
        int localCursor;
        String lastChildId;

        GroupLayout(String groupId, int depth, int viewportH, int delta)
        {
            this.groupId = groupId;
            this.depth = depth;
            this.viewportH = viewportH;
            this.delta = delta;
        }
    }

    private void setRowClip(Row row, List<GroupLayout> stack)
    {
        if (stack.isEmpty())
        {
            row.clipped = false;
            row.clipTop = 0;
            row.clipBottom = 0;
            return;
        }

        int top = Integer.MIN_VALUE;
        int bottom = Integer.MAX_VALUE;

        for (final GroupLayout group : stack)
        {
            top = Math.max(top, group.contentStart);
            bottom = Math.min(bottom, group.contentStart + group.viewportH);
        }

        row.clipped = true;
        row.clipTop = top;
        row.clipBottom = Math.max(top, bottom);
    }

    List<OptionSpec> visibleOptions(String groupId)
    {
        final List<OptionSpec> out = new ArrayList<OptionSpec>();
        final String needle = this.search.toLowerCase().trim();

        for (final OptionSpec spec : this.schema.optionsOf(groupId))
        {
            if (spec.has(OptionFlag.DEBUG_ONLY) && !this.showDebug)
            {
                continue;
            }

            if (this.isHotkeyOwned(spec.id()))
            {
                continue;
            }

            if (!spec.visible(this.store))
            {
                continue;
            }

            if (!needle.isEmpty() && !this.matches(spec, needle))
            {
                continue;
            }

            out.add(spec);
        }

        final LayoutStore ls = this.layoutStore();

        if (ls != null)
        {
            final ResolvedLayout resolved = ls.resolved();
            final List<OptionSpec> ordered = new ArrayList<OptionSpec>();

            for (final ComponentSpec child : resolved.children("group:" + groupId))
            {
                final String optionId = child.id().startsWith("option:") ? child.id().substring(7) : child.id();

                for (final OptionSpec spec : out)
                {
                    if (spec.id().equals(optionId))
                    {
                        ordered.add(spec);
                        break;
                    }
                }
            }

            out.clear();
            out.addAll(ordered);
        }

        return out;
    }

    private boolean isHotkeyOwned(String optionId)
    {
        if (this.schema == null)
        {
            return false;
        }

        for (final ConfigGroup group : this.schema.groups())
        {
            for (final OptionSpec other : this.schema.optionsOf(group.id()))
            {
                if (other.kind() == OptionKind.BOOLEAN_KEY && optionId.equals(other.hotkeyId()))
                {
                    return true;
                }
            }
        }

        return false;
    }

    private boolean matches(OptionSpec spec, String needle)
    {
        final String label = spec.labelKey() == null ? "" : this.tr(spec.labelKey());
        final String comment = spec.commentKey() == null ? "" : this.tr(spec.commentKey());
        return SearchText.matchesAny(needle, spec.id(), label, comment);
    }

    ListEditorPopup listEditorForTest()
    {
        return this.listEditor;
    }

    TriggerPopup triggerForTest()
    {
        return this.triggerPopup;
    }

    CurveEditorPopup curveForTest()
    {
        return this.curveEditor;
    }

    TargetEditorPopup targetEditorForTest()
    {
        return this.targetEditor;
    }

    boolean darkForTest()
    {
        return !this.lightTheme;
    }

    void setThemeForTest(boolean dark)
    {
        if ((!this.lightTheme) != dark)
        {
            this.persistDark(dark);
            this.syncTheme();
            this.themeFrom = this.themeTarget;
            this.themeT = 1.0F;
            this.lightMix = this.lightTheme ? 1.0F : 0.0F;
        }
    }

    void focusGroupForTest(String groupId)
    {
        this.selectedGroup = null;
        this.selectedComponentId = groupId == null ? null : (groupId.startsWith("group:") ? groupId : "group:" + groupId);
        this.detailOpen = true;
        final Float saved = this.selectedComponentId == null ? null : this.detailScrollByComponent.get(this.selectedComponentId);
        this.scroll = saved == null ? 0.0F : saved.floatValue();
        this.scrollTarget = this.scroll;
        this.pageOldRows.clear();
        this.pageT = 1.0F;
        this.rebuild();
    }

    OptionSpec specById(String id)
    {
        return id == null ? null : this.schema.find(id);
    }

    List<String> categoryKeysForTest()
    {
        return this.categoryKeys();
    }

    String categoryCollapseKeyForTest(String categoryId)
    {
        return categoryCollapsedKey(categoryId);
    }

    boolean categoryCollapsedForTest(String categoryId)
    {
        return categoryId != null && !this.isSearching()
                && this.collapsed.contains(categoryCollapsedKey(categoryId));
    }

    String selectedGroupForTest()
    {
        return this.selectedGroup;
    }

    void focusCategoryForTest(String key)
    {
        this.selectedGroup = key;
        this.scroll = 0.0F;
        this.scrollTarget = 0.0F;
        this.pageOldRows.clear();
        this.pageT = 1.0F;
        this.rebuild();
    }

    boolean hasUndoForTest(String id)
    {
        return this.hasUndo(id);
    }

    String keyboardFocusForTest()
    {
        return this.keyboardFocusKey;
    }

    List<String> keyboardTargetsForTest()
    {
        final List<String> keys = new ArrayList<String>();

        for (final Row row : this.keyboardTargets())
        {
            keys.add(this.keyboardKey(row));
        }

        return keys;
    }

    boolean keyboardNavigationEnabledForTest()
    {
        return this.keyboardNavigationOn();
    }

    boolean closingForTest()
    {
        return this.closing;
    }

    float fadeAlphaForTest()
    {
        return this.fadeAlpha;
    }

    void stepFadeForTest(float dt)
    {
        this.stepFade(dt);
    }

    int controlRightForTest()
    {
        return this.controlRight();
    }

    String actionLabelForTest(String id)
    {
        return this.tr(this.hasUndo(id) && this.shiftDown() ? "xcore.ui.undo" : "xcore.ui.reset");
    }

    int tooltipWindowCountForTest()
    {
        return this.tooltipWindowCount;
    }

    int tooltipLineCountForTest()
    {
        return this.tooltipLineCount;
    }

    int controlColumnWForTest()
    {
        return this.controlColumnW;
    }

    int labelColumnWForTest()
    {
        return this.labelColumnW;
    }

    int switcherXForTest()
    {
        return this.switcherX();
    }

    int switcherWForTest()
    {
        return this.switcherW();
    }

    int switcherButtonYForTest()
    {
        return 9;
    }

    int switcherItemYForTest(int row)
    {
        return 32 + 2 + row * this.switcherItemH();
    }

    int switcherItemCountForTest()
    {
        return this.switcherItems().size();
    }

    String switcherItemModIdForTest(int index)
    {
        return this.switcherItems().get(index).modId;
    }

    String switcherItemLabelForTest(int index)
    {
        return this.switcherItems().get(index).label;
    }

    int switcherVisibleRowsForTest()
    {
        return Math.min(this.switcherItems().size(), this.switcherMaxRows());
    }

    int switcherMaxScrollForTest()
    {
        return Math.max(0, this.switcherItems().size() - this.switcherVisibleRowsForTest());
    }

    int switcherScrollForTest()
    {
        return this.switcherScroll;
    }

    void setSwitcherScrollForTest(int scroll)
    {
        this.switcherScroll = scroll;
    }

    float popupDimForTest()
    {
        return this.popupDim;
    }

    int listChevronXForTest(String id)
    {
        for (final Row row : this.rows)
        {
            if (row.spec != null && row.spec.id().equals(id))
            {
                final int indent = optionRowIndent(row.group.feature(), row.spec.subItem(), row.depth);
                return this.listLeft() + indent + 2;
            }
        }

        return -1;
    }

    int listCountXForTest()
    {
        return this.listControlX();
    }

    boolean numberInputForTest(String id)
    {
        final OptionSpec spec = this.specById(id);
        return spec != null && this.numberInput(spec);
    }

    boolean isDisabledForTest(String id)
    {
        return this.isDisabled(this.specById(id));
    }

    int sliderTrackWForTest()
    {
        final OptionSpec spec = this.specById("display.scale");
        return spec == null ? this.sliderTrackW() : this.sliderTrackW(spec);
    }

    int sliderTrackWForTest(OptionSpec spec)
    {
        return spec == null ? this.sliderTrackW() : this.sliderTrackW(spec);
    }

    void stepAnimationsForTest(float dt)
    {
        this.stepAnimations(dt);
    }

    float uiScaleForTest()
    {
        return this.uiScale();
    }

    float lightMixForTest()
    {
        return this.lightMix;
    }

    boolean colorOpenForTest()
    {
        return this.colorId != null;
    }

    int colorPopupXForTest()
    {
        return this.colorPopupX();
    }

    int colorPopupYForTest()
    {
        return this.findRow(this.colorId) == null ? -1 : this.colorPopupY(this.findRow(this.colorId));
    }

    String headerTitleForTest()
    {
        return this.headerTitle();
    }

    int colorPopupWForTest()
    {
        return this.colorPopupW();
    }

    int colorPopupHForTest()
    {
        return this.colorPopupH();
    }

    int colorGradientButtonYForTest()
    {
        final Row row = this.findRow(this.colorId);
        return row == null ? -1 : this.colorPopupY(row) + COLOR_TOP_ROW_Y;
    }

    int colorGradientButtonHForTest()
    {
        return COLOR_TOP_ROW_H;
    }

    int colorHexTextYForTest()
    {
        final Row row = this.findRow(this.colorId);
        return row == null ? -1 : this.colorPopupY(row) + COLOR_TOP_TEXT_Y;
    }

    int colorGradientTrackCenterYForTest()
    {
        final Row row = this.findRow(this.colorId);
        return row == null ? -1 : this.colorPopupY(row) + COLOR_TOP_CENTER_Y;
    }

    Row findRow(String optionId)
    {
        if (optionId == null)
        {
            return null;
        }

        for (final Row row : this.rows)
        {
            if (!row.header && optionId.equals(row.spec.id()))
            {
                return row;
            }
        }

        return null;
    }

    private boolean isCollapsibleGroup(String groupId)
    {
        if (this.schema == null)
        {
            return false;
        }

        for (final ConfigGroup group : this.schema.groups())
        {
            if (group.id().equals(groupId))
            {
                return group.section() || (group.feature() && this.featureHasChildren(group));
            }
        }

        return false;
    }

    private boolean featureHasChildren(ConfigGroup group)
    {
        for (final OptionSpec spec : this.visibleOptions(group.id()))
        {
            if (!this.isFeatureControl(group, spec.id()))
            {
                return true;
            }
        }

        for (final ConfigGroup child : this.schema.childrenOf(group.id()))
        {
            if (child.debugOnly() && !this.showDebug)
            {
                continue;
            }

            if (this.groupHasRows(child))
            {
                return true;
            }
        }

        return false;
    }

    private boolean isDefaultCollapsedGroup(String groupId)
    {
        if (this.schema == null || groupId == null)
        {
            return false;
        }

        for (final ConfigGroup group : this.schema.groups())
        {
            if (group.id().equals(groupId))
            {
                return group.collapsedByDefault() && (group.feature() || group.section());
            }
        }

        return false;
    }

    public boolean isGroupCollapsed(String groupId)
    {
        return groupId != null && this.collapsed.contains(groupId);
    }

    private boolean isSearching()
    {
        return !this.search.trim().isEmpty();
    }

    private static boolean isCategoryCollapsedKey(String id)
    {
        return id != null && id.startsWith(CATEGORY_COLLAPSE_PREFIX);
    }

    private static String categoryCollapsedKey(String categoryId)
    {
        return CATEGORY_COLLAPSE_PREFIX + categoryId;
    }

    float listAnimOf(String optionId)
    {
        final Float value = this.listAnim.get(optionId);

        if (value != null)
        {
            return value.floatValue();
        }

        return this.expanded.contains(optionId) ? 1.0F : 0.0F;
    }

    private static float foldStep(float value, float target, float dt)
    {
        if (value == target)
        {
            return target;
        }

        final float remaining = Math.abs(target - value);
        final float rate = remaining <= 0.12F ? 12.0F : 6.5F;
        final float next = value + (target - value) * (1.0F - (float) Math.exp(-rate * dt));
        return Math.abs(target - next) < 0.01F ? target : next;
    }

    private float animOf(String groupId)
    {
        if (!this.isCollapsibleGroup(groupId))
        {
            return 1.0F;
        }

        final Float value = this.groupAnim.get(groupId);

        if (value != null)
        {
            return value.floatValue();
        }

        return this.collapsed.contains(groupId) ? 0.0F : 1.0F;
    }

    private void stepAnimations(float dt)
    {
        float step = this.scrollTarget - this.scroll;

        if (Math.abs(step) < 0.05F)
        {
            this.scroll = this.scrollTarget;
        }
        else
        {
            this.scroll += step * Math.min(1.0F, dt * 22.0F);
        }

        this.clampComponentScroll();
        final float compStep = this.componentScrollTarget - this.componentScroll;

        if (Math.abs(compStep) < 0.05F)
        {
            this.componentScroll = this.componentScrollTarget;
        }
        else
        {
            this.componentScroll += compStep * Math.min(1.0F, dt * 22.0F);
        }

        this.clampSidebarScroll();
        final float sideStep = this.sidebarScrollTarget - this.sidebarScroll;

        if (Math.abs(sideStep) < 0.05F)
        {
            this.sidebarScroll = this.sidebarScrollTarget;
        }
        else
        {
            this.sidebarScroll += sideStep * Math.min(1.0F, dt * 22.0F);
        }

        boolean heightsChanged = false;

        for (final ConfigGroup group : this.schema == null
                ? java.util.Collections.<ConfigGroup>emptyList() : this.schema.groups())
        {
            if (!group.feature() && !group.section())
            {
                continue;
            }

            final String id = group.id();
            final float target = this.collapsed.contains(id) ? 0.0F : 1.0F;
            final Float current = this.groupAnim.get(id);
            float value = current == null ? target : current.floatValue();

            if (Math.abs(target - value) > 0.005F)
            {
                heightsChanged = true;
            }

            value = foldStep(value, target, dt);
            this.groupAnim.put(id, Float.valueOf(value));
        }

        if (this.schema != null)
        {
            for (final OptionSpec spec : this.schema.options())
            {
                if (spec.kind() != OptionKind.LIST && spec.kind() != OptionKind.STRING_LIST
                        && spec.kind() != OptionKind.STRUCTURED_LIST)
                {
                    continue;
                }

                final String id = spec.id();
                final float target = this.expanded.contains(id) ? 1.0F : 0.0F;
                final Float current = this.listAnim.get(id);
                float value = current == null ? target : current.floatValue();

                if (Math.abs(target - value) > 0.005F)
                {
                    heightsChanged = true;
                }

                if (value != target)
                {
                    value = foldStep(value, target, dt);

                    if (value == target)
                    {
                        this.listAnim.remove(id);
                    }
                    else
                    {
                        this.listAnim.put(id, Float.valueOf(value));
                    }
                }
            }
        }

        final float lightTarget = this.lightTheme ? 1.0F : 0.0F;

        if (Math.abs(lightTarget - this.lightMix) > 0.002F)
        {
            this.lightMix += (lightTarget - this.lightMix) * Math.min(1.0F, dt * 12.0F);
        }
        else
        {
            this.lightMix = lightTarget;
        }

        if (this.themeT < 1.0F)
        {
            this.themeT = Math.min(1.0F, this.themeT + dt * 5.0F);
            final float t = this.themeT * this.themeT * (3.0F - 2.0F * this.themeT);
            this.theme = GuiTheme.lerp(this.themeFrom, this.themeTarget, t);
        }

        if (heightsChanged)
        {
            this.layout();
        }

        this.clampScroll();

        if (this.pageT < 1.0F)
        {
            this.pageT = Math.min(1.0F, this.pageT + dt * 4.5F);

            if (this.pageT >= 1.0F)
            {
                this.pageOldRows.clear();
            }
        }

        if (this.sidebarPillTargetY >= 0.0F)
        {
            if (this.sidebarPillY < 0.0F)
            {
                this.sidebarPillY = this.sidebarPillTargetY;
            }
            else
            {
                final float gap = this.sidebarPillTargetY - this.sidebarPillY;

                if (Math.abs(gap) < 0.3F)
                {
                    this.sidebarPillY = this.sidebarPillTargetY;
                }
                else
                {
                    this.sidebarPillY += gap * Math.min(1.0F, dt * 16.0F);
                }
            }
        }

        for (final OptionSpec spec : this.schema.options())
        {
            if (spec.kind() != OptionKind.INT && spec.kind() != OptionKind.DOUBLE)
            {
                continue;
            }

            final double target = spec.ratioOf(this.store.get(spec.id()));
            final Float shown = this.shownRatio.get(spec.id());
            final float current = shown == null ? (float) target : shown.floatValue();

            if (Math.abs((float) target - current) < 0.001F)
            {
                this.shownRatio.put(spec.id(), Float.valueOf((float) target));
            }
            else
            {
                this.shownRatio.put(spec.id(), Float.valueOf(current + ((float) target - current) * Math.min(1.0F, dt * 24.0F)));
            }
        }

        this.popupDim = foldStep(this.popupDim, this.popupOpen() ? 1.0F : 0.0F, dt);
        this.targetEditor.stepAnimations(dt);

        if (this.dropId == null)
        {
            this.dropAnim = 0.0F;
            this.dropClosing = false;
        }
        else
        {
            final float target = this.dropClosing ? 0.0F : 1.0F;
            this.dropAnim = foldStep(this.dropAnim, target, dt);

            if (this.dropClosing && this.dropAnim <= 0.01F)
            {
                this.dropId = null;
                this.dropClosing = false;
                this.dropAnim = 0.0F;
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        final long now = System.nanoTime();
        final float dt = this.lastFrameNanos == 0L ? 0.016F : (now - this.lastFrameNanos) / 1_000_000_000.0F;
        this.lastFrameNanos = now;
        this.syncImeBox();
        this.stepAnimations(Math.max(0.001F, Math.min(dt, 0.08F)));
        this.stepFade(Math.max(0.0F, Math.min(dt, 0.25F)));

        final float contentAlpha = this.contentAlpha();

        if (this.compactModal)
        {
            this.renderCompact(graphics, mouseX, mouseY, partialTick, contentAlpha);
            return;
        }

        if (this.returnScreen != null && this.returnScreen != this && this.fadeAlpha > 0.0001F)
        {
            this.returnScreen.render(graphics, mouseX, mouseY, partialTick);
        }

        this.draw(graphics, mouseX, mouseY, contentAlpha);
    }

    @Override
    public void added()
    {
        super.added();

        if (!this.introSoundPlayed)
        {
            this.introSoundPlayed = true;
            UiSounds.open();
        }
    }

    private void stepFade(float dt)
    {
        if (this.closing)
        {
            this.fadeAlpha = Math.min(1.0F, this.fadeAlpha + dt / CLOSE_FADE_SECONDS);
        }
        else
        {
            this.fadeAlpha = Math.max(0.0F, this.fadeAlpha - dt / OPEN_FADE_SECONDS);
        }
    }

    private float contentAlpha()
    {
        final float t = 1.0F - Math.max(0.0F, Math.min(1.0F, this.fadeAlpha));
        return t * t * (3.0F - 2.0F * t);
    }

    @Override
    public void tick()
    {
        super.tick();
        this.updateHold();

        if (this.closing && this.fadeAlpha >= 0.999F && this.minecraft != null)
        {
            this.finishClose();
        }
    }

    private void renderCompact(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, float contentAlpha)
    {
        if (this.returnScreen instanceof ConfigScreenBase)
        {
            this.returnScreen.render(graphics, mouseX, mouseY, partialTick);
        }

        graphics.fill(0, 0, this.width, this.height, tint(0xAA000000, Math.round(0xAA * contentAlpha)));

        if (contentAlpha <= 0.001F)
        {
            return;
        }

        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, contentAlpha);

        final float scale = this.renderScale();
        final int offsetX = this.compactOffsetX();
        final int offsetY = this.compactOffsetY();
        final int lmx = (int) Math.round(mouseX / scale) - offsetX;
        final int lmy = (int) Math.round(mouseY / scale) - offsetY;

        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.pose().translate((double) offsetX, (double) offsetY, 0.0D);

        final GuiDraw2D d = new GuiDraw2D(graphics);
        SdfRectRenderer.beginBatch(graphics);

        try
        {
            this.drawCompactBody(graphics, d, lmx, lmy);
        }
        finally
        {
            SdfRectRenderer.endBatch(graphics);
        }

        graphics.pose().popPose();
        graphics.flush();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void compactHeader(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        final int closeW = this.compactCloseW();
        final int closeX = this.compactCloseX();
        final String title = this.trimTo(this.headerTitle(), Math.max(24, closeX - 32));
        this.drawText(graphics, title, 16, 12, this.theme.text(), false);
        this.box(d, closeX, 8.0F, closeW, 20.0F, 6.0F, this.theme.panelAlt(),
                this.compactCloseHit(mouseX, mouseY) ? this.theme.accent() : this.theme.border());
        this.drawText(graphics, this.tr("xcore.ui.close"), closeX + 8, 14, this.theme.text(), false);
        d.rect(0, HEADER_H - 1, this.panelW(), 1.0F, this.theme.border());
    }

    private int compactCloseW()
    {
        return Math.max(40, this.textW(this.tr("xcore.ui.close")) + 16);
    }

    int compactCloseX()
    {
        return this.panelW() - 16 - this.compactCloseW();
    }

    private boolean compactCloseHit(double mouseX, double mouseY)
    {
        return mouseX >= this.compactCloseX() && mouseX <= this.compactCloseX() + this.compactCloseW()
                && mouseY >= 8 && mouseY <= 28;
    }

    private void draw(GuiGraphics graphics, int mouseX, int mouseY, float contentAlpha)
    {
        if (contentAlpha <= 0.001F)
        {
            return;
        }

        final GuiDraw2D d = new GuiDraw2D(graphics);
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, contentAlpha);

        final float scale = this.renderScale();
        final int lmx = Math.round(mouseX / scale);
        final int lmy = Math.round(mouseY / scale);
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1.0F);

        d.rect(0, 0, this.panelW(), this.panelH(), this.panelBg());

        if (this.particleOn())
        {
            final int lineColor = this.colorOption("particles.line_color", 0xFFAADDFF);
            final int particleColor = this.colorOption("particles.particle_color", 0xFFDFF6FF);
            this.particles.render(graphics, this.panelW(), this.panelH(), lmx, lmy,
                    this.intOption("particles.density", 90), this.doubleOption("particles.speed", 14.0D),
                    this.intOption("particles.link_distance", 110), this.intOption("particles.mouse_radius", 130),
                    this.intOption("particles.line_opacity", 55), lineColor, particleColor,
                    this.boolOption("particles.mouse_influence", true), this.lightMix);
        }

        SdfRectRenderer.beginBatch(graphics);

        try
        {
            this.drawFrameV2(graphics, d, lmx, lmy, 0, 0, 0, 0);
        }
        finally
        {
            SdfRectRenderer.endBatch(graphics);
        }

        graphics.pose().popPose();
        graphics.flush();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void drawCompactBody(GuiGraphics graphics, GuiDraw2D d, int lmx, int lmy)
    {
        this.box(d, 0.0F, 0.0F, this.panelW(), this.panelH(), 12.0F,
                tint(this.theme.panel(), 0xF5), this.theme.border());
        this.compactHeader(graphics, d, lmx, lmy);
        this.drawContentArea(graphics, d, lmx, lmy);
        this.bottomBar(graphics, d, lmx, lmy);
        this.hint = "";
        this.tooltip(graphics, lmx, lmy);
        this.drawNotices(graphics, d);
    }

    private void drawFrame(GuiGraphics graphics, GuiDraw2D d, int lmx, int lmy, int surface, int aHead, int aSide, int aBody)
    {
        d.rect(0, 0, this.panelW(), HEADER_H, tint(surface, aHead));
        d.rect(0, HEADER_H, this.sidebarW(), this.panelH() - HEADER_H, tint(surface, aSide));
        d.rect(this.sidebarW(), HEADER_H, this.panelW() - this.sidebarW(), this.panelH() - HEADER_H, tint(surface, aBody));
        d.rect(0, this.panelH() - BOTTOM_H, this.panelW(), BOTTOM_H, tint(surface, aHead));

        this.header(graphics, d);
        this.sidebar(graphics, d, lmx, lmy);
        this.drawContentArea(graphics, d, lmx, lmy);
        this.bottomBar(graphics, d, lmx, lmy);
        this.hint = "";

        this.tooltip(graphics, lmx, lmy);
        this.drawNotices(graphics, d);
    }

    private int searchW = 240;
    private int layoutBtnX = -1;
    private int layoutBtnY;
    private int layoutBtnW;
    private int layoutBtnH;
    private int themeBtnX = -1;
    private int themeBtnY;
    private int themeBtnW;
    private int themeBtnH;
    private int closeBtnX = -1;
    private int closeBtnY;
    private int closeBtnW;
    private int closeBtnH;
    private int inspectorRestoreX = -1;
    private int inspectorRestoreY;
    private int inspectorRestoreW;
    private int inspectorRestoreH;
    private int inspectorResetAllX = -1;
    private int inspectorResetAllY;
    private int inspectorResetAllW;
    private int inspectorResetAllH;
    private int inspectorSpan1X = -1;
    private int inspectorSpan1Y;
    private int inspectorSpan1W;
    private int inspectorSpan2X;
    private int inspectorSpan2W;
    private int inspectorSpanH;
    private int inspectorPinX = -1;
    private int inspectorPinY;
    private int inspectorHideX = -1;
    private int inspectorHideY;
    private static final int INSPECTOR_SWITCH_W = 28;
    private static final int INSPECTOR_SWITCH_H = 16;

    private static int opaque(int argb)
    {
        return argb | 0xFF000000;
    }

    private int panelBg()
    {
        return opaque(this.theme.background());
    }

    private int paneBg()
    {
        return opaque(this.theme.panel());
    }

    private int raisedBg()
    {
        return opaque(this.theme.panelAlt());
    }

    private int accentLine()
    {
        return tint(this.theme.accent(), 0x99);
    }

    private int trackOff()
    {
        return mixColor(0xFF2C2C30, 0xFFD5D8DE, Math.max(0.0F, Math.min(1.0F, this.lightMix)));
    }

    private int knobColor()
    {
        return mixColor(0xFFF4F4F5, 0xFFFFFFFF, Math.max(0.0F, Math.min(1.0F, this.lightMix)));
    }

    private int numberLeft()
    {
        return this.controlRight() - 202;
    }

    private int textWS(String text, float extra)
    {
        return text == null || text.isEmpty() ? 0 : Math.round(this.textW(text) * extra);
    }

    private String trimToScaled(String text, int width, float extra)
    {
        if (text == null)
        {
            return "";
        }

        if (this.textWS(text, extra) <= width)
        {
            return text;
        }

        String cut = text;

        while (cut.length() > 1 && this.textWS(cut + "…", extra) > width)
        {
            cut = cut.substring(0, cut.length() - 1);
        }

        return cut + "…";
    }

    private float drawTextScaled(GuiGraphics graphics, String text, float x, float y, int color, float extra)
    {
        if (text == null || text.isEmpty())
        {
            return 0.0F;
        }

        final float s = this.textScale() * extra;

        if (s <= 1.0001F)
        {
            graphics.drawString(this.font, text, Math.round(x), Math.round(y), color, false);
            return this.textW(text);
        }

        graphics.pose().pushPose();
        graphics.pose().translate((double) x, (double) (y + 4.0F * s), 0.0D);
        graphics.pose().scale(s, s, 1.0F);
        graphics.drawString(this.font, text, 0, -4, color, false);
        graphics.pose().popPose();
        return this.textWS(text, extra);
    }

    private int drawWrappedV2(GuiGraphics graphics, String text, float x, float y, int maxW, int maxLines, int color)
    {
        if (text == null || text.isEmpty() || maxW <= 8)
        {
            return 0;
        }

        final StringBuilder line = new StringBuilder();
        int lineNo = 0;
        float cy = y;
        final int lineH = 12;

        for (int i = 0; i < text.length(); i++)
        {
            final char ch = text.charAt(i);

            if (ch == '\n')
            {
                this.drawTextScaled(graphics, line.toString(), x, cy, color, 1.0F);
                line.setLength(0);
                lineNo++;
                cy += lineH;

                if (lineNo >= maxLines)
                {
                    return maxLines * lineH;
                }

                continue;
            }

            line.append(ch);

            if (this.textWS(line.toString(), 1.0F) > maxW)
            {
                line.setLength(line.length() - 1);
                String out = line.toString();

                if (lineNo == maxLines - 1 && i < text.length() - 1)
                {
                    out = this.trimToScaled(out + text.substring(i), maxW, 1.0F);
                    this.drawTextScaled(graphics, out, x, cy, color, 1.0F);
                    return maxLines * lineH;
                }

                this.drawTextScaled(graphics, out, x, cy, color, 1.0F);
                line.setLength(0);
                line.append(ch);
                lineNo++;
                cy += lineH;

                if (lineNo >= maxLines)
                {
                    return maxLines * lineH;
                }
            }
        }

        if (line.length() > 0)
        {
            this.drawTextScaled(graphics, line.toString(), x, cy, color, 1.0F);
            cy += lineH;
        }

        return Math.round(cy - y);
    }

    private void drawSwitchV2(GuiDraw2D d, float x, float y, boolean on, float anim)
    {
        final float t = Math.max(0.0F, Math.min(1.0F, anim));
        d.roundedRect(x, y, 28.0F, 16.0F, 8.0F, mixColor(this.trackOff(), this.theme.accent(), t));
        d.circle(x + 8.0F + 12.0F * t, y + 8.0F, 5.0F, 0.0F, mixColor(0xFFD4D4D8, 0xFFFFFFFF, t));
    }

    private void drawChip(GuiGraphics graphics, GuiDraw2D d, float x, float y, float w, float h, String text,
            boolean accent)
    {
        if (accent)
        {
            this.box(d, x, y, w, h, h / 2.0F, this.theme.accentSoft(), this.accentLine());
            this.drawTextScaled(graphics, text, x + 7.0F, y + (h - 8.0F) / 2.0F, this.theme.accent(), 1.0F);
        }
        else
        {
            this.box(d, x, y, w, h, h / 2.0F, this.raisedBg(), this.theme.divider());
            this.drawTextScaled(graphics, text, x + 7.0F, y + (h - 8.0F) / 2.0F, this.theme.textMuted(), 1.0F);
        }
    }

    private void drawIcon(GuiDraw2D d, String name, float cx, float cy, int color)
    {
        switch (name)
        {
            case "logo":
                d.line(cx - 4.2F, cy - 4.2F, cx + 4.2F, cy + 4.2F, 2.2F, color);
                d.line(cx + 4.2F, cy - 4.2F, cx - 4.2F, cy + 4.2F, 2.2F, color);
                break;
            case "search":
                d.circle(cx - 1.2F, cy - 1.2F, 4.6F, 1.4F, color);
                d.line(cx + 2.2F, cy + 2.2F, cx + 5.6F, cy + 5.6F, 1.6F, color);
                break;
            case "layout":
                d.roundedOutline(cx - 6.5F, cy - 5.5F, 13.0F, 11.0F, 2.0F, 1.2F, color);
                d.line(cx - 6.5F, cy - 1.5F, cx + 6.5F, cy - 1.5F, 1.0F, color);
                d.line(cx - 1.5F, cy - 1.5F, cx - 1.5F, cy + 5.5F, 1.0F, color);
                break;
            case "sun":
                d.circle(cx, cy, 2.4F, 1.3F, color);

                for (int i = 0; i < 8; i++)
                {
                    final double a = Math.PI * i / 4.0D;
                    final float dx = (float) Math.cos(a);
                    final float dy = (float) Math.sin(a);
                    d.line(cx + dx * 4.2F, cy + dy * 4.2F, cx + dx * 6.0F, cy + dy * 6.0F, 1.3F, color);
                }

                break;
            case "moon":
                d.circle(cx, cy, 4.8F, 1.4F, color);
                d.circle(cx + 2.4F, cy - 1.6F, 3.6F, 0.0F, this.paneBg());
                break;
            case "x":
                d.line(cx - 4.0F, cy - 4.0F, cx + 4.0F, cy + 4.0F, 1.7F, color);
                d.line(cx + 4.0F, cy - 4.0F, cx - 4.0F, cy + 4.0F, 1.7F, color);
                break;
            case "back":
                d.line(cx + 2.6F, cy - 4.0F, cx - 1.6F, cy, 1.7F, color);
                d.line(cx - 1.6F, cy, cx + 2.6F, cy + 4.0F, 1.7F, color);
                break;
            case "grip":
                for (int i = -1; i <= 1; i++)
                {
                    d.circle(cx - 2.5F, cy + i * 4.0F, 1.25F, 0.0F, color);
                    d.circle(cx + 2.5F, cy + i * 4.0F, 1.25F, 0.0F, color);
                }

                break;
            case "spark":
                d.line(cx, cy - 5.6F, cx, cy + 5.6F, 1.3F, color);
                d.line(cx - 5.6F, cy, cx + 5.6F, cy, 1.3F, color);
                d.line(cx - 3.4F, cy - 3.4F, cx + 3.4F, cy + 3.4F, 0.9F, color);
                d.line(cx + 3.4F, cy - 3.4F, cx - 3.4F, cy + 3.4F, 0.9F, color);
                break;
            case "box":
                d.roundedOutline(cx - 5.8F, cy - 5.8F, 11.6F, 11.6F, 1.8F, 1.2F, color);
                d.line(cx - 5.8F, cy - 1.4F, cx + 5.8F, cy - 1.4F, 1.0F, color);
                d.line(cx, cy - 1.4F, cx, cy + 5.8F, 1.0F, color);
                break;
            case "sliders":
                d.line(cx - 5.8F, cy - 4.0F, cx + 5.8F, cy - 4.0F, 1.2F, color);
                d.line(cx - 5.8F, cy, cx + 5.8F, cy, 1.2F, color);
                d.line(cx - 5.8F, cy + 4.0F, cx + 5.8F, cy + 4.0F, 1.2F, color);
                d.circle(cx - 2.0F, cy - 4.0F, 1.9F, 0.0F, color);
                d.circle(cx + 2.6F, cy, 1.9F, 0.0F, color);
                d.circle(cx - 1.0F, cy + 4.0F, 1.9F, 0.0F, color);
                break;
            case "hud":
                d.roundedOutline(cx - 6.2F, cy - 5.6F, 12.4F, 9.0F, 1.8F, 1.2F, color);
                d.line(cx - 3.0F, cy + 5.8F, cx + 3.0F, cy + 5.8F, 1.2F, color);
                d.line(cx - 3.4F, cy - 2.4F, cx + 1.6F, cy - 2.4F, 1.8F, color);
                break;
            case "bug":
                d.roundedOutline(cx - 3.6F, cy - 3.6F, 7.2F, 9.0F, 3.4F, 1.2F, color);
                d.line(cx - 6.0F, cy - 0.6F, cx - 3.8F, cy - 0.6F, 1.1F, color);
                d.line(cx + 3.8F, cy - 0.6F, cx + 6.0F, cy - 0.6F, 1.1F, color);
                d.line(cx - 6.0F, cy + 3.4F, cx - 3.8F, cy + 3.4F, 1.1F, color);
                d.line(cx + 3.8F, cy + 3.4F, cx + 6.0F, cy + 3.4F, 1.1F, color);
                break;
            case "flask":
                d.line(cx - 2.6F, cy - 5.6F, cx + 2.6F, cy - 5.6F, 1.3F, color);
                d.line(cx - 1.8F, cy - 5.6F, cx - 1.8F, cy - 1.6F, 1.2F, color);
                d.line(cx + 1.8F, cy - 5.6F, cx + 1.8F, cy - 1.6F, 1.2F, color);
                d.line(cx - 1.8F, cy - 1.6F, cx - 5.2F, cy + 5.0F, 1.2F, color);
                d.line(cx + 1.8F, cy - 1.6F, cx + 5.2F, cy + 5.0F, 1.2F, color);
                d.line(cx - 5.2F, cy + 5.0F, cx + 5.2F, cy + 5.0F, 1.2F, color);
                d.line(cx - 3.6F, cy + 1.6F, cx + 3.6F, cy + 1.6F, 1.1F, color);
                break;
            case "route":
                d.circle(cx - 3.6F, cy + 3.4F, 2.2F, 1.2F, color);
                d.circle(cx + 3.6F, cy - 3.4F, 2.2F, 1.2F, color);
                d.line(cx - 2.2F, cy + 2.0F, cx - 0.6F, cy - 0.6F, 1.2F, color);
                d.line(cx - 0.6F, cy - 0.6F, cx + 2.0F, cy - 2.0F, 1.2F, color);
                break;
            case "list":
                d.line(cx - 4.6F, cy - 4.0F, cx + 5.6F, cy - 4.0F, 1.2F, color);
                d.line(cx - 4.6F, cy, cx + 5.6F, cy, 1.2F, color);
                d.line(cx - 4.6F, cy + 4.0F, cx + 5.6F, cy + 4.0F, 1.2F, color);
                d.circle(cx - 6.2F, cy - 4.0F, 1.0F, 0.0F, color);
                d.circle(cx - 6.2F, cy, 1.0F, 0.0F, color);
                d.circle(cx - 6.2F, cy + 4.0F, 1.0F, 0.0F, color);
                break;
            case "star":
                d.triangle(cx, cy - 5.2F, cx + 4.6F, cy + 3.8F, cx - 4.6F, cy + 3.8F, color);
                break;
            case "starOff":
                d.line(cx, cy - 5.0F, cx + 4.4F, cy + 3.6F, 1.2F, color);
                d.line(cx + 4.4F, cy + 3.6F, cx - 4.4F, cy + 3.6F, 1.2F, color);
                d.line(cx - 4.4F, cy + 3.6F, cx, cy - 5.0F, 1.2F, color);
                break;
            case "eyeOff":
                d.line(cx - 5.6F, cy - 5.2F, cx + 5.6F, cy + 5.2F, 1.3F, color);
                d.line(cx - 5.4F, cy, cx - 2.4F, cy - 2.6F, 1.2F, color);
                d.line(cx - 2.4F, cy - 2.6F, cx, cy - 3.2F, 1.2F, color);
                d.line(cx, cy - 3.2F, cx + 2.6F, cy - 2.6F, 1.2F, color);
                d.line(cx + 2.6F, cy - 2.6F, cx + 5.4F, cy, 1.2F, color);
                d.line(cx - 4.4F, cy + 2.4F, cx, cy + 3.4F, 1.2F, color);
                d.line(cx, cy + 3.4F, cx + 4.4F, cy + 2.4F, 1.2F, color);
                break;
            case "reset":
                d.circle(cx, cy, 4.0F, 1.3F, color);
                d.line(cx - 4.6F, cy - 4.0F, cx - 4.6F, cy - 1.4F, 1.5F, color);
                d.line(cx - 4.6F, cy - 1.4F, cx - 2.0F, cy - 1.6F, 1.5F, color);
                break;
            case "pin":
                d.line(cx, cy - 5.0F, cx + 3.4F, cy - 1.2F, 1.2F, color);
                d.line(cx + 3.4F, cy - 1.2F, cx - 3.4F, cy - 1.2F, 1.2F, color);
                d.line(cx - 3.4F, cy - 1.2F, cx, cy - 5.0F, 1.2F, color);
                d.line(cx, cy - 1.2F, cx, cy + 5.2F, 1.2F, color);
                break;
            default:
                d.circle(cx, cy, 2.4F, 1.3F, color);
                break;
        }
    }

    private String componentIconKey(ConfigGroup group)
    {
        final String id = group.id();

        if (id.contains("particle"))
        {
            return "spark";
        }

        if (id.contains("highlight"))
        {
            return "box";
        }

        if (id.contains("path"))
        {
            return "route";
        }

        if (id.contains("hud"))
        {
            return "hud";
        }

        if (id.contains("debug"))
        {
            return "bug";
        }

        if (id.contains("demo"))
        {
            return "flask";
        }

        return "sliders";
    }

    private String groupCommentText(ConfigGroup group)
    {
        final String key = group.commentKey();
        return key == null || key.isEmpty() ? "" : this.tr(key);
    }

    private int categoryCount(String key)
    {
        int n = 0;

        for (final ComponentRow row : this.componentRows)
        {
            if (row.kind == ComponentRow.GROUP && row.group != null)
            {
                if (key == null || key.equals("#" + row.group.categoryId()))
                {
                    n++;
                }
            }
        }

        return n;
    }

    private int listPaneW()
    {
        final int contentW = Math.max(0, this.panelW() - this.sidebarW());
        return Math.max(280, Math.min(400, Math.round(contentW * 0.4336F)));
    }

    private int listPaneLeft()
    {
        return this.panelX() + this.sidebarW();
    }

    private int listPaneRight()
    {
        return this.uiMode == UiMetrics.Mode.SPLIT ? this.detailPaneLeft() : this.panelX() + this.panelW();
    }

    private int drawerW()
    {
        final int contentW = Math.max(0, this.panelW() - this.sidebarW());
        return Math.max(340, Math.min(460, Math.round(contentW * 0.56F)));
    }

    private int layoutBtnWidth()
    {
        return 28 + 6 + this.textW(this.tr("xcore.ui.layout_btn"));
    }

    private int featureToggleX()
    {
        return this.listLeft() + this.textW(this.tr("xcore.ui.enable_label")) + 8;
    }

    private int featureKeybindX()
    {
        return this.featureToggleX() + 28 + 12 + this.textW(this.tr("xcore.ui.keybind_label")) + 8;
    }

    private int featureTriggerX(ConfigGroup group)
    {
        return this.featureKeybindX() + this.featureKeybindW() + 12 + this.textW(this.tr("xcore.ui.trigger_label")) + 8;
    }

    private void drawFrameV2(GuiGraphics graphics, GuiDraw2D d, int lmx, int lmy, int surface, int aHead, int aSide, int aBody)
    {
        final int W = this.panelW();
        final int H = this.panelH();
        final int headerH = HEADER_H;
        final int footH = BOTTOM_H;
        final int sideW = this.sidebarW();

        d.rect(0, 0, W, H, this.panelBg());

        if (sideW > 0)
        {
            d.rect(0, headerH, sideW, H - headerH - footH, this.paneBg());
            d.rect(sideW - 1.0F, headerH, 1.0F, H - headerH - footH, this.theme.divider());
        }

        d.rect(0, 0, W, headerH, this.paneBg());
        d.rect(0, headerH - 1.0F, W, 1.0F, this.theme.divider());
        d.rect(0, H - footH, W, footH, this.paneBg());
        d.rect(0, H - footH, W, 1.0F, this.theme.divider());

        this.drawTopBarV2(graphics, d, lmx, lmy);
        this.drawSidebarV2(graphics, d, lmx, lmy);
        this.drawContentAreaV2(graphics, d, lmx, lmy);
        this.drawFooterV2(graphics, d);
        this.hint = "";
        this.tooltip(graphics, lmx, lmy);
        this.drawNotices(graphics, d);
    }

    private void drawTopBarV2(GuiGraphics graphics, GuiDraw2D d, int lmx, int lmy)
    {
        final int W = this.panelW();
        final int cy = HEADER_H / 2;
        final boolean back = this.uiMode != UiMetrics.Mode.SPLIT && this.detailOpen;
        this.backButtonW = 0;

        if (back)
        {
            final String t = this.tr("xcore.ui.back_detail");
            final int bw = this.textW(t) + 34;
            final int bx = 12;
            final int by = cy - 13;
            final boolean hov = lmx >= bx && lmx <= bx + bw && lmy >= by && lmy <= by + 26;
            this.box(d, bx, by, bw, 26.0F, 6.0F, hov ? this.raisedBg() : this.paneBg(), this.theme.divider());
            this.drawIcon(d, "back", bx + 13.0F, cy, this.theme.text());
            this.drawTextScaled(graphics, t, bx + 22.0F, cy - 4.0F, this.theme.text(), 1.0F);
            this.backButtonX = bx;
            this.backButtonY = by;
            this.backButtonW = bw;
            this.backButtonH = 26;
        }
        else
        {
            d.roundedRect(14.0F, cy - 11.0F, 22.0F, 22.0F, 6.0F, this.raisedBg());
            this.drawIcon(d, "logo", 25.0F, cy, this.theme.accent());
            final float nw = this.drawTextScaled(graphics, "X-Core", 44.0F, cy - 8.0F, this.theme.text(), 1.25F);
            final String ver = this.tr("xcore.ui.version", this.brandVersion);
            final int vw = this.textW(ver) + 12;
            final float vx = 44.0F + nw + 8.0F;
            d.roundedRect(vx, cy - 7.0F, vw, 14.0F, 7.0F, this.raisedBg());
            this.drawTextScaled(graphics, ver, vx + 6.0F, cy - 4.0F, this.theme.textMuted(), 1.0F);
        }

        final int btn = 28;
        final int closeX = W - 14 - btn;
        final int themeX = closeX - 4 - btn;
        final int layoutW = this.layoutBtnWidth();
        final int layoutX = themeX - 8 - layoutW;
        this.layoutBtnX = layoutX;
        this.layoutBtnY = cy - btn / 2;
        this.layoutBtnW = layoutW;
        this.layoutBtnH = btn;
        this.themeBtnX = themeX;
        this.themeBtnY = cy - btn / 2;
        this.themeBtnW = btn;
        this.themeBtnH = btn;
        this.closeBtnX = closeX;
        this.closeBtnY = cy - btn / 2;
        this.closeBtnW = btn;
        this.closeBtnH = btn;

        final boolean lh = lmx >= layoutX && lmx <= layoutX + layoutW && lmy >= cy - btn / 2 && lmy <= cy + btn / 2;

        if (this.layoutEditing)
        {
            this.box(d, layoutX, cy - btn / 2.0F, layoutW, btn, 6.0F, this.theme.accentSoft(), this.accentLine());
        }
        else if (lh)
        {
            d.roundedRect(layoutX, cy - btn / 2.0F, layoutW, btn, 6.0F, this.raisedBg());
        }

        this.drawIcon(d, "layout", layoutX + 14.0F, cy, this.layoutEditing ? this.theme.accent() : this.theme.textMuted());
        this.drawTextScaled(graphics, this.tr("xcore.ui.layout_btn"), layoutX + 24.0F, cy - 4.0F,
                this.layoutEditing ? this.theme.text() : this.theme.textMuted(), 1.0F);

        final boolean th = lmx >= themeX && lmx <= themeX + btn && lmy >= cy - btn / 2 && lmy <= cy + btn / 2;

        if (th)
        {
            d.roundedRect(themeX, cy - btn / 2.0F, btn, btn, 6.0F, this.raisedBg());
        }

        this.drawIcon(d, this.lightTheme ? "moon" : "sun", themeX + 14.0F, cy, th ? this.theme.text() : this.theme.textMuted());

        final boolean ch = lmx >= closeX && lmx <= closeX + btn && lmy >= cy - btn / 2 && lmy <= cy + btn / 2;

        if (ch)
        {
            d.roundedRect(closeX, cy - btn / 2.0F, btn, btn, 6.0F, this.raisedBg());
        }

        this.drawIcon(d, "x", closeX + 14.0F, cy, ch ? this.theme.text() : this.theme.textMuted());

        final int swW = 168;
        final int swX = layoutX - 10 - swW;
        this.box(d, swX, cy - 14.0F, swW, 28.0F, 6.0F, this.raisedBg(),
                this.switcherOpen ? this.accentLine() : this.theme.divider());
        final String modName = this.switcherCurrentName(this.switcherItems());
        this.drawTextScaled(graphics, this.trimToScaled(modName, swW - 30, 1.0F), swX + 10.0F, cy - 4.0F,
                this.theme.text(), 1.0F);
        this.drawIcon(d, "chevDown", swX + swW - 14.0F, cy, this.theme.textMuted());

        final int maxSearch = Math.max(150, swX - 12 - 250);
        final int sW = Math.min(240, maxSearch);
        final int sX = swX - 10 - sW;
        this.searchX = sX;
        this.searchY = cy - 14;
        this.searchW = sW;
        this.box(d, sX, cy - 14.0F, sW, 28.0F, 6.0F, this.raisedBg(),
                this.searchFocused ? this.accentLine() : this.theme.divider());
        this.drawIcon(d, "search", sX + 15.0F, cy, this.theme.textMuted());
        final int textX = sX + 26;
        final int textMax = sW - 26 - 24;
        this.recordTextField("search", this.search, textX, cy - 4, textMax, 32);
        final String shown = this.search.isEmpty() ? this.tr("xcore.ui.search_placeholder") : this.search;
        this.drawTextSelection(graphics, d, "search", this.search, textX, cy - 4, textMax);
        this.drawTextScaled(graphics, this.trimToScaled(shown, textMax, 1.0F), textX, cy - 4.0F,
                this.search.isEmpty() ? this.theme.textMuted() : this.theme.text(), 1.0F);

        if (this.searchFocused && (System.currentTimeMillis() / 500L) % 2L == 0L)
        {
            final int cursor = Math.min(this.searchCursor, this.search.length());
            final float cx = Math.min(textX + this.textW(this.search.substring(0, cursor)), sX + sW - 22);
            final int caretH = Math.max(8, Math.round(10.0F * this.textScale()));
            d.rect(cx, cy - caretH / 2.0F, 1.0F, caretH, this.theme.accent());
        }

        if (!this.searchFocused && this.search.isEmpty())
        {
            final String slash = "/";
            final int kw = 14;
            d.roundedRect(sX + sW - kw - 7.0F, cy - 7.0F, kw, 14.0F, 4.0F, this.paneBg());
            this.drawTextScaled(graphics, slash, sX + sW - kw - 7.0F + (kw - this.textW(slash)) / 2.0F, cy - 4.0F,
                    this.theme.textMuted(), 1.0F);
        }
    }

    private boolean topBarButtonClick(double mouseX, double mouseY)
    {
        if (this.closeBtnX >= 0 && mouseX >= this.closeBtnX && mouseX <= this.closeBtnX + this.closeBtnW
                && mouseY >= this.closeBtnY && mouseY <= this.closeBtnY + this.closeBtnH)
        {
            this.saveSelectionState();
            this.onClose();
            return true;
        }

        if (this.themeBtnX >= 0 && mouseX >= this.themeBtnX && mouseX <= this.themeBtnX + this.themeBtnW
                && mouseY >= this.themeBtnY && mouseY <= this.themeBtnY + this.themeBtnH)
        {
            this.toggleTheme();
            return true;
        }

        if (this.layoutBtnX >= 0 && mouseX >= this.layoutBtnX && mouseX <= this.layoutBtnX + this.layoutBtnW
                && mouseY >= this.layoutBtnY && mouseY <= this.layoutBtnY + this.layoutBtnH)
        {
            if (!this.isSearching())
            {
                this.layoutEditing = !this.layoutEditing;

                if (this.layoutEditing && this.uiMode != UiMetrics.Mode.SPLIT)
                {
                    this.detailOpen = true;
                }

                this.rebuild();
            }

            return true;
        }

        return false;
    }

    private void drawSidebarV2(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        final int sideW = this.sidebarW();

        if (sideW <= 0)
        {
            return;
        }

        final boolean rail = sideW <= UiMetrics.RAIL_W + 2;
        final int listTop = this.sidebarListTop();
        final int listBottom = this.sidebarListBottom();
        final List<String> keys = this.categoryKeys();
        this.clampSidebarScroll();
        final int scroll = Math.round(this.sidebarScroll);
        final int selIdx = this.indexOfKey(keys, this.selectedGroup);

        if (!rail)
        {
            this.drawTextScaled(graphics, this.tr("xcore.ui.category_label"), 16.0F, HEADER_H + 12.0F,
                    this.theme.textMuted(), 0.85F);
        }

        this.pushClip(graphics, 8, listTop, sideW - 8, listBottom);
        int y = listTop - scroll;

        if (selIdx >= 0)
        {
            final int targetY = listTop + selIdx * 30 - scroll;

            if (!rail)
            {
                this.sidebarPillTargetY = targetY;

                if (this.sidebarPillY < 0.0F || Math.abs(this.sidebarScrollTarget - this.sidebarScroll) > 0.25F)
                {
                    this.sidebarPillY = targetY;
                }

                d.roundedRect(8.0F, this.sidebarPillY, sideW - 16.0F, 28.0F, 5.0F, this.theme.accentSoft());
                d.roundedRect(8.0F, this.sidebarPillY + 6.0F, 2.0F, 16.0F, 1.0F, this.theme.accent());
            }
        }
        else
        {
            this.sidebarPillTargetY = -1.0F;
        }

        for (int i = 0; i < keys.size(); i++)
        {
            final String key = keys.get(i);
            final boolean selected = i == selIdx;
            final boolean hover = mouseX >= 8 && mouseX <= sideW - 8 && mouseY >= y && mouseY <= y + 28 && !selected;
            final String label = this.categoryLabel(key);

            if (rail)
            {
                if (selected)
                {
                    d.roundedRect(10.0F, y, 36.0F, 28.0F, 6.0F, this.theme.accentSoft());
                }
                else if (hover)
                {
                    d.roundedRect(10.0F, y, 36.0F, 28.0F, 6.0F, tint(this.raisedBg(), 0x99));
                }

                this.drawIcon(d, key == null ? "list" : "sliders", 28.0F, y + 14.0F,
                        selected ? this.theme.accent() : this.theme.textMuted());
            }
            else
            {
                if (hover)
                {
                    d.roundedRect(8.0F, y, sideW - 16.0F, 28.0F, 5.0F, tint(this.raisedBg(), 0x99));
                }

                this.drawTextScaled(graphics, label, 18.0F, y + 9.0F,
                        selected ? this.theme.text() : this.theme.textMuted(), selected ? 1.1F : 1.0F);
                final String cnt = String.valueOf(this.categoryCount(key));
                this.drawTextScaled(graphics, cnt, sideW - 16.0F - this.textW(cnt), y + 10.0F,
                        selected ? this.theme.accent() : this.theme.textMuted(), 1.0F);
            }

            y += 30;
        }

        this.popClip(graphics);
        this.drawSidebarScrollbarV2(d, listTop, listBottom, keys.size());

        if (!this.compactModal)
        {
            final int dy = this.panelH() - BOTTOM_H - 42;

            if (!rail)
            {
                d.rect(14.0F, dy, sideW - 28.0F, 1.0F, this.theme.divider());
                final String dl = this.showDebug ? this.tr("xcore.ui.debug_on") : this.tr("xcore.ui.debug_off");
                this.drawTextScaled(graphics, dl, 16.0F, dy + 15.0F, this.theme.textMuted(), 1.0F);
                final float tx = sideW - 16.0F - 28.0F;
                final float ty = dy + 11.0F;
                final boolean hov = mouseX >= tx - 4 && mouseX <= tx + 32 && mouseY >= ty - 4 && mouseY <= ty + 20;
                this.drawSwitchV2(d, tx, ty, this.showDebug, this.showDebug ? 1.0F : 0.0F);
                this.debugSwitchX = Math.round(tx - 4);
                this.debugSwitchY = Math.round(ty - 4);
                this.debugSwitchW = 36;
                this.debugSwitchH = 24;
            }
            else
            {
                d.rect(14.0F, dy, sideW - 28.0F, 1.0F, this.theme.divider());
                this.drawIcon(d, "bug", 28.0F, dy + 19.0F, this.showDebug ? this.theme.accent() : this.theme.textMuted());
                this.debugSwitchX = 12;
                this.debugSwitchY = dy + 6;
                this.debugSwitchW = 32;
                this.debugSwitchH = 24;
            }
        }
        else
        {
            this.debugSwitchX = -1;
        }
    }

    private int detailResetX = -1;
    private int detailResetY;
    private int detailResetW;
    private int detailResetH = 26;

    private int debugSwitchX = -1;
    private int debugSwitchY;
    private int debugSwitchW;
    private int debugSwitchH;

    private void drawSidebarScrollbarV2(GuiDraw2D d, int top, int bottom, int count)
    {
        final int view = bottom - top;
        final int content = count * 30;

        if (content <= view || view <= 0)
        {
            return;
        }

        final int x = this.sidebarW() - 7;
        final int thumbH = Math.max(18, view * view / content);
        final float max = Math.max(1.0F, content - view);
        final int thumbY = top + (int) ((view - thumbH) * this.sidebarScroll / max);
        d.roundedRect(x, top, 3.0F, view, 1.5F, tint(this.theme.textMuted(), 0x33));
        d.roundedRect(x, thumbY, 3.0F, thumbH, 1.5F, this.theme.textMuted());
    }

    private void drawFooterV2(GuiGraphics graphics, GuiDraw2D d)
    {
        final int H = this.panelH();
        final int y = H - BOTTOM_H;
        final int cy = y + BOTTOM_H / 2;
        final int keyBg = this.raisedBg();

        if (this.compactModal)
        {
            final String hint = this.hint.isEmpty() ? this.tr("xcore.ui.modal_hint") : this.hint;
            this.drawTextScaled(graphics, this.trimToScaled(hint, this.panelW() - 28, 1.0F), 14.0F, cy - 4.0F,
                    this.theme.textMuted(), 1.0F);
            return;
        }

        float x = 14.0F;
        x = this.drawFooterKey(graphics, d, x, cy, "↑", this.tr("xcore.ui.key_select"));
        x = this.drawFooterKey(graphics, d, x, cy, "↓", null);
        x = this.drawFooterKey(graphics, d, x, cy, "Enter", this.tr("xcore.ui.key_detail"));
        x = this.drawFooterKey(graphics, d, x, cy, "L", this.tr("xcore.ui.key_layout"));
        x = this.drawFooterKey(graphics, d, x, cy, "T", this.tr("xcore.ui.key_theme"));
        x = this.drawFooterKey(graphics, d, x, cy, "Esc", this.tr("xcore.ui.key_close"));

        final String suffix = " " + this.tr("xcore.ui.auto_save");
        final String countText = this.tr("xcore.ui.modified_count", this.modifiedCount());
        final int cw = this.textW(countText);
        final int sw = this.textW(suffix);
        final float rx = this.panelW() - 14.0F - cw - sw;
        this.drawTextScaled(graphics, countText, rx, cy - 4.0F, this.theme.accent(), 1.0F);
        this.drawTextScaled(graphics, "·" + suffix, rx + cw + 4.0F, cy - 4.0F, this.theme.textMuted(), 1.0F);
    }

    private float drawFooterKey(GuiGraphics graphics, GuiDraw2D d, float x, int cy, String key, String label)
    {
        final int kw = Math.max(14, this.textW(key) + 8);
        d.roundedRect(x, cy - 7.0F, kw, 14.0F, 4.0F, this.raisedBg());
        this.drawTextScaled(graphics, key, x + (kw - this.textW(key)) / 2.0F, cy - 4.0F, this.theme.textMuted(), 1.0F);
        x += kw + 4.0F;

        if (label != null)
        {
            this.drawTextScaled(graphics, label, x, cy - 4.0F, this.theme.textMuted(), 1.0F);
            x += this.textW(label) + 10.0F;
        }
        else
        {
            x += 4.0F;
        }

        return x;
    }

    private void drawContentAreaV2(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        switch (this.uiMode)
        {
            case SPLIT:
                this.drawComponentListV2(graphics, d, mouseX, mouseY);
                this.drawDetailPaneBg(d, false);
                this.content(graphics, d, mouseX, mouseY);
                this.drawDetailFooterV2(graphics, d, mouseX, mouseY);
                break;
            case DRAWER:
                this.drawComponentListV2(graphics, d, mouseX, mouseY);

                if (this.detailOpen)
                {
                    final int dx = this.detailPaneLeft();
                    d.rect(this.listPaneLeft(), HEADER_H, Math.max(0, dx - this.listPaneLeft()),
                            this.panelH() - HEADER_H - BOTTOM_H, 0x99000000);
                    this.drawDetailPaneBg(d, true);
                    this.content(graphics, d, mouseX, mouseY);
                    this.drawDetailFooterV2(graphics, d, mouseX, mouseY);
                }

                break;
            default:
                if (this.detailOpen)
                {
                    this.drawDetailPaneBg(d, false);
                    this.content(graphics, d, mouseX, mouseY);
                    this.drawDetailFooterV2(graphics, d, mouseX, mouseY);
                }
                else
                {
                    this.drawComponentListV2(graphics, d, mouseX, mouseY);
                }

                break;
        }
    }

    private void drawDetailFooterV2(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        this.detailResetX = -1;

        if (this.layoutEditing)
        {
            return;
        }

        final ConfigGroup group = this.selectedComponentGroup();

        if (group == null)
        {
            return;
        }

        final int H = this.panelH();
        final int y = H - BOTTOM_H - 40;
        final int left = this.listLeft();
        final int right = this.listRight();
        final int cy = y + 20;

        d.rect(this.detailPaneLeft() + 1.0F, y, this.panelW() - this.detailPaneLeft() - 1.0F, 1.0F, this.theme.divider());
        final int mods = this.countModified(group);
        final String leftText = this.tr("xcore.ui.detail_modified", mods);
        final float lw = this.drawTextScaled(graphics, leftText, left, cy - 4.0F,
                mods > 0 ? this.theme.accent() : this.theme.textMuted(), 1.0F);
        this.drawTextScaled(graphics, "· " + this.tr("xcore.ui.auto_save"), left + lw + 6.0F, cy - 4.0F,
                this.theme.textMuted(), 1.0F);

        final String label = this.tr("xcore.ui.reset_group");
        final int rw = this.textW(label) + 24;
        final int rx = right - rw;
        final int ry = cy - 13;
        final boolean hover = mouseX >= rx && mouseX <= rx + rw && mouseY >= ry && mouseY <= ry + 26;
        this.detailResetX = rx;
        this.detailResetY = ry;
        this.detailResetW = rw;
        this.detailResetH = 26;
        this.box(d, rx, ry, rw, 26.0F, 5.0F, hover ? raisedBg() : this.raisedBg(), this.theme.divider());
        this.drawTextScaled(graphics, label, rx + 12.0F, cy - 4.0F, hover ? this.theme.text() : this.theme.textMuted(), 1.0F);
        this.drawHoldProgress(d, rx, ry, rw, 26.0F, "group_reset:" + group.id());
    }

    private void drawDetailPaneBg(GuiDraw2D d, boolean drawer)
    {
        final int x = this.detailPaneLeft();
        final int w = this.panelW() - x;
        final int h = this.panelH() - HEADER_H - BOTTOM_H;
        d.rect(x, HEADER_H, w, h, this.paneBg());
        d.rect(x, HEADER_H, 1.0F, h, drawer ? this.theme.border() : this.theme.divider());

        if (drawer)
        {
            d.rect(x - 6.0F, HEADER_H, 6.0F, h, 0x33000000);
        }
    }

    private void drawComponentListV2(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        final int paneL = this.listPaneLeft();
        final int paneR = this.listPaneRight();
        final int left = this.componentPaneLeft();
        final int right = this.componentPaneRight();
        final int top = this.componentPaneTop();
        final int bottom = this.componentPaneBottom();
        final int total = this.visibleComponentOrder().size();

        this.drawTextScaled(graphics, this.tr("xcore.ui.list_header", total), paneL + 16.0F, top + 12.0F,
                this.theme.textMuted(), 1.0F);
        final String sort = this.layoutEditing ? this.tr("xcore.ui.layout_editing") : this.tr("xcore.ui.default_order");
        this.drawTextScaled(graphics, sort, paneR - 16.0F - this.textW(sort), top + 12.0F,
                this.layoutEditing ? this.theme.accent() : this.theme.textMuted(), 1.0F);

        this.clampComponentScroll();
        this.pushClip(graphics, paneL, top, paneR, bottom);

        if (this.componentRows.isEmpty())
        {
            this.drawTextScaled(graphics, this.tr("xcore.ui.empty_components"), left + 4.0F, top + 48.0F,
                    this.theme.textMuted(), 1.0F);
        }

        if (this.layoutEditing)
        {
            final int by = top + 36;
            d.roundedRect(left, by, right - left, 30.0F, 6.0F, this.theme.accentSoft());
            d.roundedRect(left, by, 2.0F, 30.0F, 1.0F, this.theme.accent());
            this.drawTextScaled(graphics, this.tr("xcore.ui.layout_banner"), left + 12.0F, by + 11.0F,
                    this.theme.accent(), 1.0F);
        }

        for (final ComponentRow row : this.componentRows)
        {
            final int y = (int) (top + row.y - this.componentScroll);

            if (y + row.h < top || y > bottom)
            {
                continue;
            }

            if (row.kind == ComponentRow.CATEGORY)
            {
                this.drawListSectionLabel(graphics, d, left, right, y, row.h, this.categoryLabel("#" + row.categoryId), 0);
                continue;
            }

            if (row.kind == ComponentRow.PINNED)
            {
                this.drawListSectionLabel(graphics, d, left, right, y, row.h, this.tr("xcore.ui.pinned"), 0);
                continue;
            }

            if (row.kind == ComponentRow.HIDDEN_HEADER)
            {
                final boolean hover = mouseX >= left && mouseX <= right && mouseY >= y && mouseY <= y + row.h;

                if (hover)
                {
                    d.roundedRect(left, y + 2.0F, right - left, row.h - 4.0F, 6.0F, tint(this.raisedBg(), 0x99));
                }

                final int cy = y + row.h / 2;

                if (this.hiddenComponentsExpanded)
                {
                    this.drawIcon(d, "chevDown", left + 12.0F, cy, this.theme.textMuted());
                }
                else
                {
                    this.drawIcon(d, "chevRight", left + 12.0F, cy, this.theme.textMuted());
                }

                this.drawTextScaled(graphics, this.tr("xcore.ui.hidden_components", row.hiddenCount), left + 24.0F,
                        cy - 4.0F, this.theme.textMuted(), 1.0F);
                continue;
            }

            this.drawComponentRowV2(graphics, d, row, y, left, right, mouseX, mouseY);
        }

        if (this.componentDragActive && this.componentDropY >= 0)
        {
            d.roundedRect(left, this.componentDropY - 1.0F, right - left, 2.0F, 1.0F, this.theme.accent());
            d.circle(left - 1.0F, this.componentDropY, 3.5F, 0.0F, this.theme.accent());
        }

        this.popClip(graphics);

        if (this.componentContentHeight > bottom - top)
        {
            final int x = paneR - 6;
            final int trackH = bottom - top;
            final int thumbH = Math.max(18, trackH * trackH / this.componentContentHeight);
            final int maxScroll = Math.max(1, this.componentContentHeight - trackH);
            final int thumbY = top + (int) ((trackH - thumbH) * this.componentScroll / maxScroll);
            d.roundedRect(x, top, 3.0F, trackH, 1.5F, tint(this.theme.textMuted(), 0x22));
            d.roundedRect(x, thumbY, 3.0F, thumbH, 1.5F, tint(this.theme.textMuted(), 0xCC));
        }
    }

    private void drawListSectionLabel(GuiGraphics graphics, GuiDraw2D d, int left, int right, int y, int h,
            String label, int extraPad)
    {
        final int cy = y + h / 2;
        this.drawTextScaled(graphics, label, left + 2.0F, cy - 4.0F, this.theme.textMuted(), 0.9F);
        final int lw = this.textWS(label, 0.9F);
        d.rect(left + lw + 10.0F, cy, Math.max(0, right - left - lw - 10.0F), 1.0F, this.theme.divider());
    }

    private void drawComponentRowV2(GuiGraphics graphics, GuiDraw2D d, ComponentRow row, int y, int left, int right,
            int mouseX, int mouseY)
    {
        final ConfigGroup group = row.group;
        final int h = row.h;
        final boolean hidden = row.kind == ComponentRow.HIDDEN_GROUP;
        final String componentId = "group:" + group.id();
        final boolean feature = group.feature();
        final boolean enabled = !feature || this.store.get(group.enabledId()).asBoolean();
        final boolean selected = componentId.equals(this.selectedComponentId) && !hidden;
        final boolean dragging = this.componentDragActive && group.id().equals(this.componentDragId);
        final boolean hover = mouseX >= left && mouseX <= right && mouseY >= y && mouseY <= y + h;
        final float x0 = left;
        final float x1 = right;
        final float cy = y + h / 2.0F;

        if (dragging)
        {
            d.roundedRect(x0, y + 1.0F, x1 - x0, h - 2.0F, 6.0F, tint(this.raisedBg(), 0xFF));
            d.roundedOutline(x0, y + 1.0F, x1 - x0, h - 2.0F, 6.0F, 1.0F, this.accentLine());
        }
        else if (selected)
        {
            d.roundedRect(x0, y + 1.0F, x1 - x0, h - 2.0F, 6.0F, this.raisedBg());
            d.roundedOutline(x0, y + 1.0F, x1 - x0, h - 2.0F, 6.0F, 1.0F, this.theme.divider());
            d.roundedRect(x0 + 0.5F, y + 9.0F, 2.0F, h - 18.0F, 1.0F, this.theme.accent());
        }
        else if (hover)
        {
            d.roundedRect(x0, y + 1.0F, x1 - x0, h - 2.0F, 6.0F, tint(this.raisedBg(), 0x99));
        }

        float tx = x0 + 10.0F;

        if (this.layoutEditing)
        {
            this.drawIcon(d, "grip", x0 + 10.0F, cy, this.theme.textMuted());
            tx = x0 + 22.0F;
        }

        final float tile = 26.0F;
        d.roundedRect(tx, cy - tile / 2.0F, tile, tile, 6.0F, selected ? raisedBg() : raisedBg());
        this.drawIcon(d, this.componentIconKey(group), tx + tile / 2.0F, cy,
                selected ? this.theme.text() : this.theme.textMuted());

        final float nameX = tx + tile + 10.0F;
        float tailStart = x1 - 8.0F;

        if (this.layoutEditing)
        {
            tailStart = right - 62.0F;
        }
        else if (feature)
        {
            tailStart = right - 42.0F;
        }

        final int nameMax = Math.max(40, Math.round(tailStart - nameX - 8.0F));
        final String name = this.groupLabelOf(group);
        final int nameColor = hidden ? this.theme.textMuted() : (enabled ? this.theme.text() : this.theme.textMuted());
        this.drawTextScaled(graphics, this.trimToScaled(name, nameMax, 1.18F), nameX, cy - 12.0F, nameColor, 1.18F);

        final int itemCount = this.visibleOptions(group.id()).size() + (feature ? 1 : 0);
        final int modCount = this.countModified(group);
        String sub = this.tr("xcore.ui.items_count", itemCount);

        if (modCount > 0)
        {
            sub = sub + " · " + this.tr("xcore.ui.items_modified", modCount);
        }

        this.drawTextScaled(graphics, this.trimToScaled(sub, nameMax, 1.0F), nameX, cy + 3.0F,
                modCount > 0 ? this.theme.accent() : this.theme.textMuted(), 1.0F);

        if (this.layoutEditing)
        {
            final int span = this.componentSpan(group);
            final int maxSpan = this.componentMaxSpan(group);
            this.drawIcon(d, span >= 2 ? "box" : "layout", right - 50.0F, cy, span >= 2 ? this.theme.accent() : this.theme.textMuted());
            this.drawIcon(d, this.componentPinned(group) ? "star" : "starOff", right - 31.0F, cy,
                    this.componentPinned(group) ? this.theme.accent() : this.theme.textMuted());
            this.drawIcon(d, "eyeOff", right - 13.0F, cy, this.theme.textMuted());
            return;
        }

        if (feature)
        {
            final float swX = right - 34.0F;
            final String bind = this.store.get(group.keybindId()).asString();

            if (bind != null && !bind.isEmpty())
            {
                final int cw = Math.max(20, this.textW(bind) + 12);
                this.drawChip(graphics, d, swX - 8.0F - cw, cy - 9.0F, cw, 18.0F, bind, true);
            }

            final float anim = this.toggleShown(group.enabledId(), enabled);
            this.drawSwitchV2(d, swX, cy - 8.0F, enabled, anim);
        }
        else
        {
            this.drawIcon(d, "chevRight", right - 14.0F, cy, this.theme.textMuted());
        }
    }

    private void drawDetailHeaderV2(GuiGraphics graphics, GuiDraw2D d, Row row, int y, int left, int right,
            int mouseX, int mouseY)
    {
        if (this.layoutEditing)
        {
            this.drawInspectorV2(graphics, d, row, y, left, right, mouseX, mouseY);
            return;
        }

        final ConfigGroup group = row.group;
        final boolean feature = group.feature();
        final float tx = left;
        final float ty = y + 14.0F;
        final String title = this.groupLabelOf(group);
        final float tw = this.drawTextScaled(graphics, title, tx, ty, this.theme.text(), 1.6F);
        float bx = tx + tw + 8.0F;
        final String badge = this.tr(feature ? "xcore.ui.badge_feature" : "xcore.ui.badge_section");
        final int bw = this.textW(badge) + 12;
        d.roundedRect(bx, ty + 1.0F, bw, 14.0F, 4.0F, feature ? this.theme.accentSoft() : this.raisedBg());
        this.drawTextScaled(graphics, badge, bx + 6.0F, ty + 4.0F,
                feature ? this.theme.accent() : this.theme.textMuted(), 1.0F);
        bx += bw + 6.0F;

        if (this.componentPinned(group))
        {
            final String pin = this.tr("xcore.ui.pinned");
            final int pw = this.textW(pin) + 26;
            d.roundedRect(bx, ty + 1.0F, pw, 14.0F, 4.0F, this.raisedBg());
            this.drawIcon(d, "pin", bx + 9.0F, ty + 8.0F, this.theme.accent());
            this.drawTextScaled(graphics, pin, bx + 16.0F, ty + 4.0F, this.theme.accent(), 1.0F);
        }

        final String desc = this.groupCommentText(group);

        if (!desc.isEmpty())
        {
            this.drawWrappedV2(graphics, desc, tx, ty + 24.0F, right - left, 2, this.theme.textMuted());
        }

        if (feature)
        {
            final int cy = y + 84;
            final int resetW = 74;
            final int resetX = this.listRight() - resetW;
            final int bindW = this.featureKeybindW();
            final int triggerW = this.featureTriggerW(group.settingsId());
            final int toggleX = this.featureToggleX();
            final int keybindX = this.featureKeybindX();
            final int triggerX = this.featureTriggerX(group);
            final boolean enabled = this.store.get(group.enabledId()).asBoolean();

            final String en = this.tr("xcore.ui.enable_label");
            this.drawTextScaled(graphics, en, toggleX - 8.0F - this.textW(en), cy - 4.0F, this.theme.textMuted(), 1.0F);
            final float anim = this.toggleShown(group.enabledId(), enabled);
            this.drawSwitchV2(d, toggleX, cy - 8.0F, enabled, anim);

            final String hk = this.tr("xcore.ui.keybind_label");
            this.drawTextScaled(graphics, hk, keybindX - 8.0F - this.textW(hk), cy - 4.0F, this.theme.textMuted(), 1.0F);
            final String bind = this.store.get(group.keybindId()).asString();
            final boolean capturing = group.keybindId().equals(this.captureId);
            final String bindText = capturing ? this.captureChordText()
                    : (bind.isEmpty() ? this.tr("xcore.ui.keybind_unset") : bind);
            this.drawChip(graphics, d, keybindX, cy - 10.0F, bindW, 20.0F, this.trimToScaled(bindText, bindW - 12, 1.0F), true);

            final String trg = this.tr("xcore.ui.trigger_label");
            this.drawTextScaled(graphics, trg, triggerX - 8.0F - this.textW(trg), cy - 4.0F, this.theme.textMuted(), 1.0F);
            final KeybindSettings settings = this.store.get(group.settingsId()).asKeybindSettings();
            final boolean triggerOpen = group.settingsId().equals(this.captureSettingsId);
            final String triggerText = this.triggerText(settings);
            this.box(d, triggerX, cy - 10.0F, triggerW, 20.0F, 10.0F, this.raisedBg(),
                    triggerOpen ? this.accentLine() : this.theme.divider());
            this.drawTextScaled(graphics, this.trimToScaled(triggerText, triggerW - 12, 1.0F), triggerX + 7.0F,
                    cy - 4.0F, this.theme.textMuted(), 1.0F);

            this.box(d, resetX, cy - 13.0F, resetW, 26.0F, 5.0F, this.raisedBg(), this.theme.divider());
            this.drawTextScaled(graphics, this.tr("xcore.ui.hold_reset"), resetX + (resetW - this.textW(this.tr("xcore.ui.hold_reset"))) / 2.0F,
                    cy - 4.0F, this.theme.textMuted(), 1.0F);
            this.drawHoldProgress(d, resetX, cy - 13.0F, resetW, 26.0F, "group_reset:" + group.id());
        }
        else
        {
            final String label = this.tr("xcore.ui.reset_group");
            final int rw = this.textW(label) + 24;
            final int rx = this.listRight() - rw;
            final int ry = y + row.h - 34;
            final boolean hov = mouseX >= rx && mouseX <= rx + rw && mouseY >= ry && mouseY <= ry + 24;
            this.box(d, rx, ry, rw, 24.0F, 5.0F, hov ? raisedBg() : this.raisedBg(), this.theme.divider());
            this.drawTextScaled(graphics, label, rx + 12.0F, ry + 8.0F, this.theme.textMuted(), 1.0F);
            this.drawHoldProgress(d, rx, ry, rw, 24.0F, "group_reset:" + group.id());
        }

        d.rect(left, y + row.h - 1.0F, right - left, 1.0F, this.theme.divider());
    }

    private void drawInspectorV2(GuiGraphics graphics, GuiDraw2D d, Row row, int y, int left, int right,
            int mouseX, int mouseY)
    {
        final ConfigGroup group = row.group;
        final List<ConfigGroup> order = this.visibleComponentOrder();
        final int position = order.indexOf(group) + 1;
        final int span = this.componentSpan(group);
        final int maxSpan = this.componentMaxSpan(group);
        final boolean pinned = this.componentPinned(group);
        final float x = left;
        final int w = right - left;

        this.drawTextScaled(graphics, this.tr("xcore.ui.inspector_title"), x, y + 14.0F, this.theme.text(), 1.5F);
        final int tw = this.textWS(this.tr("xcore.ui.inspector_title"), 1.5F);
        final String badge = this.tr("xcore.ui.badge_layout");
        final int bw = this.textW(badge) + 12;
        d.roundedRect(x + tw + 8.0F, y + 15.0F, bw, 14.0F, 4.0F, this.theme.accentSoft());
        this.drawTextScaled(graphics, badge, x + tw + 14.0F, y + 18.0F, this.theme.accent(), 1.0F);
        this.drawWrappedV2(graphics, this.tr("xcore.ui.inspector_desc"), x, y + 38.0F, w, 2, this.theme.textMuted());

        final int cardY = y + 66;
        final int cardH = 216;
        d.roundedRect(x, cardY, w, cardH, 8.0F, this.panelBg());
        d.roundedOutline(x, cardY, w, cardH, 8.0F, 1.0F, this.theme.divider());
        final int rowH = 34;
        float ry = cardY + 8.0F;

        this.drawInspectorKV(graphics, d, x + 14.0F, ry, w - 28.0F, this.tr("xcore.ui.inspector_current"), null);
        final String name = this.groupLabelOf(group);
        final float nx = x + w - 14.0F - this.textW(name) - 26.0F;
        d.roundedRect(nx, ry + 7.0F, 20.0F, 20.0F, 5.0F, this.raisedBg());
        this.drawIcon(d, this.componentIconKey(group), nx + 10.0F, ry + 17.0F, this.theme.text());
        this.drawTextScaled(graphics, name, nx + 26.0F, ry + 11.0F, this.theme.text(), 1.0F);
        ry += rowH;
        d.rect(x + 14.0F, ry, w - 28.0F, 1.0F, this.theme.divider());

        final String cat = this.tr("xcore.ui.all");
        final String posText = this.tr("xcore.ui.inspector_position_value", position);
        this.drawInspectorKV(graphics, d, x + 14.0F, ry, w - 28.0F, this.tr("xcore.ui.inspector_position"), posText);
        ry += rowH;
        d.rect(x + 14.0F, ry, w - 28.0F, 1.0F, this.theme.divider());

        this.drawInspectorKV(graphics, d, x + 14.0F, ry, w - 28.0F, this.tr("xcore.ui.inspector_span"), null);
        final String s1 = this.tr("xcore.ui.span_half");
        final String s2 = this.tr("xcore.ui.span_full");
        final int segH = 24;
        final int w1 = this.textW(s1) + 16;
        final int w2 = this.textW(s2) + 16;
        final int segW = w1 + w2 + 4;
        final int segX = Math.round(x + w - 14.0F - segW);
        final int segY = Math.round(ry + 5.0F);
        d.roundedRect(segX, segY, segW, segH, 5.0F, this.raisedBg());
        this.inspectorSpan1X = segX;
        this.inspectorSpan1Y = segY;
        this.inspectorSpan1W = w1;
        this.inspectorSpan2X = segX + w1 + 2;
        this.inspectorSpan2W = w2;
        this.inspectorSpanH = segH;

        if (span < 2)
        {
            d.roundedRect(segX + 2.0F, segY + 2.0F, w1, segH - 4.0F, 4.0F, this.theme.accentSoft());
        }
        else
        {
            d.roundedRect(segX + w1 + 2.0F, segY + 2.0F, w2, segH - 4.0F, 4.0F, this.theme.accentSoft());
        }

        this.drawTextScaled(graphics, s1, segX + 2.0F + (w1 - this.textW(s1)) / 2.0F, segY + 8.0F,
                span < 2 ? this.theme.accent() : this.theme.textMuted(), 1.0F);
        this.drawTextScaled(graphics, s2, segX + w1 + 4.0F + (w2 - this.textW(s2)) / 2.0F, segY + 8.0F,
                span >= 2 ? this.theme.accent() : this.theme.textMuted(), 1.0F);
        ry += rowH;
        d.rect(x + 14.0F, ry, w - 28.0F, 1.0F, this.theme.divider());

        this.drawInspectorKV(graphics, d, x + 14.0F, ry, w - 28.0F, this.tr("xcore.ui.inspector_pin"), null);
        this.inspectorPinX = Math.round(x + w - 14.0F - INSPECTOR_SWITCH_W);
        this.inspectorPinY = Math.round(ry + 9.0F);
        this.drawSwitchV2(d, this.inspectorPinX, this.inspectorPinY, pinned, pinned ? 1.0F : 0.0F);
        ry += rowH;
        d.rect(x + 14.0F, ry, w - 28.0F, 1.0F, this.theme.divider());

        this.drawInspectorKV(graphics, d, x + 14.0F, ry, w - 28.0F, this.tr("xcore.ui.inspector_hide"), null);
        this.inspectorHideX = Math.round(x + w - 14.0F - INSPECTOR_SWITCH_W);
        this.inspectorHideY = Math.round(ry + 9.0F);
        this.drawSwitchV2(d, this.inspectorHideX, this.inspectorHideY, false, 0.0F);

        final int btnY = cardY + cardH + 12;
        final int btnH = 28;
        final int halfW = (w - 10) / 2;
        final boolean h1 = mouseX >= x && mouseX <= x + halfW && mouseY >= btnY && mouseY <= btnY + btnH;
        final boolean h2 = mouseX >= x + halfW + 10 && mouseX <= x + w && mouseY >= btnY && mouseY <= btnY + btnH;
        this.inspectorRestoreX = Math.round(x);
        this.inspectorRestoreY = btnY;
        this.inspectorRestoreW = halfW;
        this.inspectorRestoreH = btnH;
        this.inspectorResetAllX = Math.round(x + halfW + 10);
        this.inspectorResetAllY = btnY;
        this.inspectorResetAllW = w - halfW - 10;
        this.inspectorResetAllH = btnH;

        this.box(d, x, btnY, halfW, btnH, 5.0F, h1 ? raisedBg() : this.raisedBg(), this.theme.divider());
        final String r1 = this.tr("xcore.ui.inspector_restore");
        this.drawIcon(d, "reset", x + 14.0F, btnY + btnH / 2.0F, this.theme.textMuted());
        this.drawTextScaled(graphics, r1, x + 24.0F, btnY + 10.0F, this.theme.text(), 1.0F);

        this.box(d, x + halfW + 10.0F, btnY, w - halfW - 10, btnH, 5.0F, h2 ? tint(this.theme.danger(), 0x22) : this.raisedBg(),
                tint(this.theme.danger(), 0x55));
        final String r2 = this.tr("xcore.ui.inspector_reset_all");
        this.drawTextScaled(graphics, r2, x + halfW + 10.0F + ((w - halfW - 10) - this.textW(r2)) / 2.0F, btnY + 10.0F,
                this.theme.danger(), 1.0F);
        this.drawHoldProgress(d, this.inspectorRestoreX, btnY, halfW, btnH, "layout_reset:group:" + group.id());
        this.drawHoldProgress(d, this.inspectorResetAllX, btnY, this.inspectorResetAllW, btnH, "layout_reset_all");

        float ty = btnY + btnH + 16.0F;
        ty = this.drawInspectorTip(graphics, d, x, ty, w, this.tr("xcore.ui.tip_drag"), null);
        ty = this.drawInspectorTip(graphics, d, x, ty, w, this.tr("xcore.ui.tip_move"), new String[] {"Shift", "↑", "↓"});
        ty = this.drawInspectorTip(graphics, d, x, ty, w, this.tr("xcore.ui.tip_pin_hide"), new String[] {"P", "H"});
        ty = this.drawInspectorTip(graphics, d, x, ty, w, this.tr("xcore.ui.tip_done"), new String[] {"Esc"});
    }

    private void drawInspectorKV(GuiGraphics graphics, GuiDraw2D d, float x, float y, float w, String key, String value)
    {
        this.drawTextScaled(graphics, key, x, y + 11.0F, this.theme.textMuted(), 1.0F);

        if (value != null)
        {
            this.drawTextScaled(graphics, value, x + w - this.textW(value), y + 11.0F, this.theme.text(), 1.0F);
        }
    }

    private float drawInspectorTip(GuiGraphics graphics, GuiDraw2D d, float x, float y, float w, String text,
            String[] keys)
    {
        float kx = x;

        if (keys != null)
        {
            for (final String key : keys)
            {
                final int kw = Math.max(14, this.textW(key) + 8);
                d.roundedRect(kx, y - 1.0F, kw, 14.0F, 4.0F, this.raisedBg());
                this.drawTextScaled(graphics, key, kx + (kw - this.textW(key)) / 2.0F, y + 2.0F, this.theme.textMuted(), 1.0F);
                kx += kw + 3.0F;
            }

            kx += 4.0F;
        }
        else
        {
            this.drawIcon(d, "grip", kx + 4.0F, y + 6.0F, this.theme.textMuted());
            kx += 14.0F;
        }

        this.drawTextScaled(graphics, this.trimToScaled(text, Math.round(x + w - kx), 1.0F), kx, y + 2.0F,
                this.theme.textMuted(), 1.0F);
        return y + 22.0F;
    }

    private void drawRowSetV2(GuiGraphics graphics, GuiDraw2D d, List<Row> rowSet, float scrollValue, int offset,
            int left, int right, int top, int bottom, int mouseX, int mouseY)
    {
        for (final Row row : rowSet)
        {
            final int y = (int) (top + row.y - scrollValue + offset);

            if (row.header)
            {
                if (row.detailHeader)
                {
                    if (y + row.h < top || y > bottom)
                    {
                        continue;
                    }

                    this.drawDetailHeaderV2(graphics, d, row, y, left, right, mouseX, mouseY);
                }

                continue;
            }

            if (this.layoutEditing)
            {
                continue;
            }

            if (y + row.h < top || y > bottom)
            {
                continue;
            }

            this.optionRowV2(graphics, d, row, y, left, right, mouseX, mouseY);
        }
    }

    private void optionRowV2(GuiGraphics graphics, GuiDraw2D d, Row row, int y, int left, int right,
            int mouseX, int mouseY)
    {
        final OptionSpec spec = row.spec;
        final int baseH = this.baseHeight(spec);
        final int cy = y + baseH / 2;
        final boolean disabled = this.isDisabled(spec);
        final boolean dangerous = spec.has(OptionFlag.DANGEROUS);
        final boolean listKind = spec.kind() == OptionKind.LIST || spec.kind() == OptionKind.STRING_LIST
                || spec.kind() == OptionKind.STRUCTURED_LIST;
        final boolean hover = mouseX >= left - 4 && mouseX <= right + 4 && mouseY >= y && mouseY <= y + row.h
                && this.popupOpen() == false;

        if (hover)
        {
            d.roundedRect(left - 4.0F, y + 1.0F, right - left + 8.0F, baseH - 2.0F, 4.0F, tint(this.raisedBg(), 0x66));
        }

        final boolean modified = this.store.isModified(spec.id());
        final String label = this.labelOf(spec);
        final float labelX = left;
        final int labelMax = Math.max(40, this.controlX() - left - 14);

        if (listKind)
        {
            if (this.listAnimOf(spec.id()) > 0.5F)
            {
                this.drawIcon(d, "chevDown", labelX + 5.0F, cy, this.theme.textMuted());
            }
            else
            {
                this.drawIcon(d, "chevRight", labelX + 5.0F, cy, this.theme.textMuted());
            }
        }

        final float lx = listKind ? labelX + 14.0F : labelX;
        final float lw = this.drawTextScaled(graphics, this.trimToScaled(label, labelMax - (listKind ? 14 : 0), 1.1F),
                lx, cy - 5.0F, disabled ? this.theme.textMuted() : (dangerous ? this.theme.danger() : this.theme.text()), 1.1F);

        if (modified)
        {
            d.circle(lx + lw + 7.0F, cy, 2.6F, 0.0F, this.theme.accent());
        }

        if (listKind)
        {
            this.control(graphics, d, spec, y, left, right, mouseX, mouseY);
        }
        else
        {
            this.controlV2(graphics, d, spec, y, left, right, mouseX, mouseY);
        }

        final int aw = this.actionW();
        final int resetX = this.resetX();
        final int btnY = cy - aw / 2;
        final boolean inBtn = mouseY >= btnY && mouseY <= btnY + aw && mouseX >= resetX && mouseX <= resetX + aw
                && !this.popupOpen();
        final boolean active = modified || this.hasUndo(spec.id());

        if (active || hover)
        {
            if (inBtn)
            {
                d.roundedRect(resetX, btnY, aw, aw, 4.0F, this.raisedBg());
            }

            this.drawIcon(d, "reset", resetX + aw / 2.0F, cy, inBtn ? this.theme.text() : (active ? this.theme.accent() : this.theme.textMuted()));
        }

        if (this.keyboardFocused(row))
        {
            this.drawKeyboardFocus(d, left, y, right, baseH);
        }

        d.rect(left, y + baseH - 1.0F, right - left, 1.0F, this.theme.divider());

        if (listKind && this.listAnimOf(spec.id()) > 0.001F)
        {
            this.expandedEntries(graphics, d, spec, row, y, left, right, mouseX, mouseY);
        }
    }

    private void controlV2(GuiGraphics graphics, GuiDraw2D d, OptionSpec spec, int y, int left, int right,
            int mouseX, int mouseY)
    {
        final OptionValue value = this.store.get(spec.id());
        final int x = this.controlX();
        final int cr = this.controlRight();
        final int cw = Math.max(40, cr - x);
        final int cy = y + this.baseHeight(spec) / 2;

        switch (spec.kind())
        {
            case BOOLEAN:
            {
                final boolean on = value.asBoolean();
                final float anim = this.toggleShown(spec.id(), on);
                this.drawSwitchV2(d, cr - 28.0F, cy - 8.0F, on, anim);
                break;
            }
            case BOOLEAN_KEY:
            {
                final boolean on = value.asBoolean();
                final float anim = this.toggleShown(spec.id(), on);
                final int tx = cr - 28;
                this.drawSwitchV2(d, tx, cy - 8.0F, on, anim);
                final int bx = x;
                final int bindW = Math.max(40, tx - 8 - bx);
                final String bindId = spec.hotkeyId();
                final boolean has = bindId != null && this.schema.find(bindId) != null;
                final boolean capturing = bindId != null && bindId.equals(this.captureId);
                final String chord = has ? this.store.get(bindId).asString() : "";
                final String text = !has ? this.tr("xcore.ui.keybind_missing")
                        : capturing ? this.captureChordText()
                        : (chord.isEmpty() ? this.tr("xcore.ui.keybind_unset") : chord);
                this.box(d, bx, cy - 11.0F, bindW, 22.0F, 5.0F, this.raisedBg(),
                        capturing ? this.accentLine() : this.theme.divider());
                this.drawTextScaled(graphics, this.trimToScaled(text, bindW - 12, 1.0F), bx + 7.0F, cy - 4.0F,
                        capturing ? this.theme.accent() : this.theme.text(), 1.0F);
                break;
            }
            case INT:
            case DOUBLE:
            {
                final boolean inputMode = this.numberInput(spec);
                final int nx = this.numberLeft();
                final int trackW = 150;
                final int btnX = cr - this.numToggleW();

                if (inputMode)
                {
                    final int w = trackW;
                    final boolean editing = spec.id().equals(this.editId);
                    this.box(d, nx, cy - 12.0F, w, 24.0F, 5.0F, this.raisedBg(),
                            editing ? this.accentLine() : this.theme.divider());
                    final String text = editing ? (this.editBuffer == null ? "" : this.editBuffer)
                            : this.numberText(spec, value);
                    this.recordTextField(spec.id(), text, nx + 7, cy - 4, w - 14, 96);

                    if (editing)
                    {
                        this.drawTextSelection(graphics, d, spec.id(), this.editBuffer, nx + 7, cy - 4, w - 14);
                        this.drawTextScaled(graphics, this.editBuffer, nx + 7.0F, cy - 4.0F, this.theme.text(), 1.0F);
                        final int caret = nx + 7 + this.textW(this.editBuffer.substring(0,
                                Math.min(this.editCursor, this.editBuffer.length())));
                        final int caretH = this.caretHeight();
                        d.rect(caret, cy - caretH / 2.0F, 1.0F, caretH, this.theme.accent());
                    }
                    else
                    {
                        this.drawTextScaled(graphics, this.trimToScaled(text, w - 14, 1.0F), nx + 7.0F, cy - 4.0F,
                                this.theme.text(), 1.0F);
                    }

                    final String sl = this.tr("xcore.ui.slider");
                    this.drawTextScaled(graphics, sl, cr - this.textW(sl), cy - 4.0F, this.theme.textMuted(), 1.0F);
                    break;
                }

                final Float shown = this.shownRatio.get(spec.id());
                final boolean dragging = spec.id().equals(this.dragId);
                final OptionValue preview = dragging ? this.dragPreview.get(spec.id()) : null;
                final OptionValue shownValue = preview == null ? value : preview;
                final double ratio = dragging || shown == null ? spec.ratioOf(shownValue) : shown.floatValue();
                final float fillW = Math.max(2.0F, (float) (trackW * ratio));
                d.roundedRect(nx, cy - 1.5F, trackW, 3.0F, 1.5F, this.trackOff());
                d.roundedRect(nx, cy - 1.5F, fillW, 3.0F, 1.5F, this.theme.accent());
                d.circle(nx + fillW, cy, dragging ? 5.6F : 5.0F, 0.0F, 0x33000000);
                d.circle(nx + fillW, cy, dragging ? 5.2F : 4.6F, 0.0F, this.knobColor());

                final String number = this.numberText(spec, shownValue);
                this.drawTextScaled(graphics, number, cr - this.textW(number), cy - 4.0F, this.theme.text(), 1.0F);
                break;
            }
            case ENUM:
            {
                final int index = value.asEnumIndex();
                final String name = index >= 0 && index < spec.enumNames().size()
                        ? this.tr(spec.enumLabel(index)) : "?";
                final boolean open = spec.id().equals(this.dropId);
                final int sw = Math.min(cw, 160);
                final int sx = cr - sw;
                this.box(d, sx, cy - 12.0F, sw, 24.0F, 5.0F, this.raisedBg(), open ? this.accentLine() : this.theme.divider());
                this.drawTextScaled(graphics, this.trimToScaled(name, sw - 28, 1.0F), sx + 8.0F, cy - 4.0F, this.theme.text(), 1.0F);
                this.drawIcon(d, "chevDown", sx + sw - 12.0F, cy, this.theme.textMuted());
                break;
            }
            case COLOR:
            {
                final int argb = value.asColor();
                final String hex = String.format("#%06X", Integer.valueOf(argb & 0x00FFFFFF));
                final int sw = 122;
                final int sx = cr - sw;
                this.box(d, sx, cy - 12.0F, sw, 24.0F, 5.0F, this.raisedBg(), this.theme.divider());
                d.roundedRect(sx + 5.0F, cy - 7.0F, 14.0F, 14.0F, 3.0F, argb | 0xFF000000);
                d.roundedOutline(sx + 5.0F, cy - 7.0F, 14.0F, 14.0F, 3.0F, 1.0F, 0x33FFFFFF);
                this.drawTextScaled(graphics, hex, sx + 25.0F, cy - 4.0F, this.theme.text(), 1.0F);
                break;
            }
            case STRING:
            {
                final boolean editing = spec.id().equals(this.editId);
                final int sw = Math.min(cw, 170);
                final int sx = cr - sw;
                this.box(d, sx, cy - 12.0F, sw, 24.0F, 5.0F, this.raisedBg(), editing ? this.accentLine() : this.theme.divider());
                this.recordTextField(spec.id(), editing ? this.editBuffer : value.asString(), sx + 8, cy - 4, sw - 16, 96);

                if (editing)
                {
                    this.drawTextSelection(graphics, d, spec.id(), this.editBuffer, sx + 8, cy - 4, sw - 16);
                    this.drawTextScaled(graphics, this.editBuffer, sx + 8.0F, cy - 4.0F, this.theme.text(), 1.0F);
                    final int caret = sx + 8 + this.textW(this.editBuffer.substring(0,
                            Math.min(this.editCursor, this.editBuffer.length())));
                    final int caretH = this.caretHeight();
                    d.rect(caret, cy - caretH / 2.0F, 1.0F, caretH, this.theme.accent());
                }
                else
                {
                    this.drawTextScaled(graphics, this.trimToScaled(value.asString(), sw - 16, 1.0F), sx + 8.0F, cy - 4.0F,
                            this.theme.text(), 1.0F);
                }

                break;
            }
            case KEYBIND:
            {
                final boolean capturing = spec.id().equals(this.captureId);
                final String chord = value.asString();
                final int sw = Math.min(cw, 150);
                final int sx = cr - sw;
                this.box(d, sx, cy - 12.0F, sw, 24.0F, 5.0F, this.raisedBg(), capturing ? this.accentLine() : this.theme.divider());
                final String text = capturing ? this.captureChordText()
                        : (chord.isEmpty() ? this.tr("xcore.ui.keybind_unset") : chord);
                this.drawTextScaled(graphics, this.trimToScaled(text, sw - 16, 1.0F), sx + 8.0F, cy - 4.0F,
                        capturing ? this.theme.accent() : this.theme.text(), 1.0F);
                break;
            }
            case KEYBIND_SETTINGS:
            {
                final KeybindSettings settings = value.asKeybindSettings();
                final boolean open = spec.id().equals(this.captureSettingsId);
                final int sw = Math.min(cw, 150);
                final int sx = cr - sw;
                this.box(d, sx, cy - 12.0F, sw, 24.0F, 5.0F, this.raisedBg(), open ? this.accentLine() : this.theme.divider());
                this.drawTextScaled(graphics, this.trimToScaled(this.triggerText(settings), sw - 16, 1.0F), sx + 8.0F,
                        cy - 4.0F, this.theme.textMuted(), 1.0F);
                break;
            }
            case ACTION:
            {
                final String text = spec.actionLabel() == null ? this.tr("xcore.ui.execute")
                        : this.tr(spec.actionLabel());
                final int bw = Math.min(cw, Math.max(90, this.textW(text) + 28));
                final int bx = cr - bw;
                this.box(d, bx, cy - 12.0F, bw, 24.0F, 5.0F, this.raisedBg(), this.theme.divider());
                this.drawTextScaled(graphics, text, bx + (bw - this.textW(text)) / 2.0F, cy - 4.0F, this.theme.text(), 1.0F);
                break;
            }
            default:
                this.control(graphics, d, spec, y, left, right, mouseX, mouseY);
                break;
        }
    }

    private void header(GuiGraphics graphics, GuiDraw2D d)
    {
        final int sx = this.switcherX() - 8 - SEARCH_W;
        final String version = this.tr("xcore.ui.version", this.brandVersion);
        final int versionW = this.textW(version);
        final int titleMax = Math.max(24, sx - 32 - versionW);
        final boolean back = this.uiMode != UiMetrics.Mode.SPLIT && this.detailOpen;
        final String title = back ? this.tr("xcore.ui.back_detail") : this.trimTo(this.headerTitle(), titleMax);
        this.backButtonX = 14;
        this.backButtonY = 6;
        this.backButtonW = back ? Math.min(titleMax, this.textW(title) + 10) : 0;
        this.backButtonH = 24;

        if (back)
        {
            this.box(d, 10.0F, 6.0F, this.backButtonW + 8.0F, 24.0F, 4.0F, this.theme.surfaceRaised(),
                    this.theme.divider());
        }

        this.drawText(graphics, title, back ? 18 : 16, 12, this.theme.text(), false);

        if (!back)
        {
            this.drawText(graphics, version, 16 + this.textW(title) + 8, 12, this.theme.textMuted(), false);
        }

        final int sy = 9;
        this.searchX = sx;
        this.searchY = sy;
        this.box(d, sx, sy, SEARCH_W, 20.0F, 6.0F, this.theme.panelAlt(),
                this.searchFocused ? this.theme.accent() : this.theme.border());
        this.recordTextField("search", this.search, sx + 8, sy + 6, SEARCH_W - 16, 32);
        final String text = this.search.isEmpty() ? this.tr("xcore.ui.search_placeholder") : this.search;
        this.drawTextSelection(graphics, d, "search", this.search, sx + 8, sy + 6, SEARCH_W - 16);
        this.drawText(graphics, this.trimTo(text, SEARCH_W - 16), sx + 8, sy + 6,
                this.search.isEmpty() ? this.theme.textMuted() : this.theme.text(), false);

        if (this.searchFocused && (System.currentTimeMillis() / 500L) % 2L == 0L)
        {
            final int cursor = Math.min(this.searchCursor, this.search.length());
            final int cx = Math.min(sx + 8 + this.textW(this.search.substring(0, cursor)), sx + SEARCH_W - 8);
            final int caretH = Math.max(8, Math.round(10.0F * this.textScale()));
            d.rect(cx, sy + 10 - caretH / 2.0F, 1.0F, caretH, this.theme.accent());
        }

        this.drawSwitcherButton(graphics, d);

        d.rect(0, HEADER_H - 1, this.panelW(), 1.0F, this.theme.border());
    }

    private static final class SwitcherItem
    {
        final String modId;
        final ConfigStore store;
        final String name;
        String label;

        SwitcherItem(String modId, ConfigStore store, String name)
        {
            this.modId = modId;
            this.store = store;
            this.name = name;
            this.label = name;
        }
    }

    int switcherW()
    {
        return 168;
    }

    int switcherX()
    {
        return this.panelW() - 14 - 28 - 4 - 28 - 8 - this.layoutBtnWidth() - 10 - this.switcherW();
    }

    private int switcherItemH()
    {
        return 18;
    }

    private int switcherMaxRows()
    {
        return 10;
    }

    private List<SwitcherItem> switcherItems()
    {
        final Map<String, ConfigStore> stores = new LinkedHashMap<String, ConfigStore>();

        for (final ConfigScreens.Entry entry : ConfigScreens.all())
        {
            if (entry != null && entry.store() != null && entry.store().schema() != null)
            {
                stores.put(entry.modId(), entry.store());
            }
        }

        final String owner = this.store.schema() == null ? null : this.store.schema().ownerId();
        stores.put(owner == null || owner.isEmpty() ? "xcore" : owner, this.store);
        final List<SwitcherItem> out = new ArrayList<SwitcherItem>();

        for (final Map.Entry<String, ConfigStore> entry : stores.entrySet())
        {
            String name = ConfigScreens.displayName(entry.getValue());

            if (name == null || name.isEmpty())
            {
                name = entry.getKey();
            }

            out.add(new SwitcherItem(entry.getKey(), entry.getValue(), name));
        }

        out.sort((a, b) ->
        {
            final int c = a.name.compareToIgnoreCase(b.name);
            return c != 0 ? c : a.modId.compareTo(b.modId);
        });
        final Map<String, Integer> counts = new HashMap<String, Integer>();

        for (final SwitcherItem item : out)
        {
            counts.put(item.name.toLowerCase(Locale.ROOT), Integer.valueOf(
                    (counts.containsKey(item.name.toLowerCase(Locale.ROOT)) ? counts.get(item.name.toLowerCase(Locale.ROOT)).intValue() : 0) + 1));
        }

        for (final SwitcherItem item : out)
        {
            if (counts.get(item.name.toLowerCase(Locale.ROOT)).intValue() > 1)
            {
                item.label = item.name + " · " + item.modId;
            }
        }

        return out;
    }

    private String switcherCurrentName(List<SwitcherItem> items)
    {
        for (final SwitcherItem item : items)
        {
            if (item.store == this.store)
            {
                return item.name;
            }
        }

        return ConfigScreens.displayName(this.store);
    }

    private int switcherCurrentIndex(List<SwitcherItem> items)
    {
        for (int i = 0; i < items.size(); i++)
        {
            if (items.get(i).store == this.store)
            {
                return i;
            }
        }

        return 0;
    }

    private void drawSwitcherButton(GuiGraphics graphics, GuiDraw2D d)
    {
        final int x = this.switcherX();
        final int w = this.switcherW();
        final int sy = 9;
        this.box(d, x, sy, w, 20.0F, 6.0F, this.theme.panelAlt(),
                this.switcherOpen ? this.theme.accent() : this.theme.border());
        final String name = this.switcherCurrentName(this.switcherItems());
        this.drawText(graphics, this.trimTo(name, w - 30), x + 8, sy + 6, this.theme.text(), false);
        this.chevronDown(d, x + w - 12.0F, sy + 10.0F, this.switcherOpen ? this.theme.accent() : this.theme.textMuted());
    }

    private void openSwitcher()
    {
        this.switcherOpen = true;
        this.searchFocused = false;
        this.blurImeBox();
        final List<SwitcherItem> items = this.switcherItems();
        final int visible = Math.min(items.size(), this.switcherMaxRows());
        final int current = this.switcherCurrentIndex(items);
        this.switcherScroll = Math.max(0, Math.min(current - visible / 2, Math.max(0, items.size() - visible)));
    }

    private boolean switcherButtonHit(double mouseX, double mouseY)
    {
        return mouseX >= this.switcherX() && mouseX <= this.switcherX() + this.switcherW()
                && mouseY >= 8 && mouseY <= 36;
    }

    private boolean switcherClick(double mouseX, double mouseY, int button)
    {
        if (this.switcherButtonHit(mouseX, mouseY))
        {
            this.switcherOpen = false;
            return true;
        }

        final List<SwitcherItem> items = this.switcherItems();
        final int visible = Math.min(items.size(), this.switcherMaxRows());
        final int maxScroll = Math.max(0, items.size() - visible);
        final int scroll = Math.max(0, Math.min(this.switcherScroll, maxScroll));
        final int x = this.switcherX();
        final int y = 32;
        final int w = this.switcherW();
        final int h = visible * this.switcherItemH() + 4;

        if (button == 0 && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY < y + h)
        {
            final int row = (int) ((mouseY - y - 2) / this.switcherItemH());
            final int index = scroll + row;

            if (row >= 0 && row < visible && index >= 0 && index < items.size())
            {
                final SwitcherItem item = items.get(index);
                this.switcherOpen = false;
                this.openSwitcherItem(item);
                return true;
            }
        }

        this.switcherOpen = false;
        return true;
    }

    private void openSwitcherItem(SwitcherItem item)
    {
        if (item.store == this.store)
        {
            return;
        }

        this.searchFocused = false;
        this.blurImeBox();
        ConfigUiState.save(this.store, this.collapsed, this.showDebug, this.colorGradient, this.colorGradientSpeed,
                this.colorGradientTarget);
        this.store.flush();
        final Screen next = this.createChildScreen(item.store, Component.literal(item.name), this.returnScreen, this.theme);

        if (next instanceof ConfigScreenBase)
        {

            ((ConfigScreenBase) next).becomeSwitchTarget(this);
        }

        this.minecraft.setScreen(next);
    }

    private void drawSwitcherPopup(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        if (!this.switcherOpen)
        {
            return;
        }

        final List<SwitcherItem> items = this.switcherItems();
        final int visible = Math.min(items.size(), this.switcherMaxRows());
        final int maxScroll = Math.max(0, items.size() - visible);
        this.switcherScroll = Math.max(0, Math.min(this.switcherScroll, maxScroll));
        final int x = this.switcherX();
        final int y = 32;
        final int w = this.switcherW();
        final int h = visible * this.switcherItemH() + 4;
        d.roundedRect(x, y, w, h, 6.0F, this.theme.border());
        d.roundedRect(x + 1.0F, y + 1.0F, w - 2.0F, Math.max(0.0F, h - 2.0F), 5.0F, this.theme.panel());
        this.enableScissor(graphics, x, y, x + w, y + h);

        for (int i = 0; i < visible; i++)
        {
            final int index = this.switcherScroll + i;

            if (index >= items.size())
            {
                break;
            }

            final SwitcherItem item = items.get(index);
            final int iy = y + 2 + i * this.switcherItemH();
            final boolean hover = mouseX >= x && mouseX <= x + w && mouseY >= iy && mouseY <= iy + this.switcherItemH();
            final boolean current = item.store == this.store;

            if (hover)
            {
                d.roundedRect(x + 2.0F, iy + 1.0F, w - 4.0F, this.switcherItemH() - 2.0F, 4.0F, this.theme.panelAlt());
            }

            this.drawText(graphics, this.trimTo(item.label, w - 26), x + 9, iy + 5,
                    current ? this.theme.accent() : this.theme.text(), false);

            if (current)
            {
                d.circle(x + w - 13.0F, iy + this.switcherItemH() / 2.0F, 2.5F, this.theme.accent());
            }
        }

        this.popClip(graphics);

        if (maxScroll > 0)
        {
            final int trackX = x + w - 5;
            final int trackY = y + 3;
            final int trackH = h - 6;
            final int thumbH = Math.max(10, trackH * visible / items.size());
            final int thumbY = trackY + (trackH - thumbH) * this.switcherScroll / maxScroll;
            d.rect(trackX, trackY, 3.0F, trackH, this.theme.panelAlt());
            d.rect(trackX, thumbY, 3.0F, thumbH, this.theme.textMuted());
        }
    }

    private String headerTitle()
    {
        final String custom = this.hasOption("display.title") ? this.store.get("display.title").asString() : "";

        if (custom != null && !custom.trim().isEmpty())
        {
            return custom;
        }

        return this.title == null ? "" : this.title.getString();
    }

    private List<String> categoryKeys()
    {
        final List<String> keys = new ArrayList<String>();
        keys.add(null);

        if (this.schema == null)
        {
            return keys;
        }

        for (final ConfigGroup group : this.schema.rootGroups())
        {
            if (group.categoryId() == null || (group.debugOnly() && !this.showDebug))
            {
                continue;
            }

            final String key = "#" + group.categoryId();

            if (!keys.contains(key))
            {
                keys.add(key);
            }
        }

        return keys;
    }

    private int indexOfKey(List<String> keys, String key)
    {
        for (int i = 0; i < keys.size(); i++)
        {
            final String candidate = keys.get(i);

            if (key == null ? candidate == null : key.equals(candidate))
            {
                return i;
            }
        }

        return -1;
    }

    private void selectCategory(String key)
    {
        if (key == null ? this.selectedGroup == null : key.equals(this.selectedGroup))
        {
            this.scrollTarget = 0.0F;
            this.scroll = 0.0F;
            return;
        }

        final List<String> keys = this.categoryKeys();
        final int from = this.indexOfKey(keys, this.selectedGroup);
        final int to = this.indexOfKey(keys, key);
        this.pageDir = to >= 0 && from >= 0 && to < from ? -1 : 1;
        this.selectedGroup = key;
        this.pageOldRows.clear();
        this.pageT = 1.0F;
        this.componentScroll = 0.0F;
        this.componentScrollTarget = 0.0F;
        this.rebuild();
    }

    private List<Row> snapshotRows()
    {
        final List<Row> out = new ArrayList<Row>();

        for (final Row row : this.rows)
        {
            final Row copy = row.categoryHeader ? new Row(row.categoryId)
                    : new Row(row.group, row.spec, row.header);
            copy.suppressHeader = row.suppressHeader;
            copy.depth = row.depth;
            copy.clipped = row.clipped;
            copy.y = row.y;
            copy.h = row.h;
            copy.fullH = row.fullH;
            copy.clipTop = row.clipTop;
            copy.clipBottom = row.clipBottom;
            out.add(copy);
        }

        return out;
    }

    private String categoryLabel(String key)
    {
        if (key == null)
        {
            return this.tr("xcore.ui.all");
        }

        final String id = key.substring(1);

        for (final ConfigGroup group : this.schema.groups())
        {
            if (id.equals(group.categoryId()))
            {
                return group.categoryLabelKey() == null ? id : this.tr(group.categoryLabelKey());
            }
        }

        return id;
    }

    private void sidebar(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        if (this.sidebarW() <= 0)
        {
            return;
        }

        final int x = this.panelX() + 8;
        final int w = this.sidebarW() - 16;
        final int listTop = this.sidebarListTop();
        final int listBottom = this.sidebarListBottom();

        d.rect(this.panelX() + this.sidebarW() - 1.0F, HEADER_H, 1.0F, this.panelH() - HEADER_H - BOTTOM_H,
                this.theme.border());

        final List<String> keys = this.categoryKeys();
        final int selectedIndex = this.indexOfKey(keys, this.selectedGroup);
        this.clampSidebarScroll();
        final int scroll = Math.round(this.sidebarScroll);
        int y = listTop - scroll;

        this.pushClip(graphics, x, listTop, x + w, listBottom);

        if (selectedIndex >= 0)
        {
            final int targetY = listTop + selectedIndex * 24 - scroll;
            this.sidebarPillTargetY = targetY;

            if (this.sidebarPillY < 0.0F || Math.abs(this.sidebarScrollTarget - this.sidebarScroll) > 0.25F)
            {
                this.sidebarPillY = targetY;
            }

            d.rect(x, this.sidebarPillY, w, 22.0F, this.theme.panelAlt());
            d.rect(x, this.sidebarPillY, 2.0F, 22.0F, this.theme.accent());
        }
        else
        {
            this.sidebarPillTargetY = -1.0F;
        }

        for (int i = 0; i < keys.size(); i++)
        {
            final String key = keys.get(i);
            final boolean selected = i == selectedIndex;
            final boolean hover = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + 22
                    && !selected;
            final String label = this.categoryLabel(key);

            if (hover)
            {
                d.rect(x, y, w, 22.0F, tint(this.theme.panelAlt(), 0x66));
            }

            this.drawText(graphics, this.trimTo(label, w - 18), x + 10, y + 7,
                    selected ? this.theme.accent() : this.theme.text(), false);
            y += 24;
        }

        this.popClip(graphics);
        this.drawSidebarScrollbar(d, listTop, listBottom, keys.size());

        if (!this.compactModal)
        {
            final String debugLabel = this.showDebug ? this.tr("xcore.ui.debug_on") : this.tr("xcore.ui.debug_off");
            this.drawDebugButton(graphics, d, debugLabel, this.debugButtonX(), this.debugButtonY(),
                    this.debugButtonW(), mouseX, mouseY);
        }
    }

    private int sidebarListTop()
    {
        return this.panelY() + HEADER_H + (this.sidebarW() <= UiMetrics.RAIL_W + 2 ? 10 : 32);
    }

    private int sidebarListBottom()
    {
        return this.panelY() + this.panelH() - BOTTOM_H - 54;
    }

    private float sidebarMaxScroll()
    {
        final float content = this.categoryKeys().size() * 30.0F;
        return Math.max(0.0F, content - (this.sidebarListBottom() - this.sidebarListTop()));
    }

    private void clampSidebarScroll()
    {
        final float max = this.sidebarMaxScroll();
        this.sidebarScrollTarget = Math.max(0.0F, Math.min(max, this.sidebarScrollTarget));
        this.sidebarScroll = Math.max(0.0F, Math.min(max, this.sidebarScroll));
    }

    private boolean inSidebar(double mouseX, double mouseY)
    {
        if (this.sidebarW() <= 0)
        {
            return false;
        }

        final int x = this.panelX() + 8;
        final int w = this.sidebarW() - 16;
        return mouseX >= x && mouseX <= x + w
                && mouseY >= this.sidebarListTop() && mouseY <= this.sidebarListBottom();
    }

    private void drawSidebarScrollbar(GuiDraw2D d, int top, int bottom, int count)
    {
        final int view = bottom - top;
        final int content = count * 24;

        if (content <= view || view <= 0)
        {
            return;
        }

        final int x = this.panelX() + this.sidebarW() - 9;
        final int thumbH = Math.max(18, view * view / content);
        final float max = Math.max(1.0F, content - view);
        final int thumbY = top + (int) ((view - thumbH) * this.sidebarScroll / max);
        d.roundedRect(x, top, 3, view, 1.5F, tint(this.theme.panelAlt(), 0x88));
        d.roundedRect(x, thumbY, 3, thumbH, 1.5F, this.theme.textMuted());
    }

    private void content(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        final int left = this.listLeft();
        final int right = this.listRight();
        final int top = this.listTop();
        final int bottom = this.listBottom();

        this.clipRects.clear();
        this.pushClip(graphics, left, top, right, bottom);

        if (this.pageT < 1.0F && !this.pageOldRows.isEmpty())
        {
            final float t = this.easeOutCubic(this.pageT);
            final int height = bottom - top;
            final int oldOffset = Math.round(-height * t * this.pageDir);
            final int newOffset = Math.round(height * (1.0F - t) * this.pageDir);

            this.drawRowSetV2(graphics, d, this.pageOldRows, this.pageOldScroll, oldOffset,
                    left, right, top, bottom, -100000, -100000);
            this.drawRowSetV2(graphics, d, this.rows, this.scroll, newOffset,
                    left, right, top, bottom, mouseX, mouseY);
        }
        else
        {
            this.drawRowSetV2(graphics, d, this.rows, this.scroll, 0,
                    left, right, top, bottom, mouseX, mouseY);
        }

        this.popClip(graphics);
        this.drawScrollbar(d, top, bottom);

        this.popups(graphics, d, mouseX, mouseY);
    }

    private float easeOutCubic(float t)
    {
        final float u = 1.0F - Math.max(0.0F, Math.min(1.0F, t));
        return 1.0F - u * u * u;
    }

    private void drawRowSet(GuiGraphics graphics, GuiDraw2D d, List<Row> rowSet, float scrollValue, int offset,
            int left, int right, int top, int bottom, int mouseX, int mouseY, boolean clipRows)
    {
        boolean clipActive = false;
        int activeTop = 0;
        int activeBottom = 0;

        for (final Row row : rowSet)
        {
            final int y = (int) (top + row.y - scrollValue + offset);
            final boolean wantsClip = row.clipped && row.clipBottom > row.clipTop;

            if (clipActive && (!wantsClip || row.clipTop != activeTop || row.clipBottom != activeBottom))
            {
                this.popClip(graphics);
                clipActive = false;
            }

            if (wantsClip && !clipActive)
            {
                this.pushClip(graphics, left,
                        (int) (top + row.clipTop - scrollValue + offset), right,
                        (int) (top + row.clipBottom - scrollValue + offset));
                clipActive = true;
                activeTop = row.clipTop;
                activeBottom = row.clipBottom;
            }

            if (row.header)
            {
                if (row.categoryHeader)
                {
                    if (y + row.h < top || y > bottom)
                    {
                        continue;
                    }

                    this.categoryHeader(graphics, d, row, y, left, right, mouseX, mouseY);
                    continue;
                }

                if (row.suppressHeader)
                {
                    continue;
                }

                if (row.detailHeader)
                {
                    if (y + row.h < top || y > bottom)
                    {
                        continue;
                    }

                    this.detailHeader(graphics, d, row, y, left, right, mouseX, mouseY);
                    continue;
                }

                if (!row.group.feature() && !row.group.section())
                {
                    continue;
                }

                if (row.clipped && (row.clipBottom <= row.clipTop
                        || row.y + row.h <= row.clipTop || row.y >= row.clipBottom))
                {
                    continue;
                }

                if (y + row.h < top || y > bottom)
                {
                    continue;
                }

                this.groupHeader(graphics, d, row, y, left, right, mouseX, mouseY);
                continue;
            }

            if (row.h <= 0 || row.y + row.h <= row.clipTop || row.y >= row.clipBottom)
            {
                continue;
            }

            if (y + row.h < top || y > bottom)
            {
                continue;
            }

            this.optionRow(graphics, d, row, y, left, right, mouseX, mouseY);
        }

        if (clipActive)
        {
            this.popClip(graphics);
        }
    }

    private void drawScrollbar(GuiDraw2D d, int top, int bottom)
    {
        final int trackH = bottom - top;

        if (this.contentHeight <= trackH)
        {
            return;
        }

        final int x = this.scrollbarX();
        final int thumbH = Math.max(18, trackH * trackH / this.contentHeight);
        final int maxScroll = Math.max(1, this.contentHeight - trackH);
        final int thumbY = top + (int) ((trackH - thumbH) * this.scroll / maxScroll);

        d.roundedRect(x, top, SCROLLBAR_W, trackH, 3.0F, tint(this.theme.panelAlt(), 0x88));
        d.roundedRect(x, thumbY, SCROLLBAR_W, thumbH, 3.0F, this.theme.textMuted());
    }

    private void bottomBar(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        final int y = this.panelH() - BOTTOM_H;
        d.rect(0, y, this.panelW(), 1.0F, this.theme.divider());

        if (this.compactModal)
        {
            final String hint = this.hint.isEmpty() ? this.tr("xcore.ui.modal_hint") : this.hint;
            this.drawText(graphics, this.trimTo(hint, this.panelW() - 32), 16, y + 9,
                    this.theme.textMuted(), false);
            return;
        }

        final String text = this.hint.isEmpty()
                ? this.tr(this.layoutEditing ? "xcore.ui.layout_hint" : "xcore.ui.hint_two_col") : this.hint;
        final String right = this.tr("xcore.ui.bottom_right_two_col", this.modifiedCount());
        final int rightW = this.textW(right);
        final String resetLabel = this.tr("xcore.ui.reset_all");
        final int resetW = this.textW(resetLabel) + 14;
        final int resetX = this.panelW() - 16 - rightW - 12 - resetW;
        final int resetY = y + 4;
        final boolean resetHover = mouseX >= resetX && mouseX <= resetX + resetW
                && mouseY >= resetY && mouseY <= resetY + 20 && !this.popupOpen();
        this.resetAllButtonX = resetX;
        this.resetAllButtonY = resetY;
        this.resetAllButtonW = resetW;
        this.actionButton(graphics, d, resetX, resetY, resetLabel, this.modifiedCount() > 0, resetHover);
        this.drawHoldProgress(d, resetX, resetY, resetW, 20.0F, "reset_all");
        final int leftMax = Math.max(20, resetX - 12 - 16);
        this.drawText(graphics, this.trimTo(text, leftMax), 16, y + 9, this.theme.textMuted(), false);
        this.drawText(graphics, right, this.panelW() - 16 - rightW, y + 9,
                this.theme.textMuted(), false);
    }

    private void drawDebugButton(GuiGraphics graphics, GuiDraw2D d, String label, int x, int y, int w,
            int mouseX, int mouseY)
    {
        final boolean hover = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + DEBUG_BTN_H;
        d.rect(x, y, w, DEBUG_BTN_H, hover ? this.theme.panelAlt() : 0x00000000);
        d.roundedOutline(x, y, w, DEBUG_BTN_H, 4.0F, 1.0F, this.theme.border());

        if (this.showDebug)
        {
            this.drawRainbowText(graphics, label, x + 8, y + 5);
        }
        else
        {
            this.drawText(graphics, label, x + 8, y + 5, this.theme.text(), false);
        }
    }

    private int debugButtonW()
    {
        final int natural = Math.max(64, Math.max(this.textW(this.tr("xcore.ui.debug_on")),
                this.textW(this.tr("xcore.ui.debug_off"))) + 16);
        return Math.max(40, Math.min(this.sidebarW() - 24, natural));
    }

    private int debugButtonX()
    {
        return this.panelX() + 12;
    }

    private int debugButtonY()
    {
        return this.panelY() + this.panelH() - BOTTOM_H - 6 - DEBUG_BTN_H;
    }

    int[] debugButtonBoundsForTest()
    {
        return new int[] { this.debugSwitchX, this.debugSwitchY, this.debugSwitchW, this.debugSwitchH };
    }

    private boolean debugButtonClick(double mouseX, double mouseY)
    {
        if (this.compactModal)
        {
            return false;
        }

        if (this.debugSwitchX < 0)
        {
            return false;
        }

        final int x = this.debugSwitchX;
        final int y = this.debugSwitchY;

        if (mouseX < x || mouseX > x + this.debugSwitchW || mouseY < y || mouseY > y + this.debugSwitchH)
        {
            return false;
        }

        if (!this.showDebug && !ConfigUiSettings.developerVerified())
        {
            this.debugPopup.open();
            return true;
        }

        this.showDebug = !this.showDebug;
        ConfigUiState.saveDebug(this.store, this.showDebug);
        this.rebuild();
        return true;
    }

    void beginDebugCodeEntry()
    {
        this.beginEdit(DEBUG_EDIT_PREFIX, "");
    }

    void cancelDebugCodeEntry()
    {
        if (this.debugEntryActive())
        {
            this.editId = null;
            this.blurImeBox();
        }
    }

    boolean debugEntryActive()
    {
        return this.editId != null && this.editId.startsWith(DEBUG_EDIT_PREFIX);
    }

    String debugCodeText()
    {
        return this.editBuffer == null ? "" : this.editBuffer;
    }

    void enableDebugAfterVerification()
    {
        this.showDebug = true;
        ConfigUiState.saveDebug(this.store, true);
        this.rebuild();
    }

    void enableScissor(GuiGraphics graphics, int x1, int y1, int x2, int y2)
    {
        final float s = this.renderScale();
        final int ox = this.compactModal ? this.compactOffsetX() : 0;
        final int oy = this.compactModal ? this.compactOffsetY() : 0;
        graphics.enableScissor(Math.round((x1 + ox) * s), Math.round((y1 + oy) * s),
                Math.round((x2 + ox) * s), Math.round((y2 + oy) * s));
    }

    private void pushClip(GuiGraphics graphics, int x1, int y1, int x2, int y2)
    {
        SdfRectRenderer.flush(graphics);

        int left = x1;
        int top = y1;
        int right = x2;
        int bottom = y2;

        if (!this.clipRects.isEmpty())
        {
            final int[] parent = this.clipRects.peek();
            left = Math.max(left, parent[0]);
            top = Math.max(top, parent[1]);
            right = Math.min(right, parent[2]);
            bottom = Math.min(bottom, parent[3]);
        }

        this.clipRects.push(new int[]{left, top, right, bottom});
        final float s = this.renderScale();
        final int ox = this.compactModal ? this.compactOffsetX() : 0;
        final int oy = this.compactModal ? this.compactOffsetY() : 0;

        if (right <= left || bottom <= top)
        {
            graphics.enableScissor(0, 0, 0, 0);
            return;
        }

        graphics.enableScissor(Math.round((left + ox) * s), Math.round((top + oy) * s),
                Math.round((right + ox) * s), Math.round((bottom + oy) * s));
    }

    private void popClip(GuiGraphics graphics)
    {
        if (this.clipRects.isEmpty())
        {
            return;
        }

        SdfRectRenderer.flush(graphics);
        this.clipRects.pop();
        graphics.disableScissor();
    }

    boolean rowVisibleAt(Row row, double mouseY, int y)
    {
        if (mouseY < y || mouseY >= y + row.h)
        {
            return false;
        }

        if (!row.clipped)
        {
            return true;
        }

        final int clipTop = (int) (this.listTop() + row.clipTop - this.scroll);
        final int clipBottom = (int) (this.listTop() + row.clipBottom - this.scroll);
        return mouseY >= clipTop && mouseY < clipBottom;
    }

    void box(GuiDraw2D d, float x, float y, float w, float h, float r, int fill, int border)
    {
        if (border != 0)
        {
            d.roundedRect(x, y, w, h, r, border);
            d.roundedRect(x + 1.0F, y + 1.0F, Math.max(0.0F, w - 2.0F), Math.max(0.0F, h - 2.0F),
                    Math.max(0.0F, r - 1.0F), fill);
        }
        else
        {
            d.roundedRect(x, y, w, h, r, fill);
        }
    }

    void chevronDown(GuiDraw2D d, float cx, float cy, int color)
    {
        d.triangleDown(cx, cy, 7.0F, 4.6F, color);
    }

    void chevronRight(GuiDraw2D d, float cx, float cy, int color)
    {
        d.triangleRight(cx, cy, 4.6F, 7.0F, color);
    }

    void chevronUp(GuiDraw2D d, float cx, float cy, int color)
    {
        d.triangleUp(cx, cy, 7.0F, 4.6F, color);
    }

    String trimTo(String text, int width)
    {
        if (text == null)
        {
            return "";
        }

        if (this.textW(text) <= width)
        {
            return text;
        }

        final StringBuilder out = new StringBuilder();
        int used = 0;

        for (int i = 0; i < text.length(); i++)
        {
            final int charWidth = this.textW(String.valueOf(text.charAt(i)));

            if (used + charWidth > width - 8)
            {
                return out.append("..").toString();
            }

            out.append(text.charAt(i));
            used += charWidth;
        }

        return out.toString();
    }

    net.minecraft.client.gui.Font font()
    {
        return this.font;
    }

    int textW(String text)
    {
        if (text == null || text.isEmpty())
        {
            return 0;
        }

        return Math.max(1, Math.round(this.font.width(text) * this.textScale()));
    }

    int textLineH()
    {
        return Math.max(1, Math.round(9.0F * this.textScale()));
    }

    void drawText(GuiGraphics graphics, String text, int x, int y, int color, boolean shadow)
    {
        if (text == null || text.isEmpty())
        {
            return;
        }

        SdfRectRenderer.flush(graphics);

        final float s = this.textScale();

        if (s <= 1.0001F)
        {
            graphics.drawString(this.font, text, x, y, color, false);
            return;
        }

        graphics.pose().pushPose();
        graphics.pose().translate((double) x, (double) (y + 4.0F), 0.0D);
        graphics.pose().scale(s, s, 1.0F);
        graphics.drawString(this.font, text, 0, -4, color, false);
        graphics.pose().popPose();
    }

    String tr(String key, Object... args)
    {
        return ConfigText.format(key, args);
    }

    String labelOf(OptionSpec spec)
    {
        return spec.labelKey() == null || spec.labelKey().isEmpty() ? spec.id() : this.tr(spec.labelKey());
    }

    String groupLabelOf(ConfigGroup group)
    {
        return group.labelKey() == null || group.labelKey().isEmpty() ? group.id() : this.tr(group.labelKey());
    }

    ConfigGroup groupById(String id)
    {
        return this.schema == null || id == null ? null : this.schema.findGroup(id);
    }

    private String headerControlAt(Row row, double mouseX, double mouseY, int y)
    {
        final ConfigGroup group = row.group;

        if (group == null || !group.feature() || group.enabledId() == null)
        {
            return null;
        }

        final int fh = this.h(FEATURE_H);

        if (mouseY < y || mouseY > y + fh)
        {
            return null;
        }

        final int cy = y + fh / 2;
        final int aw = this.actionW();
        final int bindW = this.featureKeybindW();
        final int triggerW = this.featureTriggerW(group.settingsId());
        final int resetX = this.resetX();
        final int clusterRight = resetX - FEATURE_GAP;
        final int triggerX = clusterRight - triggerW;
        final int keybindX = triggerX - FEATURE_GAP - bindW;
        final int toggleX = keybindX - FEATURE_GAP - FEATURE_TOGGLE_W;

        if (mouseX >= toggleX && mouseX <= toggleX + FEATURE_TOGGLE_W && mouseY >= cy - 7 && mouseY <= cy + 7)
        {
            return group.enabledId();
        }

        if (mouseX >= keybindX && mouseX <= keybindX + bindW)
        {
            return group.keybindId();
        }

        if (mouseX >= triggerX && mouseX <= triggerX + triggerW)
        {
            return group.settingsId();
        }

        return mouseX >= resetX && mouseX <= resetX + aw ? "" : null;
    }

    String gateOption(String groupId)
    {
        if (this.schema == null)
        {
            return null;
        }

        for (final ConfigGroup group : this.schema.groups())
        {
            if (!group.id().equals(groupId))
            {
                continue;
            }

            if (group.feature())
            {
                return group.enabledId();
            }

            final List<OptionSpec> opts = this.schema.optionsOf(group.id());

            if (opts.isEmpty() || opts.get(0).kind() != OptionKind.BOOLEAN || opts.get(0).subItem())
            {
                return null;
            }

            for (int i = 1; i < opts.size(); i++)
            {
                if (!opts.get(i).subItem())
                {
                    return null;
                }
            }

            return opts.get(0).id();
        }

        return null;
    }

    boolean isDisabled(OptionSpec spec)
    {
        if (spec == null || this.schema == null)
        {
            return false;
        }

        String groupId = spec.groupId();

        for (int guard = 0; groupId != null && guard < 64; guard++)
        {
            final ConfigGroup group = this.schema.findGroup(groupId);

            if (group == null)
            {
                break;
            }

            final String gate = this.gateOption(groupId);

            if (gate != null && !gate.equals(spec.id())
                    && !spec.id().equals(group.keybindId()) && !spec.id().equals(group.settingsId())
                    && !this.store.get(gate).asBoolean())
            {
                return true;
            }

            groupId = group.parentId();
        }

        return false;
    }

    boolean hasGroupUndo(ConfigGroup group)
    {
        for (final OptionSpec spec : this.schema.optionsOf(group.id()))
        {
            if (this.hasUndo(spec.id()))
            {
                return true;
            }
        }

        return false;
    }

    boolean hasGroupModified(ConfigGroup group)
    {
        for (final OptionSpec spec : this.schema.optionsOf(group.id()))
        {
            if (this.store.isModified(spec.id()))
            {
                return true;
            }
        }

        return false;
    }

    void actionButton(GuiGraphics graphics, GuiDraw2D d, float x, float y, String label, boolean active, boolean hover)
    {
        final int w = this.actionW();
        this.box(d, x, y, w, ACTION_H, 4.0F, this.theme.panelAlt(),
                hover ? this.theme.accent() : this.theme.border());
        this.drawText(graphics, label, (int) x + (w - this.textW(label)) / 2, (int) y + 5,
                active ? (hover ? this.theme.accent() : this.theme.text()) : tint(this.theme.textMuted(), 0x88), false);
    }

    private void groupHeader(GuiGraphics graphics, GuiDraw2D d, Row row, int y, int left, int right,
            int mouseX, int mouseY)
    {
        left += groupRowIndent(row.depth);

        if (row.group.feature())
        {
            this.featureHeader(graphics, d, row, y, left, right, mouseX, mouseY);
            return;
        }

        final int gh = this.h(GROUP_H);
        final int cy = y + gh / 2;
        final boolean open = this.animOf(row.group.id()) > 0.5F;
        final boolean hover = mouseX >= left && mouseX <= right && mouseY >= y && mouseY <= y + gh;
        final int chevron = this.theme.textMuted();

        if (hover)
        {
            d.rect(left - 4.0F, y + 1.0F, right - left + 8.0F, gh - 2.0F,
                    tint(this.theme.panelAlt(), 0x33));
            d.rect(left - 4.0F, y + 3.0F, 2.0F, Math.max(2.0F, gh - 6.0F),
                    tint(this.theme.accent(), 0xCC));
        }

        if (open)
        {
            this.chevronDown(d, left + 4.0F, cy, chevron);
        }
        else
        {
            this.chevronRight(d, left + 4.0F, cy, chevron);
        }

        final String label = this.groupLabelOf(row.group);
        this.drawText(graphics, label, left + 14, cy - 4, this.theme.textMuted(), false);

        final int labelEnd = left + 14 + this.textW(label);
        d.rect(labelEnd + 8, cy, Math.max(0.0F, right - labelEnd - 12), 1.0F, this.theme.border());

        if (this.keyboardFocused(row))
        {
            this.drawKeyboardFocus(d, left, y, right, gh);
        }
    }

    private void categoryHeader(GuiGraphics graphics, GuiDraw2D d, Row row, int y, int left, int right,
            int mouseX, int mouseY)
    {
        final int ch = this.h(CATEGORY_H);
        final boolean hover = mouseX >= left && mouseX <= right && mouseY >= y && mouseY <= y + ch;
        final int cy = y + ch / 2;
        final boolean open = this.isSearching()
                || !this.collapsed.contains(categoryCollapsedKey(row.categoryId));

        d.rect(left - 4.0F, y + 1.0F, right - left + 8.0F, ch - 2.0F,
                tint(this.theme.panelAlt(), 0x22));

        if (hover)
        {
            d.rect(left - 4.0F, y + 1.0F, right - left + 8.0F, ch - 2.0F,
                    tint(this.theme.panelAlt(), 0x55));
            d.rect(left - 4.0F, y + 3.0F, 2.0F, Math.max(2.0F, ch - 6.0F),
                    tint(this.theme.accent(), 0xCC));
        }

        if (open)
        {
            this.chevronDown(d, left + 4.0F, cy, this.theme.accent());
        }
        else
        {
            this.chevronRight(d, left + 4.0F, cy, this.theme.accent());
        }

        final String label = this.categoryLabel("#" + row.categoryId);
        this.drawText(graphics, label, left + 16, cy - 4, this.theme.accent(), false);

        final int labelEnd = left + 16 + this.textW(label);
        d.rect(labelEnd + 8, cy, Math.max(0.0F, right - labelEnd - 12), 1.0F,
                tint(this.theme.border(), 0xCC));

        if (this.keyboardFocused(row))
        {
            this.drawKeyboardFocus(d, left, y, right, ch);
        }
    }

    private void featureHeader(GuiGraphics graphics, GuiDraw2D d, Row row, int y, int left, int right,
            int mouseX, int mouseY)
    {
        final ConfigGroup group = row.group;
        final boolean enabled = this.store.get(group.enabledId()).asBoolean();
        final boolean open = this.collapsed.contains(group.id()) == false;
        final int fh = this.h(FEATURE_H);
        final int actionRight = this.listRight();
        final boolean hover = mouseX >= left && mouseX <= actionRight && mouseY >= y && mouseY <= y + fh;
        final int cy = y + fh / 2;

        if (hover)
        {
            d.rect(left - 4.0F, y + 1.0F, actionRight - left + 8.0F, fh - 2.0F, tint(this.theme.panelAlt(), 0x33));
        }

        final int aw = this.actionW();
        final int bindW = this.featureKeybindW();
        final int triggerW = this.featureTriggerW(group.settingsId());
        final int resetX = this.resetX();
        final boolean groupUndo = this.hasGroupUndo(group);
        final int clusterRight = resetX - FEATURE_GAP;
        final int triggerX = clusterRight - triggerW;
        final int keybindX = triggerX - FEATURE_GAP - bindW;
        final int toggleX = keybindX - FEATURE_GAP - FEATURE_TOGGLE_W;

        final boolean hasChildren = this.featureHasChildren(group);
        final int chevX = left + 4;
        final int nameX = hasChildren ? chevX + FEATURE_CHEV_W + 6 : left + 6;
        final int nameMax = Math.max(40, toggleX - 8 - nameX);

        d.circle(nameX + 4.0F, cy, 3.0F, enabled ? this.theme.accent() : this.theme.textMuted());
        final String label = this.groupLabelOf(group);
        this.drawText(graphics, this.trimTo(label, nameMax - 12), nameX + 13, cy - 4,
                enabled ? this.theme.text() : this.theme.textMuted(), false);

        if (hasChildren && !row.detailHeader)
        {
            if (open)
            {
                this.chevronDown(d, chevX + FEATURE_CHEV_W / 2.0F, cy, this.theme.textMuted());
            }
            else
            {
                this.chevronRight(d, chevX + FEATURE_CHEV_W / 2.0F, cy, this.theme.textMuted());
            }
        }

        final int trackY = cy - 7;
        final float anim = this.toggleShown(group.enabledId(), enabled);
        d.roundedRect(toggleX, trackY, 28.0F, 14.0F, 7.0F,
                mixColor(this.theme.panelAlt(), enabled ? this.theme.accent() : this.theme.textMuted(), anim));
        d.circle(toggleX + 7.0F + 14.0F * anim, trackY + 7.0F, 4.6F,
                mixColor(this.theme.text(), 0xFFFFFFFF, anim));

        final String bind = this.store.get(group.keybindId()).asString();
        final boolean capturing = group.keybindId().equals(this.captureId);
        final String bindText = capturing ? this.captureChordText()
                : (bind.isEmpty() ? this.tr("xcore.ui.keybind_unset") : bind);
        this.box(d, keybindX, cy - 9.0F, bindW, 18.0F, 5.0F, this.theme.panelAlt(),
                capturing ? this.theme.accent() : this.theme.border());
        this.drawText(graphics, this.trimTo(bindText, bindW - 10), keybindX + 5, cy - 4,
                capturing ? this.theme.accent() : this.theme.text(), false);

        final KeybindSettings settings = this.store.get(group.settingsId()).asKeybindSettings();
        final String triggerText = this.triggerText(settings);
        final boolean triggerOpen = group.settingsId().equals(this.captureSettingsId);
        this.box(d, triggerX, cy - 9.0F, triggerW, 18.0F, 5.0F, this.theme.panelAlt(),
                triggerOpen ? this.theme.accent() : this.theme.border());
        this.drawText(graphics, this.trimTo(triggerText, triggerW - 10), triggerX + 5, cy - 4,
                this.theme.textMuted(), false);

        final boolean hoverRow = mouseY >= cy - ACTION_H / 2.0F && mouseY <= cy + ACTION_H / 2.0F;
        final boolean showUndo = groupUndo && this.shiftDown();
        this.actionButton(graphics, d, resetX, cy - ACTION_H / 2.0F,
                this.tr(showUndo ? "xcore.ui.undo" : "xcore.ui.reset"),
                showUndo || this.hasGroupModified(group),
                hoverRow && mouseX >= resetX && mouseX <= resetX + aw);
        this.drawHoldProgress(d, resetX, cy - ACTION_H / 2.0F, aw, ACTION_H, "group_reset:" + group.id());

        if (this.keyboardFocused(row))
        {
            this.drawKeyboardFocus(d, left, y, right, fh);
        }
    }

    private float toggleShown(String id, boolean on)
    {
        final float target = on ? 1.0F : 0.0F;
        final Float stored = this.toggleAnim.get(id);
        float value = stored == null ? target : stored.floatValue();
        value += (target - value) * 0.30F;

        if (Math.abs(target - value) < 0.01F)
        {
            value = target;
        }

        this.toggleAnim.put(id, Float.valueOf(value));
        return value;
    }

    private void optionRow(GuiGraphics graphics, GuiDraw2D d, Row row, int y, int left, int right,
            int mouseX, int mouseY)
    {
        final OptionSpec spec = row.spec;
        final ConfigGroup group = row.group;
        final int indent = optionRowIndent(group.feature(), spec.subItem(), row.depth);
        final int labelX = left + indent + 2;
        final int baseH = this.baseHeight(spec);
        final boolean disabled = this.isDisabled(spec);
        final boolean dangerous = spec.has(OptionFlag.DANGEROUS);
        final boolean listKind = spec.kind() == OptionKind.LIST || spec.kind() == OptionKind.STRING_LIST
                || spec.kind() == OptionKind.STRUCTURED_LIST;
        final boolean hover = mouseX >= left - 4 && mouseX <= right + 4
                && mouseY >= y && mouseY <= y + row.h && this.popupOpen() == false;

        if (hover)
        {

            d.rect(left - 4.0F, y + 1.0F, right - left + 8.0F, baseH - 2.0F, tint(this.theme.panelAlt(), 0x33));
            d.rect(left - 4.0F, y + 3.0F, 2.0F, Math.max(2.0F, baseH - 6.0F), tint(this.theme.accent(), 0xCC));
        }

        if (group.feature())
        {
            d.rect(left + 6, y + 2.0F, 1.0F, row.h - 4.0F, tint(this.theme.border(), 0x99));
        }

        final String label = this.labelOf(spec);
        final int ctrlStart = this.controlX();
        final int labelTextX = labelX + (listKind ? LIST_CHEV_W + 2 : 0);

        if (listKind)
        {
            final int cy = y + baseH / 2;

            if (this.listAnimOf(spec.id()) > 0.5F)
            {
                this.chevronDown(d, labelX + LIST_CHEV_W / 2.0F, cy, this.theme.textMuted());
            }
            else
            {
                this.chevronRight(d, labelX + LIST_CHEV_W / 2.0F, cy, this.theme.textMuted());
            }
        }

        this.drawText(graphics, this.trimTo(label, Math.max(40, ctrlStart - labelTextX - 8)),
                labelTextX, y + baseH / 2 - 4,
                disabled ? this.theme.textMuted() : (dangerous ? this.theme.danger() : this.theme.text()), false);

        this.control(graphics, d, spec, y, left, right, mouseX, mouseY);

        if (disabled)
        {

            final int fade = mixColor(0xFF0A0F13, 0xFFE9EBEB, this.lightMix);
            final int fx0 = ctrlStart - 4;
            d.rect(fx0, y + 1.0F, Math.max(0, this.controlRight() - fx0), baseH - 2.0F, tint(fade, 0xA0));
        }

        final int aw = this.actionW();
        final int resetX = this.resetX();
        final int btnY = y + (baseH - ACTION_H) / 2;
        final boolean inBtnY = mouseY >= btnY && mouseY <= btnY + ACTION_H && !this.popupOpen();
        final boolean showUndo = this.hasUndo(spec.id()) && this.shiftDown();
        this.actionButton(graphics, d, resetX, btnY,
                this.tr(showUndo ? "xcore.ui.undo" : "xcore.ui.reset"),
                showUndo || this.store.isModified(spec.id()),
                inBtnY && mouseX >= resetX && mouseX <= resetX + aw);

        if (this.keyboardFocused(row))
        {
            this.drawKeyboardFocus(d, left, y, right, baseH);
        }

        if (listKind && this.listAnimOf(spec.id()) > 0.001F)
        {
            this.expandedEntries(graphics, d, spec, row, y, left, right, mouseX, mouseY);
        }
    }

    private boolean isSegmented(OptionSpec spec)
    {

        return false;
    }

    private int segmentCount(OptionSpec spec)
    {
        return spec.kind() == OptionKind.BOOLEAN ? 2 : spec.enumNames().size();
    }

    private String segmentLabel(OptionSpec spec, int index)
    {
        if (spec.kind() == OptionKind.BOOLEAN)
        {
            return index == 0 ? "xcore.ui.off" : "xcore.ui.on";
        }

        return spec.enumLabel(index);
    }

    private int segmentWidth(int cw, int count)
    {
        return Math.max(1, (cw - SEGMENT_GAP * Math.max(0, count - 1)) / count);
    }

    private int segmentedIndexAt(OptionSpec spec, double mouseX)
    {
        final int count = this.segmentCount(spec);

        if (count <= 0)
        {
            return -1;
        }

        final int x = this.controlX();
        final int cw = Math.max(40, this.controlRight() - x);
        final double rel = mouseX - x;

        if (rel < 0.0D || rel > cw)
        {
            return -1;
        }

        final int segW = this.segmentWidth(cw, count);

        for (int s = 0; s < count; s++)
        {
            final int sx = s * (segW + SEGMENT_GAP);
            final int sw = s == count - 1 ? cw - sx : segW;

            if (rel >= sx && rel < sx + sw)
            {
                return s;
            }
        }

        return -1;
    }

    private void drawSegmentedEnum(GuiGraphics graphics, GuiDraw2D d, OptionSpec spec, int index,
            int x, int cr, int cy, int mouseX, int mouseY)
    {
        final int count = this.segmentCount(spec);
        final int cw = Math.max(40, cr - x);
        final int segW = this.segmentWidth(cw, count);

        for (int s = 0; s < count; s++)
        {
            final int sx = x + s * (segW + SEGMENT_GAP);
            final int sw = s == count - 1 ? Math.max(1, cr - sx) : segW;
            final boolean selected = s == index;
            final boolean hover = mouseX >= sx && mouseX < sx + sw
                    && mouseY >= cy - 10 && mouseY <= cy + 10;
            final int fill = selected ? mixColor(this.theme.panelAlt(), this.theme.accent(), 0.32F)
                    : (hover ? mixColor(this.theme.panelAlt(), this.theme.accent(), 0.10F) : this.theme.panelAlt());
            final int border = selected || hover ? this.theme.accent() : this.theme.border();
            this.box(d, sx, cy - 10.0F, sw, 20.0F, 5.0F, fill, border);
            final String text = this.trimTo(this.tr(this.segmentLabel(spec, s)), Math.max(4, sw - 6));
            final int tx = sx + Math.max(2, (sw - this.textW(text)) / 2);
            final int color = selected ? this.theme.text() : (hover ? this.theme.accent() : this.theme.textMuted());
            this.drawText(graphics, text, tx, cy - 4, color, false);
        }
    }

    private void control(GuiGraphics graphics, GuiDraw2D d, OptionSpec spec, int y, int left, int right,
            int mouseX, int mouseY)
    {
        final OptionValue value = this.store.get(spec.id());
        final int x = this.controlX();
        final int cr = this.controlRight();
        final int cw = Math.max(40, cr - x);
        final int cy = y + this.baseHeight(spec) / 2;

        switch (spec.kind())
        {
            case BOOLEAN:
            {
                final boolean on = value.asBoolean();

                if (this.isSegmented(spec))
                {
                    this.drawSegmentedEnum(graphics, d, spec, on ? 1 : 0, x, cr, cy, mouseX, mouseY);
                    break;
                }

                final float anim = this.toggleShown(spec.id(), on);
                final int tx = cr - 30;
                d.roundedRect(tx, cy - 7.0F, 28.0F, 14.0F, 7.0F,
                        mixColor(this.theme.panelAlt(), this.theme.accent(), anim));
                d.circle(tx + 7.0F + 14.0F * anim, cy, 4.6F, mixColor(this.theme.text(), 0xFFFFFFFF, anim));
                break;
            }
            case BOOLEAN_KEY:
            {
                final boolean on = value.asBoolean();
                final int tx = cr - 30;
                final int bx = x;
                final int bindW = Math.max(40, tx - 8 - bx);
                final float anim = this.toggleShown(spec.id(), on);
                d.roundedRect(tx, cy - 7.0F, 28.0F, 14.0F, 7.0F,
                        mixColor(this.theme.panelAlt(), this.theme.accent(), anim));
                d.circle(tx + 7.0F + 14.0F * anim, cy, 4.6F, mixColor(this.theme.text(), 0xFFFFFFFF, anim));

                final String bindId = spec.hotkeyId();
                final boolean has = bindId != null && this.schema.find(bindId) != null;
                final boolean capturing = bindId != null && bindId.equals(this.captureId);
                final String chord = has ? this.store.get(bindId).asString() : "";
                final String text = !has ? this.tr("xcore.ui.keybind_missing")
                        : capturing ? this.captureChordText()
                        : (chord.isEmpty() ? this.tr("xcore.ui.keybind_unset") : chord);
                this.box(d, bx, cy - 9.0F, bindW, 18.0F, 5.0F, this.theme.panelAlt(),
                        capturing ? this.theme.accent() : this.theme.border());
                this.drawText(graphics, this.trimTo(text, bindW - 10), bx + 5, cy - 4,
                        capturing ? this.theme.accent() : this.theme.text(), false);
                break;
            }
            case INT:
            case DOUBLE:
            {
                final boolean inputMode = this.numberInput(spec);

                final int toggleW = this.numToggleW();
                final int btnX = cr - toggleW;
                final boolean btnHover = mouseX >= btnX && mouseX <= cr
                        && mouseY >= cy - 8 && mouseY <= cy + 8 && !this.popupOpen();
                this.box(d, btnX, cy - 8.0F, toggleW, 16.0F, 4.0F, this.theme.panelAlt(),
                        (inputMode || btnHover) ? this.theme.accent() : this.theme.border());
                this.drawText(graphics, inputMode ? this.tr("xcore.ui.slider") : this.tr("xcore.ui.input"),
                        btnX + 5, cy - 4, inputMode ? this.theme.accent() : this.theme.textMuted(), false);

                if (inputMode)
                {
                    final int w = Math.max(30, btnX - 6 - x);
                    final boolean editing = spec.id().equals(this.editId);
                    this.box(d, x, cy - 10.0F, w, 20.0F, 5.0F, this.theme.panelAlt(),
                            editing ? this.theme.accent() : this.theme.border());
                    final String text = editing ? (this.editBuffer == null ? "" : this.editBuffer)
                            : this.numberText(spec, value);
                    this.recordTextField(spec.id(), text, x + 6, cy - 4, w - 12, 96);

                    if (editing)
                    {
                        this.drawTextSelection(graphics, d, spec.id(), this.editBuffer, x + 6, cy - 4, w - 12);
                        this.drawText(graphics, this.editBuffer, x + 6, cy - 4, this.theme.text(), false);
                        final int caret = x + 6 + this.textW(this.editBuffer.substring(0,
                                Math.min(this.editCursor, this.editBuffer.length())));
                        final int caretH = this.caretHeight();
                        d.rect(caret, cy - caretH / 2.0F, 1.0F, caretH, this.theme.accent());
                    }
                    else
                    {
                        this.drawText(graphics, this.trimTo(text, w - 12), x + 6, cy - 4, this.theme.text(), false);
                    }

                    break;
                }

                final int trackW = this.sliderTrackW(spec);
                final Float shown = this.shownRatio.get(spec.id());
                final boolean dragging = spec.id().equals(this.dragId);
                final OptionValue preview = dragging ? this.dragPreview.get(spec.id()) : null;
                final OptionValue shownValue = preview == null ? value : preview;
                final double ratio = dragging || shown == null ? spec.ratioOf(shownValue) : shown.floatValue();
                final float fillW = Math.max(2.0F, (float) (trackW * ratio));
                d.roundedRect(x, cy - 1.5F, trackW, 3.0F, 1.5F, this.theme.panelAlt());
                d.roundedRect(x, cy - 1.5F, fillW, 3.0F, 1.5F, this.theme.accent());
                d.circle(x + fillW, cy, dragging ? 5.6F : 4.2F, this.theme.text());

                final String number = this.numberText(spec, shownValue);
                this.drawText(graphics, number, btnX - 8 - this.textW(number), cy - 4,
                        this.theme.text(), false);
                break;
            }
            case ENUM:
            {
                final int index = value.asEnumIndex();

                if (this.isSegmented(spec))
                {
                    this.drawSegmentedEnum(graphics, d, spec, index, x, cr, cy, mouseX, mouseY);
                    break;
                }

                final String name = index >= 0 && index < spec.enumNames().size()
                        ? this.tr(spec.enumLabel(index)) : "?";
                final boolean open = spec.id().equals(this.dropId);
                this.box(d, x, cy - 10.0F, cw, 20.0F, 5.0F, this.theme.panelAlt(),
                        open ? this.theme.accent() : this.theme.border());
                this.drawText(graphics, this.trimTo(name, cw - 26), x + 7, cy - 4, this.theme.text(), false);
                this.chevronDown(d, cr - 11.0F, cy, this.theme.textMuted());
                break;
            }
            case COLOR:
            {
                final int argb = value.asColor();
                final String hex = String.format("#%08X", Integer.valueOf(argb));
                this.box(d, x, cy - 10.0F, cw, 20.0F, 5.0F, this.theme.panelAlt(), this.theme.border());
                this.box(d, x + 5.0F, cy - 6.0F, 12.0F, 12.0F, 2.0F, argb, this.theme.border());
                this.drawText(graphics, this.trimTo(hex, cw - 26), x + 22, cy - 4,
                        this.theme.text(), false);
                break;
            }
            case STRING:
            {
                final boolean editing = spec.id().equals(this.editId);
                this.box(d, x, cy - 10.0F, cw, 20.0F, 5.0F, this.theme.panelAlt(),
                        editing ? this.theme.accent() : this.theme.border());
                this.recordTextField(spec.id(), editing ? this.editBuffer : value.asString(), x + 7, cy - 4, cw - 14, 96);

                if (editing)
                {
                    this.drawTextSelection(graphics, d, spec.id(), this.editBuffer, x + 7, cy - 4, cw - 14);
                    this.drawText(graphics, this.editBuffer, x + 7, cy - 4, this.theme.text(), false);
                    final int caret = x + 7 + this.textW(this.editBuffer.substring(0,
                            Math.min(this.editCursor, this.editBuffer.length())));
                    final int caretH = this.caretHeight();
                    d.rect(caret, cy - caretH / 2.0F, 1.0F, caretH, this.theme.accent());
                }
                else
                {
                    this.drawText(graphics, this.trimTo(value.asString(), cw - 14), x + 7, cy - 4,
                            this.theme.text(), false);
                }

                break;
            }
            case KEYBIND:
            {
                final boolean capturing = spec.id().equals(this.captureId);
                final String chord = value.asString();
                this.box(d, x, cy - 10.0F, cw, 20.0F, 5.0F, this.theme.panelAlt(),
                        capturing ? this.theme.accent() : this.theme.border());
                final String text = capturing ? this.captureChordText()
                        : (chord.isEmpty() ? this.tr("xcore.ui.keybind_unset") : chord);
                this.drawText(graphics, this.trimTo(text, cw - 14), x + 7, cy - 4,
                        capturing ? this.theme.accent() : this.theme.text(), false);
                break;
            }
            case KEYBIND_SETTINGS:
            {
                final KeybindSettings settings = value.asKeybindSettings();
                final boolean open = spec.id().equals(this.captureSettingsId);
                this.box(d, x, cy - 10.0F, cw, 20.0F, 5.0F, this.theme.panelAlt(),
                        open ? this.theme.accent() : this.theme.border());
                final String text = this.triggerText(settings);
                this.drawText(graphics, this.trimTo(text, cw - 14), x + 7, cy - 4, this.theme.textMuted(), false);
                break;
            }
            case ACTION:
            {
                final String text = spec.actionLabel() == null ? this.tr("xcore.ui.execute")
                        : this.tr(spec.actionLabel());
                this.box(d, x, cy - 10.0F, cw, 20.0F, 5.0F, this.theme.panelAlt(), this.theme.border());
                final int tw = Math.min(cw - 14, this.textW(text));
                this.drawText(graphics, this.trimTo(text, cw - 14), x + Math.max(4, (cw - tw) / 2),
                        cy - 4, this.theme.text(), false);
                break;
            }
            case CURVE:
            {

                final int btnW = this.curveEditW();
                final int editX = x;
                final int bx = x + btnW + 6;
                final int pw = Math.max(50, cr - bx);
                this.box(d, bx, cy - 10.0F, pw, 20.0F, 5.0F, this.theme.panelAlt(), this.theme.border());
                d.rect(bx + 4, cy + 5, pw - 8, 1.0F, tint(this.theme.border(), 0x88));
                d.rect(bx + 4, cy - 6, pw - 8, 1.0F, tint(this.theme.border(), 0x44));

                final int spanPx = Math.max(8, pw - 8);
                final int seg = Math.max(12, Math.min(96, spanPx / 3));
                final List<float[]> pts = CurveMath.sample(value.asString(), seg);
                final List<float[]> path = new ArrayList<float[]>();

                for (final float[] pt : pts)
                {
                    path.add(new float[] {
                            bx + 4 + Math.max(0.0F, Math.min(1.0F, pt[0])) * spanPx,
                            cy + 6 - Math.max(0.0F, Math.min(1.0F, pt[1])) * 12.0F});
                }

                d.polyline(path, 1.4F, this.theme.accent());

                this.box(d, editX, cy - 9.0F, btnW, 18.0F, 4.0F, this.theme.panelAlt(), this.theme.border());
                final String editText = this.tr("xcore.ui.edit");
                this.drawText(graphics, editText, editX + (btnW - this.textW(editText)) / 2, cy - 4,
                        this.theme.textMuted(), false);
                break;
            }
            case LIST:
            case STRING_LIST:
            case STRUCTURED_LIST:
                this.listRow(graphics, d, spec, y, left, right, mouseX, mouseY);
                break;
            default:
                break;
        }
    }

    private int sliderTrackW(OptionSpec spec)
    {
        return 150;
    }

    private int sliderTrackW()
    {
        final int btnX = this.contentRight() - this.numToggleW();
        final int reserve = Math.max(40, this.textW("0.000"));
        return Math.max(30, btnX - 8 - reserve - this.controlX());
    }

    int caretHeight()
    {
        return Math.max(8, Math.round(12.0F * this.textScale()));
    }

    private int curveEditW()
    {
        return Math.max(38, this.textW(this.tr("xcore.ui.edit")) + 14);
    }

    private boolean numberInput(OptionSpec spec)
    {
        final Boolean mode = this.inputModes.get(spec.id());
        return mode != null ? mode.booleanValue() : spec.numericInput();
    }

    private String numberText(OptionSpec spec, OptionValue value)
    {
        if (spec.kind() == OptionKind.INT)
        {
            return String.valueOf(value.asInt());
        }

        final double raw = value.asDouble();
        final String text = String.format("%.3f", Double.valueOf(raw));
        return text.replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private String listCountText(OptionSpec spec)
    {
        return this.tr("xcore.ui.list_count", Integer.valueOf(this.listEntryCount(spec)));
    }

    private String listLeadingText(OptionSpec spec)
    {
        if (spec.kind() != OptionKind.LIST)
        {
            return this.listCountText(spec);
        }

        final ListValue value = this.store.get(spec.id()).asListValue();
        return this.tr("xcore.ui.list_profile_count", value.activeProfile(), Integer.valueOf(this.listEntryCount(spec)));
    }

    private int listProfileW(OptionSpec spec)
    {
        return Math.max(64, Math.min(140, this.textW(this.listLeadingText(spec)) + 22));
    }

    private int listLeadingW(OptionSpec spec)
    {
        return spec.kind() == OptionKind.LIST ? this.listProfileW(spec) : this.textW(this.listCountText(spec));
    }

    private void listRow(GuiGraphics graphics, GuiDraw2D d, OptionSpec spec, int y, int left, int right,
            int mouseX, int mouseY)
    {
        final int addW = this.listAddW();
        final int addX = this.listAddX(spec);
        final int modeW = this.listModeW();
        final int modeX = this.listModeX(spec);
        final int inputX = this.listInputX(spec);
        final int inputW = this.listInputW(spec);
        final int cy = y + this.baseHeight(spec) / 2;

        if (spec.kind() != OptionKind.LIST)
        {
            final String inputId = spec.id() + "::input";
            final boolean editing = inputId.equals(this.editId);
            final String buffer = this.editBuffer == null ? "" : this.editBuffer;
            this.box(d, inputX, cy - 10.0F, inputW, 20.0F, 5.0F, this.theme.panelAlt(),
                    editing ? this.theme.accent() : this.theme.border());
            final String placeholder = this.listPlaceholder(spec);
            final String text = editing ? buffer : placeholder;
            this.recordTextField(inputId, editing ? buffer : "", inputX + 5, cy - 4, inputW - 12, 96);
            this.drawTextSelection(graphics, d, inputId, buffer, inputX + 5, cy - 4, inputW - 12);
            this.drawText(graphics, this.trimTo(text, inputW - 12), inputX + 5, cy - 4,
                    editing ? this.theme.text() : this.theme.textMuted(), false);

            if (editing)
            {
                final int caret = inputX + 5 + this.textW(buffer.substring(0,
                        Math.min(this.editCursor, buffer.length())));
                final int caretH = this.caretHeight();
                d.rect(Math.min(caret, inputX + inputW - 4), cy - caretH / 2.0F, 1.0F, caretH,
                        this.theme.accent());
            }
        }

        if (spec.kind() == OptionKind.LIST && spec.listModeVisible())
        {
            final ListValue.Mode mode = this.store.get(spec.id()).asListValue().mode();
            final String modeText = this.tr(mode.labelKey());
            this.box(d, modeX, cy - 10.0F, modeW, 20.0F, 5.0F, this.theme.panelAlt(), this.theme.border());
            this.drawText(graphics, modeText, modeX + (modeW - this.textW(modeText)) / 2, cy - 4,
                    this.theme.textMuted(), false);
        }

        this.box(d, addX, cy - 10.0F, addW, 20.0F, 5.0F, this.theme.panelAlt(), this.theme.border());
        final String addLabel = this.tr("xcore.ui.add");
        this.drawText(graphics, addLabel, addX + (addW - this.textW(addLabel)) / 2, cy - 4,
                this.theme.text(), false);

        if (spec.kind() == OptionKind.LIST)
        {
            final int profileX = this.listControlX();
            final int profileW = this.listProfileW(spec);
            final boolean profileHover = mouseX >= profileX && mouseX <= profileX + profileW
                    && mouseY >= cy - 10 && mouseY <= cy + 10;
            this.box(d, profileX, cy - 10.0F, profileW, 20.0F, 5.0F,
                    profileHover ? this.theme.panelAlt() : this.theme.panelAlt(),
                    profileHover ? this.theme.accent() : this.theme.border());
            final String profileText = this.trimTo(this.listLeadingText(spec), profileW - 20);
            this.drawText(graphics, profileText, profileX + 6, cy - 4, this.theme.text(), false);
            this.chevronDown(d, profileX + profileW - 10.0F, cy, this.theme.textMuted());
        }
        else
        {
            this.drawText(graphics, this.listCountText(spec), this.listControlX(), cy - 4,
                    this.theme.textMuted(), false);
        }
    }

    private static final class EntryActions
    {
        int delC;
        int downC;
        int upC;
        int editC;
        int editW;
        int actionsLeft;
    }

    private EntryActions entryActions(OptionSpec spec)
    {
        final EntryActions actions = new EntryActions();
        actions.editW = this.textW(this.tr("xcore.ui.edit"));
        actions.delC = this.rowRight(spec) - 8;
        actions.downC = actions.delC - 18;
        actions.upC = actions.downC - 18;
        final int editStep = Math.max(18, actions.editW + 6);
        actions.editC = actions.upC - editStep;
        final boolean detail = this.hasEntryEdit(spec);
        actions.actionsLeft = detail ? actions.editC - actions.editW / 2 : actions.upC - 8;
        return actions;
    }

    private void expandedEntries(GuiGraphics graphics, GuiDraw2D d, OptionSpec spec, Row row, int y, int left,
            int right, int mouseX, int mouseY)
    {
        final int indent = optionRowIndent(row.group.feature(), spec.subItem(), row.depth);
        final int base = y + this.baseHeight(spec);
        final int eh = this.entryH();
        final int cr = this.rowRight(spec);
        final boolean structured = spec.kind() == OptionKind.STRUCTURED_LIST;
        final List<String> entries = structured ? java.util.Collections.<String>emptyList() : this.listEntries(spec);
        final int entryCount = structured ? this.structuredItems(spec).size() : entries.size();
        final float progress = this.listAnimOf(spec.id());
        final int full = entryCount * eh + 6;
        final int viewport = Math.max(0, Math.round(full * progress));

        if (viewport <= 0)
        {
            return;
        }

        final int shift = full - viewport;
        final int entryTop = base + 4 - shift;
        final int clipBottom = base + viewport;
        this.pushClip(graphics, left, base, right, clipBottom);

        final boolean detail = this.hasEntryEdit(spec);
        final EntryActions actions = this.entryActions(spec);
        final int textRight = actions.actionsLeft - 8;

        for (int i = 0; i < entryCount; i++)
        {
            final int ey = entryTop + i * eh;
            final int mid = ey + eh / 2;
            final boolean hover = mouseX >= left && mouseX <= right && mouseY >= ey && mouseY < ey + eh
                    && mouseY >= base && mouseY < clipBottom;

            if (hover)
            {
                d.rect(left + indent, ey, cr - left - indent + 4, eh - 1.0F,
                        tint(this.theme.panelAlt(), 0x55));
            }

            if (structured)
            {
                final StructuredListValue.Item item = this.structuredItems(spec).get(i);
                final String title = this.structuredTitle(spec, item);
                final String summary = this.structuredSummary(spec, item);
                final String shown = summary.isEmpty() ? title : title + " · " + summary;
                this.drawText(graphics, this.trimTo(shown, Math.max(20, textRight - (left + indent + 6))),
                        left + indent + 6, mid - 4, this.theme.text(), false);
            }
            else if (spec.kind() == OptionKind.LIST)
            {
                final String id = entries.get(i);
                final ListKind kind = spec.listKind();
                final ItemStack icon = ListCatalog.icon(kind, id);
                SdfRectRenderer.flush(graphics);
                graphics.renderItem(icon, left + indent + 4, mid - 8);
                final String name = ListCatalog.displayName(kind, id);
                final boolean special = kind.supportsDetail() && !ListTargets.detail(kind, id).isEmpty();
                final String shownName = special ? this.tr("xcore.ui.special_prefix", name) : name;
                final int textLeft = left + indent + 24;
                final int maxName = Math.max(40, Math.min(180, textRight - textLeft - 40));
                final int nameW = Math.min(maxName, this.textW(shownName));
                this.drawText(graphics, this.trimTo(shownName, nameW), textLeft, mid - 4,
                        this.theme.text(), false);
                final int idX = textLeft + nameW + 4;
                final String shownId = kind.supportsDetail() ? ListTargets.core(id) : id;
                this.drawText(graphics, this.trimTo(shownId, Math.max(20, textRight - idX)), idX,
                        mid - 4, this.theme.textMuted(), false);
            }
            else
            {
                final String id = entries.get(i);
                this.drawText(graphics, this.trimTo(id, Math.max(20, textRight - (left + indent + 6))),
                        left + indent + 6, mid - 4, this.theme.text(), false);
            }

            final boolean first = i == 0;
            final boolean last = i == entryCount - 1;

            if (detail)
            {
                this.drawText(graphics, this.tr("xcore.ui.edit"), actions.editC - actions.editW / 2, mid - 4,
                        this.theme.accent(), false);
            }

            this.drawText(graphics, "x", actions.delC - this.textW("x") / 2, mid - 4, this.theme.danger(), false);
            this.chevronDown(d, actions.downC, mid, last ? tint(this.theme.textMuted(), 0x55) : this.theme.textMuted());
            this.chevronUp(d, actions.upC, mid, first ? tint(this.theme.textMuted(), 0x55) : this.theme.textMuted());
        }

        this.popClip(graphics);
    }

    private boolean popupOpen()
    {
        return this.switcherOpen || this.dropId != null || this.colorId != null || this.listEditor.isOpen()
                || this.targetEditor.isOpen() || this.curveEditor.isOpen() || this.triggerPopup.isOpen()
                || this.profilePopup.isOpen() || this.debugPopup.isOpen() || this.captureSettingsId != null;
    }

    boolean shiftDown()
    {
        return this.testShiftDown != null ? this.testShiftDown.booleanValue() : Screen.hasShiftDown();
    }

    void forceShiftForTest(Boolean value)
    {
        this.testShiftDown = value;
    }

    private void playHoverSound()
    {
        final long now = System.currentTimeMillis();

        if (this.fadeAlpha < 0.8F && now - this.lastHoverSoundAt > 35L)
        {
            this.lastHoverSoundAt = now;
            UiSounds.hover();
        }
    }

    private void tooltip(GuiGraphics graphics, int mouseX, int mouseY)
    {
        this.tooltipWindowCount = 0;
        this.tooltipLineCount = 0;

        if (this.popupOpen() || this.captureId != null || this.editId != null)
        {
            this.hoverId = null;
            return;
        }

        final boolean forced = this.tooltipForceId != null;
        final boolean forcedGroup = this.tooltipForceGroup != null;
        String found = forced ? this.tooltipForceId
                : (forcedGroup ? "g:" + this.tooltipForceGroup : null);

        if (!forced && !forcedGroup)
        {
            for (final Row row : this.rows)
            {
                final int y = this.rowY(row);

                if (mouseX < this.listLeft() || mouseX > this.listRight()
                        || !this.rowVisibleAt(row, mouseY, y))
                {
                    continue;
                }

                if (row.header)
                {
                    if (row.group == null || row.categoryHeader)
                    {
                        continue;
                    }

                    final String control = this.headerControlAt(row, mouseX, mouseY, y);

                    if (control != null)
                    {
                        found = control.isEmpty() ? null : control;
                        break;
                    }

                    if (row.group.commentKey() != null && !row.group.commentKey().isEmpty())
                    {
                        found = "g:" + row.group.id();
                        break;
                    }

                    continue;
                }

                found = row.spec.id();
                break;
            }
        }

        final long now = System.currentTimeMillis();

        if (found == null)
        {
            this.hoverId = null;
            this.tooltipSmoothId = null;
            this.tooltipSmoothReady = false;
            return;
        }

        if (!found.equals(this.tooltipSmoothId))
        {
            this.tooltipSmoothId = found;
            this.tooltipSmoothReady = false;
        }

        if (!forced && !found.equals(this.hoverId))
        {
            this.hoverId = found;
            this.hoverSince = now;

            this.playHoverSound();
        }

        if (!forced && now - this.hoverSince < 250L)
        {
            return;
        }

        final boolean groupFound = found.startsWith("g:");
        final OptionSpec spec = groupFound ? null : this.specById(found);
        final ConfigGroup group = groupFound ? this.groupById(found.substring(2)) : null;

        if (groupFound ? group == null : spec == null)
        {
            return;
        }

        final List<String> lines = new ArrayList<String>();

        if (groupFound)
        {
            if (group.commentKey() != null && !group.commentKey().isEmpty())
            {
                lines.add(this.tr(group.commentKey()));
            }
        }
        else
        {
            for (final String comment : spec.comments())
            {
                lines.add(this.tr(comment));
            }

            if (spec.condition() != null && !spec.condition().isEmpty())
            {
                lines.add(this.tr("xcore.tooltip.condition", this.tr(spec.condition())));
            }

            if (spec.has(OptionFlag.DANGEROUS))
            {
                lines.add(this.tr("xcore.tooltip.danger"));
            }

            if (this.showDebug)
            {
                final StringBuilder meta = new StringBuilder(this.tr("xcore.tooltip.meta_id", spec.id()));

                if (spec.kind() == OptionKind.INT || spec.kind() == OptionKind.DOUBLE)
                {
                    meta.append("   ").append(this.tr("xcore.tooltip.meta_range",
                            this.numberText(spec, OptionValue.ofNumber(OptionKind.DOUBLE, spec.min())),
                            this.numberText(spec, OptionValue.ofNumber(OptionKind.DOUBLE, spec.max()))));
                }

                if (spec.kind() == OptionKind.LIST || spec.kind() == OptionKind.STRUCTURED_LIST)
                {
                    meta.append("   ").append(this.tr("xcore.tooltip.meta_count",
                            Integer.valueOf(this.listEntryCount(spec))));
                }

                lines.add("§m" + meta);
            }

            final boolean detailed = !spec.details().isEmpty();
            final boolean shift = this.shiftDown();

            if (detailed)
            {
                if (shift)
                {
                    for (final String detail : spec.details())
                    {
                        lines.add(this.tr(detail));
                    }
                }
                else
                {
                    lines.add("§m" + this.tr("xcore.tooltip.shift_hint"));
                }
            }
        }

        this.tooltipLineCount = lines.size();
        this.drawTooltip(graphics, lines, mouseX, mouseY, null);
    }

    private List<String> wrapTooltipLines(List<String> lines, int maxWidth, int padding)
    {
        final List<String> wrapped = new ArrayList<String>();
        final int limit = Math.max(40, maxWidth - padding * 2);

        for (final String line : lines)
        {
            String text = line == null ? "" : line;
            boolean muted = false;

            if (text.startsWith("§m"))
            {
                muted = true;
                text = text.substring(2);
            }
            else if (text.startsWith("§"))
            {
                text = text.substring(1);
            }

            final String prefix = muted ? "§m" : "";
            final StringBuilder current = new StringBuilder();
            int used = 0;
            int i = 0;

            while (i < text.length())
            {
                String token;
                final char c = text.charAt(i);

                if (c == '$')
                {
                    final int close = text.indexOf('$', i + 1);

                    if (close > i)
                    {
                        token = text.substring(i, close + 1);
                        i = close + 1;
                    }
                    else
                    {
                        token = "$";
                        i++;
                    }
                }
                else if (c == '\\' && i + 1 < text.length() && text.charAt(i + 1) == '$')
                {
                    token = "\\$";
                    i += 2;
                }
                else
                {
                    token = String.valueOf(c);
                    i++;
                }

                final int cw = Math.max(1, MathText.width(this.font, token));

                if (used + cw > limit && current.length() > 0)
                {
                    wrapped.add(prefix + current);
                    current.setLength(0);
                    used = 0;

                    if (" ".equals(token))
                    {
                        continue;
                    }
                }

                current.append(token);
                used += cw;
            }

            if (current.length() > 0 || text.isEmpty())
            {
                wrapped.add(prefix + current);
            }
        }

        return wrapped;
    }

    private int[] drawTooltip(GuiGraphics graphics, List<String> lines, int mouseX, int mouseY, int[] anchor)
    {
        this.tooltipWindowCount++;
        if (lines == null || lines.isEmpty())
        {
            return null;
        }

        final float scale = this.textScale();
        final int padding = 7;
        final int maxWidth = Math.min(300, Math.max(120, Math.round((this.panelW() - 12) / scale)));
        final List<String> wrapped = this.wrapTooltipLines(lines, maxWidth, padding);

        if (wrapped.isEmpty())
        {
            return null;
        }

        int width = 0;

        for (final String line : wrapped)
        {
            width = Math.max(width, Math.min(maxWidth, MathText.width(this.font, line.replace("§m", ""))));
        }

        width = Math.max(120, width + padding * 2);
        final int height = wrapped.size() * 11 + padding * 2;
        final int drawnWidth = Math.round(width * scale);
        final int drawnHeight = Math.round(height * scale);
        final int[] target = this.tooltipTarget(mouseX, mouseY, drawnWidth, drawnHeight, anchor);
        final long nowNanos = System.nanoTime();
        final float moveDt = this.tooltipMoveNanos == 0L ? 0.016F
                : Math.max(0.001F, Math.min(0.05F, (nowNanos - this.tooltipMoveNanos) / 1_000_000_000.0F));
        this.tooltipMoveNanos = nowNanos;

        if (!this.tooltipSmoothReady)
        {
            this.tooltipDrawX = target[0];
            this.tooltipDrawY = target[1];
            this.tooltipSmoothReady = true;
        }
        else
        {
            this.tooltipDrawX = tooltipApproach(this.tooltipDrawX, target[0], TOOLTIP_MOVE_SPEED, moveDt);
            this.tooltipDrawY = tooltipApproach(this.tooltipDrawY, target[1], TOOLTIP_MOVE_SPEED, moveDt);
        }

        final int x = Math.round(this.tooltipDrawX);
        final int y = Math.round(this.tooltipDrawY);
        this.tooltipLastX = x;
        this.tooltipLastY = y;
        this.tooltipLastW = drawnWidth;
        this.tooltipLastH = drawnHeight;

        graphics.pose().pushPose();
        graphics.pose().translate((double) x, (double) y, 0.0D);
        graphics.pose().scale(scale, scale, 1.0F);
        final GuiDraw2D d = new GuiDraw2D(graphics);

        d.roundedRect(0, 0, width, height, 4.0F, tint(this.theme.panel(), TOOLTIP_BG_ALPHA));
        final int border = tint(this.theme.border(), 0xE0);
        d.rect(4.0F, 0.0F, width - 8.0F, 1.0F, border);
        d.rect(4.0F, height - 1.0F, width - 8.0F, 1.0F, border);
        d.rect(0.0F, 4.0F, 1.0F, height - 8.0F, border);
        d.rect(width - 1.0F, 4.0F, 1.0F, height - 8.0F, border);

        int lineY = padding;

        for (final String line : wrapped)
        {
            final boolean muted = line.startsWith("§m");
            final String text = muted ? line.substring(2) : line;
            MathText.draw(graphics, this.font, text, padding, lineY,
                    muted ? this.theme.textMuted() : this.theme.text());
            lineY += 11;
        }

        graphics.pose().popPose();
        return new int[]{x, y, drawnWidth, drawnHeight};
    }

    private int[] tooltipTarget(int mouseX, int mouseY, int w, int h, int[] anchor)
    {
        final int margin = 4;
        final int maxX = Math.max(margin, this.panelW() - w - margin);
        final int maxY = Math.max(margin, this.panelH() - h - margin);
        final int gapX = 12;
        final int gapY = 6;

        if (anchor != null)
        {
            int ax = anchor[0];
            int ay = anchor[1] - h - 4;

            if (ay < margin)
            {
                ay = anchor[1] + anchor[3] + 4;
            }

            return new int[]{clampInt(ax, margin, maxX), clampInt(ay, margin, maxY)};
        }

        final int y = mouseY - gapY;

        if (mouseX + gapX <= maxX)
        {
            return new int[]{mouseX + gapX, clampInt(y, margin, maxY)};
        }

        if (mouseX - gapX - w >= margin)
        {
            return new int[]{mouseX - gapX - w, clampInt(y, margin, maxY)};
        }

        final int leftSpace = mouseX - margin;
        final int rightSpace = this.panelW() - margin - mouseX;
        int x = leftSpace > rightSpace ? mouseX - gapX - w : mouseX + gapX;
        x = clampInt(x, margin, maxX);
        int ty = clampInt(y, margin, maxY);

        if (tooltipOverlapsCursor(x, ty, w, h, mouseX, mouseY))
        {
            final int above = mouseY - gapX - h;
            final int below = mouseY + gapX + 4;

            if (above >= margin)
            {
                ty = above;
            }
            else if (below <= maxY)
            {
                ty = below;
            }
        }

        return new int[]{x, ty};
    }

    private static boolean tooltipOverlapsCursor(int x, int y, int w, int h, int mouseX, int mouseY)
    {
        return x < mouseX + 6 && x + w > mouseX - 6 && y < mouseY + 6 && y + h > mouseY - 6;
    }

    private static int clampInt(int value, int min, int max)
    {
        return value < min ? min : (value > max ? max : value);
    }

    private static float tooltipApproach(float current, float target, float speed, float dt)
    {
        final float diff = target - current;

        if (Math.abs(diff) < 0.05F)
        {
            return target;
        }

        final float blend = 1.0F - (float) Math.exp(-speed * dt);
        return current + diff * blend;
    }

    int tooltipBgAlphaForTest()
    {
        return TOOLTIP_BG_ALPHA;
    }

    int[] tooltipTargetForTest(int mouseX, int mouseY, int w, int h)
    {
        return this.tooltipTarget(mouseX, mouseY, w, h, null);
    }

    static float tooltipApproachForTest(float current, float target, float dt)
    {
        return tooltipApproach(current, target, TOOLTIP_MOVE_SPEED, dt);
    }

    double logicalX(double x)
    {
        return x / this.renderScale() - (this.compactModal ? this.compactOffsetX() : 0);
    }

    double logicalY(double y)
    {
        return y / this.renderScale() - (this.compactModal ? this.compactOffsetY() : 0);
    }

    public boolean handleClick(double mouseX, double mouseY, int button)
    {
        if (this.closing)
        {
            return true;
        }

        return this.handleClick(mouseX, mouseY, button, true);
    }

    boolean handleClickForTest(double mouseX, double mouseY, int button)
    {
        return this.handleClick(mouseX, mouseY, button, false);
    }

    private boolean handleClick(double mouseX, double mouseY, int button, boolean deferClicks)
    {
        mouseX = this.logicalX(mouseX);
        mouseY = this.logicalY(mouseY);
        this.keyboardFocusKey = null;

        if (this.switcherOpen)
        {
            final boolean handled = this.switcherClick(mouseX, mouseY, button);

            if (handled)
            {
                UiSounds.click();
            }

            return true;
        }

        if (deferClicks)
        {
            this.rowClickPending = false;
        }
        final boolean insideList = mouseX >= this.listLeft() && mouseX <= this.listRight()
                && mouseY >= this.listTop() && mouseY <= this.listBottom();

        if (this.debugPopup.isOpen())
        {
            final boolean handled = this.debugPopup.click(mouseX, mouseY, button);

            if (handled)
            {
                UiSounds.click();
            }

            return handled;
        }

        if (this.profilePopup.isOpen())
        {
            final boolean handled = this.profilePopup.click(mouseX, mouseY, button);

            if (handled)
            {
                UiSounds.click();
            }

            return handled;
        }

        if (this.targetEditor.isOpen())
        {
            final boolean handled = this.targetEditor.click(mouseX, mouseY, button);

            if (handled)
            {
                UiSounds.click();
            }

            return handled;
        }

        if (this.listEditor.isOpen())
        {
            final boolean handled = this.listEditor.click(mouseX, mouseY, button);

            if (handled)
            {
                UiSounds.click();
            }

            return handled;
        }

        if (this.curveEditor.isOpen())
        {
            final boolean handled = this.curveEditor.click(mouseX, mouseY, button);

            if (handled)
            {
                UiSounds.click();
            }

            return handled;
        }

        if (this.triggerPopup.isOpen())
        {
            final boolean handled = this.triggerPopup.click(mouseX, mouseY, button);

            if (handled)
            {
                UiSounds.click();
            }

            return handled;
        }

        if (button == 0 && this.handleTextFieldClick(mouseX, mouseY))
        {
            return true;
        }

        this.clearTextFieldDrag();

        if (this.captureId != null)
        {
            if (!this.captureHit(mouseX, mouseY))
            {
                this.endCapture();
                return true;
            }

            if (button >= 0 && button <= 7 && this.capture.press(mouseKey(button)))
            {
                this.captureToStore();
            }

            return true;
        }

        if (this.dropId != null)
        {

            final Row dropRow = this.findRow(this.dropId);

            if (dropRow != null && dropRow.spec != null && dropRow.spec.kind() == OptionKind.ENUM
                    && !this.dropClosing)
            {
                final int dropCy = this.rowY(dropRow) + this.baseHeight(dropRow.spec) / 2;

                if (this.rowControlHit(dropRow.spec, mouseX, mouseY, dropCy))
                {
                    UiSounds.click();
                    this.beginDropClose();
                    return true;
                }
            }

            if (!this.dropClosing && this.dropClick(mouseX, mouseY))
            {
                UiSounds.click();
                return true;
            }
        }

        if (this.colorId != null && this.colorClick(mouseX, mouseY))
        {
            UiSounds.click();
            return true;
        }

        if (this.colorId != null)
        {
            this.coalesceKey = null;
            this.coalesceActive = false;
            this.resetColorTransient();
        }

        if (this.dropId != null)
        {
            this.beginDropClose();
        }

        this.colorId = null;

        if (this.editId != null)
        {
            final String pendingEdit = this.editId;
            boolean structuredInput = false;

            if (pendingEdit.endsWith("::input") && this.editBuffer != null && !this.editBuffer.trim().isEmpty())
            {
                final OptionSpec pendingSpec = this.specById(pendingEdit.substring(0, pendingEdit.length() - 7));
                structuredInput = pendingSpec != null && pendingSpec.kind() == OptionKind.STRUCTURED_LIST;
            }

            this.commitEdit();

            if (structuredInput)
            {
                return true;
            }
        }

        if (this.compactModal && button == 0 && this.compactCloseHit(mouseX, mouseY))
        {
            this.onClose();
            return true;
        }

        if (this.compactModal && button == 0 && mouseY >= 0 && mouseY <= HEADER_H)
        {

            this.compactDragging = true;
            this.compactDragFromX = (float) mouseX;
            this.compactDragFromY = (float) mouseY;
            if (this.compactUserOffsetX < 0)
            {
                this.compactUserOffsetX = this.compactOffsetX();
                this.compactUserOffsetY = this.compactOffsetY();
            }
            return true;
        }

        if (!this.compactModal && !this.popupOpen() && this.topBarButtonClick(mouseX, mouseY))
        {
            UiSounds.click();
            return true;
        }

        if (!this.compactModal && !this.popupOpen() && this.switcherButtonHit(mouseX, mouseY))
        {
            this.openSwitcher();
            UiSounds.click();
            return true;
        }

        if (!this.compactModal && button == 0 && this.detailResetX >= 0
                && mouseX >= this.detailResetX && mouseX <= this.detailResetX + this.detailResetW
                && mouseY >= this.detailResetY && mouseY <= this.detailResetY + this.detailResetH)
        {
            final ConfigGroup sel = this.selectedComponentGroup();

            if (sel != null)
            {
                this.beginHold("group_reset:" + sel.id());
                UiSounds.click();
                return true;
            }
        }

        if (!this.compactModal && mouseX >= this.searchX && mouseX <= this.searchX + this.searchW
                && mouseY >= this.searchY && mouseY <= this.searchY + 28)
        {
            this.syncImeBox();
            this.searchFocused = true;
            this.searchCursor = this.textIndexAt(this.search, this.searchX + 8, mouseX);
            this.focusImeBox(this.search, this.searchCursor, 32);
            this.beginTextFieldDrag("search", mouseX);
            UiSounds.click();
            return true;
        }

        if (this.searchFocused)
        {
            this.syncImeBox();
            this.searchFocused = false;
            this.blurImeBox();
        }

        if (!this.compactModal && this.backButtonW > 0 && mouseX >= this.backButtonX - 6
                && mouseX <= this.backButtonX + this.backButtonW + 6
                && mouseY >= this.backButtonY && mouseY <= this.backButtonY + this.backButtonH)
        {
            this.detailOpen = false;
            this.rebuild();
            UiSounds.click();
            return true;
        }

        if (this.debugButtonClick(mouseX, mouseY))
        {
            UiSounds.click();
            return true;
        }

        if (this.sidebarClick(mouseX, mouseY))
        {
            UiSounds.click();
            return true;
        }

        if (button == 0 && !this.compactModal && this.resetAllButtonW > 0
                && mouseX >= this.resetAllButtonX && mouseX <= this.resetAllButtonX + this.resetAllButtonW
                && mouseY >= this.resetAllButtonY && mouseY <= this.resetAllButtonY + 20)
        {
            this.beginHold("reset_all");
            UiSounds.click();
            return true;
        }

        if (this.componentClick(mouseX, mouseY, button))
        {
            UiSounds.click();
            return true;
        }

        if (this.scrollbarClick(mouseX, mouseY))
        {
            UiSounds.click();
            return true;
        }

        if (!insideList)
        {
            return false;
        }

        if (this.pageT < 0.999F)
        {
            return true;
        }

        final Row hitRow = this.interactiveRowAt(mouseX, mouseY);
        final boolean startsDrag = hitRow != null && this.optionStartsDrag(hitRow, mouseX, mouseY);

        if (deferClicks && button == 0 && hitRow != null && !startsDrag)
        {
            this.rowClickPending = true;
            this.rowClickX = mouseX;
            this.rowClickY = mouseY;
            this.rowClickButton = button;
            this.rowClickScroll = this.scroll;
            return true;
        }

        if (this.clickRowAt(mouseX, mouseY, button))
        {
            if (deferClicks && startsDrag)
            {
                UiSounds.click();
            }

            return true;
        }

        if (button == 0)
        {
            this.contentDrag = true;
            this.contentDragFromY = (float) mouseY;
            this.contentDragFromScroll = this.scroll;
            this.scrollTarget = this.scroll;
            return true;
        }

        return false;
    }

    private boolean clickRowAt(double mouseX, double mouseY, int button)
    {
        for (final Row row : this.rows)
        {
            final int y = this.rowY(row);

            if (!this.rowVisibleAt(row, mouseY, y))
            {
                continue;
            }

            if (row.header)
            {
                return this.headerClick(row, y, mouseX, mouseY, button);
            }

            if (this.optionClick(row, y, mouseX, mouseY, button))
            {
                return true;
            }

            break;
        }

        return false;
    }

    private Row interactiveRowAt(double mouseX, double mouseY)
    {
        for (final Row row : this.rows)
        {
            final int y = this.rowY(row);

            if (!this.rowVisibleAt(row, mouseY, y))
            {
                continue;
            }

            if (row.header)
            {
                if (row.categoryHeader)
                {
                    return row;
                }

                return row.group != null && (row.group.feature() || row.group.section()) ? row : null;
            }

            return row.spec != null && this.optionHit(row.spec, y, mouseX, mouseY) ? row : null;
        }

        return null;
    }

    private boolean optionHit(OptionSpec spec, int y, double mouseX, double mouseY)
    {
        final int baseH = this.baseHeight(spec);
        final int btnY = y + (baseH - ACTION_H) / 2;

        if (mouseY >= btnY && mouseY <= btnY + ACTION_H
                && mouseX >= this.resetX() && mouseX <= this.resetX() + this.actionW())
        {
            return true;
        }

        if (spec.kind() == OptionKind.LIST || spec.kind() == OptionKind.STRING_LIST
                || spec.kind() == OptionKind.STRUCTURED_LIST)
        {
            return this.listRowControlHit(spec, y, mouseX, mouseY);
        }

        return this.rowControlHit(spec, mouseX, mouseY, y + baseH / 2);
    }

    private boolean optionStartsDrag(Row row, double mouseX, double mouseY)
    {
        if (row.header || row.spec == null)
        {
            return false;
        }

        final OptionSpec spec = row.spec;

        if ((spec.kind() != OptionKind.INT && spec.kind() != OptionKind.DOUBLE) || this.numberInput(spec))
        {
            return false;
        }

        final int cy = this.rowY(row) + this.baseHeight(spec) / 2;

        return mouseY >= cy - 10 && mouseY <= cy + 10
                && mouseX >= this.numberLeft() - 6 && mouseX <= this.numberLeft() + this.sliderTrackW(spec) + 6
                && mouseX < this.controlRight() - this.numToggleW();
    }

    private boolean headerClick(Row row, int y, double mouseX, double mouseY, int button)
    {
        if (row.detailHeader && button == 0)
        {
            if (this.layoutEditing)
            {
                final ConfigGroup g = row.group;
                final LayoutStore ls = this.layoutStore();

                final int ix = this.listLeft();
                final int iw = this.listRight() - ix;
                final int btnY = y + 66 + 216 + 12;
                final int btnH = 28;
                final int halfW = (iw - 10) / 2;

                if (mouseX >= ix && mouseX <= ix + halfW && mouseY >= btnY && mouseY <= btnY + btnH)
                {
                    this.beginHold("layout_reset:group:" + g.id());
                    return true;
                }

                if (mouseX >= ix + halfW + 10 && mouseX <= ix + iw
                        && mouseY >= btnY && mouseY <= btnY + btnH)
                {
                    this.beginHold("layout_reset_all");
                    return true;
                }

                if (ls != null && this.inspectorSpan1X >= 0 && mouseY >= this.inspectorSpan1Y
                        && mouseY <= this.inspectorSpan1Y + this.inspectorSpanH)
                {
                    if (mouseX >= this.inspectorSpan1X && mouseX <= this.inspectorSpan1X + this.inspectorSpan1W)
                    {
                        ls.setSpan("group:" + g.id(), 1);
                        return true;
                    }

                    if (mouseX >= this.inspectorSpan2X && mouseX <= this.inspectorSpan2X + this.inspectorSpan2W)
                    {
                        ls.setSpan("group:" + g.id(), 2);
                        return true;
                    }
                }

                if (this.inspectorPinX >= 0 && mouseX >= this.inspectorPinX - 4
                        && mouseX <= this.inspectorPinX + INSPECTOR_SWITCH_W + 4
                        && mouseY >= this.inspectorPinY - 4 && mouseY <= this.inspectorPinY + INSPECTOR_SWITCH_H + 4)
                {
                    this.toggleSelectedPin();
                    return true;
                }

                if (this.inspectorHideX >= 0 && mouseX >= this.inspectorHideX - 4
                        && mouseX <= this.inspectorHideX + INSPECTOR_SWITCH_W + 4
                        && mouseY >= this.inspectorHideY - 4 && mouseY <= this.inspectorHideY + INSPECTOR_SWITCH_H + 4)
                {
                    this.hideSelectedComponent();
                    return true;
                }

                return true;
            }

            if (!row.group.feature())
            {
                final String label = this.tr("xcore.ui.reset_group");
                final int rw = this.textW(label) + 24;
                final int resetX = this.listRight() - rw;
                final int by = y + row.h - 34;

                if (mouseX >= resetX && mouseX <= resetX + rw && mouseY >= by && mouseY <= by + 24)
                {
                    this.beginHold("group_reset:" + row.group.id());
                }

                return true;
            }
        }

        if (row.categoryHeader)
        {
            if (button != 0)
            {
                return false;
            }

            if (!this.isSearching())
            {
                this.toggleCollapsed(categoryCollapsedKey(row.categoryId));
            }

            return true;
        }

        final ConfigGroup group = row.group;

        if (!group.feature())
        {
            if (!group.section() || button != 0)
            {
                return false;
            }

            this.toggleCollapsed(group.id());
            return true;
        }

        final int aw = 74;
        final int bindW = this.featureKeybindW();
        final int triggerW = this.featureTriggerW(group.settingsId());
        final int resetX = this.listRight() - aw;
        final boolean groupUndo = this.hasGroupUndo(group);
        final int toggleX = this.featureToggleX();
        final int keybindX = this.featureKeybindX();
        final int triggerX = this.featureTriggerX(group);
        final int chevX = this.listLeft() + groupRowIndent(row.depth) + 4;

        if (button != 0)
        {
            return false;
        }

        if (mouseX >= resetX && mouseX <= resetX + aw)
        {
            if (groupUndo && this.shiftDown())
            {
                this.undoOneOfGroup(group);
            }
            else
            {
                this.beginHold("group_reset:" + group.id());
            }

            return true;
        }

        if (mouseX >= triggerX && mouseX <= triggerX + triggerW)
        {
            this.captureSettingsId = group.settingsId();
            this.triggerPopup.open(group.settingsId(), triggerX, y + 86);
            return true;
        }

        if (mouseX >= keybindX && mouseX <= keybindX + bindW)
        {
            if (button == 0)
            {
                this.beginCapture(group.keybindId(), keybindX, y + 68, keybindX + bindW, y + 100);
            }

            return true;
        }

        if (mouseX >= toggleX && mouseX <= toggleX + FEATURE_TOGGLE_W)
        {
            this.setBooleanOption(group.enabledId(), !this.store.get(group.enabledId()).asBoolean(),
                    this.groupLabelOf(group));
            return true;
        }

        if (mouseX >= chevX && mouseX <= chevX + FEATURE_CHEV_W)
        {
            if (!row.detailHeader)
            {
                this.toggleCollapsed(group.id());
            }

            return true;
        }

        if (!row.detailHeader)
        {
            this.toggleCollapsed(group.id());
        }

        return true;
    }

    private void toggleCollapsed(String groupId)
    {
        if (!this.isCollapsibleGroup(groupId) && !isCategoryCollapsedKey(groupId))
        {
            return;
        }

        if (this.collapsed.contains(groupId))
        {
            this.collapsed.remove(groupId);

            if (this.isDefaultCollapsedGroup(groupId))
            {
                this.collapsed.add(GROUP_EXPANDED_PREFIX + groupId);
            }
        }
        else
        {
            this.collapsed.add(groupId);
            this.collapsed.remove(GROUP_EXPANDED_PREFIX + groupId);
        }

        ConfigUiState.saveCollapsed(this.store, this.collapsed);
        this.rebuild();
    }

    private void resetGroup(ConfigGroup group)
    {
        for (final OptionSpec spec : this.schema.optionsOf(group.id()))
        {
            this.store.reset(spec.id());
        }

        this.store.flush();
        this.rebuild();
        this.hint = this.tr("xcore.ui.reset_done", this.groupLabelOf(group));
    }

    private int listChevronX(OptionSpec spec)
    {
        final Row row = this.findRow(spec.id());
        final boolean feature = row != null && row.group != null && row.group.feature();
        final int indent = optionRowIndent(feature, spec.subItem(), row == null ? 0 : row.depth);
        return this.listLeft() + indent + 2;
    }

    private int listExpandHitEnd(OptionSpec spec, int chevX)
    {
        return Math.min(this.listControlX() - 4, chevX + LIST_CHEV_W + 2 + this.textW(this.labelOf(spec)));
    }

    private boolean listRowControlHit(OptionSpec spec, int y, double mouseX, double mouseY)
    {
        final int base = y + this.baseHeight(spec);

        if (mouseY < y)
        {
            return false;
        }

        if (mouseY <= base)
        {
            final int chevX = this.listChevronX(spec);
            final int chevEnd = this.listExpandHitEnd(spec, chevX);
            final int inputX = this.listInputX(spec);
            final int inputW = this.listInputW(spec);
            final int modeX = this.listModeX(spec);
            final int addX = this.listAddX(spec);

            return (mouseX >= chevX && mouseX <= chevEnd)
                    || (spec.kind() == OptionKind.LIST
                            && mouseX >= this.listControlX() && mouseX <= this.listControlX() + this.listProfileW(spec))
                    || (spec.kind() != OptionKind.LIST && mouseX >= inputX && mouseX <= inputX + inputW)
                    || (spec.kind() == OptionKind.LIST && spec.listModeVisible()
                            && mouseX >= modeX && mouseX <= modeX + this.listModeW())
                    || (mouseX >= addX && mouseX <= addX + this.listAddW());
        }

        if (!this.expanded.contains(spec.id()))
        {
            return false;
        }

        final int full = this.listFullHeight(spec);
        final int viewport = Math.max(0, Math.round(full * this.listAnimOf(spec.id())));

        if (mouseY < base || mouseY >= base + viewport)
        {
            return false;
        }

        final int shift = full - viewport;
        final int entryTop = base + 4 - shift;
        final int eh = this.entryH();
        final int index = (int) Math.floor((mouseY - entryTop) / eh);
        final int entryCount = this.listEntryCount(spec);

        if (index < 0 || index >= entryCount)
        {
            return false;
        }

        final EntryActions actions = this.entryActions(spec);
        final boolean detail = this.hasEntryEdit(spec);

        if (detail)
        {

            return true;
        }

        return Math.abs(mouseX - actions.delC) <= 8
                || Math.abs(mouseX - actions.downC) <= 8
                || Math.abs(mouseX - actions.upC) <= 8;
    }

    private boolean rowControlHit(OptionSpec spec, double mouseX, double mouseY, int cy)
    {
        if (spec.kind() == OptionKind.LIST || spec.kind() == OptionKind.STRING_LIST
                || spec.kind() == OptionKind.STRUCTURED_LIST)
        {
            return false;
        }

        final int x = this.controlX();
        final int cw = Math.max(40, this.controlRight() - x);
        final int cr = this.controlRight();
        final double dy = mouseY - cy;

        switch (spec.kind())
        {
            case BOOLEAN:
            {
                if (this.isSegmented(spec))
                {
                    return mouseX >= x && mouseX <= cr && Math.abs(dy) <= 10;
                }

                return mouseX >= cr - 36 && mouseX <= cr && Math.abs(dy) <= 10;
            }
            case BOOLEAN_KEY:
                return mouseX >= x && mouseX <= cr && Math.abs(dy) <= 10;
            case INT:
            case DOUBLE:
            {
                final int toggleW = this.numToggleW();
                final int btnX = cr - toggleW;
                final int nx = this.numberLeft();

                if (mouseX >= btnX && mouseX <= cr)
                {
                    return Math.abs(dy) <= 10;
                }

                if (this.numberInput(spec))
                {
                    return mouseX >= nx && mouseX <= nx + this.sliderTrackW(spec) && Math.abs(dy) <= 12;
                }

                return mouseX >= nx - 6 && mouseX <= nx + this.sliderTrackW(spec) + 6 && Math.abs(dy) <= 10;
            }
            case ENUM:
            case COLOR:
            case STRING:
            case KEYBIND:
            case KEYBIND_SETTINGS:
            case ACTION:
                return mouseX >= x && mouseX <= x + cw && Math.abs(dy) <= 10;
            case CURVE:
                return mouseX >= x && mouseX <= x + this.curveEditW() && Math.abs(dy) <= 9;
            default:
                return false;
        }
    }

    private boolean optionClick(Row row, int y, double mouseX, double mouseY, int button)
    {
        final OptionSpec spec = row.spec;
        final int right = this.listRight();
        final int baseH = this.baseHeight(spec);
        final int cy = y + baseH / 2;

        if (button != 0)
        {
            return false;
        }

        final int aw = this.actionW();
        final int resetX = this.resetX();
        final boolean hasUndo = this.hasUndo(spec.id());
        final int btnY = y + (baseH - ACTION_H) / 2;

        if (mouseY >= btnY && mouseY <= btnY + ACTION_H)
        {
            if (mouseX >= resetX && mouseX <= resetX + aw)
            {
                if (hasUndo && this.shiftDown())
                {
                    this.undoOption(spec.id());
                    this.rebuild();
                }
                else
                {
                    this.resetOption(spec.id());
                }

                return true;
            }
        }

        final boolean listKind = spec.kind() == OptionKind.LIST || spec.kind() == OptionKind.STRING_LIST
                || spec.kind() == OptionKind.STRUCTURED_LIST;

        if (listKind)
        {
            if (!this.listRowControlHit(spec, y, mouseX, mouseY))
            {
                return false;
            }

            return this.listRowClick(row, y, mouseX, mouseY);
        }

        if (!this.rowControlHit(spec, mouseX, mouseY, cy))
        {
            return false;
        }

        final int cr = this.controlRight();

        switch (spec.kind())
        {
            case BOOLEAN:
            {
                if (this.isSegmented(spec))
                {
                    if (button == 0)
                    {
                        final int selected = this.segmentedIndexAt(spec, mouseX);

                        if (selected >= 0)
                        {
                            this.setBooleanOption(spec.id(), selected == 1, this.labelOf(spec));
                        }
                    }

                    return true;
                }

                this.toggle(spec);
                return true;
            }
            case BOOLEAN_KEY:
            {
                final int tx = cr - 30;

                if (mouseX >= tx)
                {
                    this.toggle(spec);
                }
                else
                {
                    final String bindId = spec.hotkeyId();

                    if (button == 0 && bindId != null && this.schema.find(bindId) != null)
                    {
                        this.beginCapture(bindId, this.controlX(), cy - 10.0, tx, cy + 10.0);
                    }
                }

                return true;
            }
            case INT:
            case DOUBLE:
            {
                final int toggleW = this.numToggleW();
                final int btnX = cr - toggleW;

                if (mouseX >= btnX)
                {
                    final boolean toInput = !this.numberInput(spec);
                    this.inputModes.put(spec.id(), Boolean.valueOf(toInput));
                    if (toInput)
                    {

                        this.beginNumberInputEdit(spec);
                    }
                    return true;
                }

                if (this.numberInput(spec))
                {
                    if (mouseX >= this.numberLeft() && mouseX <= this.numberLeft() + this.sliderTrackW(spec))
                    {
                        this.beginEdit(spec.id(), this.numberText(spec, this.store.get(spec.id())));
                        this.beginTextFieldDrag(spec.id(), mouseX);
                        return true;
                    }

                    return false;
                }

                this.coalesceKey = spec.id();
                this.coalesceActive = false;
                this.dragId = spec.id();
                this.setFromMouse(spec, mouseX);
                return true;
            }
            case ENUM:
            {
                if (this.isSegmented(spec))
                {
                    if (button == 0)
                    {
                        final int selected = this.segmentedIndexAt(spec, mouseX);

                        if (selected >= 0)
                        {
                            this.store.set(spec.id(), OptionValue.ofEnum(selected));
                            this.store.flush();
                        }
                    }

                    return true;
                }

                if (spec.id().equals(this.dropId) && !this.dropClosing)
                {
                    this.beginDropClose();
                }
                else
                {
                    this.dropId = spec.id();
                    this.dropAnim = 0.0F;
                    this.dropClosing = false;
                }

                return true;
            }
            case COLOR:
                this.colorId = spec.id().equals(this.colorId) ? null : spec.id();
                this.popupOffsetX = 0.0F;
                this.popupOffsetY = 0.0F;
                this.coalesceKey = this.colorId == null ? null : spec.id();
                this.coalesceActive = false;
                this.resetColorTransient();

                if (this.colorId != null)
                {
                    final float[] hsv = rgbToHsv(this.store.get(spec.id()).asColor());
                    this.colorHue = hsv[0];
                }

                return true;
            case STRING:
                this.beginEdit(spec.id(), this.store.get(spec.id()).asString());
                this.beginTextFieldDrag(spec.id(), mouseX);
                return true;
            case KEYBIND:
                if (button == 0)
                {
                    this.beginCapture(spec.id(), this.controlX(), cy - 10.0, this.controlRight(), cy + 10.0);
                }
                return true;
            case KEYBIND_SETTINGS:
                this.captureSettingsId = spec.id();
                this.triggerPopup.open(spec.id(), this.controlX(), cy);
                return true;
            case ACTION:
                if (spec.action() != null)
                {
                    spec.action().accept(this.store);
                }
                else
                {
                    this.resetAll();
                }

                return true;
            case CURVE:
                this.curveEditor.open(spec);
                return true;
            default:
                return false;
        }
    }

    private void toggle(OptionSpec spec)
    {
        this.setBooleanOption(spec.id(), !this.store.get(spec.id()).asBoolean(), this.labelOf(spec));
    }

    private void setBooleanOption(String optionId, boolean value, String label)
    {
        final List<String> disabled = this.store.setWithExclusions(optionId, OptionValue.ofBoolean(value));
        this.store.flush();

        if (disabled.isEmpty())
        {
            return;
        }

        final StringBuilder names = new StringBuilder();

        for (final String partner : disabled)
        {
            if (names.length() > 0)
            {
                names.append(", ");
            }

            names.append(this.labelForOption(partner));
        }

        this.showNotice(this.tr("xcore.ui.notice.exclusive", label, names.toString()));
    }

    private String labelForOption(String id)
    {
        final ConfigGroup group = this.schema == null ? null : this.schema.findGroup(
                id.endsWith(".enabled") ? id.substring(0, id.length() - ".enabled".length()) : id);

        if (group != null && id.equals(group.enabledId()))
        {
            return this.groupLabelOf(group);
        }

        final OptionSpec spec = this.schema == null ? null : this.schema.find(id);
        return spec == null ? id : this.labelOf(spec);
    }

    private boolean listRowClick(Row row, int y, double mouseX, double mouseY)
    {
        final OptionSpec spec = row.spec;
        final int chevX = this.listChevronX(spec);
        final int chevEnd = this.listExpandHitEnd(spec, chevX);
        final int addX = this.listAddX(spec);
        final int modeX = this.listModeX(spec);
        final int inputX = this.listInputX(spec);
        final int inputW = this.listInputW(spec);
        final int baseH = this.baseHeight(spec);
        final int base = y + baseH;

        if (mouseY >= y && mouseY <= base)
        {
            if (mouseX >= chevX && mouseX <= chevEnd)
            {
                this.toggleListExpanded(spec);
                return true;
            }

            if (spec.kind() == OptionKind.LIST
                    && mouseX >= this.listControlX() && mouseX <= this.listControlX() + this.listProfileW(spec))
            {
                this.profilePopup.open(spec);
                return true;
            }

            if (spec.kind() != OptionKind.LIST && mouseX >= inputX && mouseX <= inputX + inputW)
            {
                this.beginEdit(spec.id() + "::input", "");
                this.beginTextFieldDrag(spec.id() + "::input", mouseX);
                return true;
            }

            if (spec.kind() == OptionKind.LIST && spec.listModeVisible()
                    && mouseX >= modeX && mouseX <= modeX + this.listModeW())
            {
                final ListValue current = this.store.get(spec.id()).asListValue();
                this.store.set(spec.id(), OptionValue.ofList(current.withMode(current.mode().next())));
                this.store.flush();
                return true;
            }

            if (mouseX >= addX && mouseX <= addX + this.listAddW())
            {

                if (spec.kind() == OptionKind.STRING_LIST)
                {
                    if (spec.listKind() != null)
                    {
                        this.listEditor.open(spec);
                    }
                    else
                    {
                        this.addListEntry(spec, this.editBuffer);
                        this.editBuffer = "";
                    }
                }
                else if (spec.kind() == OptionKind.STRUCTURED_LIST)
                {
                    final int created = this.createStructuredItem(spec, "");

                    if (created >= 0)
                    {
                        this.openStructuredItem(spec, created);
                    }
                }
                else
                {
                    this.listEditor.open(spec);
                }

                return true;
            }

            return false;
        }

        if (!this.expanded.contains(spec.id()) || mouseY < base)
        {
            return false;
        }

        final int full = this.listFullHeight(spec);
        final int viewport = Math.max(0, Math.round(full * this.listAnimOf(spec.id())));

        if (mouseY >= base + viewport)
        {
            return false;
        }

        final int shift = full - viewport;
        final int entryTop = base + 4 - shift;
        final int eh = this.entryH();
        final int index = (int) Math.floor((mouseY - entryTop) / eh);
        final boolean structured = spec.kind() == OptionKind.STRUCTURED_LIST;
        final List<String> entries = structured ? java.util.Collections.<String>emptyList() : this.listEntries(spec);
        final int entryCount = structured ? this.structuredItems(spec).size() : entries.size();

        if (index < 0 || index >= entryCount)
        {
            return false;
        }

        final EntryActions actions = this.entryActions(spec);
        final boolean detail = this.hasEntryEdit(spec);

        if (structured)
        {
            if (Math.abs(mouseX - actions.editC) <= actions.editW / 2.0 + 3)
            {
                this.openStructuredItem(spec, index);
                return true;
            }

            if (Math.abs(mouseX - actions.delC) <= 8)
            {
                this.setStructuredList(spec, this.store.get(spec.id()).asStructuredList().remove(index));
                return true;
            }

            if (Math.abs(mouseX - actions.downC) <= 8)
            {
                this.setStructuredList(spec, this.store.get(spec.id()).asStructuredList().move(index, 1));
                return true;
            }

            if (Math.abs(mouseX - actions.upC) <= 8)
            {
                this.setStructuredList(spec, this.store.get(spec.id()).asStructuredList().move(index, -1));
                return true;
            }

            final long now = System.currentTimeMillis();

            if (spec.id().equals(this.listClickId) && index == this.listClickIndex
                    && now - this.listClickAt <= 400L)
            {
                this.listClickId = null;
                this.listClickIndex = -1;
                this.openStructuredItem(spec, index);
                return true;
            }

            this.listClickId = spec.id();
            this.listClickIndex = index;
            this.listClickAt = now;
            return true;
        }

        if (detail && Math.abs(mouseX - actions.editC) <= actions.editW / 2.0 + 3)
        {
            this.targetEditor.open(spec, index, entries.get(index));
            return true;
        }

        if (Math.abs(mouseX - actions.delC) <= 8)
        {
            final List<String> next = new ArrayList<String>(entries);
            next.remove(index);
            this.setEntries(spec, next);
            return true;
        }

        if (Math.abs(mouseX - actions.downC) <= 8)
        {
            if (index + 1 < entries.size())
            {
                final List<String> next = new ArrayList<String>(entries);
                final String moved = next.remove(index);
                next.add(index + 1, moved);
                this.setEntries(spec, next);
            }

            return true;
        }

        if (Math.abs(mouseX - actions.upC) <= 8)
        {
            if (index > 0)
            {
                final List<String> next = new ArrayList<String>(entries);
                final String moved = next.remove(index);
                next.add(index - 1, moved);
                this.setEntries(spec, next);
            }

            return true;
        }

        if (detail)
        {

            final long now = System.currentTimeMillis();

            if (spec.id().equals(this.listClickId) && index == this.listClickIndex
                    && now - this.listClickAt <= 400L)
            {
                this.listClickId = null;
                this.listClickIndex = -1;
                this.targetEditor.open(spec, index, entries.get(index));
                return true;
            }

            this.listClickId = spec.id();
            this.listClickIndex = index;
            this.listClickAt = now;
            return true;
        }

        return false;
    }

    void setEntries(OptionSpec spec, List<String> entries)
    {
        if (spec.kind() == OptionKind.LIST)
        {
            this.store.set(spec.id(), OptionValue.ofList(this.store.get(spec.id()).asListValue().withEntries(entries)));
        }
        else
        {
            this.store.set(spec.id(), OptionValue.ofStringList(entries));
        }

        this.store.flush();
        this.rebuild();
    }

    private void setStructuredList(OptionSpec spec, StructuredListValue next)
    {
        this.store.set(spec.id(), OptionValue.ofStructuredList(next));
        this.store.flush();
        this.rebuild();
    }

    private int createStructuredItem(OptionSpec spec, String preferredTitle)
    {
        final StructuredListValue current = this.store.get(spec.id()).asStructuredList();
        String title = preferredTitle == null ? "" : preferredTitle.trim();

        if (title.isEmpty())
        {
            title = this.nextNewItemTitle(spec);
        }
        else
        {
            for (final StructuredListValue.Item item : current.items())
            {
                if (title.equals(this.structuredTitle(spec, item)))
                {
                    this.hint = this.tr("xcore.ui.name_duplicate");
                    return -1;
                }
            }
        }

        final Map<String, OptionValue> values = new LinkedHashMap<String, OptionValue>();

        for (final OptionSpec field : spec.itemSchema().options())
        {
            values.put(field.id(), field.defaultValue());
        }

        values.put(spec.titleFieldId(), OptionValue.ofString(title));
        final StructuredListValue next = current.add(new StructuredListValue.Item(values));
        this.store.set(spec.id(), OptionValue.ofStructuredList(next));
        this.store.flush();
        this.hint = "";
        this.expanded.add(spec.id());
        this.rebuild();
        return next.size() - 1;
    }

    private void openStructuredItem(OptionSpec spec, int index)
    {
        final StructuredListValue list = this.store.get(spec.id()).asStructuredList();

        if (list.get(index) == null)
        {
            return;
        }

        final StructuredItemStore childStore = new StructuredItemStore(this.store, spec, index);
        final String base = spec.labelKey() == null || spec.labelKey().isEmpty()
                ? this.tr("xcore.config.title") : this.tr(spec.labelKey());
        final String itemTitle = this.structuredTitle(spec, list.get(index));
        final String fullTitle = itemTitle.isEmpty() ? base : base + " · " + itemTitle;
        final Screen child = this.createChildScreen(childStore, Component.literal(fullTitle), this, this.theme);

        if (child instanceof ConfigScreenBase)
        {
            ((ConfigScreenBase) child).setCompactModal(true);
        }

        this.minecraft.setScreen(child);
    }

    public boolean openStructuredItemForTest(String optionId, int index)
    {
        final OptionSpec spec = this.specById(optionId);

        if (spec == null || spec.kind() != OptionKind.STRUCTURED_LIST
                || this.store.get(optionId).asStructuredList().get(index) == null)
        {
            return false;
        }

        this.openStructuredItem(spec, index);
        return true;
    }

    void addListEntry(OptionSpec spec, String raw)
    {
        final String text = raw == null ? "" : raw.trim();

        if (text.isEmpty())
        {
            return;
        }

        if (spec.kind() == OptionKind.STRING_LIST)
        {
            final List<String> next = new ArrayList<String>(this.store.get(spec.id()).asList());

            if (!next.contains(text))
            {
                next.add(text);
            }

            this.setEntries(spec, next);
            return;
        }

        final boolean tag = text.startsWith("#");

        if (!ListCatalog.valid(spec.listKind(), text))
        {
            this.hint = this.tr("xcore.ui.invalid_id", text);
            return;
        }

        if (tag && !spec.listKind().acceptsTags())
        {
            this.hint = this.tr("xcore.ui.tag_not_accepted");
            return;
        }

        final ListValue current = this.store.get(spec.id()).asListValue();
        final boolean repeatable = spec.listKind().supportsDetail();

        if (!repeatable && current.entries().contains(text))
        {
            this.hint = this.tr("xcore.ui.already_in_list", text);
            return;
        }

        final List<String> next = new ArrayList<String>(current.entries());
        next.add(text);
        this.store.set(spec.id(), OptionValue.ofList(current.withEntries(next)));
        this.store.flush();
        this.expanded.add(spec.id());
        this.rebuild();
    }

    void toggleListEntry(OptionSpec spec, String raw)
    {
        final String id = raw == null ? "" : raw.trim();

        if (id.isEmpty())
        {
            return;
        }

        if (spec.kind() == OptionKind.STRING_LIST)
        {
            final List<String> current = this.store.get(spec.id()).asList();

            if (current.contains(id))
            {
                this.removeListEntry(spec, id);
            }
            else
            {
                this.addListEntry(spec, id);
            }

            return;
        }

        if (spec.listKind().supportsDetail())
        {

            this.addListEntry(spec, id);
            return;
        }

        final List<String> current = this.store.get(spec.id()).asListValue().entries();

        if (current.contains(id))
        {
            this.removeListEntry(spec, id);
            return;
        }

        this.addListEntry(spec, id);
    }

    void replaceListEntry(OptionSpec spec, int index, String text)
    {
        final List<String> entries = new ArrayList<String>(
                spec.kind() == OptionKind.LIST ? this.store.get(spec.id()).asListValue().entries()
                        : this.store.get(spec.id()).asList());

        if (index < 0 || index >= entries.size())
        {
            return;
        }

        entries.set(index, text);
        this.expanded.add(spec.id());
        this.setEntries(spec, entries);
    }

    void removeListEntry(OptionSpec spec, String id)
    {
        final List<String> current = spec.kind() == OptionKind.LIST
                ? this.store.get(spec.id()).asListValue().entries()
                : this.store.get(spec.id()).asList();

        if (!current.contains(id))
        {
            return;
        }

        final List<String> next = new ArrayList<String>(current);
        next.remove(id);
        this.setEntries(spec, next);
    }

    boolean profileEditActive()
    {
        return this.editId != null && this.editId.startsWith(PROFILE_EDIT_PREFIX);
    }

    void beginProfileRename(OptionSpec spec)
    {
        if (spec == null)
        {
            return;
        }

        final ListValue current = this.store.get(spec.id()).asListValue();
        this.beginEdit(PROFILE_EDIT_PREFIX + spec.id(), current.activeProfile());
    }

    void beginProfileRename(OptionSpec spec, double mouseX)
    {
        this.beginProfileRename(spec);
        this.beginTextFieldDrag(PROFILE_EDIT_PREFIX + spec.id(), mouseX);
    }

    void commitProfileRename()
    {
        if (this.profileEditActive())
        {
            this.commitEdit();
        }
    }

    void cancelProfileRename()
    {
        if (this.profileEditActive())
        {
            this.editId = null;
            this.blurImeBox();
        }
    }

    private void beginNumberInputEdit(OptionSpec spec)
    {
        final String text = this.numberText(spec, this.store.get(spec.id()));
        this.beginEdit(spec.id(), text);
        if (this.imeBox != null)
        {
            this.imeBox.setCursorPosition(text.length());
            this.imeBox.setHighlightPos(0);
            this.editCursor = text.length();
            this.imeHighlight = 0;
        }
    }

    private void beginEdit(String id, String initial)
    {
        this.clearTextFieldDrag();

        if (this.searchFocused)
        {
            this.syncImeBox();
            this.searchFocused = false;
        }

        this.listEditor.blurSearch();
        this.blurImeBox();
        this.editId = id;
        this.editBuffer = initial == null ? "" : initial;
        this.editCursor = this.editBuffer.length();
        this.focusImeBox(this.editBuffer, this.editCursor, 96);
    }

    private boolean commitEdit()
    {
        this.clearTextFieldDrag();

        if (this.editId == null)
        {
            return false;
        }

        this.syncImeBox();
        final String id = this.editId;
        final String text = this.editBuffer;
        this.editId = null;
        this.blurImeBox();

        if (id.startsWith(PROFILE_EDIT_PREFIX))
        {
            this.profilePopup.applyRename(text);
            return true;
        }

        if (id.endsWith("::input"))
        {
            final String optionId = id.substring(0, id.length() - 7);
            final OptionSpec spec = this.specById(optionId);

            if (spec != null)
            {
                if (spec.kind() == OptionKind.STRUCTURED_LIST)
                {
                    final String title = text == null ? "" : text.trim();

                    if (!title.isEmpty())
                    {
                        final int created = this.createStructuredItem(spec, title);

                        if (created >= 0)
                        {
                            this.openStructuredItem(spec, created);
                        }
                    }
                }
                else
                {
                    this.addListEntry(spec, text);
                }
            }

            return true;
        }

        final OptionSpec spec = this.specById(id);

        if (spec == null)
        {
            return true;
        }

        if (spec.kind() == OptionKind.INT || spec.kind() == OptionKind.DOUBLE)
        {
            try
            {
                final double raw = Double.parseDouble(text.trim());

                if (!Double.isFinite(raw))
                {
                    this.hint = this.tr("xcore.ui.invalid_number");
                }
                else
                {
                    this.store.set(id, spec.clamp(OptionValue.ofNumber(spec.kind(), raw)));
                }
            }
            catch (Throwable ignored)
            {
                this.hint = this.tr("xcore.ui.invalid_number");
            }
        }
        else if (spec.kind() == OptionKind.STRING)
        {
            final boolean changed = this.store.set(id, OptionValue.ofString(text));

            if (!changed && this.store instanceof StructuredItemStore)
            {
                final String message = ((StructuredItemStore) this.store).validationMessage();

                if (message != null && !message.isEmpty())
                {
                    this.hint = this.tr(message);
                }
            }
        }

        this.store.flush();
        return true;
    }

    private void resetAll()
    {
        for (final OptionSpec spec : this.schema.options())
        {
            this.store.reset(spec.id());
        }

        this.store.flush();
        this.rebuild();
        this.hint = this.tr("xcore.ui.restored_defaults");
    }

    static boolean deferredSlider(OptionSpec spec)
    {
        return spec != null && "display.scale".equals(spec.id());
    }

    private void setFromMouse(OptionSpec spec, double mouseX)
    {
        final double ratio = Math.max(0.0D, Math.min(1.0D,
                (mouseX - this.numberLeft()) / Math.max(1, this.sliderTrackW(spec))));
        final OptionValue next = spec.fromRatio(ratio);

        if (deferredSlider(spec))
        {
            this.dragPreview.put(spec.id(), next);
            this.shownRatio.put(spec.id(), Float.valueOf((float) spec.ratioOf(next)));
            return;
        }

        this.store.set(spec.id(), next);
        this.shownRatio.put(spec.id(), Float.valueOf((float) spec.ratioOf(this.store.get(spec.id()))));
    }

    private boolean sidebarClick(double mouseX, double mouseY)
    {
        if (!this.inSidebar(mouseX, mouseY))
        {
            return false;
        }

        this.clampSidebarScroll();
        int y = this.sidebarListTop() - Math.round(this.sidebarScroll);

        for (final String key : this.categoryKeys())
        {
            if (mouseY >= y && mouseY <= y + 28)
            {
                this.selectCategory(key);
                return true;
            }

            y += 30;
        }

        return false;
    }

    private boolean scrollbarClick(double mouseX, double mouseY)
    {
        if (this.contentHeight <= this.listBottom() - this.listTop())
        {
            return false;
        }

        if (mouseX < this.scrollbarX() - 3 || mouseX > this.scrollbarX() + SCROLLBAR_W + 3
                || mouseY < this.listTop() || mouseY > this.listBottom())
        {
            return false;
        }

        final int trackH = this.listBottom() - this.listTop();
        final int thumbH = Math.max(18, trackH * trackH / this.contentHeight);
        final int maxScroll = Math.max(1, this.contentHeight - trackH);
        final int thumbY = this.listTop() + (int) ((trackH - thumbH) * this.scroll / maxScroll);

        if (mouseY >= thumbY && mouseY <= thumbY + thumbH)
        {
            this.scrollbarGrab = (float) mouseY - thumbY;
        }
        else
        {
            this.scrollbarGrab = thumbH / 2.0F;
            this.scrollbarTo((float) mouseY);
        }

        this.scrollbarDrag = true;
        return true;
    }

    private void scrollbarTo(float mouseY)
    {
        final int trackH = this.listBottom() - this.listTop();
        final int thumbH = Math.max(18, trackH * trackH / this.contentHeight);
        final int travel = Math.max(1, trackH - thumbH);
        final int maxScroll = Math.max(1, this.contentHeight - trackH);
        final float top = Math.max(0.0F, Math.min(travel, mouseY - this.listTop() - this.scrollbarGrab));
        this.scrollTarget = Math.max(0.0F, Math.min(maxScroll, maxScroll * top / travel));
        this.scroll = this.scrollTarget;
    }

    public boolean handleDrag(double mouseX, double mouseY, int button, double dragX, double dragY)
    {
        if (this.closing)
        {
            return true;
        }

        mouseX = this.logicalX(mouseX);
        mouseY = this.logicalY(mouseY);

        if (button == 0 && this.updateTextFieldDrag(mouseX))
        {
            return true;
        }

        if (this.componentDragId != null && button == 0)
        {
            if (!this.componentDragActive && (Math.abs(mouseY - this.componentDragStartY) > 3.0D
                    || Math.abs(mouseX - this.componentDragStartX) > 3.0D))
            {
                this.componentDragActive = true;
            }

            if (this.componentDragActive)
            {
                this.componentDropIndex = this.componentDropIndexAt(mouseY);
            }

            return true;
        }

        if (this.componentScrollbarDrag)
        {
            this.componentScrollbarTo((float) mouseY);
            return true;
        }

        if (this.componentContentDrag)
        {
            final float delta = this.componentContentDragFromY - (float) mouseY;
            final float next = Math.max(0.0F, Math.min(this.maxComponentScroll(),
                    this.componentContentDragFromScroll + delta));
            this.componentScrollTarget = next;
            this.componentScroll = next;
            return true;
        }

        if (this.compactModal && this.compactDragging)
        {
            final int maxX = Math.max(4, this.uiWidth() - this.panelW() - 4);
            final int maxY = Math.max(4, this.uiHeight() - this.panelH() - 4);
            this.compactUserOffsetX = Math.max(4, Math.min(maxX,
                    (int) Math.round(this.compactUserOffsetX + mouseX - this.compactDragFromX)));
            this.compactUserOffsetY = Math.max(4, Math.min(maxY,
                    (int) Math.round(this.compactUserOffsetY + mouseY - this.compactDragFromY)));
            this.compactDragFromX = (float) mouseX;
            this.compactDragFromY = (float) mouseY;
            return true;
        }

        if (this.debugPopup.isOpen())
        {
            this.debugPopup.drag(mouseX, mouseY);
            return true;
        }

        if (this.profilePopup.isOpen() && this.profilePopup.drag(mouseX, mouseY))
        {
            return true;
        }

        if (this.targetEditor.isOpen() && this.targetEditor.drag(mouseX, mouseY))
        {
            return true;
        }

        if (this.listEditor.isOpen() && this.listEditor.drag(mouseX, mouseY))
        {
            return true;
        }

        if (this.curveEditor.isOpen() && this.curveEditor.drag(mouseX, mouseY))
        {
            return true;
        }

        if (this.triggerPopup.isOpen() && this.triggerPopup.drag(mouseX, mouseY))
        {
            return true;
        }

        if (this.rowClickPending && button == 0)
        {
            final double dx = mouseX - this.rowClickX;
            final double dy = mouseY - this.rowClickY;

            if (dx * dx + dy * dy > ROW_CLICK_SLOP * ROW_CLICK_SLOP)
            {
                this.rowClickPending = false;
                this.contentDrag = true;
                this.contentDragFromY = (float) this.rowClickY;
                this.contentDragFromScroll = this.rowClickScroll;
                this.scrollTarget = this.scroll;
            }
            else
            {
                return true;
            }
        }

        if (this.gradientDrag && this.colorId != null)
        {
            final Row row = this.findRow(this.colorId);

            if (row != null)
            {
                final int trackX = this.colorPopupX() + GRADIENT_TRACK_X;
                this.applyGradientSpeed(mouseX, trackX, GRADIENT_TRACK_W);
            }

            return true;
        }

        if (this.popupDragging)
        {
            this.popupOffsetX = this.popupBaseX + (float) mouseX - this.popupFromX;
            this.popupOffsetY = this.popupBaseY + (float) mouseY - this.popupFromY;
            return true;
        }

        if (this.scrollbarDrag)
        {
            this.scrollbarTo((float) mouseY);
            return true;
        }

        if (this.contentDrag)
        {
            final float delta = this.contentDragFromY - (float) mouseY;
            final float next = Math.max(0.0F, Math.min(this.maxScroll(), this.contentDragFromScroll + delta));
            this.scrollTarget = next;
            this.scroll = next;
            return true;
        }

        if (this.dragId != null)
        {
            final OptionSpec spec = this.specById(this.dragId);

            if (spec != null)
            {
                this.setFromMouse(spec, mouseX);
            }

            return true;
        }

        if (this.colorId != null)
        {
            final OptionSpec spec = this.specById(this.colorId);

            if (spec != null && this.colorDragMode != 0)
            {
                if (this.coalesceKey == null)
                {
                    this.coalesceKey = spec.id();
                    this.coalesceActive = false;
                }

                this.colorDrag(spec, mouseX, mouseY);
            }

            return true;
        }

        return false;
    }

    public boolean handleRelease(double mouseX, double mouseY, int button)
    {
        if (this.closing)
        {
            return true;
        }

        if (this.textSelecting)
        {
            this.clearTextFieldDrag();
            return true;
        }

        this.debugPopup.release();

        if (button == 0 && this.componentScrollbarDrag)
        {
            this.componentScrollbarDrag = false;
            return true;
        }

        if (button == 0 && this.componentContentDrag)
        {
            this.componentContentDrag = false;
            return true;
        }

        if (button == 0 && this.componentDragId != null)
        {
            this.finishComponentDrag();
            return true;
        }

        if (button == 0 && this.holdButtonId != null)
        {
            final boolean done = this.holdToConfirm.release(System.currentTimeMillis());

            if (!done)
            {
                this.holdButtonId = null;
            }

            return true;
        }

        this.profilePopup.release();
        this.targetEditor.release();
        this.curveEditor.release();
        this.compactDragging = false;
        this.popupDragging = false;
        this.scrollbarDrag = false;
        this.contentDrag = false;
        this.gradientDrag = false;
        this.coalesceKey = null;
        this.coalesceActive = false;

        if (this.colorDragMode != 0)
        {
            this.colorDragMode = 0;
            this.store.flush();
        }

        if (this.captureId != null)
        {
            if (button >= 0 && button <= 7 && this.capture.release(mouseKey(button)))
            {
                this.endCapture();
            }

            return true;
        }

        if (this.dragId != null)
        {
            final OptionValue preview = this.dragPreview.remove(this.dragId);

            if (preview != null)
            {
                this.store.set(this.dragId, preview);
            }

            this.dragId = null;
            this.store.flush();
            return true;
        }

        if (this.rowClickPending)
        {
            final boolean sameButton = button == this.rowClickButton;
            final double lx = this.logicalX(mouseX);
            final double ly = this.logicalY(mouseY);
            final boolean click = sameButton
                    && Math.hypot(lx - this.rowClickX, ly - this.rowClickY) <= ROW_CLICK_SLOP;
            this.rowClickPending = false;

            if (click && this.clickRowAt(this.rowClickX, this.rowClickY, this.rowClickButton))
            {
                UiSounds.click();
            }

            return true;
        }

        return false;
    }

    private void beginCapture(String id, double x1, double y1, double x2, double y2)
    {
        if (this.captureId != null)
        {
            this.endCapture();
        }

        final OptionValue start = this.store == null ? null : this.store.get(id);
        this.captureStartChord = start == null ? "" : start.asString();
        this.captureId = id;
        this.capture.clear();
        KeyBinds.captureBegin();
        this.capture.ignoreHeld(this.downKeyCodes);
        this.captureMinX = Math.min(x1, x2);
        this.captureMinY = Math.min(y1, y2);
        this.captureMaxX = Math.max(x1, x2);
        this.captureMaxY = Math.max(y1, y2);
    }

    private void endCapture()
    {
        if (this.captureId == null)
        {
            return;
        }

        this.captureId = null;
        this.capture.clear();
        this.captureStartChord = "";
        KeyBinds.captureEnd();
    }

    private boolean captureHit(double mouseX, double mouseY)
    {
        return mouseX >= this.captureMinX && mouseX <= this.captureMaxX
                && mouseY >= this.captureMinY && mouseY <= this.captureMaxY;
    }

    public boolean handleKeyRelease(int keyCode)
    {
        if (this.closing)
        {
            return true;
        }

        this.downKeyCodes.remove(Integer.valueOf(keyCode));

        if (this.captureId == null)
        {
            return false;
        }

        if (this.capture.release(keyCode))
        {
            this.endCapture();
        }

        return true;
    }

    private void captureToStore()
    {
        if (this.captureId == null || !this.capture.hasCandidate())
        {
            return;
        }

        final int[] candidate = this.capture.candidate();
        final String chord = this.chordText(candidate);
        final String[] conflict = this.findCaptureConflict(candidate);

        if (conflict != null)
        {
            final String start = this.captureStartChord == null ? "" : this.captureStartChord;
            this.store.set(this.captureId, OptionValue.ofKeyBind(start));
            this.store.flush();
            this.showNotice(this.tr("xcore.ui.notice.bind_conflict", chord, conflict[0], conflict[1]), true);
            return;
        }

        this.store.set(this.captureId, OptionValue.ofKeyBind(chord));
        this.store.flush();
    }

    private String[] findCaptureConflict(int[] candidate)
    {
        if (candidate == null || candidate.length == 0)
        {
            return null;
        }

        final int[] wanted = sortChordKeys(candidate);

        for (final ConfigScreens.Entry entry : ConfigScreens.all())
        {
            final ConfigSchema otherSchema = entry.store() == null ? null : entry.store().schema();

            if (otherSchema == null)
            {
                continue;
            }

            for (final OptionSpec spec : otherSchema.options())
            {
                if (spec.kind() != OptionKind.KEYBIND
                        || (entry.store() == this.store && this.captureId != null && this.captureId.equals(spec.id())))
                {
                    continue;
                }

                final OptionValue value = entry.store().get(spec.id());
                final int[] keys = value == null ? null : KeyBinds.resolveChord(value.asString());

                if (keys == null || keys.length == 0 || !sameChordKeys(wanted, sortChordKeys(keys)))
                {
                    continue;
                }

                String owner = ConfigScreens.displayName(entry.store());

                if (owner == null || owner.isEmpty())
                {
                    owner = otherSchema.ownerId();
                }

                return new String[] { owner, this.labelOf(spec) };
            }
        }

        return null;
    }

    private static int[] sortChordKeys(int[] keys)
    {
        final int[] copy = keys.clone();
        Arrays.sort(copy);
        return copy;
    }

    private static boolean sameChordKeys(int[] left, int[] right)
    {
        if (left.length != right.length)
        {
            return false;
        }

        for (int i = 0; i < left.length; i++)
        {
            if (left[i] != right[i])
            {
                return false;
            }
        }

        return true;
    }

    private String captureChordText()
    {
        final OptionValue value = this.captureId == null ? null : this.store.get(this.captureId);
        final String chord = value == null ? "" : value.asString();
        return chord.isEmpty() ? this.tr("xcore.ui.keybind_unset") : chord;
    }

    private String chordText(int[] keys)
    {
        final StringBuilder text = new StringBuilder();

        for (int i = 0; i < keys.length; i++)
        {
            if (i > 0)
            {
                text.append('+');
            }

            text.append(describeKey(keys[i]));
        }

        return text.toString();
    }

    private boolean keyboardNavigationOn()
    {
        return ConfigUiSettings.initialized() && ConfigUiSettings.keyboardNavigation();
    }

    private boolean keyboardNavigationEnabled()
    {
        return this.keyboardNavigationOn() && !this.closing && !this.popupOpen()
                && this.captureId == null && this.editId == null && !this.searchFocused;
    }

    private String keyboardKey(Row row)
    {
        if (row == null || row.h <= 0)
        {
            return null;
        }

        if (row.header)
        {
            if (row.categoryHeader)
            {
                return this.isSearching() ? null : "c:" + row.categoryId;
            }

            if (row.group == null || row.suppressHeader
                    || (!row.group.feature() && !row.group.section()))
            {
                return null;
            }

            return "g:" + row.group.id();
        }

        return row.spec == null ? null : "o:" + row.spec.id();
    }

    private boolean keyboardRowVisible(Row row)
    {
        final int y = this.rowY(row);

        if (row.h <= 0 || y + row.h <= this.listTop() || y >= this.listBottom())
        {
            return false;
        }

        if (row.header)
        {
            return true;
        }

        return row.clipBottom > row.clipTop && row.y + row.h > row.clipTop && row.y < row.clipBottom;
    }

    private List<Row> keyboardTargets()
    {
        final List<Row> targets = new ArrayList<Row>();

        for (final Row row : this.rows)
        {
            if (this.keyboardKey(row) != null && this.keyboardRowVisible(row))
            {
                targets.add(row);
            }
        }

        return targets;
    }

    private Row keyboardRowByKey(String key)
    {
        if (key == null)
        {
            return null;
        }

        for (final Row row : this.rows)
        {
            if (key.equals(this.keyboardKey(row)))
            {
                return row;
            }
        }

        return null;
    }

    private void setKeyboardFocus(Row row)
    {
        final String key = this.keyboardKey(row);

        if (key == null)
        {
            this.keyboardFocusKey = null;
            return;
        }

        if (!key.equals(this.keyboardFocusKey))
        {
            this.keyboardFocusKey = key;
            this.playHoverSound();
        }

        this.scrollKeyboardRowIntoView(row);
    }

    private void scrollKeyboardRowIntoView(Row row)
    {
        final int top = this.listTop();
        final int bottom = this.listBottom();
        final int rowTop = (int) (top + row.y - this.scrollTarget);

        if (rowTop < top)
        {
            this.scrollTarget -= (top - rowTop);
        }
        else if (rowTop + row.h > bottom)
        {
            this.scrollTarget += rowTop + row.h - bottom;
        }

        this.clampScroll();
    }

    private boolean moveKeyboardFocus(int step, boolean wrap)
    {
        final List<Row> targets = this.keyboardTargets();

        if (targets.isEmpty())
        {
            this.keyboardFocusKey = null;
            return true;
        }

        int index = -1;

        if (this.keyboardFocusKey != null)
        {
            for (int i = 0; i < targets.size(); i++)
            {
                if (this.keyboardFocusKey.equals(this.keyboardKey(targets.get(i))))
                {
                    index = i;
                    break;
                }
            }
        }

        if (index < 0)
        {
            index = step >= 0 ? 0 : targets.size() - 1;
        }
        else
        {
            index += step;

            if (index < 0)
            {
                index = wrap ? targets.size() - 1 : 0;
            }
            else if (index >= targets.size())
            {
                index = wrap ? 0 : targets.size() - 1;
            }
        }

        this.setKeyboardFocus(targets.get(index));
        return true;
    }

    private boolean keyboardFocusEdge(boolean first)
    {
        final List<Row> targets = this.keyboardTargets();

        if (targets.isEmpty())
        {
            this.keyboardFocusKey = null;
            return true;
        }

        this.setKeyboardFocus(targets.get(first ? 0 : targets.size() - 1));
        return true;
    }

    private boolean keyboardActivate()
    {
        final Row row = this.keyboardRowByKey(this.keyboardFocusKey);

        if (row == null || this.keyboardKey(row) == null || !this.keyboardRowVisible(row))
        {
            return false;
        }

        final boolean acted = row.header ? this.keyboardActivateHeader(row) : this.keyboardActivateOption(row);

        if (acted)
        {
            UiSounds.click();
        }

        return acted;
    }

    private boolean keyboardActivateHeader(Row row)
    {
        if (row.categoryHeader)
        {
            if (this.isSearching())
            {
                return false;
            }

            this.toggleCollapsed(categoryCollapsedKey(row.categoryId));
            return true;
        }

        final ConfigGroup group = row.group;

        if (group == null)
        {
            return false;
        }

        if (group.feature() && group.enabledId() != null && this.schema.find(group.enabledId()) != null)
        {
            this.setBooleanOption(group.enabledId(), !this.store.get(group.enabledId()).asBoolean(),
                    this.groupLabelOf(group));
            return true;
        }

        if (this.isCollapsibleGroup(group.id()))
        {
            this.toggleCollapsed(group.id());
            return true;
        }

        return false;
    }

    private boolean keyboardActivateOption(Row row)
    {
        final OptionSpec spec = row.spec;

        if (spec == null)
        {
            return false;
        }

        switch (spec.kind())
        {
            case BOOLEAN:
            case BOOLEAN_KEY:
                this.toggle(spec);
                return true;
            case INT:
            case DOUBLE:
                this.beginEdit(spec.id(), this.numberText(spec, this.store.get(spec.id())));
                return true;
            case ENUM:
                if (spec.id().equals(this.dropId) && !this.dropClosing)
                {
                    this.beginDropClose();
                }
                else
                {
                    this.dropId = spec.id();
                    this.dropAnim = 0.0F;
                    this.dropClosing = false;
                }

                return true;
            case COLOR:
                if (spec.id().equals(this.colorId))
                {
                    this.colorId = null;
                }
                else
                {
                    this.colorId = spec.id();
                    this.popupOffsetX = 0.0F;
                    this.popupOffsetY = 0.0F;
                    this.coalesceKey = spec.id();
                    this.coalesceActive = false;
                    this.resetColorTransient();
                    this.colorHue = rgbToHsv(this.store.get(spec.id()).asColor())[0];
                }

                return true;
            case STRING:
                this.beginEdit(spec.id(), this.store.get(spec.id()).asString());
                return true;
            case KEYBIND:
            {
                final int cy = this.rowY(row) + this.baseHeight(spec) / 2;
                this.beginCapture(spec.id(), this.controlX(), cy - 10.0, this.controlRight(), cy + 10.0);
                return true;
            }
            case KEYBIND_SETTINGS:
            {
                final int cy = this.rowY(row) + this.baseHeight(spec) / 2;
                this.captureSettingsId = spec.id();
                this.triggerPopup.open(spec.id(), this.controlX(), cy);
                return true;
            }
            case ACTION:
                if (spec.action() != null)
                {
                    spec.action().accept(this.store);
                }
                else
                {
                    this.resetAll();
                }

                return true;
            case CURVE:
                this.curveEditor.open(spec);
                return true;
            case LIST:
            case STRING_LIST:
            case STRUCTURED_LIST:
                this.toggleListExpanded(spec);
                return true;
            default:
                return false;
        }
    }

    private boolean keyboardAdjust(int direction)
    {
        final Row row = this.keyboardRowByKey(this.keyboardFocusKey);

        if (row == null || this.keyboardKey(row) == null || !this.keyboardRowVisible(row))
        {
            return false;
        }

        final boolean acted = row.header ? this.keyboardAdjustHeader(row, direction)
                : this.keyboardAdjustOption(row.spec, direction);

        if (acted)
        {
            UiSounds.click();
        }

        return acted;
    }

    private boolean keyboardAdjustHeader(Row row, int direction)
    {
        if (row.categoryHeader)
        {
            return !this.isSearching() && this.setCollapsed(categoryCollapsedKey(row.categoryId), direction < 0);
        }

        final ConfigGroup group = row.group;

        if (group == null || !this.isCollapsibleGroup(group.id()))
        {
            return false;
        }

        return this.setCollapsed(group.id(), direction < 0);
    }

    private boolean keyboardAdjustOption(OptionSpec spec, int direction)
    {
        if (spec == null)
        {
            return false;
        }

        if (spec.kind() == OptionKind.LIST || spec.kind() == OptionKind.STRING_LIST
                || spec.kind() == OptionKind.STRUCTURED_LIST)
        {
            return this.setListExpanded(spec, direction > 0);
        }

        if (spec.kind() == OptionKind.INT || spec.kind() == OptionKind.DOUBLE)
        {
            final OptionValue current = this.store.get(spec.id());
            final double step = spec.step() > 0.0D ? spec.step() : 1.0D;
            final OptionValue raw = spec.kind() == OptionKind.INT
                    ? OptionValue.ofInt((int) Math.round(current.asDouble() + direction * step))
                    : OptionValue.ofNumber(OptionKind.DOUBLE, current.asDouble() + direction * step);
            final OptionValue next = spec.clamp(raw);

            if (!next.equals(current))
            {
                this.store.set(spec.id(), next);
                this.shownRatio.put(spec.id(), Float.valueOf((float) spec.ratioOf(next)));
                this.store.flush();
            }

            return true;
        }

        if (spec.kind() == OptionKind.ENUM)
        {
            final int next = this.store.get(spec.id()).asEnumIndex() + direction;

            if (next >= 0 && next < spec.enumNames().size())
            {
                this.store.set(spec.id(), OptionValue.ofEnum(next));
                this.store.flush();
            }

            return true;
        }

        return false;
    }

    private boolean setCollapsed(String key, boolean wantCollapsed)
    {
        if (!this.isCollapsibleGroup(key) && !isCategoryCollapsedKey(key))
        {
            return false;
        }

        if (this.collapsed.contains(key) != wantCollapsed)
        {
            this.toggleCollapsed(key);
        }

        return true;
    }

    private void toggleListExpanded(OptionSpec spec)
    {
        final boolean expand = !this.expanded.contains(spec.id());
        final float current = this.listAnimOf(spec.id());
        this.listAnim.put(spec.id(), Float.valueOf(current));

        if (expand)
        {
            this.expanded.add(spec.id());
        }
        else
        {
            this.expanded.remove(spec.id());
        }

        this.rebuild();
    }

    private boolean setListExpanded(OptionSpec spec, boolean expanded)
    {
        if (this.expanded.contains(spec.id()) == expanded)
        {
            return true;
        }

        final float current = this.listAnimOf(spec.id());
        this.listAnim.put(spec.id(), Float.valueOf(current));

        if (expanded)
        {
            this.expanded.add(spec.id());
        }
        else
        {
            this.expanded.remove(spec.id());
        }

        this.rebuild();
        return true;
    }

    private boolean keyboardFocused(Row row)
    {
        return this.keyboardNavigationOn() && this.keyboardFocusKey != null
                && this.keyboardFocusKey.equals(this.keyboardKey(row));
    }

    private void drawKeyboardFocus(GuiDraw2D d, int left, int y, int right, int height)
    {
        d.roundedOutline(left - 4.0F, y + 1.0F, right - left + 8.0F, height - 2.0F, 4.0F, 1.5F,
                tint(this.theme.accent(), 0xE0));
    }

    public boolean handleKey(int keyCode)
    {
        return this.handleKey(keyCode, this.shiftDown());
    }

    public boolean handleKey(int keyCode, boolean shiftDown)
    {
        if (this.closing)
        {
            return true;
        }

        this.downKeyCodes.add(Integer.valueOf(keyCode));

        if (this.captureId != null)
        {
            if (keyCode == 256)
            {
                if (!this.capture.hasCandidate())
                {
                    this.store.set(this.captureId, OptionValue.ofKeyBind(""));
                    this.store.flush();
                }

                this.endCapture();
            }
            else if (this.capture.press(keyCode))
            {
                this.captureToStore();
            }

            return true;
        }

        if (this.handleTextShortcut(keyCode))
        {
            return true;
        }

        if (this.imeBox != null && this.imeBox.isFocused() && !this.shiftDown())
        {
            this.imeHighlight = this.imeBox.getCursorPosition();
        }

        if (this.switcherOpen)
        {
            if (keyCode == 256)
            {
                this.switcherOpen = false;
            }

            return true;
        }

        if (this.debugPopup.isOpen())
        {
            if (keyCode == 256)
            {
                this.debugPopup.close();
                return true;
            }

            if (keyCode == 257 || keyCode == 335)
            {
                this.debugPopup.submit();
                return true;
            }

            if (keyCode == 258 || keyCode == 264 || keyCode == 265)
            {
                return true;
            }

            return false;
        }

        if (this.profilePopup.isOpen())
        {
            if (this.profileEditActive())
            {
                if (keyCode == 257 || keyCode == 335)
                {
                    this.commitProfileRename();
                    return true;
                }

                if (keyCode == 256)
                {
                    this.cancelProfileRename();
                    return true;
                }
            }
            else
            {
                if (keyCode == 256)
                {
                    this.profilePopup.close();
                }

                return true;
            }
        }

        if (this.targetEditor.isOpen())
        {
            return this.targetEditor.key(keyCode);
        }

        if (this.listEditor.isOpen())
        {
            if (this.listEditor.searchFocusedForTest() && this.imeBox != null && this.imeBox.isFocused())
            {
                if (keyCode == 256)
                {

                    this.syncImeBox();
                    return this.listEditor.key(keyCode);
                }

                if (keyCode == 258 || keyCode == 264 || keyCode == 265)
                {

                    return true;
                }

                return false;
            }

            return this.listEditor.key(keyCode);
        }

        if (this.curveEditor.isOpen())
        {
            return this.curveEditor.key(keyCode);
        }

        if (this.triggerPopup.isOpen())
        {
            return this.triggerPopup.key(keyCode);
        }

        if (this.colorId != null && this.colorEditKind != null)
        {
            if (keyCode == 256)
            {
                this.colorEditKind = null;
                this.colorEditBuffer = "";
                this.colorEditCursor = 0;
            }
            else if (keyCode == 257 || keyCode == 335)
            {
                this.commitColorEdit();
            }
            else if (keyCode == 259)
            {
                if (this.colorEditCursor > 0)
                {
                    this.colorEditBuffer = this.colorEditBuffer.substring(0, this.colorEditCursor - 1)
                            + this.colorEditBuffer.substring(this.colorEditCursor);
                    this.colorEditCursor--;
                }
            }
            else if (keyCode == 261)
            {
                if (this.colorEditCursor < this.colorEditBuffer.length())
                {
                    this.colorEditBuffer = this.colorEditBuffer.substring(0, this.colorEditCursor)
                            + this.colorEditBuffer.substring(this.colorEditCursor + 1);
                }
            }
            else if (keyCode == 263)
            {
                this.colorEditCursor = Math.max(0, this.colorEditCursor - 1);
            }
            else if (keyCode == 262)
            {
                this.colorEditCursor = Math.min(this.colorEditBuffer.length(), this.colorEditCursor + 1);
            }
            else if (keyCode == 268)
            {
                this.colorEditCursor = 0;
            }
            else if (keyCode == 269)
            {
                this.colorEditCursor = this.colorEditBuffer.length();
            }

            return true;
        }

        if (this.editId != null)
        {
            if (keyCode == 256)
            {
                this.editId = null;
                this.blurImeBox();
            }
            else if (keyCode == 257 || keyCode == 335)
            {
                this.commitEdit();
            }
            else if (keyCode == 258 || keyCode == 264 || keyCode == 265)
            {

            }
            else
            {

                return false;
            }

            return true;
        }

        if (this.searchFocused)
        {
            if (keyCode == 258 || keyCode == 264 || keyCode == 265)
            {
                return true;
            }

            return false;
        }

        if (keyCode == 256)
        {

            if (this.colorId != null)
            {
                this.commitColorEdit();
                this.colorId = null;
                this.coalesceKey = null;
                this.coalesceActive = false;
                this.resetColorTransient();
                return true;
            }

            if (this.dropId != null)
            {
                this.beginDropClose();
                return true;
            }

            if (this.layoutEditing)
            {
                this.layoutEditing = false;
                this.rebuild();
                return true;
            }

            if (this.uiMode != UiMetrics.Mode.SPLIT && this.detailOpen)
            {
                this.detailOpen = false;
                this.rebuild();
                return true;
            }

            this.saveSelectionState();
            this.onClose();
            return true;
        }

        if (keyCode == 76)
        {

            if (!this.isSearching())
            {
                this.layoutEditing = !this.layoutEditing;

                if (this.layoutEditing && this.uiMode != UiMetrics.Mode.SPLIT)
                {
                    this.detailOpen = true;
                }

                this.rebuild();
            }

            return true;
        }

        if (this.layoutEditing && keyCode == 80)
        {
            this.toggleSelectedPin();
            return true;
        }

        if (this.layoutEditing && keyCode == 72)
        {
            this.hideSelectedComponent();
            return true;
        }

        if ((keyCode == 264 || keyCode == 265) && this.keyboardFocusKey == null)
        {
            if (this.layoutEditing && shiftDown)
            {
                this.moveSelectedComponent(keyCode == 265 ? -1 : 1);
            }
            else
            {
                this.selectAdjacentComponent(keyCode == 265 ? -1 : 1);
            }

            return true;
        }

        if ((keyCode == 257 || keyCode == 335) && this.keyboardFocusKey == null
                && this.selectedComponentId != null)
        {
            if (this.uiMode != UiMetrics.Mode.SPLIT && !this.detailOpen)
            {
                this.detailOpen = true;
                this.rebuild();
            }

            return true;
        }

        if (this.keyboardNavigationEnabled())
        {
            if (keyCode == 258)
            {
                return this.moveKeyboardFocus(shiftDown ? -1 : 1, true);
            }

            if (keyCode == 265)
            {
                return this.moveKeyboardFocus(-1, false);
            }

            if (keyCode == 264)
            {
                return this.moveKeyboardFocus(1, false);
            }

            if (keyCode == 268)
            {
                return this.keyboardFocusEdge(true);
            }

            if (keyCode == 269)
            {
                return this.keyboardFocusEdge(false);
            }

            if (keyCode == 257 || keyCode == 335 || keyCode == 32)
            {
                return this.keyboardFocusKey != null && this.keyboardActivate();
            }

            if (keyCode == 263)
            {
                return this.keyboardFocusKey != null && this.keyboardAdjust(-1);
            }

            if (keyCode == 262)
            {
                return this.keyboardFocusKey != null && this.keyboardAdjust(1);
            }
        }

        if (keyCode == 84)
        {
            this.toggleTheme();
            return true;
        }

        return false;
    }

    public boolean handleChar(char typed)
    {
        if (this.closing || this.captureId != null)
        {
            return true;
        }

        if (this.debugPopup.isOpen())
        {
            return false;
        }

        if (this.profilePopup.isOpen())
        {
            if (this.profileEditActive())
            {

                return false;
            }

            return true;
        }

        if (this.targetEditor.isOpen())
        {
            return this.targetEditor.charTyped(typed);
        }

        if (this.listEditor.isOpen())
        {
            if (this.listEditor.searchFocusedForTest() && this.imeBox != null && this.imeBox.isFocused())
            {

                return false;
            }

            return this.listEditor.charTyped(typed);
        }

        if (this.colorId != null && this.colorEditKind != null && typed >= 32)
        {
            final char c = Character.toUpperCase(typed);
            final boolean hex = "hex".equals(this.colorEditKind);
            final boolean digit = c >= '0' && c <= '9';

            final boolean allowed = hex
                    ? digit || (c >= 'A' && c <= 'F') || (c == '#')
                    : (digit || (c == '-' && this.colorEditBuffer.isEmpty() && this.colorEditCursor == 0));
            final int limit = hex ? 9 : 4;

            if (allowed && this.colorEditBuffer.length() < limit)
            {
                this.colorEditBuffer = this.colorEditBuffer.substring(0, this.colorEditCursor) + c
                        + this.colorEditBuffer.substring(this.colorEditCursor);
                this.colorEditCursor++;
            }

            return true;
        }

        return false;
    }

    public boolean handleScroll(double mouseX, double mouseY, double delta)
    {
        if (this.closing)
        {
            return true;
        }

        mouseX = this.logicalX(mouseX);
        mouseY = this.logicalY(mouseY);

        if (this.switcherOpen)
        {
            final List<SwitcherItem> items = this.switcherItems();
            final int visible = Math.min(items.size(), this.switcherMaxRows());
            final int maxScroll = Math.max(0, items.size() - visible);
            final int step = delta > 0.0D ? -1 : (delta < 0.0D ? 1 : 0);
            this.switcherScroll = Math.max(0, Math.min(maxScroll, this.switcherScroll + step));
            return true;
        }

        if (this.debugPopup.isOpen())
        {
            return true;
        }

        if (this.profilePopup.isOpen())
        {
            this.profilePopup.scroll(delta);
            return true;
        }

        if (this.targetEditor.isOpen())
        {
            this.targetEditor.scroll(delta);
            return true;
        }

        if (this.listEditor.isOpen())
        {
            this.listEditor.scroll(delta);
            return true;
        }

        if (this.inSidebar(mouseX, mouseY))
        {
            this.sidebarScrollTarget = Math.max(0.0F, Math.min(this.sidebarMaxScroll(),
                    this.sidebarScrollTarget - (float) (delta * 26.0D)));
            return true;
        }

        if (this.inComponentPane(mouseX, mouseY))
        {
            this.componentScrollTarget -= (float) (delta * 26.0D);
            this.clampComponentScroll();
            return true;
        }

        if (mouseX >= this.listLeft() && mouseX <= this.listRight()
                && mouseY >= this.listTop() && mouseY <= this.listBottom())
        {
            this.scrollTarget -= (float) (delta * 26.0D);
            this.clampScroll();
            return true;
        }

        return false;
    }

    private float maxScroll()
    {
        return Math.max(0.0F, this.contentHeight - (this.listBottom() - this.listTop()));
    }

    private void clampScroll()
    {
        final float max = this.maxScroll();
        this.scrollTarget = Math.max(0.0F, Math.min(max, this.scrollTarget));
        this.scroll = Math.max(0.0F, Math.min(max, this.scroll));
    }

    private static String describeKey(int keyCode)
    {
        if (keyCode <= -100)
        {
            return "MOUSE" + (-100 - keyCode);
        }

        try
        {
            final String name = com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(keyCode).getName();
            final String prefix = "key.keyboard.";

            if (name.startsWith(prefix))
            {
                final String rest = name.substring(prefix.length());

                if (!rest.isEmpty() && !"unknown".equals(rest) && !isNumeric(rest))
                {
                    return rest.replace('.', '_').toUpperCase(Locale.ROOT);
                }
            }
        }
        catch (Throwable ignored)
        {

        }

        return "KEY_" + keyCode;
    }

    private static boolean isNumeric(String text)
    {
        for (int i = 0; i < text.length(); i++)
        {
            final char c = text.charAt(i);

            if (c < '0' || c > '9')
            {
                return false;
            }
        }

        return true;
    }

    private static int mouseKey(int button)
    {
        return -100 - button;
    }

    private void detachStore()
    {
        if (this.storeListener != null)
        {
            this.store.removeListener(this.storeListener);
            this.storeListener = null;
        }

        this.undoStacks.clear();
    }

    @Override
    public void removed()
    {
        super.removed();
        this.endCapture();
        this.downKeyCodes.clear();
        this.holdButtonId = null;
        this.componentDragId = null;
        this.detachLayoutListener();
        this.detachStore();
    }

    @Override
    public void onClose()
    {
        if (this.closing)
        {
            return;
        }

        this.closing = true;
        this.rowClickPending = false;
        UiSounds.close();
    }

    private void finishClose()
    {
        if (!this.closing)
        {
            return;
        }

        this.closing = false;
        this.store.flush();
        ConfigUiState.save(this.store, this.collapsed, this.showDebug, this.colorGradient, this.colorGradientSpeed,
                this.colorGradientTarget, this.selectedComponentId == null ? "" : this.selectedComponentId,
                this.detailScrollByComponent);
        this.detachLayoutListener();
        this.detachStore();

        if (this.returnScreen == null)
        {
            super.onClose();
        }
        else
        {
            this.minecraft.setScreen(this.returnScreen);
        }
    }

    void onTriggerClosed()
    {
        this.captureSettingsId = null;
    }

    private void beginDropClose()
    {
        if (this.dropId != null)
        {
            this.dropClosing = true;
        }
    }

    private void popups(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        if (this.popupDim > 0.004F)
        {

            d.rect(0, 0, this.panelW(), this.panelH(), Math.round(122.0F * this.popupDim) << 24);
        }

        this.drawDrop(graphics, d, mouseX, mouseY);
        this.drawColorPopup(graphics, d, mouseX, mouseY);
        this.triggerPopup.render(graphics, d, mouseX, mouseY);
        this.targetEditor.render(graphics, d, mouseX, mouseY);
        this.profilePopup.render(graphics, d, mouseX, mouseY);
        this.debugPopup.render(graphics, d, mouseX, mouseY);
        this.listEditor.render(graphics, d, mouseX, mouseY);
        this.curveEditor.render(graphics, d, mouseX, mouseY);
        this.drawSwitcherPopup(graphics, d, mouseX, mouseY);
    }

    private void drawDrop(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        final Row row = this.findRow(this.dropId);

        if (row == null || row.spec == null)
        {
            return;
        }

        final OptionSpec spec = row.spec;
        final List<String> names = spec.enumNames();
        final int pw = Math.min(Math.max(60, this.rowRight(spec) - this.controlX()), 160);
        final int x = this.controlRight() - pw;
        final int itemH = 20;
        final int visible = Math.min(names.size(), 8);
        final int fullH = visible * itemH + 4;
        final int y = Math.max(this.listTop(), Math.min(this.rowY(row) + this.baseHeight(spec) - 2,
                this.listBottom() - fullH - 8));
        final float p = Math.max(0.0F, Math.min(1.0F, this.dropAnim));

        if (p <= 0.01F)
        {
            return;
        }

        final int ph = Math.max(2, Math.round(fullH * p));
        d.roundedRect(x, y, pw, ph, 6.0F, this.theme.border());
        d.roundedRect(x + 1.0F, y + 1.0F, pw - 2.0F, Math.max(0.0F, ph - 2.0F), 5.0F, this.theme.panel());
        this.enableScissor(graphics, x, y, x + pw, y + ph);

        for (int i = 0; i < visible; i++)
        {
            final int iy = y + i * itemH;

            if (iy >= y + ph)
            {
                break;
            }

            final boolean hover = !this.dropClosing && mouseX >= x && mouseX <= x + pw
                    && mouseY >= iy && mouseY <= iy + itemH;
            final boolean current = this.store.get(spec.id()).asEnumIndex() == i;

            if (hover)
            {
                d.roundedRect(x + 2.0F, iy + 1.0F, pw - 4.0F, itemH - 2.0F, 4.0F, this.theme.panelAlt());
            }

            this.drawText(graphics, this.trimTo(this.tr(spec.enumLabel(i)), pw - 24), x + 9, iy + 6,
                    current ? this.theme.accent() : this.theme.text(), false);

            if (current)
            {
                d.circle(x + pw - 11.0F, iy + itemH / 2.0F, 2.5F, this.theme.accent());
            }
        }

        graphics.disableScissor();
    }

    private boolean dropClick(double mouseX, double mouseY)
    {
        final Row row = this.findRow(this.dropId);

        if (row == null || row.spec == null)
        {
            this.dropId = null;
            this.dropClosing = false;
            this.dropAnim = 0.0F;
            return false;
        }

        final int itemH = 20;
        final int visible = Math.min(row.spec.enumNames().size(), 8);
        final int pw = Math.min(Math.max(60, this.rowRight(row.spec) - this.controlX()), 160);
        final int x = this.controlRight() - pw;
        final int fullH = visible * itemH + 4;
        final int y = Math.max(this.listTop(), Math.min(this.rowY(row) + this.baseHeight(row.spec) - 2,
                this.listBottom() - fullH - 8));

        if (mouseX >= x && mouseX <= x + pw && mouseY >= y && mouseY <= y + fullH)
        {
            final int index = (int) ((mouseY - y) / itemH);

            if (index >= 0 && index < row.spec.enumNames().size())
            {
                this.store.set(row.spec.id(), OptionValue.ofEnum(index));
                this.store.flush();
            }

            this.beginDropClose();
            return true;
        }

        this.beginDropClose();
        return false;
    }

    private static final int COLOR_POPUP_W = 340;
    private static final int COLOR_POPUP_H = 122;
    private static final int PALETTE_SIZE = 72;
    private static final int HUE_W = 10;
    private static final String[] COLOR_CHANNEL_LABELS = {"R", "G", "B", "A"};

    private static final int COLOR_TOP_ROW_Y = 3;
    private static final int COLOR_TOP_ROW_H = 18;
    private static final int COLOR_TOP_TEXT_Y = COLOR_TOP_ROW_Y + (COLOR_TOP_ROW_H - 8) / 2;
    private static final int COLOR_TOP_CENTER_Y = COLOR_TOP_ROW_Y + COLOR_TOP_ROW_H / 2;

    private static final int GRADIENT_BUTTON_X = 128;
    private static final int GRADIENT_BUTTON_W = 40;

    private static final int GRADIENT_TRACK_X = 176;
    private static final int GRADIENT_TRACK_W = 84;

    private int colorPopupW()
    {
        return COLOR_POPUP_W;
    }

    private int colorPopupH()
    {
        return COLOR_POPUP_H;
    }

    private int colorPopupX()
    {
        final int base = (this.panelW() - this.colorPopupW()) / 2 + Math.round(this.popupOffsetX);
        final int min = this.panelX() + 8;
        final int max = this.panelX() + this.panelW() - this.colorPopupW() - 8;
        return Math.max(min, Math.min(Math.max(min, max), base));
    }

    private int colorPopupY(Row row)
    {
        final int base = (this.panelH() - this.colorPopupH()) / 2 + Math.round(this.popupOffsetY);
        final int min = this.panelY() + 4;
        final int max = this.panelY() + this.panelH() - this.colorPopupH() - 4;
        return Math.max(min, Math.min(Math.max(min, max), base));
    }

    private int colorPaletteX()
    {
        return this.colorPopupX() + 10;
    }

    private int colorPaletteY(Row row)
    {
        return this.colorPopupY(row) + 34;
    }

    private int colorPaletteSize()
    {
        return PALETTE_SIZE;
    }

    private int colorHueX()
    {
        return this.colorPaletteX() + PALETTE_SIZE + 6;
    }

    private int colorHueW()
    {
        return HUE_W;
    }

    private int colorLabelX()
    {
        return this.colorPopupX() + 110;
    }

    private int colorTrackX()
    {
        return this.colorPopupX() + 130;
    }

    private int colorTrackW()
    {
        return this.colorPopupW() - 130 - 76;
    }

    private int colorChannelY(Row row, int index)
    {
        return this.colorPopupY(row) + 32 + index * 20;
    }

    private int[] colorHexBox(Row row)
    {
        return new int[]{this.colorPopupX() + 6, this.colorPopupY(row) + 3, 118, 18};
    }

    private static int colorChannelShift(int channel)
    {
        return channel == 3 ? 24 : (2 - channel) * 8;
    }

    static float clamp01(float value)
    {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    static int hsvToArgb(float hueDeg, float sat, float val, int alpha)
    {
        final float h = (((hueDeg % 360.0F) + 360.0F) % 360.0F) / 60.0F;
        final float s = clamp01(sat);
        final float v = clamp01(val);
        final int i = (int) Math.floor(h);
        final float f = h - i;
        final float p = v * (1.0F - s);
        final float q = v * (1.0F - s * f);
        final float t = v * (1.0F - s * (1.0F - f));
        float r;
        float g;
        float b;

        switch (i % 6)
        {
            case 0:
                r = v; g = t; b = p;
                break;
            case 1:
                r = q; g = v; b = p;
                break;
            case 2:
                r = p; g = v; b = t;
                break;
            case 3:
                r = p; g = q; b = v;
                break;
            case 4:
                r = t; g = p; b = v;
                break;
            default:
                r = v; g = p; b = q;
                break;
        }

        return ((alpha & 0xFF) << 24) | (Math.round(r * 255.0F) << 16)
                | (Math.round(g * 255.0F) << 8) | Math.round(b * 255.0F);
    }

    static float[] rgbToHsv(int argb)
    {
        final float r = ((argb >> 16) & 0xFF) / 255.0F;
        final float g = ((argb >> 8) & 0xFF) / 255.0F;
        final float b = (argb & 0xFF) / 255.0F;
        final float max = Math.max(r, Math.max(g, b));
        final float min = Math.min(r, Math.min(g, b));
        final float d = max - min;
        float h;

        if (d <= 0.00001F)
        {
            h = 0.0F;
        }
        else if (max == r)
        {
            h = ((g - b) / d) % 6.0F;
        }
        else if (max == g)
        {
            h = (b - r) / d + 2.0F;
        }
        else
        {
            h = (r - g) / d + 4.0F;
        }

        h *= 60.0F;

        if (h < 0.0F)
        {
            h += 360.0F;
        }

        final float s = max <= 0.00001F ? 0.0F : d / max;
        return new float[]{h, s, max};
    }

    private void drawColorPopup(GuiGraphics graphics, GuiDraw2D d, int mouseX, int mouseY)
    {
        final Row row = this.findRow(this.colorId);

        if (row == null)
        {
            return;
        }

        final int argb = this.store.get(row.spec.id()).asColor();
        final int x = this.colorPopupX();
        final int y = this.colorPopupY(row);
        final int w = this.colorPopupW();
        final int h = this.colorPopupH();

        d.roundedRect(x, y, w, h, 6.0F, this.theme.panel());
        d.roundedOutline(x, y, w, h, 6.0F, 1.0F, this.theme.border());

        final int[] hexBox = this.colorHexBox(row);
        final boolean hexEdit = "hex".equals(this.colorEditKind);
        final boolean hexHover = mouseX >= hexBox[0] && mouseX <= hexBox[0] + hexBox[2]
                && mouseY >= hexBox[1] && mouseY <= hexBox[1] + hexBox[3];

        if (hexEdit || hexHover)
        {
            d.roundedRect(hexBox[0], hexBox[1], hexBox[2], hexBox[3], 3.0F, this.theme.panelAlt());
            d.roundedOutline(hexBox[0], hexBox[1], hexBox[2], hexBox[3], 3.0F, 1.0F,
                    hexEdit ? this.theme.accent() : this.theme.border());
        }

        if (hexEdit)
        {
            this.drawText(graphics, "#" + this.colorEditBuffer, x + 10, y + COLOR_TOP_TEXT_Y, this.theme.text(), false);
            final int cursorX = x + 10 + this.textW("#" + this.colorEditBuffer.substring(0, this.colorEditCursor));
            d.rect(cursorX, y + COLOR_TOP_TEXT_Y - 1.0F, 1.0F, 10.0F, this.theme.accent());
        }
        else
        {
            this.drawText(graphics, String.format("#%08X", Integer.valueOf(argb)), x + 10, y + COLOR_TOP_TEXT_Y,
                    this.theme.text(), false);
        }

        this.box(d, x + w - 58.0F, y + COLOR_TOP_CENTER_Y - 6.0F, 30.0F, 12.0F, 3.0F, argb, this.theme.border());

        this.drawGradientControls(graphics, d, x, y, mouseX, mouseY);

        final int cx = x + w - 22;
        final boolean closeHover = mouseX >= cx && mouseX <= cx + 14
                && mouseY >= y + COLOR_TOP_CENTER_Y - 7 && mouseY <= y + COLOR_TOP_CENTER_Y + 7;

        if (closeHover)
        {
            d.roundedRect(cx, y + COLOR_TOP_CENTER_Y - 7.0F, 14.0F, 14.0F, 4.0F, this.theme.panelAlt());
        }

        this.drawText(graphics, "x", cx + 5, y + COLOR_TOP_TEXT_Y,
                closeHover ? this.theme.danger() : this.theme.textMuted(), false);

        final float[] hsv = rgbToHsv(argb);
        final float hue = hsv[1] > 0.001F ? hsv[0] : this.colorHue;
        final int px = this.colorPaletteX();
        final int py = this.colorPaletteY(row);
        final int ps = this.colorPaletteSize();
        final int strips = 36;

        for (int i = 0; i < strips; i++)
        {
            final float s = i / (float) (strips - 1);
            final float x0 = px + i * (ps / (float) strips);
            final float x1 = px + (i + 1) * (ps / (float) strips);
            d.gradientRect(x0, py, Math.max(1.0F, x1 - x0 + 0.5F), ps,
                    hsvToArgb(hue, s, 1.0F, 0xFF), hsvToArgb(hue, s, 0.0F, 0xFF));
        }

        d.rect(px - 1.0F, py - 1.0F, ps + 2.0F, 1.0F, this.theme.border());
        d.rect(px - 1.0F, py + ps, ps + 2.0F, 1.0F, this.theme.border());
        d.rect(px - 1.0F, py, 1.0F, ps, this.theme.border());
        d.rect(px + ps, py, 1.0F, ps, this.theme.border());
        final float markerX = px + ps * hsv[1];
        final float markerY = py + ps * (1.0F - hsv[2]);
        this.drawCross(d, markerX, markerY, 4.0F, 0xFF000000);
        this.drawCross(d, markerX, markerY, 2.5F, 0xFFFFFFFF);

        final int hx = this.colorHueX();
        final int hw = this.colorHueW();
        final int segments = 6;
        final float segH = ps / (float) segments;

        for (int i = 0; i < segments; i++)
        {
            d.gradientRect(hx, py + i * segH, hw, segH + 0.5F,
                    hsvToArgb(i * 60.0F, 1.0F, 1.0F, 0xFF), hsvToArgb((i + 1) * 60.0F, 1.0F, 1.0F, 0xFF));
        }

        d.rect(hx - 1.0F, py - 1.0F, hw + 2.0F, 1.0F, this.theme.border());
        d.rect(hx - 1.0F, py + ps, hw + 2.0F, 1.0F, this.theme.border());
        d.rect(hx - 1.0F, py, 1.0F, ps, this.theme.border());
        d.rect(hx + hw, py, 1.0F, ps, this.theme.border());
        final float hueY = py + ps * (hue / 360.0F);
        d.rect(hx - 2.0F, hueY - 1.0F, hw + 4.0F, 2.0F, 0xFF000000);
        d.rect(hx - 1.0F, hueY - 0.5F, hw + 2.0F, 1.0F, 0xFFFFFFFF);

        final int[] channels = {(argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF};
        final int numberBoxX = x + w - 42;

        for (int i = 0; i < 4; i++)
        {
            final int sy = this.colorChannelY(row, i);
            final int trackX = this.colorTrackX();
            final int trackW = this.colorTrackW();
            final float ratio = channels[i] / 255.0F;
            final boolean editing = COLOR_CHANNEL_LABELS[i].equals(this.colorEditKind);

            this.drawText(graphics, COLOR_CHANNEL_LABELS[i], this.colorLabelX(), sy, this.theme.textMuted(), false);
            d.roundedRect(trackX, sy + 4.0F, trackW, 3.0F, 1.5F, this.theme.panelAlt());
            d.roundedRect(trackX, sy + 4.0F, Math.max(2.0F, trackW * ratio), 3.0F, 1.5F, this.theme.accent());
            d.circle(trackX + trackW * ratio, sy + 5.5F, 4.0F, this.theme.text());

            if (editing)
            {
                d.roundedRect(numberBoxX, sy - 3.0F, 36.0F, 17.0F, 3.0F, this.theme.panelAlt());
                d.roundedOutline(numberBoxX, sy - 3.0F, 36.0F, 17.0F, 3.0F, 1.0F, this.theme.accent());
                this.drawText(graphics, this.colorEditBuffer, numberBoxX + 3, sy, this.theme.text(), false);
                final int cursorX = numberBoxX + 3 + this.textW(this.colorEditBuffer.substring(0, this.colorEditCursor));
                d.rect(cursorX, sy - 1.0F, 1.0F, 12.0F, this.theme.accent());
            }
            else
            {
                final String number = String.valueOf(channels[i]);
                final boolean numberHover = mouseX >= numberBoxX && mouseX <= numberBoxX + 36
                        && mouseY >= sy - 3 && mouseY <= sy + 14;

                if (numberHover)
                {
                    d.roundedRect(numberBoxX, sy - 3.0F, 36.0F, 17.0F, 3.0F, this.theme.panelAlt());
                }

                this.drawText(graphics, number, x + w - 10 - this.textW(number), sy,
                        numberHover ? this.theme.text() : this.theme.textMuted(), false);
            }
        }

    }

    private void drawGradientControls(GuiGraphics graphics, GuiDraw2D d, int x, int y, int mouseX, int mouseY)
    {
        final int bx = x + GRADIENT_BUTTON_X;
        final int by = y + COLOR_TOP_ROW_Y;
        final int textY = by + (COLOR_TOP_ROW_H - 8) / 2;
        final boolean gradOn = this.colorGradient;
        final boolean hover = mouseX >= bx && mouseX <= bx + GRADIENT_BUTTON_W
                && mouseY >= by && mouseY <= by + COLOR_TOP_ROW_H;

        this.box(d, bx, by, GRADIENT_BUTTON_W, COLOR_TOP_ROW_H, 3.0F,
                gradOn ? this.theme.accent() : (hover ? this.theme.panelAlt() : this.theme.panel()),
                gradOn ? this.theme.accent() : this.theme.border());
        final String label = this.tr("xcore.ui.color_gradient");
        this.drawText(graphics, label, bx + (GRADIENT_BUTTON_W - this.textW(label)) / 2, textY,
                gradOn ? 0xFF10151C : this.theme.text(), false);

        final int trackX = x + GRADIENT_TRACK_X;
        final int trackW = GRADIENT_TRACK_W;
        final int trackY = by + COLOR_TOP_ROW_H / 2;
        final float ratio = (this.colorGradientSpeed - 0.1F) / 2.9F;
        d.roundedRect(trackX, trackY - 1.5F, trackW, 3.0F, 1.5F, this.theme.panelAlt());
        d.roundedRect(trackX, trackY - 1.5F, Math.max(2.0F, trackW * ratio), 3.0F, 1.5F, this.theme.accent());
        d.circle(trackX + trackW * ratio, trackY, 4.0F, this.theme.text());
        final String speedText = String.format(java.util.Locale.ROOT, "%.1fx", Double.valueOf(this.colorGradientSpeed));
        this.drawText(graphics, speedText, trackX + trackW + 5, textY,
                this.theme.textMuted(), false);
    }

    private void drawCross(GuiDraw2D d, float cx, float cy, float r, int argb)
    {
        d.line(cx - r, cy, cx + r, cy, 1.0F, argb);
        d.line(cx, cy - r, cx, cy + r, 1.0F, argb);
    }

    private boolean colorClick(double mouseX, double mouseY)
    {
        final Row row = this.findRow(this.colorId);

        if (row == null)
        {
            this.colorId = null;
            this.resetColorTransient();
            return false;
        }

        final int x = this.colorPopupX();
        final int y = this.colorPopupY(row);
        final int w = this.colorPopupW();
        final int h = this.colorPopupH();

        if (mouseX >= x + w - 24 && mouseX <= x + w - 8
                && mouseY >= y + COLOR_TOP_CENTER_Y - 7 && mouseY <= y + COLOR_TOP_CENTER_Y + 7)
        {
            this.commitColorEdit();
            this.colorId = null;
            this.coalesceKey = null;
            this.coalesceActive = false;
            this.resetColorTransient();
            return true;
        }

        if (mouseX < x || mouseX > x + w || mouseY < y || mouseY > y + h)
        {
            this.commitColorEdit();
            this.colorId = null;
            this.coalesceKey = null;
            this.coalesceActive = false;
            this.resetColorTransient();
            return false;
        }

        final int[] hexBox = this.colorHexBox(row);

        if (mouseX >= hexBox[0] && mouseX <= hexBox[0] + hexBox[2]
                && mouseY >= hexBox[1] && mouseY <= hexBox[1] + hexBox[3])
        {
            this.commitColorEdit();
            this.beginColorEdit("hex", String.format("%08X", Integer.valueOf(this.store.get(row.spec.id()).asColor())));
            return true;
        }

        final int gradientButtonX = x + GRADIENT_BUTTON_X;

        if (mouseY >= y + 3 && mouseY <= y + 21)
        {
            if (mouseX >= gradientButtonX && mouseX <= gradientButtonX + GRADIENT_BUTTON_W)
            {
                this.commitColorEdit();
                this.colorGradient = !this.colorGradient;
                this.colorGradientTarget = row.spec.id();
                ConfigUiState.saveGradient(this.store, this.colorGradient, this.colorGradientSpeed,
                        this.colorGradient ? this.colorGradientTarget : "");
                return true;
            }

            final int speedTrackX = x + GRADIENT_TRACK_X;

            if (mouseX >= speedTrackX - 4 && mouseX <= speedTrackX + GRADIENT_TRACK_W + 4)
            {
                this.commitColorEdit();
                this.gradientDrag = true;
                this.applyGradientSpeed(mouseX, speedTrackX, GRADIENT_TRACK_W);
                return true;
            }
        }

        if (mouseY <= y + 24)
        {
            this.commitColorEdit();
            this.popupDragging = true;
            this.popupFromX = (float) mouseX;
            this.popupFromY = (float) mouseY;
            this.popupBaseX = this.popupOffsetX;
            this.popupBaseY = this.popupOffsetY;
            return true;
        }

        final int px = this.colorPaletteX();
        final int py = this.colorPaletteY(row);
        final int ps = this.colorPaletteSize();

        if (mouseX >= px - 2 && mouseX <= px + ps + 2 && mouseY >= py - 2 && mouseY <= py + ps + 2)
        {
            this.commitColorEdit();
            this.colorDragMode = 2;
            this.applySvColor(row.spec, mouseX, mouseY);
            return true;
        }

        final int hx = this.colorHueX();

        if (mouseX >= hx - 3 && mouseX <= hx + this.colorHueW() + 3 && mouseY >= py - 2 && mouseY <= py + ps + 2)
        {
            this.commitColorEdit();
            this.colorDragMode = 3;
            this.applyHueColor(row.spec, mouseY);
            return true;
        }

        final int channel = (int) Math.floor((mouseY - (y + 32)) / 20.0D);

        if (channel >= 0 && channel <= 3 && mouseY >= y + 30)
        {
            final int sy = this.colorChannelY(row, channel);
            final int numberBoxX = x + w - 42;

            if (mouseX >= numberBoxX && mouseX <= numberBoxX + 36 && mouseY >= sy - 3 && mouseY <= sy + 15)
            {
                this.commitColorEdit();
                final int value = (this.store.get(row.spec.id()).asColor() >> colorChannelShift(channel)) & 0xFF;
                this.beginColorEdit(COLOR_CHANNEL_LABELS[channel], String.valueOf(value));
                return true;
            }

            final int trackX = this.colorTrackX();
            final int trackW = this.colorTrackW();

            if (mouseX >= trackX - 4 && mouseX <= trackX + trackW + 4)
            {
                this.commitColorEdit();
                this.colorDragMode = 1;
                this.colorDrag(row.spec, mouseX, mouseY);
                return true;
            }

            this.commitColorEdit();
            this.setColorChannel(row.spec, channel, mouseX < trackX ? 0 : 255);
            return true;
        }

        this.commitColorEdit();
        return true;
    }

    private void applyGradientSpeed(double mouseX, int trackX, int trackW)
    {
        final double ratio = Math.max(0.0D, Math.min(1.0D, (mouseX - trackX) / Math.max(1, trackW)));
        this.colorGradientSpeed = (float) (0.1D + ratio * 2.9D);
        ConfigUiState.saveGradientSpeed(this.store, this.colorGradientSpeed);
    }

    private void colorDrag(OptionSpec spec, double mouseX, double mouseY)
    {
        final Row row = this.findRow(spec.id());

        if (row == null)
        {
            return;
        }

        if (this.colorDragMode == 2)
        {
            this.applySvColor(spec, mouseX, mouseY);
            return;
        }

        if (this.colorDragMode == 3)
        {
            this.applyHueColor(spec, mouseY);
            return;
        }

        if (this.colorDragMode != 1)
        {
            return;
        }

        final int trackX = this.colorTrackX();
        final int trackW = this.colorTrackW();
        final int channel = (int) Math.floor((mouseY - (this.colorPopupY(row) + 32)) / 20.0D);

        if (channel < 0 || channel > 3)
        {
            return;
        }

        final int value = (int) Math.round(255.0D * Math.max(0.0D, Math.min(1.0D, (mouseX - trackX) / trackW)));
        this.setColorChannel(spec, channel, value);
    }

    private void applySvColor(OptionSpec spec, double mouseX, double mouseY)
    {
        final Row row = this.findRow(spec.id());

        if (row == null)
        {
            return;
        }

        final int px = this.colorPaletteX();
        final int py = this.colorPaletteY(row);
        final int ps = this.colorPaletteSize();
        final float s = clamp01((float) ((mouseX - px) / ps));
        final float v = 1.0F - clamp01((float) ((mouseY - py) / ps));
        final int argb = this.store.get(spec.id()).asColor();
        final float[] hsv = rgbToHsv(argb);
        final float hue = hsv[1] > 0.001F ? hsv[0] : this.colorHue;
        this.colorHue = hue;
        this.store.set(spec.id(), OptionValue.ofColor(hsvToArgb(hue, s, v, (argb >>> 24) & 0xFF)));
    }

    private void applyHueColor(OptionSpec spec, double mouseY)
    {
        final Row row = this.findRow(spec.id());

        if (row == null)
        {
            return;
        }

        final int py = this.colorPaletteY(row);
        final int ps = this.colorPaletteSize();
        final float hue = clamp01((float) ((mouseY - py) / ps)) * 360.0F;
        this.colorHue = hue >= 360.0F ? 0.0F : hue;
        final int argb = this.store.get(spec.id()).asColor();
        final float[] hsv = rgbToHsv(argb);
        float s = hsv[1];
        float v = hsv[2];

        if (s < 0.01F)
        {
            s = 1.0F;
        }

        if (v < 0.01F)
        {
            v = 1.0F;
        }

        this.store.set(spec.id(), OptionValue.ofColor(hsvToArgb(this.colorHue, s, v, (argb >>> 24) & 0xFF)));
    }

    private void setColorChannel(OptionSpec spec, int channel, int value)
    {
        final int clamped = Math.max(0, Math.min(255, value));
        final int shift = colorChannelShift(channel);
        int argb = this.store.get(spec.id()).asColor();
        argb = (argb & ~(0xFF << shift)) | (clamped << shift);
        this.store.set(spec.id(), OptionValue.ofColor(argb));
        final float[] hsv = rgbToHsv(argb);

        if (hsv[1] > 0.001F)
        {
            this.colorHue = hsv[0];
        }
    }

    private void beginColorEdit(String kind, String initial)
    {
        this.colorEditKind = kind;
        this.colorEditBuffer = initial == null ? "" : initial;
        this.colorEditCursor = this.colorEditBuffer.length();
    }

    private void resetColorTransient()
    {
        this.colorEditKind = null;
        this.colorEditBuffer = "";
        this.colorEditCursor = 0;
        this.colorDragMode = 0;
    }

    private boolean commitColorEdit()
    {
        if (this.colorEditKind == null || this.colorId == null)
        {
            this.colorEditKind = null;
            return false;
        }

        final Row row = this.findRow(this.colorId);
        final String kind = this.colorEditKind;
        final String text = this.colorEditBuffer == null ? "" : this.colorEditBuffer.trim();
        this.colorEditKind = null;
        this.colorEditBuffer = "";
        this.colorEditCursor = 0;

        if (row == null)
        {
            return true;
        }

        if ("hex".equals(kind))
        {
            String hex = text.startsWith("#") ? text.substring(1) : text;

            if (hex.length() == 6)
            {
                hex = "FF" + hex;
            }

            if (hex.length() == 8)
            {
                try
                {
                    final int argb = (int) Long.parseLong(hex, 16);
                    this.store.set(row.spec.id(), OptionValue.ofColor(argb));
                    this.store.flush();
                    final float[] hsv = rgbToHsv(argb);

                    if (hsv[1] > 0.001F)
                    {
                        this.colorHue = hsv[0];
                    }
                }
                catch (NumberFormatException ignored)
                {

                }
            }
        }
        else
        {
            final int channel = "R".equals(kind) ? 0 : ("G".equals(kind) ? 1 : ("B".equals(kind) ? 2 : 3));

            try
            {

                final int value = Integer.parseInt(text);
                this.setColorChannel(row.spec, channel, Math.max(0, Math.min(255, value)));
                this.store.flush();
            }
            catch (NumberFormatException ignored)
            {

            }
        }

        return true;
    }

    void drawRainbowText(GuiGraphics graphics, String text, int x, int y)
    {
        if (text == null || text.isEmpty())
        {
            return;
        }

        final float s = this.textScale();

        final float baseHue = com.xiuming.xcore.text.RainbowText.baseHue(System.currentTimeMillis());
        int index = 0;

        if (s <= 1.0001F)
        {
            int cx = x;

            for (int i = 0; i < text.length(); i++)
            {
                final int cp = text.codePointAt(i);
                final String ch = new String(Character.toChars(cp));
                graphics.drawString(this.font, ch, cx, y,
                        com.xiuming.xcore.text.RainbowText.colorAt(baseHue, index), false);
                cx += this.font.width(ch);
                index++;
                if (cp > 0xFFFF)
                {
                    i++;
                }
            }

            return;
        }

        graphics.pose().pushPose();
        graphics.pose().translate((double) x, (double) (y + 4.0F), 0.0D);
        graphics.pose().scale(s, s, 1.0F);
        int cx = 0;

        for (int i = 0; i < text.length(); i++)
        {
            final int cp = text.codePointAt(i);
            final String ch = new String(Character.toChars(cp));
            graphics.drawString(this.font, ch, cx, -4,
                    com.xiuming.xcore.text.RainbowText.colorAt(baseHue, index), false);
            cx += this.font.width(ch);
            index++;
            if (cp > 0xFFFF)
            {
                i++;
            }
        }

        graphics.pose().popPose();
    }

    int colorPaletteXForTest()
    {
        return this.colorPaletteX();
    }

    int colorPaletteYForTest()
    {
        final Row row = this.colorId == null ? null : this.findRow(this.colorId);
        return row == null ? -1 : this.colorPaletteY(row);
    }

    int colorPaletteSizeForTest()
    {
        return this.colorPaletteSize();
    }

    int colorHueXForTest()
    {
        return this.colorHueX();
    }

    int colorHueWForTest()
    {
        return this.colorHueW();
    }

    int colorChannelYForTest(int index)
    {
        final Row row = this.colorId == null ? null : this.findRow(this.colorId);
        return row == null ? -1 : this.colorChannelY(row, index);
    }

    int colorTrackXForTest()
    {
        return this.colorTrackX();
    }

    int colorTrackWForTest()
    {
        return this.colorTrackW();
    }

    int[] colorHexBoxForTest()
    {
        final Row row = this.colorId == null ? null : this.findRow(this.colorId);
        return row == null ? new int[]{0, 0, 0, 0} : this.colorHexBox(row);
    }

    String colorEditKindForTest()
    {
        return this.colorEditKind;
    }

    boolean debugRainbowActiveForTest()
    {
        return this.showDebug;
    }

    static int rainbowColorForTest(int index)
    {
        return com.xiuming.xcore.text.RainbowText.colorAt(0.0F, index);
    }

    static int rainbowColorAtForTest(float baseHue, int index)
    {
        return com.xiuming.xcore.text.RainbowText.colorAt(baseHue, index);
    }

    static float rainbowBaseHueForTest(long timeMs)
    {
        return com.xiuming.xcore.text.RainbowText.baseHue(timeMs);
    }

    boolean gradientForTest()
    {
        return this.colorGradient;
    }

    float gradientSpeedForTest()
    {
        return this.colorGradientSpeed;
    }

    String gradientTargetForTest()
    {
        return this.colorGradientTarget;
    }

    void setGradientForTest(boolean enabled, float speed)
    {
        this.colorGradient = enabled;
        this.colorGradientSpeed = speed;
        this.colorGradientTarget = enabled && this.colorId != null ? this.colorId : "";
        ConfigUiState.saveGradient(this.store, enabled, speed, this.colorGradientTarget);
    }

    static void gradientTickForTest(ConfigStore store)
    {
        GradientDriver.tick(store);
    }
}
