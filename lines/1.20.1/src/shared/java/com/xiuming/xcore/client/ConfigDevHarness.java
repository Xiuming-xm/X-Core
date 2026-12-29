package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.xiuming.xcore.XCore;
import com.xiuming.xcore.config.ConfigGroup;
import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.ListKind;
import com.xiuming.xcore.config.ListValue;
import com.xiuming.xcore.config.OptionFlag;
import com.xiuming.xcore.config.OptionKind;
import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.gui.GuiTheme;
import com.xiuming.xcore.highlight.HighlightSpec;
import com.xiuming.xcore.keybind.KeyBindSpec;
import com.xiuming.xcore.log.Log;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class ConfigDevHarness
{
    private static final Log LOG = Log.of("xcore-selftest");
    private static int tick;
    private static boolean started;
    private static boolean finished;

    private static boolean drawerHold;

    private static int waitTicks;
    private static String pendingListId;
    private static int worldTick;
    private static boolean worldFinished;
    private static int wX;
    private static int wY;
    private static int wZ;

    private static boolean uiHitBefore;

    private static double backX;
    private static double backY;
    private static double backZ;
    private static final List<String> worldEntities = new ArrayList<String>();

    private static final Map<BlockPos, BlockState> wallBackup = new LinkedHashMap<BlockPos, BlockState>();

    private static double entityBaselineScore;

    private static double entityBaselineSpread;
    private static double entityOpaqueSpread;

    private static double eyeX;
    private static double eyeY;
    private static double eyeZ;

    private static int geometryRebuildsBefore;
    private static int geometryCacheHitsBefore;

    private static double chestBaselineWarm;
    private static double chestBaselineScore;
    private static BlockPos chestTestPos;

    private ConfigDevHarness()
    {
    }

    public static void tick(Minecraft minecraft)
    {
        if (Boolean.getBoolean("xcore.selftest.world"))
        {
            tickWorld(minecraft);
            return;
        }

        if (finished || !Boolean.getBoolean("xcore.selftest") || minecraft == null)
        {
            return;
        }

        if (!started)
        {
            if (!(minecraft.screen instanceof ConfigScreenBase))
            {
                return;
            }

            started = true;
        }

        tick++;
        final ConfigScreenBase screen = minecraft.screen instanceof ConfigScreenBase
                ? (ConfigScreenBase) minecraft.screen : null;
        final ConfigStore store = DemoConfig.store();

        if (drawerHold && screen != null)
        {
            screen.groupAnim.put("highlight", Float.valueOf(0.55F));
            screen.layout();
        }

        switch (tick)
        {
            case 1:
                if (screen != null)
                {
                    checkLayout(screen);
                    verifyCaptureStateMachine();
                    verify(screen.darkForTest(), "默认主题=深色");
                    verify(screen.lightMixForTest() == 0.0F, "首帧 lightMix=0（无浅色闪屏）");
                    verify(store.get("ui.theme").asEnumIndex() == 0, "ui.theme 默认 0=深色");

                    verify(store.get("particles.keybind").asString().isEmpty()
                                    && store.get("highlight.keybind").asString().isEmpty(),
                            "v17 粒子与高亮按键默认未设置");
                    verify(store.get("particles.trigger").asKeybindSettings().activateOn()
                                    == com.xiuming.xcore.config.KeybindSettings.ActivateOn.PRESS
                            && store.get("particles.trigger").asKeybindSettings().context()
                                    == com.xiuming.xcore.config.KeybindSettings.Context.GUI
                            && store.get("highlight.trigger").asKeybindSettings().activateOn()
                                    == com.xiuming.xcore.config.KeybindSettings.ActivateOn.PRESS
                            && store.get("highlight.trigger").asKeybindSettings().context()
                                    == com.xiuming.xcore.config.KeybindSettings.Context.GUI,
                            "v17 粒子与高亮触发设置默认=按下/仅界面内");
                    verify(screen.specById("ui.dark") == null && screen.specById("ui.particles") == null
                            && screen.specById("ui.background") == null
                            && screen.specById("ui.number_input") == null, "旧 UI 配置项已移除");

                    if (screen.showDebug)
                    {
                        clickDebugButton(screen);
                    }
                    final List<String> keys = screen.categoryKeysForTest();
                    verify(keys.size() == 2 && keys.get(0) == null && keys.contains("#general")
                            && !keys.contains("#demo"), "侧栏分类=全部/通用（示例默认隐藏） keys=" + keys);
                    verify(!screen.showDebug && screen.findRow("demo.mode") == null,
                            "未点调试按钮时示例分组与选项均不渲染");
                    clickDebugButton(screen);
                    final int[] debugButton = screen.debugButtonBoundsForTest();
                    verify(screen.showDebug && screen.categoryKeysForTest().contains("#demo")
                            && screen.findRow("demo.mode") != null,
                            "点击左侧栏调试按钮后示例分组与选项出现");
                    verify(debugButton[0] >= screen.panelX()
                                    && debugButton[0] + debugButton[2] <= screen.panelX() + screen.sidebarW()
                                    && debugButton[1] + debugButton[3]
                                            <= screen.panelY() + screen.panelH() - ConfigScreenBase.BOTTOM_H,
                            "v31 调试按钮回到左侧栏底部 bounds="
                                    + java.util.Arrays.toString(debugButton) + " sidebarW=" + screen.sidebarW());
                    verify(screen.specById("demo.structured") != null
                                    && screen.specById("demo.structured").kind() == OptionKind.STRUCTURED_LIST
                                    && screen.specById("demo.structured").itemSchema() != null
                                    && screen.specById("demo.structured").itemSchema().find("tags") != null
                                    && store.get("demo.structured").asStructuredList().size() == 2,
                            "结构化列表示例已接入（条目字段含列表）");
                    verify(screen.debugRainbowActiveForTest()
                            && ConfigScreenBase.rainbowColorForTest(0) != ConfigScreenBase.rainbowColorForTest(2)
                            && (ConfigScreenBase.rainbowColorForTest(0) >>> 24) == 0xFF,
                            "v16 调试开启时底栏调试文本为炫彩渐变");

                    final float hue0 = ConfigScreenBase.rainbowBaseHueForTest(0L);
                    final float hueMid = ConfigScreenBase.rainbowBaseHueForTest(2000L);
                    verify(Math.abs(hueMid - hue0 - 0.5F) < 0.02F,
                            "v17 炫彩基础色相随时间线性流动 h0=" + hue0 + " hMid=" + hueMid);
                    verify(ConfigScreenBase.rainbowColorAtForTest(hue0, 0)
                                    != ConfigScreenBase.rainbowColorAtForTest(hueMid, 0)
                            && ConfigScreenBase.rainbowColorAtForTest(hue0, 0)
                                    != ConfigScreenBase.rainbowColorAtForTest(hue0, 3),
                            "v17 炫彩颜色随时间与字符序号双重变化");
                    boolean generalOk = false;
                    boolean demoOk = false;

                    for (final ConfigGroup group : screen.schema.groups())
                    {
                        if ("general".equals(group.categoryId()) && "通用".equals(screen.tr(group.categoryLabelKey())))
                        {
                            generalOk = true;
                        }

                        if ("demo".equals(group.categoryId()) && "示例".equals(screen.tr(group.categoryLabelKey())))
                        {
                            demoOk = true;
                        }
                    }

                    verify(generalOk && demoOk, "分类标签=通用/示例");
                    verify(screen.selectedGroupForTest() == null, "默认选中全部");
                    verify(screen.specById("particles.density") != null
                            && screen.schema.groups().stream().filter(g -> "particles".equals(g.id()))
                                    .anyMatch(g -> "粒子网络背景".equals(screen.tr(g.labelKey()))),
                            "粒子设置并入粒子网络背景功能组");
                    verify(screen.specById("display.enabled") == null && screen.specById("display.mode") == null,
                            "v10 移除“启用界面显示”与排布选项");
                    verify(screen.specById("display.text_size") != null
                            && screen.specById("display.text_size").defaultValue().asInt() == 100,
                            "v10 新增文本大小选项，默认 100%");
                    verify(screen.specById("particles.mouse_radius").defaultValue().asInt() == 130,
                            "v10 粒子鼠标影响半径默认 130");
                    final ConfigScreenBase.Row flatUi = findHeader(screen, "ui");
                    verify(flatUi != null && flatUi.h == 0 && !screen.collapsed.contains("ui"),
                            "v25 未声明 section 的非功能分组仍扁平展示（无标题高度/不可折叠）");
                }

                break;
            case 2:
                if (screen != null)
                {

                    screen.handleClickForTest(446, 19, 0);
                }

                break;
            case 3:
                verify(screen != null && screen.darkForTest() && store.get("ui.theme").asEnumIndex() == 0,
                        "点击旧芯片位置不再切换主题");
                shot(minecraft, "v7-main-dark");

                if (screen != null)
                {
                    final GuiTheme light = GuiTheme.terminalLight();
                    verify(light.textMuted() == 0xFF526575 && light.accent() == 0xFF2E5D89,
                            "v10 亮色主题侧栏文字与强调色对比度令牌");
                    screen.setThemeForTest(false);
                    verify(!screen.darkForTest() && screen.lightMixForTest() > 0.999F,
                            "v10 亮色主题切换完成");
                }

                break;
            case 4:
                if (screen != null)
                {
                    verify(!screen.darkForTest() && screen.lightMixForTest() > 0.999F,
                            "v10 亮色主题跨帧稳定");
                    shot(minecraft, "v10-light");
                    screen.setThemeForTest(true);
                    verify(screen.darkForTest() && store.get("ui.theme").asEnumIndex() == 0,
                            "v10 亮色截图后恢复深色");
                    screen.focusCategoryForTest("#general");
                }

                break;
            case 5:
                if (screen != null)
                {
                    boolean onlyGeneral = true;

                    for (final OptionSpec spec : screen.schema.options())
                    {
                        if (spec.groupId().equals("demo") && screen.findRow(spec.id()) != null)
                        {
                            onlyGeneral = false;
                        }
                    }

                    verify(onlyGeneral && screen.findRow("particles.density") != null, "分类页=通用只显示通用分组");
                    shot(minecraft, "v7-general");
                }

                break;
            case 6:
                store.set("particles.enabled", OptionValue.ofBoolean(false));
                store.flush();
                break;
            case 7:
                if (screen != null)
                {
                    verify(screen.isDisabledForTest("particles.density"), "particles.enabled 关闭后子项置灰");
                    final ConfigScreenBase.Row row = screen.findRow("particles.density");

                    if (row != null)
                    {
                        final double before = store.get("particles.density").asDouble();
                        screen.handleClickForTest(screen.controlRight() - 15.0,
                                screen.rowY(row) + row.h / 2.0, 0);
                        verify(store.get("particles.density").asDouble() != before, "置灰子项仍可编辑");
                    }

                    shot(minecraft, "v10-particles-disabled");
                }

                break;
            case 8:
                store.set("particles.enabled", OptionValue.ofBoolean(true));
                store.set("display.scale", OptionValue.ofNumber(OptionKind.DOUBLE, 1.25));
                store.set("display.title", OptionValue.ofString("X-Core v7"));
                store.flush();
                break;
            case 9:
                if (screen != null)
                {
                    verify(Math.abs(screen.uiScaleForTest() - 1.25F) < 0.001F, "界面缩放生效 scale=" + screen.uiScaleForTest());
                    verify("X-Core v7".equals(screen.headerTitleForTest()), "标题替换生效 title=" + screen.headerTitleForTest());
                    verify(screen.h(26) == 21, "删除排布后默认紧凑行高=21 实际=" + screen.h(26));
                    verify(Math.abs(screen.textScale() - 1.0F) < 0.001F,
                            "默认文本大小=100% text=" + screen.textScale());
                    shot(minecraft, "v10-display-scaled");

                    final ConfigScreenBase.Row hitRow = showRow(screen, "particles.mouse_influence");

                    if (hitRow != null)
                    {
                        uiHitBefore = store.get("particles.mouse_influence").asBoolean();
                        final double scale = screen.uiScaleForTest();
                        final double lx = screen.listLeft() + 28.0;
                        final double ly = screen.rowY(hitRow) + hitRow.h / 2.0;

                        screen.handleClickForTest(lx * scale, ly * scale, 0);
                        screen.handleRelease(lx * scale, ly * scale, 0);
                    }
                }

                break;
            case 10:
                if (screen != null)
                {
                    verify(store.get("particles.mouse_influence").asBoolean() == uiHitBefore,
                            "点击选项行标签空白不触发开关");
                    final ConfigScreenBase.Row row = showRow(screen, "particles.mouse_influence");

                    if (row != null)
                    {
                        final double lx = screen.controlRightForTest() - 15.0;
                        final double ly = screen.rowY(row) + row.h / 2.0;
                        final double scale = screen.uiScaleForTest();
                        screen.handleClickForTest(lx * scale, ly * scale, 0);
                        verify(store.get("particles.mouse_influence").asBoolean() != uiHitBefore,
                                "缩放后鼠标命中换算正确（点中开关）");
                    }

                    store.set("particles.mouse_influence", OptionValue.ofBoolean(true));
                    store.set("display.scale", OptionValue.ofNumber(OptionKind.DOUBLE, 1.0));
                    store.set("display.title", OptionValue.ofString("X-Core"));
                    store.set("display.text_size", OptionValue.ofNumber(OptionKind.INT, 150));
                    store.flush();
                }

                break;
            case 11:
                if (screen != null)
                {
                    verify(Math.abs(screen.uiScaleForTest() - 1.0F) < 0.001F, "界面缩放恢复 1.0");
                    verify(Math.abs(screen.textScale() - 1.5F) < 0.001F,
                            "文本大小=150% text=" + screen.textScale());
                    verify(screen.h(26) == 31, "文本 150% 行高=31 实际=" + screen.h(26));
                    verify(screen.actionW() >= screen.textW(screen.tr("xcore.ui.undo")) + 12,
                            "文本 150% 行操作按钮宽度自适应 actionW=" + screen.actionW());
                    shot(minecraft, "v10-text-150");
                    store.set("display.text_size", OptionValue.ofNumber(OptionKind.INT, 100));
                    store.flush();
                }

                break;
            case 12:
                if (screen != null)
                {
                    verify(Math.abs(screen.textScale() - 1.0F) < 0.001F,
                            "文本大小恢复 100% text=" + screen.textScale());
                    verify(screen.h(26) == 21, "紧凑排布行高=21 实际=" + screen.h(26));
                    shot(minecraft, "v10-text-100");
                }

                break;
            case 13:
                store.set("demo.int", OptionValue.ofNumber(OptionKind.INT, 8));
                store.flush();

                if (screen != null)
                {
                    screen.focusCategoryForTest("#demo");
                }

                break;
            case 14:
                if (screen != null)
                {
                    verify(store.get("demo.int").asInt() == 8 && screen.hasUndoForTest("demo.int"),
                            "修改 demo.int 后有撤回记录");
                    final ConfigScreenBase.Row row = showRow(screen, "demo.int");

                    if (row != null)
                    {
                        verify(screen.rowRight(row.spec) == screen.controlRight()
                                && screen.undoX() == screen.resetX()
                                && screen.resetX() == screen.controlRight() + 8
                                && screen.resetX() + screen.actionW() <= screen.listRight() - 16
                                && screen.controlRight() - screen.controlX() <= screen.controlColumnWForTest()
                                && screen.labelColumnWForTest() >= 48
                                && screen.labelColumnWForTest() <= Math.max(48, (screen.listRight() - screen.listLeft() - 16) / 2)
                                && screen.controlColumnWForTest() >= 60,
                                "v36 操作按钮紧邻控件列，右侧保留至少 16px 空白，标签列不超过一半");
                        verify("重置".equals(screen.actionLabelForTest("demo.int")),
                                "v13 正常修改后操作按钮只显示重置 label=" + screen.actionLabelForTest("demo.int"));
                        screen.forceShiftForTest(Boolean.TRUE);
                        verify("撤回".equals(screen.actionLabelForTest("demo.int")),
                                "v13 按住 Shift 重置按钮变为撤回 label=" + screen.actionLabelForTest("demo.int"));
                        screen.handleClickForTest(screen.resetX() + screen.actionW() / 2.0,
                                screen.rowY(row) + row.h / 2.0, 0);
                    }
                }

                break;
            case 15:
                verify(store.get("demo.int").asInt() == 5 && screen != null && !screen.hasUndoForTest("demo.int"),
                        "v13 Shift+重置按钮执行撤回并弹空撤回栈");

                if (screen != null)
                {
                    screen.forceShiftForTest(Boolean.FALSE);
                    final ConfigScreenBase.Row row = showRow(screen, "demo.int");
                    verify("重置".equals(screen.actionLabelForTest("demo.int")),
                            "v13 松开 Shift 恢复重置 label=" + screen.actionLabelForTest("demo.int"));
                    verify(row != null && screen.rowRight(row.spec) == screen.controlRight()
                            && screen.resetX() == screen.controlRight() + 8
                            && screen.resetX() + screen.actionW() <= screen.listRight() - 16,
                            "v36 没有可撤回值时操作按钮仍不贴右");
                    screen.forceShiftForTest(null);
                }

                store.set("demo.int", OptionValue.ofNumber(OptionKind.INT, 9));
                store.flush();
                break;
            case 16:
                if (screen != null)
                {
                    final ConfigScreenBase.Row row = showRow(screen, "demo.int");

                    if (row != null)
                    {
                        screen.handleClickForTest(screen.resetX() + screen.actionW() / 2.0,
                                screen.rowY(row) + row.h / 2.0, 0);
                    }
                }

                break;
            case 17:
                verify(store.get("demo.int").asInt() == 5 && !store.isModified("demo.int"), "重置回到默认值");
                break;
            case 18:
                if (screen != null)
                {
                    final ConfigScreenBase.Row row = showRow(screen, "demo.int");

                    if (row != null)
                    {
                        screen.handleClickForTest(screen.controlRightForTest() - screen.numToggleW() / 2.0,
                                screen.rowY(row) + row.h / 2.0, 0);
                    }
                }

                break;
            case 19:
                verify(screen != null && screen.numberInputForTest("demo.int"), "数值项切换为输入框");
                verify(screen == null || !screen.numberInputForTest("demo.decimal"), "数值输入模式逐项独立");
                shot(minecraft, "v7-numeric-input");
                break;
            case 20:
                if (screen != null)
                {
                    final ConfigScreenBase.Row row = showRow(screen, "demo.int");

                    if (row != null)
                    {
                        screen.handleClickForTest(screen.controlRightForTest() - screen.numToggleW() / 2.0,
                                screen.rowY(row) + row.h / 2.0, 0);
                    }
                }

                break;
            case 21:
                verify(screen != null && !screen.numberInputForTest("demo.int"), "数值项切回滑条");

                if (screen != null)
                {
                    final ConfigScreenBase.Row row = showRow(screen, "demo.color");

                    if (row != null)
                    {
                        screen.handleClickForTest(screen.controlRight() - 55.0, screen.rowY(row) + row.h / 2.0, 0);
                    }
                }

                break;
            case 22:
                if (screen != null)
                {
                    final boolean centred = screen.colorOpenForTest()
                            && screen.colorPopupXForTest() == (screen.uiWidth() - screen.colorPopupWForTest()) / 2
                            && screen.colorPopupYForTest() == (screen.uiHeight() - screen.colorPopupHForTest()) / 2;
                    verify(centred, "取色弹窗默认居中");
                    shot(minecraft, "v7-color-centered");
                    final int cpx = screen.colorPopupXForTest();
                    final int cpy = screen.colorPopupYForTest();
                    final int popupW = screen.colorPopupWForTest();

                    final int[] hexBox = screen.colorHexBoxForTest();
                    screen.handleClickForTest(hexBox[0] + 10.0, hexBox[1] + 8.0, 0);
                    verify("hex".equals(screen.colorEditKindForTest()),
                            "v16 点击 #xxxxx 区域进入十六进制输入 kind=" + screen.colorEditKindForTest());
                    for (int i = 0; i < 10; i++)
                    {
                        screen.handleKey(259);
                    }
                    for (final char ch : "FF112233".toCharArray())
                    {
                        screen.handleChar(ch);
                    }
                    screen.handleKey(257);
                    verify(store.get("demo.color").asColor() == 0xFF112233,
                            "v16 十六进制输入生效 color=" + String.format("#%08X", store.get("demo.color").asColor()));

                    final int gy = screen.colorChannelYForTest(1);
                    screen.handleClickForTest(cpx + popupW - 30.0, gy + 8.0, 0);
                    verify("G".equals(screen.colorEditKindForTest()),
                            "v16 点击 ARGB 右侧数值进入输入 kind=" + screen.colorEditKindForTest());
                    for (int i = 0; i < 5; i++)
                    {
                        screen.handleKey(259);
                    }
                    for (final char ch : "200".toCharArray())
                    {
                        screen.handleChar(ch);
                    }
                    screen.handleKey(257);
                    verify(((store.get("demo.color").asColor() >> 8) & 0xFF) == 200,
                            "v16 通道数值输入生效 G=" + ((store.get("demo.color").asColor() >> 8) & 0xFF));

                    screen.handleClickForTest(cpx + popupW - 30.0, gy + 8.0, 0);
                    for (int i = 0; i < 5; i++)
                    {
                        screen.handleKey(259);
                    }
                    for (final char ch : "-1".toCharArray())
                    {
                        screen.handleChar(ch);
                    }
                    screen.handleKey(257);
                    verify(((store.get("demo.color").asColor() >> 8) & 0xFF) == 0,
                            "v17 通道输入 -1 收敛到 0 G=" + ((store.get("demo.color").asColor() >> 8) & 0xFF));
                    screen.handleClickForTest(cpx + popupW - 30.0, gy + 8.0, 0);
                    for (int i = 0; i < 5; i++)
                    {
                        screen.handleKey(259);
                    }
                    for (final char ch : "999".toCharArray())
                    {
                        screen.handleChar(ch);
                    }
                    screen.handleKey(257);
                    verify(((store.get("demo.color").asColor() >> 8) & 0xFF) == 255,
                            "v17 通道输入 999 收敛到 255 G=" + ((store.get("demo.color").asColor() >> 8) & 0xFF));

                    final int by = screen.colorChannelYForTest(2);
                    screen.handleClickForTest(cpx + 112.0, by + 8.0, 0);
                    verify((store.get("demo.color").asColor() & 0xFF) == 0,
                            "v16 点击滑条左侧标签把通道设为最小值 B=" + (store.get("demo.color").asColor() & 0xFF));
                    screen.handleClickForTest(screen.colorTrackXForTest() + screen.colorTrackWForTest() + 14.0, by + 8.0, 0);
                    verify((store.get("demo.color").asColor() & 0xFF) == 255,
                            "v16 点击滑条右侧空白把通道设为最大值 B=" + (store.get("demo.color").asColor() & 0xFF));

                    screen.handleClickForTest(screen.colorPaletteXForTest(), screen.colorPaletteYForTest(), 0);
                    verify((store.get("demo.color").asColor() & 0xFFFFFF) == 0xFFFFFF,
                            "v16 点击色块左上角设为白色 color=" + String.format("#%08X", store.get("demo.color").asColor()));
                    screen.handleClickForTest(screen.colorHueXForTest() + screen.colorHueWForTest() / 2.0,
                            screen.colorPaletteYForTest(), 0);
                    final int redColor = store.get("demo.color").asColor();
                    verify(((redColor >> 16) & 0xFF) > 200 && (redColor & 0xFF) < 60,
                            "v16 点击色相条顶部得到红色 color=" + String.format("#%08X", redColor));
                    screen.handleClickForTest(screen.colorPaletteXForTest() + screen.colorPaletteSizeForTest() / 2.0,
                            screen.colorPaletteYForTest() + screen.colorPaletteSizeForTest() / 2.0, 0);
                    final int midColor = store.get("demo.color").asColor();
                    verify(midColor != redColor && midColor != 0xFFFFFFFF,
                            "v16 点击色块内部按位置调整颜色 color=" + String.format("#%08X", midColor));

                    verify(screen.colorPopupHForTest() >= 120 && screen.colorPopupHForTest() <= 130,
                            "v18 取色弹窗缩回单行渐变高度 h=" + screen.colorPopupHForTest());
                    screen.setGradientForTest(true, 2.0F);
                    verify(screen.gradientForTest() && Math.abs(screen.gradientSpeedForTest() - 2.0F) < 0.01F,
                            "v17 渐变开关与速度状态生效");
                    verify("demo.color".equals(screen.gradientTargetForTest()),
                            "v18 渐变绑定到目标颜色项 target=" + screen.gradientTargetForTest());

                    final int topBtnY = screen.colorGradientButtonYForTest();
                    final int topBtnH = screen.colorGradientButtonHForTest();
                    final int topTextY = screen.colorHexTextYForTest();
                    verify(topBtnY == screen.colorPopupYForTest() + 3 && topBtnH == 18
                            && topTextY == topBtnY + (topBtnH - 8) / 2,
                            "v19 取色弹窗顶部文字统一垂直居中 textY=" + topTextY + " btnY=" + topBtnY);
                    verify(screen.colorGradientTrackCenterYForTest() == topBtnY + topBtnH / 2,
                            "v19 渐变速度条与按钮垂直居中对齐 center=" + screen.colorGradientTrackCenterYForTest()
                                    + " btnCenter=" + (topBtnY + topBtnH / 2));
                    final int gradientStart = store.get("demo.color").asColor();
                    for (int i = 0; i < 20; i++)
                    {
                        ConfigScreenBase.gradientTickForTest(store);
                    }
                    final int gradientAfter = store.get("demo.color").asColor();
                    verify(gradientAfter != gradientStart,
                            "v17 渐变开启后颜色自动变化 before=" + String.format("#%08X", gradientStart)
                                    + " after=" + String.format("#%08X", gradientAfter));

                    screen.handleClickForTest(cpx + popupW - 16.0, cpy + 10.0, 0);
                    final int beforeClosed = store.get("demo.color").asColor();
                    for (int i = 0; i < 20; i++)
                    {
                        ConfigScreenBase.gradientTickForTest(store);
                    }
                    verify(store.get("demo.color").asColor() != beforeClosed,
                            "v18 关闭取色弹窗后渐变仍持续");
                    screen.setGradientForTest(false, 2.0F);
                    final int gradientStopped = store.get("demo.color").asColor();
                    for (int i = 0; i < 20; i++)
                    {
                        ConfigScreenBase.gradientTickForTest(store);
                    }
                    verify(store.get("demo.color").asColor() == gradientStopped,
                            "v17 渐变关闭后颜色保持静止");
                    screen.setGradientForTest(false, 1.0F);

                    screen.triggerForTest().open("demo.trigger", 0, 0);
                }

                break;
            case 23:
                if (screen != null)
                {
                    final TriggerPopup trig = screen.triggerForTest();
                    verify(trig.isOpen() && trig.leftForTest() == (screen.uiWidth() - trig.wForTest()) / 2
                            && trig.topForTest() == (screen.uiHeight() - trig.hForTest()) / 2,
                            "触发设置弹窗默认居中");
                    shot(minecraft, "v7-trigger-centered");
                }

                break;
            case 24:
                if (screen != null)
                {
                    screen.triggerForTest().key(256);
                    final ListEditorPopup le = screen.listEditorForTest();
                    le.open(screen.specById("demo.items"));

                    final net.minecraft.client.gui.components.events.GuiEventListener focus =
                            screen.getFocused();
                    final EditBox imeList = focus instanceof EditBox ? (EditBox) focus : null;
                    verify(imeList != null && imeList.isVisible(),
                            "v27 添加列表搜索栏获得真实 EditBox 焦点");
                    if (imeList != null)
                    {
                        imeList.setValue("橡木");
                        verify("橡木".equals(le.searchForTest()),
                                "v27 IME 直接注入同步添加列表搜索 search=" + le.searchForTest());
                        imeList.setValue("xm");
                        verify(le.filteredCountForTest() > 0,
                                "v28 添加列表支持拼音搜索 count=" + le.filteredCountForTest());
                        imeList.setValue("");
                        verify("".equals(le.searchForTest()), "v27 清空添加列表搜索后候选项恢复");
                    }
                }

                break;
            case 25:
                if (screen != null)
                {

                    if (!screen.listEditorForTest().isOpen())
                    {
                        screen.listEditorForTest().open(screen.specById("demo.items"));
                    }

                    screen.listEditorForTest().scroll(-3.0);
                }

                break;
            case 26:
                if (screen != null)
                {
                    final ListEditorPopup le = screen.listEditorForTest();
                    verify(le.scrollForTest() > 0.0F, "列表弹窗滚轮滚动 scroll=" + le.scrollForTest());
                    final int idx = (int) Math.floor(le.scrollForTest() / le.rowHForTest()) + 1;
                    pendingListId = le.filteredIdForTest(idx);
                    verify(pendingListId != null, "滚动后第 " + idx + " 行有候选项 id=" + pendingListId);

                    if (pendingListId != null)
                    {
                        final double cx = screen.uiWidth() / 2.0;
                        final double cy = le.listTopForTest() + idx * (double) le.rowHForTest()
                                - le.scrollForTest() + le.rowHForTest() / 2.0;
                        screen.handleClickForTest(cx, cy, 0);
                        screen.handleClickForTest(cx, cy, 0);
                    }
                }

                break;
            case 27:
                verify(pendingListId != null && store.get("demo.items").asList().contains(pendingListId),
                        "滚动区双击添加命中正确条目 id=" + pendingListId);
                shot(minecraft, "v7-list-scrolled");
                break;
            case 28:
                if (screen != null && pendingListId != null)
                {
                    final ListEditorPopup le = screen.listEditorForTest();
                    final List<String> entries = store.get("demo.items").asList();
                    final int idx = entries.indexOf(pendingListId);
                    verify(idx >= 0, "待移除条目在列表里");

                    final int filteredIndex = findFilteredIndex(le, pendingListId);
                    final double cx = screen.uiWidth() / 2.0;
                    final double cy = le.listTopForTest() + filteredIndex * (double) le.rowHForTest()
                            - le.scrollForTest() + le.rowHForTest() / 2.0;
                    screen.handleClickForTest(cx, cy, 0);
                    screen.handleClickForTest(cx, cy, 0);
                }

                break;
            case 29:
                verify(pendingListId != null && !store.get("demo.items").asList().contains(pendingListId),
                        "同位置再次双击把条目移除");
                if (screen != null)
                {
                    screen.listEditorForTest().key(256);
                    screen.curveForTest().open(screen.specById("demo.curve"));
                }

                break;
            case 30:
                shot(minecraft, "v7-curve");
                break;
            case 31:
                if (screen != null)
                {
                    screen.curveForTest().key(256);
                    screen.tooltipForceId = "demo.curve";
                    verify("[按Shift显示详细Tooltips]".equals(screen.tr("xcore.tooltip.shift_hint")),
                            "v12 二级 Tooltip 提示文本=" + screen.tr("xcore.tooltip.shift_hint"));
                    verify(!screen.specById("demo.curve").details().isEmpty()
                            && screen.specById("demo.curve").comments().stream()
                                    .noneMatch(key -> screen.tr(key).contains("LaTeX")),
                            "v12 详细 Tooltip 与精简说明分离（无开发示例残留）");
                    verify(screen.groupById("particles").commentKey() != null
                            && !screen.tr(screen.groupById("particles").commentKey())
                                    .startsWith("xcore.group.particles.comment"),
                            "v28 分组标题 Tooltip 使用独立说明键");
                }

                break;
            case 32:
                shot(minecraft, "v7-tooltip");

                if (screen != null)
                {
                    verify(screen.tooltipWindowCountForTest() == 1,
                            "v13 Tooltip 始终只有一个窗口 count=" + screen.tooltipWindowCountForTest());
                    screen.forceShiftForTest(Boolean.TRUE);
                }

                break;
            case 33:
                shot(minecraft, "v12-tooltip-detail");
                if (screen != null)
                {
                    verify(screen.tooltipWindowCountForTest() == 1
                            && screen.tooltipLineCountForTest() > screen.specById("demo.curve").comments().size(),
                            "v13 Shift 详细说明与原 Tooltip 合并为同一窗口 lines="
                                    + screen.tooltipLineCountForTest() + " windows="
                                    + screen.tooltipWindowCountForTest());
                    screen.forceShiftForTest(null);
                    screen.tooltipForceId = null;
                }
                if (screen != null)
                {
                    verify(screen.tooltipBgAlphaForTest() > 0x80 && screen.tooltipBgAlphaForTest() < 0xFF,
                            "v15 Tooltip 背景半透明 alpha=" + screen.tooltipBgAlphaForTest());
                    final int pw = screen.uiWidth();
                    final int ph = screen.uiHeight();
                    final int[] right = screen.tooltipTargetForTest(pw - 20, 200, 140, 40);
                    verify(right[0] + 140 <= pw - 20 - 6 && right[0] >= 4,
                            "v15 鼠标靠右时 Tooltip 自动换到左侧 x=" + right[0] + " rightEdge=" + (right[0] + 140));
                    final int[] normal = screen.tooltipTargetForTest(100, 200, 140, 40);
                    verify(normal[0] == 112, "v15 鼠标靠左时 Tooltip 仍在右侧 x=" + normal[0]);
                    final int[] bottom = screen.tooltipTargetForTest(100, ph - 10, 140, 40);
                    verify(bottom[1] + 40 <= ph - 4, "v15 Tooltip 纵向不超出面板 bottom=" + (bottom[1] + 40));
                    final float mid = ConfigScreenBase.tooltipApproachForTest(0.0F, 100.0F, 0.05F);
                    final float next = ConfigScreenBase.tooltipApproachForTest(mid, 100.0F, 0.05F);
                    verify(mid > 0.0F && mid < 100.0F && next > mid && next < 100.0F,
                            "v15 Tooltip 位置平滑移动 mid=" + mid + " next=" + next);
                    final float settled = ConfigScreenBase.tooltipApproachForTest(99.99F, 100.0F, 0.016F);
                    verify(Math.abs(settled - 100.0F) < 0.001F, "v15 Tooltip 平滑收尾吸附 settled=" + settled);
                }
                shot(minecraft, "v7-demo");

                if (screen != null)
                {

                    screen.focusCategoryForTest("#general");
                    final boolean testBefore = store.get("highlight.connect").asBoolean();
                    final ConfigScreenBase.Row dragRow = showRow(screen, "highlight.connect");
                    final double dragY = screen.rowY(dragRow) + dragRow.h / 2.0;
                    final float dragStart = screen.scrollTarget;
                    final float dragMax = Math.max(0.0F,
                            screen.contentHeight - (screen.listBottom() - screen.listTop()));
                    final boolean dragUp = dragStart < dragMax - 1.0F;
                    final float dragDelta = dragUp ? 12.0F : -12.0F;
                    final double dragToY = dragY - dragDelta;
                    screen.handleClickForTest(screen.listLeft() + 30.0, dragY, 0);
                    verify(screen.contentDrag && screen.scrollTarget == dragStart
                            && store.get("highlight.connect").asBoolean() == testBefore,
                            "v10 点击行空白进入拖动且不误触");
                    screen.handleDrag(screen.listLeft() + 30.0, dragToY, 0, 0.0, dragDelta);
                    final float dragExpected = Math.max(0.0F,
                            Math.min(dragMax, dragStart + dragDelta));
                    verify(Math.abs(screen.scrollTarget - dragExpected) <= 1.0F
                            && Math.abs(screen.scroll - screen.scrollTarget) <= 0.001F,
                            "v10 内容拖动跟随鼠标不漂移 start=" + dragStart + " now=" + screen.scrollTarget
                                    + " expected=" + dragExpected);
                    screen.handleRelease(screen.listLeft() + 30.0, dragToY, 0);

                    screen.focusCategoryForTest("#demo");
                    final ConfigScreenBase.Row wordsRow = showRow(screen, "demo.words");
                    final double wordsY = screen.rowY(wordsRow) + wordsRow.h / 2.0;
                    final int wordsBefore = store.get("demo.words").asList().size();
                    final float contentBefore = screen.contentHeight;
                    verify(screen.controlRightForTest() < screen.contentRight()
                            && screen.controlColumnWForTest() >= 60,
                            "v13 控件列按自然宽度收束，不再拉伸到右侧");
                    verify(screen.listCountXForTest() == screen.controlX()
                            && screen.listInputX(wordsRow.spec) > screen.listCountXForTest(),
                            "v13 列表计数纳入控件列左缘，不再凸出到标签栏");
                    final int chevronX = screen.listChevronXForTest("demo.words");
                    verify(chevronX < screen.controlX(),
                            "v13 列表折叠按钮位于列表标签左侧 chevron=" + chevronX + " control=" + screen.controlX());
                    screen.handleClickForTest(chevronX + 8.0, wordsY, 0);
                    verify(screen.expanded.contains("demo.words")
                            && screen.listAnimOf("demo.words") < 0.01F,
                            "v10 字符串列表展开从当前进度起步");
                    screen.stepAnimationsForTest(0.05F);
                    final float mid = screen.listAnimOf("demo.words");
                    verify(mid > 0.05F && mid < 0.99F,
                            "v10 字符串列表展开有中间动画进度=" + mid);
                    verify(screen.contentHeight > contentBefore,
                            "v10 字符串列表展开高度随动画增长 before=" + contentBefore
                                    + " mid=" + screen.contentHeight);
                    screen.stepAnimationsForTest(1.0F);
                    verify(screen.listAnimOf("demo.words") > 0.999F
                            && screen.findRow("demo.words") != null,
                            "v10 字符串列表展开动画收尾");

                    final int inputX = screen.listInputX(screen.specById("demo.words"));
                    screen.handleClickForTest(inputX + 8.0, wordsY, 0);
                    verify("demo.words::input".equals(screen.editId) && screen.editBuffer != null
                            && screen.editBuffer.isEmpty(),
                            "v10 字符串列表只有一个输入框 id=" + screen.editId);
                    final net.minecraft.client.gui.components.events.GuiEventListener imeFieldFocus =
                            minecraft.screen.getFocused();
                    verify(imeFieldFocus instanceof EditBox, "v26 字段编辑获得真实 EditBox 焦点");

                    if (imeFieldFocus instanceof EditBox)
                    {
                        ((EditBox) imeFieldFocus).setValue("中文");
                    }

                    verify("中文".equals(screen.editBuffer),
                            "v26 IME 直接注入同步到字段 editBuffer=" + screen.editBuffer);
                    screen.handleKey(256);
                    verify(screen.editId == null && store.get("demo.words").asList().size() == wordsBefore,
                            "v10 字符串列表编辑可取消");
                    verify(!(minecraft.screen.getFocused() instanceof EditBox),
                            "v26 取消字段编辑清除真实焦点");
                    screen.editBuffer = "";
                    shot(minecraft, "v10-string-list");

                    screen.handleClickForTest(screen.listChevronXForTest("demo.words") + 8.0, wordsY, 0);
                    verify(!screen.expanded.contains("demo.words"),
                            "v10 字符串列表可再收起");
                    screen.stepAnimationsForTest(1.0F);
                    verify(Math.abs(screen.contentHeight - contentBefore) <= 1,
                            "v10 字符串列表收起后高度回落 before=" + contentBefore
                                    + " now=" + screen.contentHeight);
                }

                break;
            case 34:
                store.set("demo.text", OptionValue.ofString("changed"));
                store.flush();
                verify(screen != null && screen.hasUndoForTest("demo.text"), "关闭前 demo.text 有撤回记录");
                break;
            case 35:
                if (screen != null)
                {
                    screen.onClose();
                }

                break;
            case 36:
                XCore.configUi().open(DemoConfig.store(), "xcore.config.title");
                break;
            case 37:
            {
                final ConfigScreenBase reopened = minecraft.screen instanceof ConfigScreenBase
                        ? (ConfigScreenBase) minecraft.screen : null;
                verify(reopened != null && reopened.darkForTest() && reopened.lightMixForTest() == 0.0F,
                        "重开仍深色且首帧 lightMix=0");
                verify(reopened != null && !reopened.hasUndoForTest("demo.text"), "撤回数据不跨界面保留");
                verify("changed".equals(store.get("demo.text").asString()), "修改值关闭后仍持久化");
                shot(minecraft, "v7-reopen-dark");
                store.reset("demo.text");
                store.flush();
                break;
            }
            case 38:
                if (screen != null)
                {
                    verify("颜色".equals(screen.labelOf(screen.specById("highlight.color")))
                            && "线粗".equals(screen.labelOf(screen.specById("highlight.width")))
                            && "穿透渲染".equals(screen.labelOf(screen.specById("highlight.through_walls")))
                            && "面透明度".equals(screen.labelOf(screen.specById("highlight.fill_opacity")))
                            && "线透明度".equals(screen.labelOf(screen.specById("highlight.line_opacity"))),
                            "v8 通用高亮字段=颜色/线粗/穿透渲染/面透明度/线透明度");
                    verify(screen.specById("highlight.fill") == null
                            && screen.specById("highlight.line_opacity").defaultValue().asInt() == 100,
                            "v8 旧填充开关移除，线透明度默认 100");
                    verify(screen.specById("highlight.blocks").listKind() == ListKind.BLOCK_TARGET
                            && screen.specById("highlight.entities").listKind() == ListKind.ENTITY_TARGET,
                            "v8 高亮列表改为目标种类");
                    verify("平原村庄".equals(StructureNames.zh("minecraft", "village_plains"))
                            && "海底废墟（冷水）".equals(StructureNames.zh("minecraft", "ocean_ruin_cold")),
                            "v8 结构中文名映射");
                    verify("下拉菜单（枚举）".equals(screen.labelOf(screen.specById("demo.mode"))),
                            "v8 枚举示例标签=下拉菜单");

                    if (!screen.showDebug)
                    {
                        clickDebugButton(screen);
                    }

                    screen.focusCategoryForTest("#demo");
                    verify(screen.controlRightForTest() < screen.contentRight(),
                            "v13 自然控件列右缘小于内容右缘 control=" + screen.controlRightForTest()
                                    + " content=" + screen.contentRight());
                    final ConfigScreenBase.Row row = showRow(screen, "demo.mode");

                    if (row != null)
                    {
                        final double ly = screen.rowY(row) + row.h / 2.0;
                        screen.handleClickForTest(screen.controlX() + 10.0, ly, 0);
                        verify("demo.mode".equals(screen.dropId) && store.get("demo.mode").asEnumIndex() == 0
                                && screen.dropAnim < 1.0F, "v8 三项枚举也走下拉菜单（点行不直接改值）");
                        final float dimStart = screen.popupDimForTest();
                        screen.stepAnimationsForTest(0.016F);
                        final float dimMid = screen.popupDimForTest();
                        verify(dimMid > dimStart && dimMid < 1.0F,
                                "v13 弹层变暗有淡入过渡 start=" + dimStart + " mid=" + dimMid);
                        screen.stepAnimationsForTest(1.0F);
                        verify(screen.dropAnim > 0.999F, "v8 下拉菜单展开动画完成");
                        final int visible = Math.min(screen.specById("demo.mode").enumNames().size(), 8);
                        final int dy = Math.min(screen.rowY(row) + row.h - 2,
                                screen.listBottom() - visible * 16 - 8);
                        screen.handleClickForTest(screen.controlX() + 10.0, dy + 2 * 16 + 8.0, 0);
                        verify(screen.dropClosing && store.get("demo.mode").asEnumIndex() == 2,
                                "v8 下拉菜单点击第三项生效并开始收起");
                        screen.stepAnimationsForTest(1.0F);
                        verify(screen.dropId == null, "v8 下拉菜单收起动画结束清理状态");
                        final float dimClosed = screen.popupDimForTest();
                        screen.stepAnimationsForTest(0.05F);
                        verify(screen.popupDimForTest() < dimClosed && screen.popupDimForTest() > 0.0F,
                                "v13 弹层关闭后遮罩淡出 from=" + dimClosed + " now=" + screen.popupDimForTest());
                        screen.stepAnimationsForTest(1.0F);

                        screen.handleClickForTest(screen.controlX() + 10.0, ly, 0);
                        screen.stepAnimationsForTest(1.0F);
                        verify("demo.mode".equals(screen.dropId) && !screen.dropClosing,
                                "v12 枚举菜单可展开");
                        screen.handleClickForTest(screen.controlX() + 10.0, ly, 0);
                        verify(screen.dropClosing, "v12 再次点击锚点进入收起动画");
                        screen.stepAnimationsForTest(1.0F);
                        verify(screen.dropId == null, "v12 再次点击锚点后菜单折叠");
                    }

                    final OptionSpec segmentSpec = screen.specById("demo.segment");
                    verify(segmentSpec != null && segmentSpec.kind() == OptionKind.ENUM,
                            "v31 枚举选项恢复下拉控件");
                    final ConfigScreenBase.Row segmentRow = showRow(screen, "demo.segment");

                    if (segmentRow != null)
                    {
                        final double segY = screen.rowY(segmentRow) + segmentRow.h / 2.0;
                        final double segX = screen.controlX() + 10.0;
                        screen.handleClickForTest(segX, segY, 0);
                        verify("demo.segment".equals(screen.dropId) && !screen.dropClosing,
                                "v31 枚举下拉可展开");
                        screen.handleClickForTest(segX, segY, 0);
                        screen.stepAnimationsForTest(1.0F);
                        verify(screen.dropId == null, "v31 枚举下拉可收起");
                    }

                    final String generalCategoryKey = screen.categoryCollapseKeyForTest("general");
                    final String demoCategoryKey = screen.categoryCollapseKeyForTest("demo");
                    screen.search = "";
                    screen.collapsed.remove("display");
                    screen.collapsed.remove(generalCategoryKey);
                    screen.collapsed.remove(demoCategoryKey);
                    screen.groupAnim.remove("display");
                    screen.focusCategoryForTest(null);
                    screen.stepAnimationsForTest(1.0F);

                    int categoryHeaderCount = 0;
                    for (final ConfigScreenBase.Row categoryRow : screen.rows)
                    {
                        if (categoryRow.categoryHeader)
                        {
                            categoryHeaderCount++;
                        }
                    }

                    verify(categoryHeaderCount == 2, "v31 分类标题数量=" + categoryHeaderCount);
                    final ConfigScreenBase.Row displaySection = findHeader(screen, "display");
                    verify(displaySection != null
                                    && displaySection.h == screen.h(ConfigScreenBase.GROUP_H),
                            "v25 section 分组显示可折叠标题 h="
                                    + (displaySection == null ? -1 : displaySection.h));
                    shot(minecraft, "v25-category-section");

                    if (displaySection != null)
                    {
                        scrollTo(screen, displaySection);
                        screen.handleClickForTest(screen.listLeft() + 30.0,
                                screen.rowY(displaySection) + displaySection.h / 2.0, 0);
                        verify(screen.collapsed.contains("display")
                                        && screen.findRow("display.scale") != null
                                        && screen.optionCount == expectedOptions(screen),
                                "v25 section 点击折叠，子行保留且计数排除折叠组");
                        screen.stepAnimationsForTest(1.0F);
                        final ConfigScreenBase.Row sectionAgain = findHeader(screen, "display");

                        if (sectionAgain != null)
                        {
                            scrollTo(screen, sectionAgain);
                            screen.handleClickForTest(screen.listLeft() + 30.0,
                                    screen.rowY(sectionAgain) + sectionAgain.h / 2.0, 0);
                            verify(!screen.collapsed.contains("display")
                                            && screen.optionCount == expectedOptions(screen),
                                    "v25 section 再次点击展开");
                            screen.stepAnimationsForTest(1.0F);
                        }
                    }

                    screen.focusCategoryForTest(null);
                    ConfigScreenBase.Row generalHeader = findCategoryHeader(screen, "general");
                    final ConfigScreenBase.Row demoHeader = findCategoryHeader(screen, "demo");
                    verify(generalHeader != null && demoHeader != null
                                    && findHeader(screen, "demo") != null,
                            "v31 全部页分类标题与分组标题可命中");

                    if (generalHeader != null)
                    {
                        scrollTo(screen, generalHeader);
                        screen.handleClickForTest(screen.listLeft() + 30.0,
                                screen.rowY(generalHeader) + generalHeader.h / 2.0, 0);
                        verify(screen.collapsed.contains(generalCategoryKey)
                                        && screen.categoryCollapsedForTest("general")
                                        && screen.findRow("display.scale") == null
                                        && screen.findRow("demo.segment") != null
                                        && screen.selectedGroupForTest() == null
                                        && screen.optionCount == expectedOptions(screen),
                                "v25 分类标题只折叠整类，选中状态不变");

                        screen.search = "display";
                        screen.rebuild();
                        verify(!screen.categoryCollapsedForTest("general")
                                        && screen.collapsed.contains(generalCategoryKey)
                                        && screen.findRow("display.scale") != null,
                                "v25 搜索强制展开匹配分类但不改持久化状态");
                        final ConfigScreenBase.Row generalInSearch = findCategoryHeader(screen, "general");

                        if (generalInSearch != null)
                        {
                            screen.handleClickForTest(screen.listLeft() + 30.0,
                                    screen.rowY(generalInSearch) + generalInSearch.h / 2.0, 0);
                            verify(screen.collapsed.contains(generalCategoryKey)
                                            && !screen.categoryCollapsedForTest("general"),
                                    "v25 搜索期间点击分类标题不折叠");
                        }

                        screen.search = "";
                        screen.rebuild();
                        verify(screen.categoryCollapsedForTest("general")
                                        && screen.findRow("display.scale") == null,
                                "v25 清空搜索后分类恢复原折叠状态");
                        generalHeader = findCategoryHeader(screen, "general");

                        if (generalHeader != null)
                        {
                            scrollTo(screen, generalHeader);
                            screen.handleClickForTest(screen.listLeft() + 30.0,
                                    screen.rowY(generalHeader) + generalHeader.h / 2.0, 0);
                            verify(!screen.collapsed.contains(generalCategoryKey)
                                            && !screen.categoryCollapsedForTest("general")
                                            && screen.findRow("display.scale") != null,
                                    "v25 分类可再次展开");
                        }
                    }

                    screen.focusCategoryForTest("#general");
                    boolean categoryHeaderOnSubPage = false;
                    for (final ConfigScreenBase.Row pageRow : screen.rows)
                    {
                        if (pageRow.categoryHeader)
                        {
                            categoryHeaderOnSubPage = true;
                            break;
                        }
                    }
                    verify(!categoryHeaderOnSubPage, "v25 分类页不显示分类标题");
                    screen.focusCategoryForTest(null);

                    final GuiTheme themeBeforeIme = screen.theme;
                    screen.handleClickForTest(screen.searchX + 20.0, screen.searchY + 8.0, 0);
                    verify(screen.searchFocused, "v26 点击搜索框进入焦点");
                    final net.minecraft.client.gui.components.events.GuiEventListener imeFocus =
                            minecraft.screen.getFocused();
                    final EditBox imeSearch = imeFocus instanceof EditBox ? (EditBox) imeFocus : null;
                    verify(imeSearch != null, "v26 搜索框焦点是真实 EditBox");
                    verify(imeSearch != null && "".equals(imeSearch.getValue()),
                            "v26 搜索框 EditBox 初值与搜索文本一致");
                    minecraft.screen.keyPressed(84, 0, 0);
                    verify(screen.theme == themeBeforeIme, "v26 搜索聚焦时 T 不切换主题");
                    minecraft.screen.charTyped('t', 0);
                    verify("t".equals(screen.search),
                            "v26 原版 charTyped 写入搜索 search=" + screen.search);
                    minecraft.screen.keyPressed(258, 0, 0);
                    verify(screen.searchFocused && minecraft.screen.getFocused() instanceof EditBox,
                            "v26 Tab 不夺走搜索焦点");

                    if (imeSearch != null)
                    {
                        imeSearch.setValue("中文x");
                        imeSearch.setCursorPosition(3);
                    }

                    verify("中文x".equals(screen.search),
                            "v26 IME 直接注入同步搜索 search=" + screen.search);
                    minecraft.screen.keyPressed(259, 0, 0);
                    verify("中文".equals(screen.search),
                            "v26 退格走真实 EditBox search=" + screen.search);
                    screen.handleClickForTest(screen.searchX - 20.0, screen.searchY + 6.0, 0);
                    verify(!screen.searchFocused && !(minecraft.screen.getFocused() instanceof EditBox)
                                    && "中文".equals(screen.search),
                            "v26 点击搜索框外退出焦点并保留搜索文本");
                    screen.search = "";
                    screen.rebuild();

                    final ConfigScreenBase v27Parent = screen;
                    final boolean v27Opened = screen.openStructuredItemForTest("demo.structured", 0);
                    verify(v27Opened, "v27 结构化条目入口可打开");
                    final ConfigScreenBase v27Modal = minecraft.screen instanceof ConfigScreenBase
                            ? (ConfigScreenBase) minecraft.screen : null;
                    verify(v27Modal != null && v27Modal != v27Parent, "v27 结构化条目进入子屏幕");

                    if (v27Modal != null)
                    {
                        verify(v27Modal.compactModal(), "v27 结构化条目使用紧凑模态");
                        verify(v27Modal.sidebarW() == 0 && v27Modal.panelW() < v27Modal.uiWidth()
                                        && v27Modal.panelH() < v27Modal.uiHeight(),
                                "v27 紧凑模态隐藏侧栏并缩小面板 panel=" + v27Modal.panelW() + "x"
                                        + v27Modal.panelH() + " ui=" + v27Modal.uiWidth() + "x"
                                        + v27Modal.uiHeight());
                        verify(v27Modal.specById("enabled") != null && v27Modal.specById("tags") != null,
                                "v27 紧凑模态加载条目字段");
                        verify(v27Modal.getTitle().getString().contains("·"),
                                "v27 紧凑模态标题包含条目名 title=" + v27Modal.getTitle().getString());

                        shot(minecraft, "v27-structured-modal");
                        v27Modal.handleClickForTest((v27Modal.compactOffsetX() + v27Modal.compactCloseX() + 4.0)
                                        * v27Modal.uiScale(),
                                (v27Modal.compactOffsetY() + 14.0) * v27Modal.uiScale(), 0);
                        verify(minecraft.screen == v27Parent, "v27 关闭按钮返回父配置页");
                    }

                    final OptionSpec v31BoolSpec = screen.specById("demo.segment_bool");
                    verify(v31BoolSpec != null && v31BoolSpec.kind() == OptionKind.BOOLEAN,
                            "v31 布尔选项恢复开关控件");
                    screen.focusCategoryForTest("#demo");
                    final ConfigScreenBase.Row v31BoolRow = showRow(screen, "demo.segment_bool");
                    verify(v31BoolRow != null, "v31 布尔开关行可见");
                    shot(minecraft, "v31-bool-switch");

                    if (v31BoolRow != null)
                    {
                        final double v31Y = screen.rowY(v31BoolRow) + v31BoolRow.h / 2.0;
                        final double v31X = screen.controlX() + screen.controlW(v31BoolSpec) - 18.0;
                        store.set("demo.segment_bool", OptionValue.ofBoolean(true));
                        screen.handleClickForTest(v31X, v31Y, 0);
                        verify(!store.get("demo.segment_bool").asBoolean(),
                                "v31 单击开关=关");
                        screen.handleClickForTest(v31X, v31Y, 0);
                        verify(store.get("demo.segment_bool").asBoolean(),
                                "v31 再次单击开关=开");
                    }

                    final OptionSpec v29Hud = screen.specById("hud.edit");
                    verify(v29Hud != null && v29Hud.kind() == OptionKind.ACTION && v29Hud.action() != null,
                            "v29 HUD 演示动作已接入");
                    verify(screen.specById("hud.anchor") != null && screen.specById("hud.offset_x") != null
                                    && screen.specById("hud.offset_y") != null,
                            "v29 HUD 演示提供锚点与偏移配置");

                    if (v29Hud != null && v29Hud.action() != null)
                    {
                        v29Hud.action().accept(store);
                        final Screen v29HudScreen = minecraft.screen;
                        verify(v29HudScreen != null
                                        && "XCoreHudEditScreen".equals(v29HudScreen.getClass().getSimpleName()),
                                "v29 通用 HUD 编辑器可打开");

                        if (v29HudScreen != null)
                        {
                            shot(minecraft, "v29-hud-editor");
                            v29HudScreen.onClose();
                        }

                        verify(minecraft.screen == screen, "v29 HUD 编辑关闭后回到配置页");
                    }
                }

                break;
            case 39:
                if (screen != null)
                {
                    screen.focusCategoryForTest("#general");
                    verify(screen.specById("highlight.test") == null,
                            "v15 高亮测试配置及其选项已删除");
                    final OptionSpec blocks = screen.specById("highlight.blocks");
                    verify(blocks.defaultValue().asListValue().isEmpty()
                            && screen.specById("highlight.entities").defaultValue().asListValue().isEmpty(),
                            "v15 高亮方块/实体默认列表为空 blocks="
                                    + blocks.defaultValue().asListValue().entries().size() + " entities="
                                    + screen.specById("highlight.entities").defaultValue().asListValue().entries().size());
                    final int before = store.get("highlight.blocks").asListValue().entries().size();
                    screen.addListEntry(blocks, "minecraft:oak_stairs[facing=east]");
                    screen.addListEntry(blocks, "minecraft:oak_stairs[facing=west]");
                    screen.addListEntry(blocks, "minecraft:oak_stairs[facing=east]");
                    final List<String> entries = store.get("highlight.blocks").asListValue().entries();
                    int oakEast = 0;

                    for (final String entry : entries)
                    {
                        if ("minecraft:oak_stairs[facing=east]".equals(entry))
                        {
                            oakEast++;
                        }
                    }

                    verify(entries.size() == before + 3 && oakEast == 2,
                            "v8 目标列表允许重复添加（同方块不同状态/重复项）");
                    final int listSize = entries.size();
                    store.set("highlight.color", OptionValue.ofColor(0xFF112233));
                    store.flush();
                    verify(store.get("highlight.blocks").asListValue().entries().size() == listSize,
                            "v8 修改通用配置不写入特殊列表");
                    final int index = entries.indexOf("minecraft:oak_stairs[facing=east]");
                    final TargetEditorPopup te = screen.targetEditorForTest();

                    final ConfigScreenBase.Row blocksRow = showRow(screen, "highlight.blocks");
                    screen.listAnim.put("highlight.blocks", Float.valueOf(1.0F));
                    screen.stepAnimationsForTest(1.0F);
                    final int entryY = screen.rowY(blocksRow) + screen.baseHeight(blocks) + 4 + screen.entryH() / 2;
                    final double entryX = screen.listLeft() + 60.0;
                    verify(!te.isOpen(), "v15 双击前目标编辑窗关闭");
                    screen.handleClickForTest(entryX, entryY, 0);
                    verify(!te.isOpen(), "v15 单击列表条目不打开编辑窗");
                    screen.handleClickForTest(entryX, entryY, 0);
                    verify(te.isOpen(), "v15 双击列表条目进入编辑界面");
                    if (te.isOpen())
                    {
                        te.key(256);
                    }

                    te.open(blocks, index, entries.get(index));
                    verify(te.isOpen() && te.propertiesForTest().contains("facing")
                            && te.propertiesForTest().contains("waterlogged"),
                            "v8 方块详细状态弹窗枚举属性");

                    verify(!te.hasLegacyStyleForTest(), "v19 过滤条件弹窗不显示样式覆盖");
                    final int waterloggedIndex = te.propertyIndexForTest("waterlogged");
                    verify(waterloggedIndex >= 0 && te.clickPropertyValueForTest("waterlogged")
                            && te.propDropForTest() == waterloggedIndex,
                            "v10 方块属性点击值框打开下拉菜单");
                    final int trueIndex = te.propertyValueIndexForTest("waterlogged", "true");
                    te.stepAnimations(1.0F);
                    te.clickPropertyOptionForTest(1 + trueIndex);
                    verify(te.propDropClosingForTest() && "true".equals(te.valueForTest("waterlogged")),
                            "v10 方块属性下拉菜单选择 waterlogged=true 并进入收起动画");
                    te.stepAnimations(1.0F);
                    verify(te.propDropForTest() == -1, "v13 属性下拉选择后收起动画清理状态");
                    te.saveForTest();
                    final String saved = store.get("highlight.blocks").asListValue().entries().get(index);
                    verify(saved.startsWith("minecraft:oak_stairs[") && saved.contains("facing=east")
                            && saved.contains("waterlogged=true") && !te.isOpen(),
                            "v8 方块状态保存回列表 entry=" + saved);
                    verify(store.get("highlight.blocks").asListValue().entries().size() == listSize,
                            "v8 详细编辑不新增列表条目");

                    final String styleEntry = "minecraft:stone";
                    screen.addListEntry(blocks, styleEntry);
                    final List<String> styleEntries = store.get("highlight.blocks").asListValue().entries();
                    final int styleIndex = styleEntries.indexOf(styleEntry);
                    verify(styleIndex >= 0, "v20 样式测试条目可写入列表");
                    te.open(blocks, styleIndex, styleEntry);
                    verify(te.tabForTest() == 0 && te.switchTabForTest(1) && te.tabForTest() == 1,
                            "v20 编辑窗有独立的过滤/高亮样式分类页签");
                    verify(te.styleForTest() != null && te.styleForTest().renderFaces,
                            "v20 高亮样式页默认渲染面");
                    verify(te.clickStyleToggleForTest(0) && !te.styleForTest().through,
                            "v20 样式页可切换穿透渲染且默认显式覆盖");
                    verify(te.clickStyleToggleForTest(1) && !te.styleForTest().renderFaces,
                            "v20 样式页可切换是否渲染面");
                    verify(te.clickStyleSliderForTest(2, 0.5F)
                            && Math.abs(te.styleForTest().fillOpacity - 50) <= 1,
                            "v20 样式页面透明度滑条 fill=" + te.styleForTest().fillOpacity);
                    verify(te.clickStyleSliderForTest(3, 0.25F)
                            && Math.abs(te.styleForTest().lineOpacity - 25) <= 1,
                            "v20 样式页线透明度滑条 line=" + te.styleForTest().lineOpacity);
                    verify(te.clickStyleSliderForTest(4, 1.0F) && te.styleForTest().width == 6,
                            "v20 样式页线粗细滑条 width=" + te.styleForTest().width);
                    verify(te.clickStyleGradientForTest() && te.styleGradientForTest()
                            && store.get("highlight.blocks").asListValue().entries().get(styleIndex).contains("|g="),
                            "v20 样式页颜色支持与普通颜色配置一致的渐变开关");
                    final ConfigUiState.State gradState = ConfigUiState.load(store);
                    verify(gradState.gradient && ("entry:highlight.blocks:" + styleIndex).equals(gradState.gradientTarget),
                            "v20 条目渐变目标写入界面状态 target=" + gradState.gradientTarget);
                    verify(te.clickStyleGradientForTest() && !te.styleGradientForTest(),
                            "v20 条目渐变可再次点击关闭");
                    te.saveForTest();
                    final String styled = store.get("highlight.blocks").asListValue().entries().get(styleIndex);
                    final ListTargets.Style styledParsed = ListTargets.style(styled);
                    verify(styledParsed != null && !styledParsed.throughInherit && !styledParsed.facesInherit
                            && !styledParsed.through && !styledParsed.renderFaces && styledParsed.width == 6
                            && Math.abs(styledParsed.fillOpacity - 50) <= 1
                            && Math.abs(styledParsed.lineOpacity - 25) <= 1,
                            "v20 样式页保存为七段条目后缀 entry=" + styled);
                    te.open(blocks, styleIndex, styled);
                    verify(te.hasLegacyStyleForTest() && te.switchTabForTest(1) && te.clickStyleResetForTest(),
                            "v20 样式页可恢复全局样式");
                    te.saveForTest();
                    final String styleReset = store.get("highlight.blocks").asListValue().entries().get(styleIndex);
                    verify(ListTargets.style(styleReset) == null, "v20 恢复全局样式后移除条目后缀 entry=" + styleReset);

                    final OptionSpec entities = screen.specById("highlight.entities");
                    screen.addListEntry(entities, "minecraft:axolotl{Variant:3}");
                    final List<String> entityEntries = store.get("highlight.entities").asListValue().entries();
                    final int eIndex = entityEntries.indexOf("minecraft:axolotl{Variant:3}");
                    te.open(entities, eIndex, entityEntries.get(eIndex));
                    te.typeForTest("{Variant:4,Health:20.0f}");
                    te.saveForTest();
                    final String savedEntity = store.get("highlight.entities").asListValue().entries().get(eIndex);
                    verify("minecraft:axolotl{Variant:4,Health:20.0f}".equals(savedEntity),
                            "v8 实体 SNBT 详细编辑 entry=" + savedEntity);
                    te.open(entities, eIndex, savedEntity);
                    te.typeForTest("{bad");
                    te.saveForTest();
                    verify(te.isOpen(), "v8 非法 SNBT 保存被拦截");
                    te.key(256);

                    verify(NbtMatcher.matchesSnbtForTest("{CustomName:\"re:.*Diamond.*\"}",
                                    "{CustomName:\"Big Diamond Block\"}"),
                            "v18 NBT 字符串 re: 正则匹配命中");
                    verify(!NbtMatcher.matchesSnbtForTest("{CustomName:\"re:.*Diamond.*\"}",
                                    "{CustomName:\"Iron Block\"}"),
                            "v18 NBT 正则不匹配时不命中");
                    verify(NbtMatcher.matchesSnbtForTest("{Items:[{id:\"re:minecraft:.*diamond.*\"}]}",
                                    "{Items:[{id:\"minecraft:diamond_sword\"},{id:\"minecraft:stick\"}]}"),
                            "v18 容器 Items 列表内正则匹配命中物品");
                    verify(ListTargets.valid(ListKind.BLOCK_TARGET,
                                    "minecraft:chest{Items:[{id:\"re:minecraft:.*diamond.*\"}]}"),
                            "v18 方块条目接受 {...} 方块实体 NBT 条件");
                    verify(!ListTargets.valid(ListKind.BLOCK_TARGET, "minecraft:chest{not snbt}"),
                            "v18 非法方块 NBT 条件被拒绝");

                    te.open(blocks, index, store.get("highlight.blocks").asListValue().entries().get(index));

                    final List<String> beforeStyle = store.get("highlight.blocks").asListValue().entries();
                    final String noStyle = beforeStyle.get(index);
                    verify(!te.hasLegacyStyleForTest(), "v19 无旧覆盖条目不显示样式覆盖提示");
                    te.saveForTest();
                    verify(noStyle.equals(store.get("highlight.blocks").asListValue().entries().get(index)),
                            "v19 过滤条件未改动保存不添加样式后缀");

                    final String legacyEntry = "minecraft:oak_stairs[facing=east]|g=#FF112233,1,3,40,80";
                    screen.addListEntry(blocks, legacyEntry);
                    final List<String> legacyEntries = store.get("highlight.blocks").asListValue().entries();
                    final int legacyIndex = legacyEntries.indexOf(legacyEntry);
                    verify(legacyIndex >= 0, "v19 旧版样式覆盖条目可写入列表");
                    te.open(blocks, legacyIndex, legacyEntry);
                    verify(te.hasLegacyStyleForTest(), "v19 打开旧覆盖条目时提示样式覆盖");
                    te.cycleForTest("waterlogged");
                    te.saveForTest();
                    final String keptLegacy = store.get("highlight.blocks").asListValue().entries().get(legacyIndex);
                    verify(keptLegacy.contains("waterlogged=true")
                            && keptLegacy.endsWith("|g=#FF112233,1,3,40,80"),
                            "v19 过滤条件保存保留旧样式覆盖 entry=" + keptLegacy);

                    te.open(blocks, legacyIndex, keptLegacy);
                    verify(te.hasLegacyStyleForTest() && te.clickClearStyleForTest(),
                            "v19 旧样式覆盖可一键清除");
                    te.saveForTest();
                    final String clearedLegacy = store.get("highlight.blocks").asListValue().entries().get(legacyIndex);
                    verify(clearedLegacy.contains("waterlogged=true") && ListTargets.style(clearedLegacy) == null,
                            "v19 清除样式覆盖后保存仅保留过滤条件 entry=" + clearedLegacy);

                    final ListTargets.Style globalForTest = ListTargets.Style.of(0xFF999999, true, 2, 15, 70);
                    final ListTargets.Style legacyParsed = ListTargets.style(
                            "minecraft:stone|g=#FF112233,0,3,40,80");
                    final ListTargets.Style explicitParsed = ListTargets.style(
                            "minecraft:stone|g=#FF112233,0,3,40,80,1");
                    verify(legacyParsed != null && legacyParsed.throughInherit
                            && legacyParsed.inheritThrough(globalForTest).through
                            && explicitParsed != null && !explicitParsed.throughInherit
                            && !explicitParsed.inheritThrough(globalForTest).through,
                            "v10 穿透继承：旧五段跟随全局，六段末尾 1 固定覆盖");
                    verify("minecraft:stone|g=#FF112233,0,3,40,80"
                            .equals(ListTargets.withStyle("minecraft:stone", legacyParsed))
                            && "minecraft:stone|g=#FF112233,0,3,40,80,1"
                                    .equals(ListTargets.withStyle("minecraft:stone", explicitParsed)),
                            "v10 穿透继承后缀格式：继承五段/显式六段");

                    te.open(blocks, index, store.get("highlight.blocks").asListValue().entries().get(index));
                    verify(te.contentRightForTest() == te.pxForTest() + te.wForTest() - 22,
                            "v13 详细条件内容右缘为滚动条留出 22px，不再裁切按钮/边框");
                    final int propIndex = te.propertyIndexForTest("waterlogged");
                    verify(propIndex >= 0 && te.clickPropertyValueForTest("waterlogged")
                            && te.propDropForTest() == propIndex && te.propDropAnimForTest() < 0.05F,
                            "v13 属性下拉从 0 开始平滑展开");
                    verify(te.dropItemHForTest() == 18, "v13 属性下拉项高度紧凑为 18px");
                    te.stepAnimations(0.05F);
                    final float dropMid = te.propDropAnimForTest();
                    verify(dropMid > 0.05F && dropMid < 0.99F,
                            "v13 属性下拉展开存在中间动画进度=" + dropMid);
                    te.stepAnimations(1.0F);
                    verify(te.propDropAnimForTest() > 0.999F, "v13 属性下拉展开动画收尾");
                    verify(te.clickPropertyValueForTest("waterlogged") && te.propDropClosingForTest(),
                            "v13 再次点击属性下拉锚点进入收起动画");
                    te.stepAnimations(1.0F);
                    verify(te.propDropForTest() < 0, "v13 属性下拉收起动画结束后清理状态");

                    screen.addListEntry(blocks, "#minecraft:logs");
                    final List<String> tagEntries = store.get("highlight.blocks").asListValue().entries();
                    final int tagIndex = tagEntries.indexOf("#minecraft:logs");
                    te.open(blocks, tagIndex, tagEntries.get(tagIndex));
                    verify(te.isOpen() && te.propertiesForTest().isEmpty() && !te.hasLegacyStyleForTest(),
                            "v19 标签目标无属性且无样式编辑入口");
                    te.saveForTest();
                    final String tagSaved = store.get("highlight.blocks").asListValue().entries().get(tagIndex);
                    verify("#minecraft:logs".equals(tagSaved),
                            "v19 标签目标保存保持原条目 entry=" + tagSaved);

                    te.open(entities, eIndex, store.get("highlight.entities").asListValue().entries().get(eIndex));
                    verify(!te.hasLegacyStyleForTest(), "v19 实体过滤弹窗不显示样式覆盖");
                    te.saveForTest();
                    verify("minecraft:axolotl{Variant:4,Health:20.0f}"
                            .equals(store.get("highlight.entities").asListValue().entries().get(eIndex)),
                            "v19 实体过滤保存不添加样式后缀");

                    final ListEditorPopup le = screen.listEditorForTest();
                    le.open(blocks);
                    le.setSearchForTest("oak_stairs");
                    final int oakIndex = findFilteredIndex(le, "minecraft:oak_stairs");
                    verify(oakIndex >= 0 && "已有".equals(le.badgeForTest(oakIndex)),
                            "v9 目标候选已有基础 ID 显示已有 badge=" + le.badgeForTest(oakIndex));
                    final int beforeDouble = store.get("highlight.blocks").asListValue().entries().size();
                    final double clickX = screen.uiWidth() / 2.0;
                    final double clickY = le.listTopForTest() + oakIndex * (double) le.rowHForTest()
                            - le.scrollForTest() + le.rowHForTest() / 2.0;
                    screen.handleClickForTest(clickX, clickY, 0);
                    screen.handleClickForTest(clickX, clickY, 0);
                    verify(store.get("highlight.blocks").asListValue().entries().size() == beforeDouble + 1,
                            "v9 已有目标双击仍继续追加");
                    le.key(256);

                    te.open(blocks, index, store.get("highlight.blocks").asListValue().entries().get(index));
                }

                break;
            case 40:
                pauseForTest(40, 40);
                break;
            case 41:
            case 42:

                break;
            case 43:
                if (screen != null)
                {
                    final TargetEditorPopup te = screen.targetEditorForTest();
                    verify(te.isOpen(), "v19 过滤条件弹窗在截图前仍打开");
                    shot(minecraft, "v19-target-filter");

                    if (te.isOpen())
                    {
                        te.key(256);
                    }

                    screen.focusCategoryForTest("#demo");
                    final CurveEditorPopup ce = screen.curveForTest();
                    ce.open(screen.specById("demo.curve"));
                    final int curveBefore = ce.pointCountForTest();
                    ce.click(ce.pointPixelXForTest(1), ce.pointPixelYForTest(1), 1);
                    final String curveText = store.get("demo.curve").asString();
                    verify(curveBefore == 3 && ce.pointCountForTest() == 2
                            && curveText.split(";").length == 2,
                            "v8 曲线右键删除中间点 count=" + ce.pointCountForTest() + " value=" + curveText);
                    ce.key(256);

                    final ConfigScreenBase.Row bindRow = showRow(screen, "demo.keybind");
                    final double bindX = screen.controlX() + 10.0;
                    final double bindY = screen.rowY(bindRow) + bindRow.h / 2.0;

                    screen.handleClickForTest(bindX, bindY, 0);
                    verify("demo.keybind".equals(screen.captureId), "v23 左键进入捕获");
                    screen.handleKey(341);
                    verify("LEFT_CONTROL".equals(store.get("demo.keybind").asString())
                                    && screen.captureId != null,
                            "v23 首键立即写入 value=" + store.get("demo.keybind").asString());
                    screen.handleKey(340);
                    screen.handleKey(90);
                    final String comboChord = store.get("demo.keybind").asString();
                    verify("LEFT_CONTROL+LEFT_SHIFT+Z".equals(comboChord) && screen.captureId != null,
                            "v23 三键立即写入 value=" + comboChord);
                    verify(KeyBinds.resolveChord(comboChord).length == 3,
                            "v23 三键组合解析=" + Arrays.toString(KeyBinds.resolveChord(comboChord)));
                    screen.handleKey(90);
                    verify(comboChord.equals(store.get("demo.keybind").asString()),
                            "v23 重复按下不改弦 value=" + store.get("demo.keybind").asString());
                    screen.handleKey(256);
                    verify(comboChord.equals(store.get("demo.keybind").asString())
                                    && screen.captureId == null,
                            "v23 ESC（已有新键）只退出并保留 value=" + store.get("demo.keybind").asString());
                    screen.handleKeyRelease(256);
                    screen.handleKeyRelease(341);
                    screen.handleKeyRelease(340);
                    screen.handleKeyRelease(90);

                    screen.handleClickForTest(bindX, bindY, 0);
                    screen.handleKey(256);
                    verify(store.get("demo.keybind").asString().isEmpty() && screen.captureId == null,
                            "v23 ESC（无新键）清空 value=" + store.get("demo.keybind").asString());
                    screen.handleKeyRelease(256);

                    screen.handleClickForTest(bindX, bindY, 0);
                    screen.handleKey(90);
                    screen.handleKey(341);
                    verify("Z+LEFT_CONTROL".equals(store.get("demo.keybind").asString()),
                            "v23 按键按顺序累积 value=" + store.get("demo.keybind").asString());
                    screen.handleKey(256);
                    screen.handleKeyRelease(256);
                    screen.handleKeyRelease(90);
                    screen.handleKeyRelease(341);
                    screen.handleClickForTest(bindX, bindY, 0);
                    screen.handleKey(90);
                    verify("Z".equals(store.get("demo.keybind").asString()),
                            "v23 首键替换旧弦 value=" + store.get("demo.keybind").asString());
                    screen.handleKey(261);
                    verify(!store.get("demo.keybind").asString().isEmpty() && screen.captureId != null,
                            "v23 Delete 可绑定且不清空 value=" + store.get("demo.keybind").asString());
                    screen.handleKey(256);
                    final String deleteChord = store.get("demo.keybind").asString();
                    verify(!deleteChord.isEmpty() && screen.captureId == null,
                            "v23 Delete 后 ESC 保留 value=" + deleteChord);
                    screen.handleKeyRelease(256);
                    screen.handleKeyRelease(90);
                    screen.handleKeyRelease(261);

                    screen.handleClickForTest(bindX, bindY, 0);
                    screen.handleKey(341);
                    screen.handleClickForTest(0.0, 0.0, 3);
                    verify(screen.captureId == null
                                    && !store.get("demo.keybind").asString().contains("MOUSE3"),
                            "v24 捕获中点空白退出且不加入鼠标键 value=" + store.get("demo.keybind").asString());
                    screen.handleKeyRelease(341);

                    screen.handleClickForTest(bindX, bindY, 0);
                    screen.handleKey(341);
                    screen.handleClickForTest(bindX, bindY, 3);
                    final String mouseChord = store.get("demo.keybind").asString();
                    verify("LEFT_CONTROL+MOUSE3".equals(mouseChord) && screen.captureId != null,
                            "v23 键鼠组合立即写入 value=" + mouseChord);
                    screen.handleRelease(bindX, bindY, 3);
                    verify(screen.captureId == null,
                            "v24 鼠标松开立即结束捕获 value=" + store.get("demo.keybind").asString());
                    screen.handleKeyRelease(341);

                    screen.handleClickForTest(bindX, bindY, 0);
                    screen.handleKey(90);
                    screen.handleKeyRelease(90);
                    verify("Z".equals(store.get("demo.keybind").asString()) && screen.captureId == null,
                            "v24 键盘松开立即结束捕获 value=" + store.get("demo.keybind").asString());

                    screen.handleClickForTest(bindX, bindY, 1);
                    verify(screen.captureId == null, "v23 右键不应开始捕获");
                    screen.handleClickForTest(bindX, bindY, 0);
                    verify("demo.keybind".equals(screen.captureId), "v23 左键应开始捕获");
                    screen.handleKey(256);
                    screen.handleKeyRelease(256);

                    final int tabKey = org.lwjgl.glfw.GLFW.GLFW_KEY_TAB;
                    final int shiftKey = org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT;
                    verify(!KeyBinds.extraModifiersBlock(new int[] { tabKey }, true,
                                    candidateKey -> candidateKey == shiftKey),
                            "v23 allowExtraKeys=true 时额外 SHIFT 不应阻断");
                    verify(KeyBinds.extraModifiersBlock(new int[] { tabKey }, false,
                                    candidateKey -> candidateKey == shiftKey),
                            "v23 allowExtraKeys=false 时额外 SHIFT 应阻断");
                    verify(!KeyBinds.extraModifiersBlock(new int[] { tabKey, shiftKey }, false,
                                    candidateKey -> candidateKey == shiftKey),
                            "v23 SHIFT 已在弦内时不应阻断");

                    final KeyBinds runtime = new KeyBinds();
                    final String[] runtimeChord = { "LEFT_CONTROL+LEFT_SHIFT+Z" };
                    runtime.setChordProvider(id -> runtimeChord[0]);
                    runtime.register(KeyBindSpec.of("xcore.selftest.empty_default",
                            "xcore.selftest", "xcore.selftest.empty_default", ""), () -> { });
                    runtime.tick(Minecraft.getInstance());
                    verify(runtime.keysForTest("xcore.selftest.empty_default").length == 3,
                            "v22 空默认弦运行期 count="
                                    + runtime.keysForTest("xcore.selftest.empty_default").length);
                    runtimeChord[0] = "";
                    runtime.tick(Minecraft.getInstance());
                    verify(runtime.keysForTest("xcore.selftest.empty_default").length == 0,
                            "v22 空字符串运行期解绑 count="
                                    + runtime.keysForTest("xcore.selftest.empty_default").length);
                    runtime.setChordProvider(id -> null);
                    runtime.register(KeyBindSpec.of("xcore.selftest.null_provider",
                            "xcore.selftest", "xcore.selftest.null_provider", "G"), () -> { });
                    runtime.tick(Minecraft.getInstance());
                    verify(runtime.keysForTest("xcore.selftest.null_provider").length == 1,
                            "v22 null provider 默认弦 count="
                                    + runtime.keysForTest("xcore.selftest.null_provider").length);

                    final ConfigScreenBase.Row decimal = showRow(screen, "demo.decimal");
                    final double decimalY = screen.rowY(decimal) + decimal.h / 2.0;
                    final double decimalBefore = store.get("demo.decimal").asDouble();
                    final int track = screen.sliderTrackWForTest(decimal.spec);
                    screen.handleClickForTest(screen.listLeft() + 20.0, decimalY, 0);
                    verify(store.get("demo.decimal").asDouble() == decimalBefore && screen.dragId == null,
                            "v8 滑条行非轨道区域点击不误触");

                    screen.handleRelease(screen.listLeft() + 20.0, decimalY, 0);
                    screen.handleClickForTest(screen.controlX() + track * 0.5, decimalY, 0);
                    verify("demo.decimal".equals(screen.dragId), "v8 滑条轨道按下开始拖动");
                    screen.handleDrag(screen.controlX() + track * 0.9, decimalY, 0, 0.0, 0.0);
                    verify(store.get("demo.decimal").asDouble() != decimalBefore,
                            "v8 普通滑条拖动实时生效");
                    screen.handleRelease(screen.controlX() + track * 0.9, decimalY, 0);

                    screen.focusCategoryForTest("#general");
                    final ConfigScreenBase.Row scale = showRow(screen, "display.scale");
                    final double scaleY = screen.rowY(scale) + scale.h / 2.0;
                    final double scaleBefore = store.get("display.scale").asDouble();
                    final float uiBefore = screen.uiScaleForTest();
                    final int scaleTrack = screen.sliderTrackWForTest();
                    screen.handleClickForTest(screen.controlX() + scaleTrack * 0.8, scaleY, 0);
                    verify(store.get("display.scale").asDouble() == scaleBefore
                            && "display.scale".equals(screen.dragId),
                            "v8 界面缩放按下只进入拖动预览");
                    screen.handleDrag(screen.controlX() + scaleTrack * 0.2, scaleY, 0, 0.0, 0.0);
                    verify(store.get("display.scale").asDouble() == scaleBefore
                            && screen.uiScaleForTest() == uiBefore,
                            "v8 界面缩放拖动途中不修改实际值");
                    screen.handleRelease(screen.controlX() + scaleTrack * 0.2, scaleY, 0);
                    verify(store.get("display.scale").asDouble() != scaleBefore,
                            "v8 界面缩放松开后生效 value=" + store.get("display.scale").asDouble());
                    store.set("display.scale", OptionValue.ofNumber(OptionKind.DOUBLE, 1.0D));
                    store.flush();

                    final ConfigScreenBase.Row header = findHeader(screen, "highlight");

                    if (header != null)
                    {
                        scrollTo(screen, header);
                        screen.handleClickForTest(screen.listLeft() + 30.0,
                                screen.rowY(header) + header.h / 2.0, 0);
                        verify(screen.collapsed.contains("highlight")
                                && ConfigUiState.loadCollapsed(store).contains("highlight"),
                                "v8 折叠状态写入 sidecar");
                        verify(screen.findRow("highlight.blocks") != null
                                && screen.optionCount == expectedOptions(screen),
                                "v8 折叠后子行保留用于动画，计数排除折叠组");
                        screen.stepAnimationsForTest(0.05F);
                        final Float anim = screen.groupAnim.get("highlight");
                        verify(anim != null && anim.floatValue() < 1.0F,
                                "v8 折叠高度动画进行中 anim=" + anim);
                        ConfigScreenBase.Row firstChild = null;
                        int groupContent = 0;
                        boolean inside = false;

                        for (final ConfigScreenBase.Row row : screen.rows)
                        {
                            if (row.header)
                            {
                                inside = row.group != null && row.group.id().equals("highlight");
                                continue;
                            }

                            if (inside)
                            {
                                if (firstChild == null)
                                {
                                    firstChild = row;
                                }

                                groupContent += row.fullH;
                            }
                        }

                        if (firstChild != null)
                        {
                            final int viewport = firstChild.clipBottom - firstChild.clipTop;
                            verify(firstChild.h == firstChild.fullH && viewport > 0 && viewport < groupContent
                                    && firstChild.y < firstChild.clipTop,
                                    "v9 折叠中父组不压扁子行，只整体上移并裁剪 viewport=" + viewport
                                            + " content=" + groupContent + " y=" + firstChild.y + " clip="
                                            + firstChild.clipTop);
                            verify(!screen.rowVisibleAt(firstChild, screen.rowY(firstChild),
                                    screen.rowY(firstChild)),
                                    "v9 折叠中滚出分组视口的子行不参与命中/提示 y=" + firstChild.y + " clip="
                                            + firstChild.clipTop + " rowY=" + screen.rowY(firstChild));
                        }
                    }

                    drawerHold = screen.collapsed.contains("highlight");
                }

                break;
            case 44:

                pauseForTest(44, 40);
                break;
            case 45:
                shot(minecraft, "v9-drawer-mid");
                drawerHold = false;

                if (screen != null)
                {

                    screen.focusCategoryForTest("#general");
                    final ConfigScreenBase.Row header = findHeader(screen, "particles");

                    if (header != null)
                    {
                        if (screen.collapsed.contains("particles"))
                        {
                            scrollTo(screen, header);
                            screen.handleClickForTest(screen.listLeft() + 30.0,
                                    screen.rowY(header) + header.h / 2.0, 0);
                            screen.stepAnimationsForTest(1.0F);
                        }

                        final ConfigScreenBase.Row expandedNext = nextHeader(screen, "particles");
                        final int expandedGap = expandedNext == null ? -1
                                : expandedNext.y - (header.y + header.h + groupContent(screen, header));
                        verify(expandedGap == screen.h(6),
                                "v10 紧凑布局展开组间距=" + screen.h(6) + " 实际=" + expandedGap);
                        scrollTo(screen, header);
                        screen.handleClickForTest(screen.listLeft() + 30.0,
                                screen.rowY(header) + header.h / 2.0, 0);
                        screen.stepAnimationsForTest(1.0F);
                        final ConfigScreenBase.Row collapsedNext = nextHeader(screen, "particles");
                        final int collapsedGap = collapsedNext == null ? -1
                                : collapsedNext.y - (header.y + header.h);
                        verify(screen.collapsed.contains("particles") && collapsedGap == 0,
                                "v10 紧凑布局折叠父组之间无空隙 gap=" + collapsedGap);

                        scrollTo(screen, header);
                        screen.handleClickForTest(screen.listLeft() + 30.0,
                                screen.rowY(header) + header.h / 2.0, 0);
                        screen.stepAnimationsForTest(1.0F);
                    }
                }

                break;
            case 46:

                pauseForTest(46, 40);
                break;
            case 47:
                shot(minecraft, "v9-compact-collapsed");

                if (screen != null)
                {

                    screen.focusCategoryForTest("#general");
                    screen.handleClickForTest(60.0, 105.0, 0);
                    verify("#demo".equals(screen.selectedGroup) && screen.pageT < 1.0F
                            && !screen.pageOldRows.isEmpty(),
                            "v8 侧栏切换启动整页滑动");
                    screen.stepAnimationsForTest(0.05F);
                    verify(screen.pageT > 0.0F && screen.pageT < 1.0F,
                            "v8 分类页滑动推进 pageT=" + screen.pageT);
                }

                break;
            case 48:

                break;
            case 49:
                if (screen != null)
                {
                    screen.onClose();
                }

                break;
            case 50:
                XCore.configUi().open(DemoConfig.store(), "xcore.config.title");
                break;
            case 51:
                if (minecraft.screen instanceof ConfigScreenBase)
                {
                    final ConfigScreenBase reopened = (ConfigScreenBase) minecraft.screen;
                    final ListEditorPopup le = reopened.listEditorForTest();
                    le.open(reopened.specById("highlight.blocks"));
                    le.setSearchForTest("oak_stairs");
                }

                break;
            case 52:

                pauseForTest(52, 40);
                break;
            case 53:
                break;
            case 54:
                if (minecraft.screen instanceof ConfigScreenBase)
                {
                    final ListEditorPopup le = ((ConfigScreenBase) minecraft.screen).listEditorForTest();
                    verify(le.isOpen(), "v9 候选列表弹窗在截图前仍打开");
                    shot(minecraft, "v9-add-existing");
                    le.key(256);
                }

                break;
            case 55:

                pauseForTest(55, 40);
                break;
            case 56:
            {
                final ConfigScreenBase reopened = minecraft.screen instanceof ConfigScreenBase
                        ? (ConfigScreenBase) minecraft.screen : null;
                verify(reopened != null && reopened.collapsed.contains("highlight"),
                        "v8 重开界面折叠状态保留");
                shot(minecraft, "v8-reopen-collapsed");

                if (reopened != null && reopened.collapsed.contains("highlight"))
                {
                    final ConfigScreenBase.Row header = findHeader(reopened, "highlight");

                    if (header != null)
                    {
                        scrollTo(reopened, header);
                        reopened.handleClickForTest(reopened.listLeft() + 30.0,
                                reopened.rowY(header) + header.h / 2.0, 0);
                        verify(!reopened.collapsed.contains("highlight"), "v8 重开后可以再展开");
                    }
                }

                try
                {
                    java.nio.file.Files.deleteIfExists(ConfigUiState.uiFileForTest(store));
                }
                catch (Throwable ignored)
                {

                }

                if (reopened != null)
                {
                    for (final OptionSpec spec : reopened.schema.options())
                    {
                        store.reset(spec.id());
                    }
                }

                store.flush();
                break;
            }
            case 57:
                if (minecraft.screen instanceof ConfigScreenBase)
                {
                    final ConfigScreenBase cfg = (ConfigScreenBase) minecraft.screen;

                    cfg.colorId = "demo.color";
                    cfg.handleKey(256);
                    verify(cfg.colorId == null && minecraft.screen instanceof ConfigScreenBase,
                            "v18 ESC 先关闭取色弹窗而非退出配置界面");

                    cfg.handleKey(256);
                }

                break;
            case 58:
                verify(minecraft.screen == null || minecraft.screen instanceof TitleScreen, "ESC 一次关闭");
                LOG.info("selftest", "done", "SELFTEST DONE");
                LOG.flush();
                System.out.println("[SELFTEST] DONE");
                finished = true;
                break;
            default:
                break;
        }
    }

    private static int findFilteredIndex(ListEditorPopup le, String id)
    {
        for (int i = 0; i < le.filteredCountForTest(); i++)
        {
            if (id.equals(le.filteredIdForTest(i)))
            {
                return i;
            }
        }

        return 0;
    }

    private static void clickDebugButton(ConfigScreenBase screen)
    {
        final int[] bounds = screen.debugButtonBoundsForTest();
        screen.handleClickForTest(bounds[0] + bounds[2] / 2.0, bounds[1] + bounds[3] / 2.0, 0);
    }

    private static ConfigScreenBase.Row showRow(ConfigScreenBase screen, String id)
    {
        final ConfigScreenBase.Row row = screen.findRow(id);

        if (row == null)
        {
            return null;
        }

        scrollTo(screen, row);
        return row;
    }

    private static void scrollTo(ConfigScreenBase screen, ConfigScreenBase.Row row)
    {
        final float max = Math.max(0.0F, screen.contentHeight - (screen.listBottom() - screen.listTop()));
        screen.scrollTarget = Math.max(0.0F, Math.min(max, row.y - 30));
        screen.scroll = screen.scrollTarget;
    }

    private static ConfigScreenBase.Row findHeader(ConfigScreenBase screen, String groupId)
    {
        for (final ConfigScreenBase.Row row : screen.rows)
        {
            if (row.header && row.group != null && row.group.id().equals(groupId))
            {
                return row;
            }
        }

        return null;
    }

    private static ConfigScreenBase.Row findCategoryHeader(ConfigScreenBase screen, String categoryId)
    {
        for (final ConfigScreenBase.Row row : screen.rows)
        {
            if (row.categoryHeader && categoryId.equals(row.categoryId))
            {
                return row;
            }
        }

        return null;
    }

    private static ConfigScreenBase.Row nextHeader(ConfigScreenBase screen, String groupId)
    {
        boolean seen = false;

        for (final ConfigScreenBase.Row row : screen.rows)
        {

            if (!row.header || row.group == null || !row.group.feature())
            {
                continue;
            }

            if (seen)
            {
                return row;
            }

            if (row.group.id().equals(groupId))
            {
                seen = true;
            }
        }

        return null;
    }

    private static int groupContent(ConfigScreenBase screen, ConfigScreenBase.Row header)
    {
        int total = 0;
        boolean inside = false;

        for (final ConfigScreenBase.Row row : screen.rows)
        {
            if (row.header)
            {
                inside = row == header;
                continue;
            }

            if (inside)
            {
                total += row.fullH;
            }
        }

        return total;
    }

    private static void tickWorld(Minecraft minecraft)
    {
        if (worldFinished || minecraft == null || minecraft.level == null || minecraft.player == null)
        {
            return;
        }

        worldTick++;
        final ConfigStore store = DemoConfig.store();

        switch (worldTick)
        {
            case 10:
                worldSetup(minecraft);
                break;
            case 12:
                verify(ListCatalog.entries(ListKind.STRUCTURE).size() > 0,
                        "结构列表来自集成服务器注册表 count=" + ListCatalog.entries(ListKind.STRUCTURE).size());
                break;
            case 45:
            {
                final HighlightModule module = DemoFeatures.highlightForTest();
                final int hits = module == null ? -1 : module.hitCount();
                verify(hits == 13, "放置的 13 个方块全部命中 hits=" + hits);
                verify(module != null && module.boxCount() == 8, "合并后盒子=8（石头对/床/箱/门/高草各1 + L形3）实际="
                        + (module == null ? -1 : module.boxCount()));
                verify(module != null && module.hasBox(wX + 4, wY, wZ + 5, 2, 1, 1), "两块石头合并成 2x1x1 长方体");
                verify(module != null && module.hasBox(wX + 3, wY, wZ + 7, 2, 1, 1), "床脚+床头合并成 2x1x1 长方体");
                verify(module != null && module.hasBox(wX + 6, wY, wZ + 5, 2, 1, 1), "大箱子左右合并成 2x1x1 长方体");
                verify(module != null && module.hasBox(wX + 4, wY, wZ + 8, 1, 2, 1), "门上下合并成 1x2x1 长方体");
                verify(module != null && module.hasBox(wX + 6, wY, wZ + 8, 1, 2, 1), "高草丛上下合并成 1x2x1 长方体");
                verify(module != null && module.hasBox(wX + 4, wY, wZ + 9, 1, 1, 1)
                        && module.hasBox(wX + 5, wY, wZ + 9, 1, 1, 1)
                        && module.hasBox(wX + 4, wY + 1, wZ + 9, 1, 1, 1)
                        && !module.hasBox(wX + 4, wY, wZ + 9, 2, 2, 1), "L 形不填满包围盒 → 退回逐格");
                verify(Highlights.INSTANCE.lastRendered() > 0,
                        "世界高亮渲染 specs=" + Highlights.INSTANCE.lastRendered());
                shotWorld(minecraft, "v7-world-merged");
                break;
            }
            case 50:
                store.set("highlight.connect", OptionValue.ofBoolean(false));
                store.flush();
                break;
            case 54:

                setOcclusionWall(minecraft, true);

                store.set("highlight.color", OptionValue.ofColor(0xFFFF00FF));
                store.flush();
                break;
            case 52:
            {
                final HighlightModule module = DemoFeatures.highlightForTest();
                verify(module != null && module.boxCount() == 13,
                        "关闭高亮连接后逐格 13 个盒子 实际=" + (module == null ? -1 : module.boxCount()));
                shotWorld(minecraft, "v7-world-connect-off");
                break;
            }
            case 58:
                store.set("highlight.connect", OptionValue.ofBoolean(true));
                store.set("highlight.through_walls", OptionValue.ofBoolean(true));
                store.flush();
                break;
            case 62:
                verify(DemoFeatures.highlightForTest() != null && DemoFeatures.highlightForTest().boxCount() == 8,
                        "重新打开连接恢复 8 个盒子");
                verify(DemoFeatures.highlightForTest() != null && DemoFeatures.highlightForTest().hitCount() == 13,
                        "挡路的土墙不在白名单内，不参与高亮 hits="
                                + (DemoFeatures.highlightForTest() == null ? -1
                                        : DemoFeatures.highlightForTest().hitCount()));
                verify(Highlights.INSTANCE.lastRendered() > 0, "穿透绘制有输出");
                shotWorld(minecraft, "v7-world-through");
                final int throughPixels = countMagentaPixels(minecraft);
                verify(throughPixels > 200,
                        "穿透高亮在遮挡墙后可见 magentaPixels=" + throughPixels);
                System.out.println("[SELFTEST-WORLD] throughSpecs=" + Highlights.INSTANCE.lastThroughSpecs()
                        + " visibleSpecs=" + Highlights.INSTANCE.lastVisibleSpecs()
                        + " magentaPixels=" + throughPixels);
                break;
            case 66:
                store.set("highlight.through_walls", OptionValue.ofBoolean(false));
                store.flush();
                break;
            case 70:
                verify(Highlights.INSTANCE.lastRendered() > 0, "非穿透绘制有输出");
                shotWorld(minecraft, "v7-world-opaque");
                final int opaquePixels = countMagentaPixels(minecraft);
                verify(opaquePixels < 50,
                        "关闭穿透后高亮被遮挡墙挡住 magentaPixels=" + opaquePixels);
                System.out.println("[SELFTEST-WORLD] throughSpecs=" + Highlights.INSTANCE.lastThroughSpecs()
                        + " visibleSpecs=" + Highlights.INSTANCE.lastVisibleSpecs()
                        + " magentaPixels=" + opaquePixels);
                break;
            case 71:
                verify(minecraft.level.getBlockState(new BlockPos(wX + 2, wY, wZ + 9)).is(Blocks.DIRT),
                        "遮挡墙已同步到客户端并覆盖测试目标");

                store.set("highlight.color", OptionValue.ofColor(0x00000000));
                store.flush();
                break;
            case 72:
            {
                final Vec3 eye = minecraft.player.getEyePosition();
                final BlockHitResult eyeHit = minecraft.level.clip(new ClipContext(eye,
                        eye.add(minecraft.player.getLookAngle().scale(32.0D)),
                        ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, minecraft.player));
                System.out.println("[SELFTEST-WORLD] eye=" + eye + " look=" + minecraft.player.getLookAngle()
                        + " hit=" + eyeHit.getType() + " " + eyeHit.getBlockPos() + " "
                        + minecraft.level.getBlockState(eyeHit.getBlockPos()) + " player=" + minecraft.player.position());
                verify(eyeHit.getType() == HitResult.Type.BLOCK
                        && eyeHit.getBlockPos().getX() == wX + 2
                        && minecraft.level.getBlockState(eyeHit.getBlockPos()).is(Blocks.DIRT),
                        "瞄准线先命中遮挡墙 " + eyeHit.getBlockPos());

                shotWorld(minecraft, "v11-world-occluder-only");
                break;
            }
            case 73:
                store.set("highlight.color", OptionValue.ofColor(0xFFFF00FF));
                store.flush();
                break;
            case 74:

                setOcclusionWall(minecraft, false);
                break;
            case 75:

                break;
            case 76:
            {
                verify(!minecraft.level.getBlockState(new BlockPos(wX + 2, wY, wZ + 9)).is(Blocks.DIRT),
                        "遮挡墙已从客户端移除");
                final int positivePixels = countMagentaPixels(minecraft);
                verify(positivePixels > 200,
                        "无遮挡时非穿透高亮可见 magentaPixels=" + positivePixels);
                verify(Highlights.INSTANCE.lastVisibleSpecs() > 0,
                        "无遮挡时受遮挡组 specs=" + Highlights.INSTANCE.lastVisibleSpecs());
                shotWorld(minecraft, "v11-world-visible-positive");
                store.reset("highlight.color");
                store.flush();
                break;
            }
            case 77:
            {

                store.set("highlight.blocks", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>())));
                store.set("highlight.entities", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>(worldEntities))));
                store.set("highlight.through_walls", OptionValue.ofBoolean(true));
                store.set("highlight.fill_opacity", OptionValue.ofNumber(OptionKind.INT, 60));
                store.set("highlight.range", OptionValue.ofNumber(OptionKind.INT, 24));
                store.flush();
                break;
            }
            case 112:
            {
                final HighlightModule module = DemoFeatures.highlightForTest();
                final int entities = module == null ? -1 : module.entityHitCount();
                verify(entities > 0, "实体高亮命中 entities=" + entities);
                verify(Highlights.INSTANCE.lastRendered() > 0,
                        "实体高亮渲染 specs=" + Highlights.INSTANCE.lastRendered());
                shotWorld(minecraft, "v7-world-entities");
                break;
            }
            case 118:
                store.set("highlight.enabled", OptionValue.ofBoolean(false));
                store.flush();
                break;
            case 132:
            {
                final HighlightModule module = DemoFeatures.highlightForTest();
                verify(module != null && module.hitCount() == 0, "关闭高亮后 hits=0");
                verify(Highlights.INSTANCE.lastRendered() == 0,
                        "关闭高亮后渲染 specs=" + Highlights.INSTANCE.lastRendered());
                shotWorld(minecraft, "v7-world-off");
                break;
            }
            case 136:
            {
                verify("平原村庄".equals(ListCatalog.displayName(ListKind.STRUCTURE, "minecraft:village_plains")),
                        "v8 结构列表显示中文名");
                final ListKind[] registryKinds = new ListKind[] {ListKind.MOB_EFFECT, ListKind.POTION,
                        ListKind.ENCHANTMENT, ListKind.SOUND_EVENT, ListKind.ATTRIBUTE};

                for (final ListKind kind : registryKinds)
                {
                    final List<ListCatalog.Entry> catalog = ListCatalog.entries(kind);
                    verify(!catalog.isEmpty(), "v36 注册表列表 " + kind + " 非空 count=" + catalog.size());
                    verify(!catalog.isEmpty() && ListCatalog.valid(kind, catalog.get(0).id()),
                            "v36 注册表列表 " + kind + " 首项可校验 id=" + (catalog.isEmpty() ? "" : catalog.get(0).id()));
                }

                verify(!ListCatalog.valid(ListKind.MOB_EFFECT, "xcore:missing_effect")
                        && !ListCatalog.valid(ListKind.POTION, "xcore:missing_potion")
                        && !ListCatalog.valid(ListKind.ENCHANTMENT, "xcore:missing_enchantment")
                        && !ListCatalog.valid(ListKind.SOUND_EVENT, "xcore:missing_sound")
                        && !ListCatalog.valid(ListKind.ATTRIBUTE, "xcore:missing_attribute"),
                        "v36 注册表列表拒绝不存在的 id");
                verify(ListCatalog.valid(ListKind.BLOCK_TARGET, "minecraft:oak_stairs[facing=east]")
                        && !ListCatalog.valid(ListKind.BLOCK_TARGET, "minecraft:oak_stairs[facing=up]")
                        && !ListCatalog.valid(ListKind.BLOCK_TARGET, "#minecraft:logs[facing=east]")
                        && ListCatalog.valid(ListKind.ENTITY_TARGET, "minecraft:axolotl{Variant:3}")
                        && !ListCatalog.valid(ListKind.ENTITY_TARGET, "minecraft:axolotl{bad"),
                        "v8 目标条件校验");

                final CompoundTag actual = new CompoundTag();
                actual.putByte("A", (byte) 1);
                actual.putString("Name", "xcore");
                final ListTag actualList = new ListTag();
                final CompoundTag second = new CompoundTag();
                second.putInt("Y", 2);
                final CompoundTag first = new CompoundTag();
                first.putInt("X", 1);
                actualList.add(second);
                actualList.add(first);
                actual.put("Items", actualList);
                final CompoundTag required = new CompoundTag();
                required.putInt("A", 1);
                final ListTag requiredList = new ListTag();
                requiredList.add(first.copy());
                requiredList.add(second.copy());
                required.put("Items", requiredList);
                final CompoundTag requiredEmptyList = new CompoundTag();
                requiredEmptyList.put("Items", new ListTag());
                verify(NbtMatcher.matches(required, actual), "v8 NBT 数字跨类型与列表无序匹配");
                verify(!NbtMatcher.matches(requiredEmptyList, actual), "v8 NBT 空列表只匹配空列表");
                verify(NbtMatcher.matches(new CompoundTag(), actual), "v8 NBT 空 Compound 匹配任意 Compound");

                final Level level = minecraft.level;
                level.setBlock(new BlockPos(wX + 8, wY, wZ + 5), Blocks.OAK_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, Direction.EAST), 3);
                level.setBlock(new BlockPos(wX + 9, wY, wZ + 5), Blocks.OAK_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, Direction.WEST), 3);
                store.set("highlight.blocks", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>(Arrays.asList("minecraft:oak_stairs[facing=east]")))));
                store.set("highlight.entities", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>())));
                store.set("highlight.enabled", OptionValue.ofBoolean(true));
                store.set("highlight.range", OptionValue.ofNumber(OptionKind.INT, 10));
                store.set("highlight.connect", OptionValue.ofBoolean(false));
                store.set("highlight.fill_opacity", OptionValue.ofNumber(OptionKind.INT, 35));
                store.set("highlight.line_opacity", OptionValue.ofNumber(OptionKind.INT, 40));
                store.flush();
                break;
            }
            case 170:
            {
                final HighlightModule module = DemoFeatures.highlightForTest();
                verify(module != null && module.hitCount() == 1
                        && module.hasBox(wX + 8, wY, wZ + 5, 1, 1, 1)
                        && !module.hasBox(wX + 9, wY, wZ + 5, 1, 1, 1),
                        "v8 方块状态条件只命中朝向 east 的楼梯 hits=" + (module == null ? -1 : module.hitCount()));
                verify(Highlights.INSTANCE.lastRendered() > 0, "v8 线透明度配置仍正常渲染");
                shotWorld(minecraft, "v8-world-block-state");
                break;
            }
            case 172:
                store.set("highlight.blocks", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>(Arrays.asList(
                                "minecraft:oak_stairs[facing=east]|g=#FF112233,0,3,40,80",
                                "minecraft:oak_stairs[facing=west]")))));
                store.set("highlight.color", OptionValue.ofColor(0xFF999999));
                store.set("highlight.width", OptionValue.ofNumber(OptionKind.INT, 2));
                store.set("highlight.through_walls", OptionValue.ofBoolean(true));
                store.set("highlight.fill_opacity", OptionValue.ofNumber(OptionKind.INT, 15));
                store.set("highlight.line_opacity", OptionValue.ofNumber(OptionKind.INT, 70));
                store.set("highlight.connect", OptionValue.ofBoolean(true));
                store.flush();
                break;
            case 205:
            {
                final HighlightModule module = DemoFeatures.highlightForTest();
                final ListTargets.Style eastStyle = ListTargets.Style.of(0xFF112233, true, 3, 40, 80, true);
                final ListTargets.Style globalStyle = ListTargets.Style.of(0xFF999999, true, 2, 15, 70);
                verify(module != null && module.hitCount() == 2
                        && module.hasBox(wX + 8, wY, wZ + 5, 1, 1, 1)
                        && module.hasBox(wX + 9, wY, wZ + 5, 1, 1, 1),
                        "v8 同一方块重复条目分别匹配不同状态 hits=" + (module == null ? -1 : module.hitCount()));
                verify(module != null && module.styleAt(wX + 8, wY, wZ + 5) != null
                        && eastStyle.equals(module.styleAt(wX + 8, wY, wZ + 5))
                        && globalStyle.equals(module.styleAt(wX + 9, wY, wZ + 5)),
                        "v10 旧五段条目的穿透继承全局（全局开），无覆盖条目回退全局样式 east="
                                + (module == null ? null : module.styleAt(wX + 8, wY, wZ + 5)));
                verify(module != null && module.boxCount() == 2 && !module.hasBox(wX + 8, wY, wZ + 5, 2, 1, 1),
                        "v9 完整样式不同的相邻方块不合并盒数=" + (module == null ? -1 : module.boxCount()));
                shotWorld(minecraft, "v8-world-block-multi");
                store.set("highlight.through_walls", OptionValue.ofBoolean(false));
                store.flush();
                break;
            }
            case 206:
            {
                final HighlightModule module = DemoFeatures.highlightForTest();
                final ListTargets.Style inheritedOff = ListTargets.Style.of(0xFF112233, false, 3, 40, 80, true);
                final ListTargets.Style globalOff = ListTargets.Style.of(0xFF999999, false, 2, 15, 70);
                verify(module != null && inheritedOff.equals(module.styleAt(wX + 8, wY, wZ + 5))
                        && globalOff.equals(module.styleAt(wX + 9, wY, wZ + 5)),
                        "v10 旧五段条目的穿透随全局关闭 east="
                                + (module == null ? null : module.styleAt(wX + 8, wY, wZ + 5)));
                store.set("highlight.through_walls", OptionValue.ofBoolean(true));
                store.flush();
            }

                store.set("highlight.blocks", OptionValue.ofList(ListValue.of(ListValue.Mode.BLACKLIST,
                        new ArrayList<String>(Arrays.asList(
                                "minecraft:oak_stairs[facing=east]|g=#FF112233,0,3,40,80")))));
                store.set("highlight.entities", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>())));
                store.set("highlight.range", OptionValue.ofNumber(OptionKind.INT, 4));
                store.set("highlight.connect", OptionValue.ofBoolean(false));
                store.flush();

                if (minecraft.player != null)
                {
                    backX = minecraft.player.getX();
                    backY = minecraft.player.getY();
                    backZ = minecraft.player.getZ();
                    minecraft.player.setPos(wX + 6.5D, wY + 1.0D, wZ + 5.5D);
                }

                break;
            case 207:
            {
                final HighlightModule blacklist = DemoFeatures.highlightForTest();
                final ListTargets.Style globalStyle = ListTargets.Style.of(0xFF999999, true, 2, 15, 70);
                final ListTargets.Style stoneStyle = blacklist == null ? null
                        : blacklist.styleAt(wX + 4, wY, wZ + 5);
                final ListTargets.Style eastStyle = blacklist == null ? null
                        : blacklist.styleAt(wX + 8, wY, wZ + 5);
                final ListTargets.Style westStyle = blacklist == null ? null
                        : blacklist.styleAt(wX + 9, wY, wZ + 5);
                verify(blacklist != null && globalStyle.equals(stoneStyle) && eastStyle == null
                        && globalStyle.equals(westStyle),
                        "v9 黑名单未命中方块走全局样式，被排除条目不在命中样式里 stone=" + stoneStyle
                                + " east=" + eastStyle + " west=" + westStyle + " hits="
                                + (blacklist == null ? -1 : blacklist.hitCount()));

                if (minecraft.player != null)
                {
                    minecraft.player.setPos(backX, backY, backZ);
                }

                store.set("highlight.range", OptionValue.ofNumber(OptionKind.INT, 10));
                store.flush();

                final MinecraftServer server = minecraft.getSingleplayerServer();

                if (server != null)
                {
                    server.executeIfPossible(() -> {
                        final ServerLevel serverLevel = server.overworld();
                        final AABB area = new AABB(wX + 7.5D, wY - 1.0D, wZ + 6.5D,
                                wX + 10.5D, wY + 3.0D, wZ + 8.5D);

                        for (final Entity entity : serverLevel.getEntities((Entity) null, area,
                                candidate -> candidate instanceof ArmorStand))
                        {
                            entity.discard();
                        }

                        final ArmorStand marked = new ArmorStand(serverLevel, wX + 8.5D, wY, wZ + 7.5D);
                        final CompoundTag tag = new CompoundTag();
                        tag.putBoolean("Marker", true);
                        marked.load(tag);
                        marked.setPos(wX + 8.5D, wY, wZ + 7.5D);
                        serverLevel.addFreshEntity(marked);
                        final ArmorStand plain = new ArmorStand(serverLevel, wX + 9.5D, wY, wZ + 7.5D);
                        plain.setPos(wX + 9.5D, wY, wZ + 7.5D);
                        serverLevel.addFreshEntity(plain);
                    });
                }

                store.set("highlight.blocks", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>())));
                store.set("highlight.entities", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>(Arrays.asList(
                                "minecraft:armor_stand{Marker:1}|g=#FF445566,1,1,10,60")))));
                store.set("highlight.line_opacity", OptionValue.ofNumber(OptionKind.INT, 100));
                store.flush();
                break;
            }
            case 220:
            {
                final HighlightModule module = DemoFeatures.highlightForTest();
                verify(module != null && module.entityHitCount() == 1,
                        "v8 实体 NBT 条件只命中 Marker 盔甲架 entities="
                                + (module == null ? -1 : module.entityHitCount()));
                verify(module != null && ListTargets.Style.of(0xFF445566, true, 1, 10, 60, true)
                        .equals(module.entityStyle()),
                        "v9 实体目标通用样式覆盖生效 line="
                                + (module == null || module.entityStyle() == null ? -1 : module.entityStyle().lineOpacity));
                verify(Highlights.INSTANCE.lastRendered() > 0, "v8 实体目标渲染正常");
                shotWorld(minecraft, "v8-world-entity-nbt");
                break;
            }
            case 222:
            {

                store.set("highlight.enabled", OptionValue.ofBoolean(true));
                store.set("highlight.blocks", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>())));
                store.set("highlight.entities", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>())));
                store.set("highlight.through_walls", OptionValue.ofBoolean(false));
                store.set("highlight.connect", OptionValue.ofBoolean(false));
                store.set("highlight.color", OptionValue.ofColor(0xFFFF00FF));
                store.set("highlight.width", OptionValue.ofNumber(OptionKind.INT, 2));
                store.set("highlight.fill_opacity", OptionValue.ofNumber(OptionKind.INT, 100));
                store.set("highlight.line_opacity", OptionValue.ofNumber(OptionKind.INT, 100));
                store.set("highlight.range", OptionValue.ofNumber(OptionKind.INT, 24));
                store.flush();
                final MinecraftServer server = minecraft.getSingleplayerServer();
                final Vec3 eye = minecraft.player.getEyePosition();
                final Vec3 look = minecraft.player.getLookAngle();
                eyeX = eye.x;
                eyeY = eye.y;
                eyeZ = eye.z;

                if (server != null)
                {
                    final double sx = eye.x + look.x * 3.0D;
                    final double sy = eye.y + look.y * 3.0D - 0.65D;
                    final double sz = eye.z + look.z * 3.0D;
                    server.executeIfPossible(() -> {
                        final ServerLevel serverLevel = server.overworld();
                        final net.minecraft.world.entity.animal.Sheep sheep =
                                new net.minecraft.world.entity.animal.Sheep(
                                        net.minecraft.world.entity.EntityType.SHEEP, serverLevel);
                        sheep.setNoAi(true);
                        sheep.setNoGravity(true);
                        sheep.setInvulnerable(true);
                        sheep.addTag("xcore_v12_selftest");
                        sheep.setPos(sx, sy, sz);
                        serverLevel.addFreshEntity(sheep);
                    });
                }

                break;
            }
            case 246:
            {

                entityBaselineScore = centerPatchMagentaScore(minecraft);
                entityBaselineSpread = centerPatchColorSpread(minecraft);
                System.out.println("[SELFTEST-WORLD] entity baseline score=" + entityBaselineScore
                        + " spread=" + entityBaselineSpread);
                store.set("highlight.entities", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>(java.util.Collections.singletonList("minecraft:sheep")))));
                store.flush();
                break;
            }
            case 274:
            {
                final HighlightModule module = DemoFeatures.highlightForTest();
                verify(module != null && module.entityHitCount() > 0,
                        "v12 实体高亮扫描命中 sheep entities=" + (module == null ? -1 : module.entityHitCount()));
                verify(Highlights.INSTANCE.lastVisibleSpecs() > 0,
                        "v12 关闭穿透时实体高亮仍走受遮挡组 specs=" + Highlights.INSTANCE.lastVisibleSpecs());
                verify(!Highlights.INSTANCE.depthSamplingActive(),
                        "v17 高亮使用真实场景深度批次，不再使用实体前深度快照着色器");
                if (Highlights.gpuPipelineSupported())
                {
                    verify(Highlights.INSTANCE.gpuBufferActive() && Highlights.INSTANCE.lastGpuBoxes() > 0,
                            "v15 高亮走常驻 GPU 缓冲 boxes=" + Highlights.INSTANCE.lastGpuBoxes()
                                    + " active=" + Highlights.INSTANCE.gpuBufferActive());
                }
                else
                {
                    System.out.println("[SELFTEST] N/A v15 高亮常驻 GPU 缓冲（v17 已移除，统一走标准批次）");
                }
                shotWorld(minecraft, "v12-world-entity-visible");
                final double enabledScore = centerPatchMagentaScore(minecraft);
                final double entityCoverage = centerPatchMagentaFraction(minecraft);
                System.out.println("[SELFTEST-WORLD] entity enabled score=" + enabledScore
                        + " baseline=" + entityBaselineScore + " coverage=" + entityCoverage);
                verify(enabledScore - entityBaselineScore > 60.0D,
                        "v12 关闭穿透时实体高亮覆盖在实体纹理之上 delta=" + (enabledScore - entityBaselineScore));
                verify(entityCoverage > 0.9D,
                        "v13 实体轮廓内逐像素高亮覆盖比例超过 90% coverage=" + entityCoverage);
                entityOpaqueSpread = centerPatchColorSpread(minecraft);

                store.set("highlight.fill_opacity", OptionValue.ofNumber(OptionKind.INT, 25));
                store.flush();
                break;
            }
            case 275:
            {

                minecraft.gameRenderer.render(minecraft.getFrameTime(), System.nanoTime(), true);
                geometryRebuildsBefore = Highlights.INSTANCE.geometryRebuilds();
                geometryCacheHitsBefore = Highlights.INSTANCE.geometryCacheHits();

                final List<HighlightSpec> cullCases = new ArrayList<HighlightSpec>();
                cullCases.add(HighlightSpec.box(-0.5D, -0.5D, -0.5D, 0.2F, 0.2F, 0.2F).build());
                cullCases.add(HighlightSpec.box(2.0D, 0.0D, 0.0D, 0.2F, 0.2F, 0.2F).build());
                cullCases.add(HighlightSpec.box(-0.4D, -0.4D, -0.4D, 0.2F, 0.2F, 0.2F).build());
                cullCases.add(HighlightSpec.box(-0.3D, -0.3D, -0.3D, 0.2F, 0.2F, 0.2F).build());
                final int[] frustumStats = Highlights.cullForTest(cullCases, new org.joml.Matrix4f(), Vec3.ZERO,
                        8, 10.0D);
                verify(frustumStats[0] == 3 && frustumStats[1] == 1 && frustumStats[2] == 0
                        && frustumStats[3] == 0,
                        "v15 视锥剔除：视锥外规格被跳过 kept=" + frustumStats[0] + " frustum=" + frustumStats[1]);
                final int[] budgetStats = Highlights.cullForTest(cullCases, new org.joml.Matrix4f(), Vec3.ZERO,
                        2, 10.0D);
                verify(budgetStats[0] == 2 && budgetStats[3] == 1,
                        "v15 绘制预算：超出预算保留最近规格 kept=" + budgetStats[0]
                                + " dropped=" + budgetStats[3]);
                final int[] distanceStats = Highlights.cullForTest(cullCases, new org.joml.Matrix4f(), Vec3.ZERO,
                        8, 0.1D);
                verify(distanceStats[0] == 0 && distanceStats[2] == 3,
                        "v15 距离剔除：超过阈值的规格被跳过 distance=" + distanceStats[2]);
                break;
            }
            case 276:
            {
                shotWorld(minecraft, "v14-world-entity-fill25");
                if (Highlights.gpuPipelineSupported())
                {
                    verify(Highlights.INSTANCE.geometryRebuilds() == geometryRebuildsBefore
                            && Highlights.INSTANCE.geometryCacheHits() > geometryCacheHitsBefore,
                            "v15 规格未变时复用静态几何缓存 hits=" + Highlights.INSTANCE.geometryCacheHits()
                                    + " rebuilds=" + Highlights.INSTANCE.geometryRebuilds());
                }
                else
                {
                    System.out.println("[SELFTEST] N/A v15 静态几何缓存（v17 已移除，统一走标准批次）");
                }
                final double translucentSpread = centerPatchColorSpread(minecraft);
                System.out.println("[SELFTEST-WORLD] entity spread baseline=" + entityBaselineSpread
                        + " opaque=" + entityOpaqueSpread + " fill25=" + translucentSpread);
                verify(translucentSpread > entityOpaqueSpread * 2.0D,
                        "v14 面透明时实体纹理仍透出 translucent=" + translucentSpread
                                + " opaque=" + entityOpaqueSpread);
                store.set("highlight.enabled", OptionValue.ofBoolean(false));
                store.flush();
                final MinecraftServer server = minecraft.getSingleplayerServer();

                if (server != null)
                {
                    server.executeIfPossible(() -> {
                        final ServerLevel serverLevel = server.overworld();

                        for (final Entity entity : serverLevel.getEntities((Entity) null,
                                new AABB(eyeX, eyeY - 6.0D, eyeZ, eyeX + 0.01D, eyeY + 6.0D, eyeZ + 0.01D)
                                        .inflate(8.0D), candidate -> candidate.getTags().contains("xcore_v12_selftest")))
                        {
                            entity.discard();
                        }

                        final Vec3 look = minecraft.player.getLookAngle();
                        chestTestPos = new BlockPos((int) Math.floor(eyeX + look.x * 3.0D),
                                (int) Math.floor(eyeY + look.y * 3.0D - 0.5D),
                                (int) Math.floor(eyeZ + look.z * 3.0D));
                        serverLevel.setDayTime(6000L);
                        serverLevel.setBlock(chestTestPos, Blocks.TRAPPED_CHEST.defaultBlockState(), 3);
                    });
                }

                break;
            }
            case 282:
            {

                if (chestTestPos != null && minecraft.player != null)
                {
                    final Vec3 eye = minecraft.player.getEyePosition();
                    final double tx = chestTestPos.getX() + 0.5D;
                    final double ty = chestTestPos.getY() + 0.5D - 0.14D;
                    final double tz = chestTestPos.getZ() + 0.5D;
                    final double dx = tx - eye.x;
                    final double dy = ty - eye.y;
                    final double dz = tz - eye.z;
                    final float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                    final float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.max(0.001D, Math.sqrt(dx * dx + dz * dz))));
                    minecraft.player.setYRot(yaw);
                    minecraft.player.setXRot(pitch);
                    minecraft.player.yRotO = yaw;
                    minecraft.player.xRotO = pitch;
                    minecraft.player.setYHeadRot(yaw);
                }
                break;
            }
            case 284:
            {
                final net.minecraft.world.level.block.state.BlockState placed = minecraft.level.getBlockState(chestTestPos);
                verify(placed.is(Blocks.TRAPPED_CHEST), "v15 盒内实体测试方块已放置 " + chestTestPos + " state=" + placed);
                chestBaselineWarm = centerPatchWarmFraction(minecraft);
                chestBaselineScore = centerPatchMagentaScore(minecraft);
                shotWorld(minecraft, "v15-world-chest-baseline");
                System.out.println("[SELFTEST-WORLD] chest baseline warm=" + chestBaselineWarm
                        + " score=" + chestBaselineScore);
                store.set("highlight.enabled", OptionValue.ofBoolean(true));
                store.set("highlight.blocks", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>(java.util.Collections.singletonList("minecraft:trapped_chest")))));
                store.set("highlight.entities", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                        new ArrayList<String>())));
                store.set("highlight.through_walls", OptionValue.ofBoolean(false));
                store.set("highlight.connect", OptionValue.ofBoolean(false));
                store.set("highlight.color", OptionValue.ofColor(0xFFFF00FF));
                store.set("highlight.fill_opacity", OptionValue.ofNumber(OptionKind.INT, 25));
                store.set("highlight.line_opacity", OptionValue.ofNumber(OptionKind.INT, 100));
                store.set("highlight.range", OptionValue.ofNumber(OptionKind.INT, 24));
                store.flush();
                break;
            }
            case 292:
            {
                final HighlightModule module = DemoFeatures.highlightForTest();
                verify(module != null && module.hitCount() == 1,
                        "v15 半透明盒只命中盒内方块实体 hits=" + (module == null ? -1 : module.hitCount()));
                verify(Highlights.INSTANCE.lastVisibleSpecs() > 0,
                        "v15 半透明盒内实体走受遮挡组 specs=" + Highlights.INSTANCE.lastVisibleSpecs());
                shotWorld(minecraft, "v15-world-chest-fill25");
                final double warm = centerPatchWarmFraction(minecraft);
                final double overlayScore = centerPatchMagentaScore(minecraft);
                System.out.println("[SELFTEST-WORLD] chest fill25 warm=" + warm + " baseline=" + chestBaselineWarm
                        + " score=" + overlayScore + " baseScore=" + chestBaselineScore);
                verify(warm > Math.max(0.2D, chestBaselineWarm * 0.45D),
                        "v15 半透明高亮盒内的方块实体仍可见 warm=" + warm + " baseline=" + chestBaselineWarm);
                verify(overlayScore - chestBaselineScore > 40.0D,
                        "v16 半透明盒子覆盖在盒内实体之上（品红分数上升） delta="
                                + (overlayScore - chestBaselineScore));
                final MinecraftServer server = minecraft.getSingleplayerServer();

                if (server != null && chestTestPos != null)
                {
                    final BlockPos removePos = chestTestPos;
                    server.executeIfPossible(() -> server.overworld().setBlock(removePos, Blocks.AIR.defaultBlockState(), 3));
                }

                break;
            }
            case 300:
            {
                for (final String id : new String[]{"highlight.enabled", "highlight.blocks", "highlight.entities",
                        "highlight.through_walls", "highlight.fill_opacity",
                        "highlight.line_opacity", "highlight.width", "highlight.range", "highlight.connect"})
                {
                    store.reset(id);
                }

                store.flush();
                LOG.info("selftest", "world", "WORLD SELFTEST DONE");
                LOG.flush();
                System.out.println("[SELFTEST-WORLD] DONE");
                worldFinished = true;
                break;
            }
            default:
                break;
        }
    }

    private static void setOcclusionWall(Minecraft minecraft, boolean present)
    {
        final MinecraftServer server = minecraft.getSingleplayerServer();

        if (server == null)
        {
            System.out.println("[SELFTEST-WORLD] occlusion wall skipped: no integrated server");
            return;
        }

        server.executeIfPossible(() ->
        {
            final ServerLevel level = server.overworld();

            if (present)
            {
                if (wallBackup.isEmpty())
                {
                    for (int dz = 1; dz <= 13; dz++)
                    {
                        for (int dy = 0; dy <= 4; dy++)
                        {
                            final BlockPos pos = new BlockPos(wX + 2, wY + dy, wZ + dz);
                            wallBackup.put(pos, level.getBlockState(pos));
                        }
                    }
                }

                for (final BlockPos pos : wallBackup.keySet())
                {
                    level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 3);
                }
            }
            else
            {
                for (final Map.Entry<BlockPos, BlockState> entry : wallBackup.entrySet())
                {
                    level.setBlock(entry.getKey(), entry.getValue(), 3);
                }

                wallBackup.clear();
            }
        });
    }

    private static double centerPatchMagentaFraction(Minecraft minecraft)
    {
        NativeImage image = null;

        try
        {
            image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget());
            final int width = image.getWidth();
            final int height = image.getHeight();
            final int cx = width / 2;
            final int cy = height / 2 - Math.max(8, height / 30);
            int magenta = 0;
            int count = 0;

            for (int y = cy - 10; y <= cy + 10; y++)
            {
                for (int x = cx - 10; x <= cx + 10; x++)
                {
                    if (x < 0 || y < 0 || x >= width || y >= height)
                    {
                        continue;
                    }

                    final int red = image.getRedOrLuminance(x, y) & 0xFF;
                    final int green = image.getGreenOrLuminance(x, y) & 0xFF;
                    final int blue = image.getBlueOrLuminance(x, y) & 0xFF;

                    if (red > 90 && blue > 80 && red > green * 1.6D && blue > green * 1.6D)
                    {
                        magenta++;
                    }

                    count++;
                }
            }

            return count == 0 ? 0.0D : (double) magenta / (double) count;
        }
        catch (Throwable error)
        {
            System.out.println("[SELFTEST-WORLD] patch-fraction FAILED " + error);
            return 0.0D;
        }
        finally
        {
            if (image != null)
            {
                image.close();
            }
        }
    }

    private static double centerPatchWarmFraction(Minecraft minecraft)
    {
        NativeImage image = null;

        try
        {
            image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget());
            final int width = image.getWidth();
            final int height = image.getHeight();
            final int cx = width / 2;
            final int cy = height / 2 - Math.max(8, height / 30);
            int warm = 0;
            int count = 0;

            for (int y = cy - 10; y <= cy + 10; y++)
            {
                for (int x = cx - 10; x <= cx + 10; x++)
                {
                    if (x < 0 || y < 0 || x >= width || y >= height)
                    {
                        continue;
                    }

                    final int red = image.getRedOrLuminance(x, y) & 0xFF;
                    final int green = image.getGreenOrLuminance(x, y) & 0xFF;
                    final int blue = image.getBlueOrLuminance(x, y) & 0xFF;

                    if (red > blue + 6 && red >= green)
                    {
                        warm++;
                    }

                    count++;
                }
            }

            return count == 0 ? 0.0D : (double) warm / (double) count;
        }
        catch (Throwable error)
        {
            System.out.println("[SELFTEST-WORLD] patch-warm FAILED " + error);
            return 0.0D;
        }
        finally
        {
            if (image != null)
            {
                image.close();
            }
        }
    }

    private static double centerPatchColorSpread(Minecraft minecraft)
    {
        NativeImage image = null;

        try
        {
            image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget());
            final int width = image.getWidth();
            final int height = image.getHeight();
            final int cx = width / 2;
            final int cy = height / 2 - Math.max(8, height / 30);
            int sumR = 0;
            int sumG = 0;
            int sumB = 0;
            int count = 0;

            for (int y = cy - 10; y <= cy + 10; y++)
            {
                for (int x = cx - 10; x <= cx + 10; x++)
                {
                    if (x < 0 || y < 0 || x >= width || y >= height)
                    {
                        continue;
                    }

                    sumR += image.getRedOrLuminance(x, y) & 0xFF;
                    sumG += image.getGreenOrLuminance(x, y) & 0xFF;
                    sumB += image.getBlueOrLuminance(x, y) & 0xFF;
                    count++;
                }
            }

            if (count == 0)
            {
                return 0.0D;
            }

            final double meanR = (double) sumR / count;
            final double meanG = (double) sumG / count;
            final double meanB = (double) sumB / count;
            double deviation = 0.0D;

            for (int y = cy - 10; y <= cy + 10; y++)
            {
                for (int x = cx - 10; x <= cx + 10; x++)
                {
                    if (x < 0 || y < 0 || x >= width || y >= height)
                    {
                        continue;
                    }

                    deviation += Math.abs((image.getRedOrLuminance(x, y) & 0xFF) - meanR)
                            + Math.abs((image.getGreenOrLuminance(x, y) & 0xFF) - meanG)
                            + Math.abs((image.getBlueOrLuminance(x, y) & 0xFF) - meanB);
                }
            }

            return deviation / (count * 3.0D);
        }
        catch (Throwable error)
        {
            System.out.println("[SELFTEST-WORLD] patch-spread FAILED " + error);
            return 0.0D;
        }
        finally
        {
            if (image != null)
            {
                image.close();
            }
        }
    }

    private static double centerPatchMagentaScore(Minecraft minecraft)
    {
        NativeImage image = null;

        try
        {
            image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget());
            final int width = image.getWidth();
            final int height = image.getHeight();
            final int cx = width / 2;
            final int cy = height / 2 - Math.max(8, height / 30);
            int sum = 0;
            int count = 0;

            for (int y = cy - 30; y <= cy + 30; y++)
            {
                for (int x = cx - 30; x <= cx + 30; x++)
                {
                    if (x < 0 || y < 0 || x >= width || y >= height)
                    {
                        continue;
                    }

                    final int red = image.getRedOrLuminance(x, y) & 0xFF;
                    final int green = image.getGreenOrLuminance(x, y) & 0xFF;
                    final int blue = image.getBlueOrLuminance(x, y) & 0xFF;
                    sum += red + blue - 2 * green;
                    count++;
                }
            }

            return count == 0 ? 0.0D : (double) sum / (double) count;
        }
        catch (Throwable error)
        {
            System.out.println("[SELFTEST-WORLD] patch-score FAILED " + error);
            return 0.0D;
        }
        finally
        {
            if (image != null)
            {
                image.close();
            }
        }
    }

    private static int countMagentaPixels(Minecraft minecraft)
    {
        NativeImage image = null;

        try
        {
            image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget());
            final int width = image.getWidth();
            final int height = image.getHeight();
            int count = 0;

            for (int y = height / 10; y < height * 9 / 10; y++)
            {
                for (int x = width / 10; x < width * 9 / 10; x++)
                {
                    final int red = image.getRedOrLuminance(x, y) & 0xFF;
                    final int green = image.getGreenOrLuminance(x, y) & 0xFF;
                    final int blue = image.getBlueOrLuminance(x, y) & 0xFF;

                    if (red > 90 && blue > 80 && red > green * 1.6D && blue > green * 1.6D)
                    {
                        count++;
                    }
                }
            }

            return count;
        }
        catch (Throwable error)
        {
            System.out.println("[SELFTEST-WORLD] pixel-count FAILED " + error);
            return -1;
        }
        finally
        {
            if (image != null)
            {
                image.close();
            }
        }
    }

    private static void worldSetup(Minecraft minecraft)
    {
        final Level level = minecraft.level;
        final BlockPos base = minecraft.player.blockPosition();
        BlockPos groundPos = base.below();

        for (int dy = 1; dy <= 12; dy++)
        {
            final BlockState state = level.getBlockState(base.below(dy));

            if (!state.isAir())
            {
                groundPos = base.below(dy);
                break;
            }
        }

        final int y = groundPos.getY() + 1;
        wX = base.getX();
        wY = y;
        wZ = base.getZ();

        level.setBlock(new BlockPos(wX + 4, y, wZ + 5), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(wX + 5, y, wZ + 5), Blocks.STONE.defaultBlockState(), 3);

        level.setBlock(new BlockPos(wX + 4, y, wZ + 7), Blocks.RED_BED.defaultBlockState()
                .setValue(BlockStateProperties.BED_PART, BedPart.FOOT)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST), 3);
        level.setBlock(new BlockPos(wX + 3, y, wZ + 7), Blocks.RED_BED.defaultBlockState()
                .setValue(BlockStateProperties.BED_PART, BedPart.HEAD)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST), 3);

        level.setBlock(new BlockPos(wX + 6, y, wZ + 5), Blocks.CHEST.defaultBlockState()
                .setValue(BlockStateProperties.CHEST_TYPE, ChestType.LEFT)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), 3);
        level.setBlock(new BlockPos(wX + 7, y, wZ + 5), Blocks.CHEST.defaultBlockState()
                .setValue(BlockStateProperties.CHEST_TYPE, ChestType.RIGHT)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), 3);

        level.setBlock(new BlockPos(wX + 4, y, wZ + 8), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockStateProperties.DOOR_HINGE, DoorHingeSide.LEFT)
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER), 3);
        level.setBlock(new BlockPos(wX + 4, y + 1, wZ + 8), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockStateProperties.DOOR_HINGE, DoorHingeSide.LEFT)
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), 3);

        level.setBlock(new BlockPos(wX + 6, y, wZ + 8), Blocks.TALL_GRASS.defaultBlockState()
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER), 3);
        level.setBlock(new BlockPos(wX + 6, y + 1, wZ + 8), Blocks.TALL_GRASS.defaultBlockState()
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), 3);

        level.setBlock(new BlockPos(wX + 4, y, wZ + 9), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(wX + 5, y, wZ + 9), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(wX + 4, y + 1, wZ + 9), Blocks.STONE.defaultBlockState(), 3);

        final List<String> blocks = new ArrayList<String>();
        blocks.add(BuiltInRegistries.BLOCK.getKey(Blocks.STONE).toString());
        blocks.add(BuiltInRegistries.BLOCK.getKey(Blocks.RED_BED).toString());
        blocks.add(BuiltInRegistries.BLOCK.getKey(Blocks.CHEST).toString());
        blocks.add(BuiltInRegistries.BLOCK.getKey(Blocks.OAK_DOOR).toString());
        blocks.add(BuiltInRegistries.BLOCK.getKey(Blocks.TALL_GRASS).toString());

        worldEntities.clear();

        try
        {
            final List<Entity> entities = level.getEntities((Entity) null, new AABB(base).inflate(24.0D),
                    entity -> entity != null && entity.isAlive() && !(entity instanceof Player));

            for (final Entity entity : entities)
            {
                final ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());

                if (id != null && !worldEntities.contains(id.toString()))
                {
                    worldEntities.add(id.toString());
                }
            }
        }
        catch (Throwable ignored)
        {

        }

        final ConfigStore store = DemoConfig.store();
        store.set("highlight.blocks", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST, blocks)));
        store.set("highlight.entities", OptionValue.ofList(ListValue.of(ListValue.Mode.WHITELIST,
                new ArrayList<String>())));
        store.set("highlight.enabled", OptionValue.ofBoolean(true));
        store.set("highlight.range", OptionValue.ofNumber(OptionKind.INT, 10));
        store.set("highlight.through_walls", OptionValue.ofBoolean(true));
        store.set("highlight.fill_opacity", OptionValue.ofNumber(OptionKind.INT, 35));
        store.set("highlight.width", OptionValue.ofNumber(OptionKind.INT, 2));
        store.set("highlight.test", OptionValue.ofBoolean(false));
        store.set("highlight.connect", OptionValue.ofBoolean(true));
        store.flush();

        final double targetX = wX + 5.5D;
        final double targetZ = wZ + 7.0D;
        final double dx = targetX - minecraft.player.getX();
        final double dz = targetZ - minecraft.player.getZ();
        final double dy = (y + 0.5D) - (minecraft.player.getY() + 1.62D);
        final float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        final float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.max(0.001D, Math.sqrt(dx * dx + dz * dz))));
        minecraft.player.setYRot(yaw);
        minecraft.player.setXRot(pitch);
        minecraft.player.yRotO = yaw;
        minecraft.player.xRotO = pitch;
        minecraft.player.setYHeadRot(yaw);

        System.out.println("[SELFTEST-WORLD] graphics=" + minecraft.options.graphicsMode().get()
                + " fov=" + minecraft.options.fov().get());
        System.out.println("[SELFTEST-WORLD] ground=" + groundPos + " placedAt=(" + wX + "," + y + "," + wZ + ")"
                + " blocks=" + blocks + " entities=" + worldEntities + " pos=" + base
                + " dim=" + level.dimension().location()
                + " structures=" + ListCatalog.entries(ListKind.STRUCTURE).size());
    }

    private static void checkLayout(ConfigScreenBase screen)
    {
        int rows = 0;
        int lastBottom = Integer.MIN_VALUE;
        int overlap = 0;

        for (final ConfigScreenBase.Row row : screen.rows)
        {
            rows++;

            if (row.h < 0 || row.h > 0 && row.y < lastBottom)
            {
                overlap++;
            }

            lastBottom = row.y + row.h;
        }

        verify(rows > 10, "行数>10 rows=" + rows);
        verify(overlap == 0, "行不重叠 overlap=" + overlap);
        verify(screen.optionCount == expectedOptions(screen), "每个可见项都有行 count=" + screen.optionCount);
    }

    private static int expectedOptions(ConfigScreenBase screen)
    {
        int count = 0;

        for (final ConfigGroup group : screen.schema.groups())
        {
            if (screen.selectedGroup != null)
            {
                if (screen.selectedGroup.startsWith("#"))
                {
                    if (!screen.selectedGroup.substring(1).equals(group.categoryId()))
                    {
                        continue;
                    }
                }
                else if (!screen.selectedGroup.equals(group.id()))
                {
                    continue;
                }
            }

            if (group.debugOnly() && !screen.showDebug)
            {
                continue;
            }

            if (screen.selectedGroup == null && screen.categoryCollapsedForTest(group.categoryId()))
            {
                continue;
            }

            if ((group.feature() || group.section()) && screen.collapsed.contains(group.id()))
            {
                continue;
            }

            for (final OptionSpec spec : screen.visibleOptions(group.id()))
            {
                if (!screen.isFeatureControl(group, spec.id()))
                {
                    count++;
                }
            }
        }

        return count;
    }

    private static void shotWorld(Minecraft minecraft, String name)
    {
        shotCurrentFrame(minecraft, name);
    }

    private static void shotCurrentFrame(Minecraft minecraft, String name)
    {
        try
        {
            Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.getMainRenderTarget(),
                    component -> { });
            System.out.println("[SELFTEST] current-frame " + name);
        }
        catch (Throwable error)
        {
            System.out.println("[SELFTEST] current-frame FAILED " + name + " " + error);
        }
    }

    private static void shot(Minecraft minecraft, String name)
    {
        try
        {

            minecraft.gameRenderer.render(minecraft.getFrameTime(), System.nanoTime(), true);
            Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.getMainRenderTarget(),
                    component -> { });
            LOG.info("selftest", "shot", "screenshot {0}", name);
            System.out.println("[SELFTEST] shot " + name);
        }
        catch (Throwable error)
        {
            LOG.warn("selftest", "shot", "截图失败 {0}", String.valueOf(error));
            System.out.println("[SELFTEST] shot FAILED " + name + " " + error);
            error.printStackTrace();
        }
    }

    private static void pauseForTest(int caseNumber, int ticks)
    {
        if (waitTicks < ticks)
        {
            waitTicks++;
            tick = caseNumber - 1;
            return;
        }

        waitTicks = 0;
    }

    private static void verifyCaptureStateMachine()
    {
        final KeyChordCapture capture = new KeyChordCapture();
        final Set<Integer> held = new HashSet<Integer>();
        held.add(Integer.valueOf(340));
        capture.ignoreHeld(held);
        verify(!capture.press(340), "键位捕获忽略进入前已按住的键");
        verify(!capture.release(340), "进入前已按住的键松开不结束捕获");
        verify(capture.press(65), "捕获记录新按下的键");
        verify(capture.press(-101), "捕获记录鼠标键");
        verify(!capture.press(65), "捕获忽略重复按下");
        final int[] chord = capture.candidate();
        verify(chord.length == 2 && chord[0] == 65 && chord[1] == -101, "组合键按按下顺序记录");
        verify(capture.release(65), "已记录输入松开立即结束捕获");
        verify(capture.isFinished(), "捕获结束后状态为已结束");
        verify(!capture.press(66) && !capture.release(-101), "捕获结束后不再记录输入");
        capture.clear();
        capture.press(341);
        capture.press(65);
        verify(capture.release(341), "先按下的键松开同样结束当前捕获");
        capture.clear();
        verify(!capture.press(0) && !capture.press(-1), "未知键码不进入捕获");
        verify(!capture.release(999), "未记录输入松开不影响捕获");
    }

    private static void verify(boolean ok, String name)
    {
        System.out.println("[SELFTEST] " + (ok ? "OK " : "FAIL ") + name);

        if (ok)
        {
            LOG.info("selftest", "check", "OK {0}", name);
        }
        else
        {
            LOG.warn("selftest", "check", "FAIL {0}", name);
        }
    }
}
