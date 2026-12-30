package com.xiuming.xcore.client;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import com.xiuming.xcore.XCore;
import com.xiuming.xcore.config.ConfigGroup;
import com.xiuming.xcore.config.ConfigSchema;
import com.xiuming.xcore.config.ConfigScreens;
import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.JsonConfigStore;
import com.xiuming.xcore.config.ListKind;
import com.xiuming.xcore.config.ListValue;
import com.xiuming.xcore.config.OptionKind;
import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;

import net.minecraft.client.Minecraft;

public final class ConfigUiDevHarness
{
    private static final String TAG = "[SELFTEST-UI]";

    private static int phase;
    private static int waitTicks;
    private static int totalTicks;
    private static int failures;
    private static boolean done;
    private static boolean originalKeyboard;
    private static boolean originalUiSounds;
    private static boolean settingsReady;
    private static Path uiFile;
    private static Path storeFile;
    private static ConfigScreenBase screen;
    private static JsonConfigStore uiStore;
    private static JsonConfigStore store;
    private static JsonConfigStore reloaded;
    private static JsonConfigStore captureStore;
    private static Path captureFile;

    private ConfigUiDevHarness()
    {
    }

    public static void tick(Minecraft minecraft)
    {
        if (minecraft == null || done || !Boolean.getBoolean("xcore.selftest.ui"))
        {
            return;
        }

        if (Boolean.getBoolean("xcore.selftest") || Boolean.getBoolean("xcore.selftest.menu")
                || Boolean.getBoolean("xcore.selftest.world"))
        {
            System.out.println(TAG + " skipped: another selftest is active");
            done = true;
            return;
        }

        totalTicks++;

        if (totalTicks > 1200)
        {
            fail("超时，phase=" + phase);
            finish(minecraft);
            return;
        }

        if (waitTicks > 0)
        {
            waitTicks--;
            return;
        }

        try
        {
            switch (phase)
            {
                case 0:
                    phaseZero(minecraft);
                    break;
                case 1:
                    phaseKeyboard(minecraft);
                    break;
                case 2:
                    phaseDrag(minecraft);
                    break;
                case 3:
                    phaseClose(minecraft);
                    break;
                case 4:
                    verify(minecraft.screen != screen, "关闭淡出结束后界面已关闭");
                    openCaptureTests(minecraft);
                    phase = 5;
                    waitTicks = 2;
                    break;
                case 5:
                    runCaptureTests(minecraft);
                    phase = 6;
                    waitTicks = 2;
                    break;
                case 6:
                    finish(minecraft);
                    break;
                default:
                    finish(minecraft);
                    break;
            }
        }
        catch (Throwable error)
        {
            fail("异常: " + error);
            finish(minecraft);
        }
    }

    private static void phaseZero(Minecraft minecraft) throws Exception
    {
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null
                || minecraft.getOverlay() != null || totalTicks < 20)
        {
            return;
        }

        if (!ConfigUiSettings.initialized())
        {
            fail("ConfigUiSettings 未初始化，无法自检");
            finish(minecraft);
            return;
        }

        settingsReady = true;
        originalKeyboard = ConfigUiSettings.keyboardNavigation();
        originalUiSounds = ConfigUiSettings.uiSounds();
        ConfigUiSettings.setUiSounds(true);

        final Path dir = minecraft.gameDirectory.toPath().resolve("config").resolve("xcore");
        uiFile = dir.resolve("selftest-ui.json");
        storeFile = dir.resolve("selftest-store.json");
        Files.deleteIfExists(uiFile);
        Files.deleteIfExists(storeFile);

        final ConfigSchema uiSchema = ConfigSchema.of("xcore_ui_selftest")
                .group(ConfigGroup.section("selftest", "xcore.selftest.group", 0)
                        .category("selftest", "xcore.selftest.category"))
                .option(OptionSpec.bool("ui.sounds", true).group("general")
                        .label("xcore.opt.ui.sounds.label").comment("xcore.opt.ui.sounds.comment.0").build())
                .option(OptionSpec.bool("ui.keyboard", false).group("general")
                        .label("xcore.opt.ui.keyboard.label").comment("xcore.opt.ui.keyboard.comment.0").build())
                .option(OptionSpec.bool("selftest.toggle", false).group("selftest")
                        .label("xcore.selftest.toggle").comment("xcore.selftest.toggle.comment").build())
                .option(OptionSpec.intRange("selftest.number", 5, 0, 10).group("selftest")
                        .label("xcore.selftest.number").comment("xcore.selftest.number.comment").build())
                .option(OptionSpec.enumOf("selftest.mode", 0, "a", "b", "c").group("selftest")
                        .label("xcore.selftest.mode").comment("xcore.selftest.mode.comment").build())
                .build();

        final ConfigSchema storeSchema = ConfigSchema.of("xcore_store_selftest")
                .group(ConfigGroup.of("basic", "xcore.selftest.basic", 0))
                .option(OptionSpec.bool("store.bool", false).group("basic")
                        .label("xcore.selftest.store.bool").comment("xcore.selftest.store.bool.comment").build())
                .option(OptionSpec.intRange("store.number", 5, 0, 10).group("basic")
                        .label("xcore.selftest.store.number").comment("xcore.selftest.store.number.comment").build())
                .option(OptionSpec.list("store.list", ListKind.BLOCK, ListValue.empty()).group("basic")
                        .label("xcore.selftest.store.list").comment("xcore.selftest.store.list.comment").build())
                .build();

        uiStore = new JsonConfigStore(uiSchema, uiFile).load();
        store = new JsonConfigStore(storeSchema, storeFile).load();
        runRegistryListTests();

        if (!XCore.configUi().available())
        {
            fail("ConfigUi 不可用");
            finish(minecraft);
            return;
        }

        UiSounds.resetCountsForTest();
        XCore.configUi().open(uiStore, "xcore.selftest.title");
        phase = 1;
        waitTicks = 2;
    }

    private static void phaseKeyboard(Minecraft minecraft)
    {
        if (!(minecraft.screen instanceof ConfigScreenBase))
        {
            fail("配置界面未打开");
            finish(minecraft);
            return;
        }

        screen = (ConfigScreenBase) minecraft.screen;
        screen.stepFadeForTest(1.0F);
        verify(screen.fadeAlphaForTest() <= 0.001F, "打开淡入可完成");
        verify(UiSounds.countForTest("open") == 1, "打开界面触发一次开场音效");
        verify(screen.resetX() == screen.controlRight() + 8
                && screen.resetX() + screen.actionW() <= screen.listRight() + 1
                && screen.labelColumnWForTest() >= 48
                && screen.controlColumnWForTest() >= 60,
                "设计稿：重置图标紧邻控件列并贴详情右内边距，标签列与控件列有效");
        verify(screen.labelColumnWForTest() + screen.controlColumnWForTest() + 8 + screen.actionW()
                <= screen.listRight() - screen.listLeft() + 1,
                "设计稿：标签列、控件列与操作按钮总宽不超出内容区");

        runStoreTests();

        final List<String> categories = screen.categoryKeysForTest();
        verify(categories.equals(Arrays.asList(null, "#general", "#selftest")), "侧栏分类顺序=" + categories);
        screen.focusCategoryForTest("#general");
        final List<String> generalTargets = screen.keyboardTargetsForTest();
        verify(generalTargets.equals(Arrays.asList("o:ui.open_config", "o:display.title")),
                "通用分类包含打开配置界面与标题=" + generalTargets);

        screen.focusGroupForTest("selftest");

        if (screen.collapsed.contains("selftest"))
        {
            screen.collapsed.remove("selftest");
            screen.rebuild();
        }

        final List<String> targets = screen.keyboardTargetsForTest();
        verify(targets.equals(Arrays.asList("g:selftest", "o:selftest.toggle", "o:selftest.number",
                "o:selftest.mode")), "键盘目标顺序=" + targets);

        ConfigUiSettings.setKeyboardNavigation(false);
        verify(!screen.keyboardNavigationEnabledForTest(), "键盘操作关闭时界面不启用");
        screen.handleKey(258, false);
        verify(screen.keyboardFocusForTest() == null, "键盘操作关闭时 Tab 不聚焦");

        uiStore.set("ui.keyboard", OptionValue.ofBoolean(true));
        uiStore.flush();
        verify(ConfigUiSettings.keyboardNavigation(), "配置项开启键盘操作");
        verify(screen.keyboardNavigationEnabledForTest(), "界面随配置启用键盘操作");
        verify(screen.keyboardFocusForTest() == null, "切换键盘操作时清空焦点");

        UiSounds.resetCountsForTest();
        screen.handleKey(258, false);
        verify("g:selftest".equals(screen.keyboardFocusForTest()), "Tab 聚焦分组标题");
        screen.handleKey(258, false);
        verify("o:selftest.toggle".equals(screen.keyboardFocusForTest()), "Tab 聚焦布尔项");
        screen.handleKey(257, false);
        verify(uiStore.get("selftest.toggle").asBoolean(), "Enter 切换布尔项");
        screen.handleKey(258, false);
        verify("o:selftest.number".equals(screen.keyboardFocusForTest()), "Tab 聚焦数值项");
        screen.handleKey(262, false);
        verify(uiStore.get("selftest.number").asInt() == 6, "Right 增加数值=" + uiStore.get("selftest.number").asInt());
        screen.handleKey(263, false);
        verify(uiStore.get("selftest.number").asInt() == 5, "Left 减少数值=" + uiStore.get("selftest.number").asInt());
        screen.handleKey(258, true);
        verify("o:selftest.toggle".equals(screen.keyboardFocusForTest()), "Shift+Tab 反向移动");
        screen.handleKey(258, false);
        screen.handleKey(258, false);
        verify("o:selftest.mode".equals(screen.keyboardFocusForTest()), "Tab 可到末尾选项");
        screen.handleKey(269, false);
        verify("o:selftest.mode".equals(screen.keyboardFocusForTest()), "End 停在最后一项");
        screen.handleKey(268, false);
        verify("g:selftest".equals(screen.keyboardFocusForTest()), "Home 回到第一项");
        screen.handleKey(257, false);
        verify(screen.collapsed.contains("selftest"), "Enter 折叠分组");
        screen.handleKey(257, false);
        verify(!screen.collapsed.contains("selftest"), "Enter 展开分组");
        verify(UiSounds.countForTest("hover") > 0, "键盘移动触发悬停音效");
        verify(UiSounds.countForTest("click") > 0, "键盘操作触发点击音效");

        uiStore.set("ui.sounds", OptionValue.ofBoolean(false));
        verify(!ConfigUiSettings.uiSounds(), "配置项关闭界面音效");
        UiSounds.resetCountsForTest();
        screen.handleKey(258, false);
        screen.handleKey(257, false);
        verify(UiSounds.countForTest("hover") == 0, "关闭音效后键盘移动静音");
        verify(UiSounds.countForTest("click") == 0, "关闭音效后键盘操作静音");
        uiStore.set("ui.sounds", OptionValue.ofBoolean(true));
        verify(ConfigUiSettings.uiSounds(), "配置项重新开启界面音效");

        final double scale = screen.uiScaleForTest();
        screen.handleClickForTest(2.0 * scale, 2.0 * scale, 0);
        verify(screen.keyboardFocusForTest() == null, "鼠标按下清除键盘焦点");

        uiStore.set("ui.keyboard", OptionValue.ofBoolean(false));
        uiStore.flush();
        verify(!ConfigUiSettings.keyboardNavigation(), "配置项关闭键盘操作");
        verify(!screen.keyboardNavigationEnabledForTest(), "界面随配置关闭键盘操作");
        verify(screen.keyboardFocusForTest() == null, "关闭键盘操作时清空焦点");
        screen.handleKey(258, false);
        verify(screen.keyboardFocusForTest() == null, "关闭键盘操作后 Tab 不聚焦");

        uiStore.reset("selftest.toggle");
        uiStore.reset("selftest.number");
        uiStore.reset("selftest.mode");
        uiStore.flush();
        screen.focusGroupForTest("selftest");
        if (screen.collapsed.contains("selftest"))
        {
            screen.collapsed.remove("selftest");
            screen.rebuild();
        }

        final int switcherBaseCount = screen.switcherItemCountForTest();
        verify(switcherBaseCount >= 2, "v36 顶栏切换器包含当前与已登记模组 count=" + switcherBaseCount);
        final double switcherScale = screen.uiScaleForTest();
        final int switcherBtnX = screen.switcherXForTest() + screen.switcherWForTest() / 2;
        final int switcherBtnY = screen.switcherButtonYForTest() + 10;
        final JsonConfigStore[] extraStores = new JsonConfigStore[11];

        for (int i = 0; i < extraStores.length; i++)
        {
            extraStores[i] = new JsonConfigStore(ConfigSchema.of("xcore_switcher_extra_" + i).build(),
                    uiFile.getParent().resolve("selftest-switcher-" + i + ".json")).load();
            ConfigScreens.register(extraStores[i]);
        }

        screen.handleClickForTest(switcherBtnX * switcherScale, switcherBtnY * switcherScale, 0);
        verify(screen.switcherOpen, "v36 点击右上角打开切换器");
        verify(screen.switcherMaxScrollForTest() > 0,
                "v36 超过 10 个模组时切换器可滚动 max=" + screen.switcherMaxScrollForTest());
        final int switcherScrollBefore = screen.switcherScrollForTest();
        screen.handleScroll(switcherBtnX * switcherScale,
                (screen.switcherItemYForTest(0) + 9) * switcherScale, 1.0D);
        verify(screen.switcherScrollForTest() != switcherScrollBefore,
                "v36 滚轮滚动切换器列表 before=" + switcherScrollBefore
                        + " after=" + screen.switcherScrollForTest());
        screen.handleKey(256, false);
        verify(!screen.switcherOpen, "v36 Esc 关闭切换器");

        for (final JsonConfigStore extraStore : extraStores)
        {
            ConfigScreens.unregister(extraStore);
        }

        verify(screen.switcherItemCountForTest() == switcherBaseCount,
                "v36 注销后切换器条目恢复 count=" + screen.switcherItemCountForTest());
        screen.handleClickForTest(switcherBtnX * switcherScale, switcherBtnY * switcherScale, 0);
        final String keyboardBefore = screen.keyboardFocusForTest();
        screen.handleKey(258, false);
        verify(screen.switcherOpen && keyboardBefore == null && screen.keyboardFocusForTest() == null,
                "v36 切换器打开时 Tab 不进入键盘焦点序列");
        screen.handleClickForTest(4.0 * switcherScale, 4.0 * switcherScale, 0);
        verify(!screen.switcherOpen, "v36 点击外部关闭切换器");

        screen.handleClickForTest(switcherBtnX * switcherScale, switcherBtnY * switcherScale, 0);
        int storeIndex = -1;

        for (int i = 0; i < screen.switcherItemCountForTest(); i++)
        {
            if ("xcore_store_selftest".equals(screen.switcherItemModIdForTest(i)))
            {
                storeIndex = i;
            }
        }

        verify(storeIndex >= 0, "v36 切换器包含其它模组配置页");
        final int storeRow = Math.max(0, Math.min(storeIndex, screen.switcherVisibleRowsForTest() - 1));
        screen.setSwitcherScrollForTest(Math.max(0, storeIndex - storeRow));
        final int storeItemY = screen.switcherItemYForTest(storeIndex - screen.switcherScrollForTest()) + 9;
        screen.handleClickForTest((screen.switcherXForTest() + screen.switcherWForTest() / 2.0) * switcherScale,
                storeItemY * switcherScale, 0);
        verify(minecraft.screen != screen && minecraft.screen instanceof ConfigScreenBase,
                "v36 选择其它模组后切换配置界面");

        if (minecraft.screen instanceof ConfigScreenBase)
        {
            final ConfigScreenBase targetScreen = (ConfigScreenBase) minecraft.screen;
            verify(targetScreen.store == ConfigScreens.find("xcore_store_selftest").store(),
                    "v36 切换后绑定目标存储");
            screen = targetScreen;
            final double targetScale = targetScreen.uiScaleForTest();
            final double targetBtnX = targetScreen.switcherXForTest() + targetScreen.switcherWForTest() / 2.0;
            final double targetBtnY = targetScreen.switcherButtonYForTest() + 10;
            targetScreen.handleClickForTest(targetBtnX * targetScale, targetBtnY * targetScale, 0);
            int returnIndex = -1;

            for (int i = 0; i < targetScreen.switcherItemCountForTest(); i++)
            {
                if ("xcore_ui_selftest".equals(targetScreen.switcherItemModIdForTest(i)))
                {
                    returnIndex = i;
                }
            }

            verify(returnIndex >= 0, "v36 目标模组切换器包含原模组");
            targetScreen.setSwitcherScrollForTest(0);
            final int returnItemY = targetScreen.switcherItemYForTest(returnIndex) + 9;
            targetScreen.handleClickForTest((targetScreen.switcherXForTest() + targetScreen.switcherWForTest() / 2.0)
                    * targetScale, returnItemY * targetScale, 0);
            verify(minecraft.screen instanceof ConfigScreenBase && minecraft.screen != targetScreen,
                    "v36 可从目标模组切回原模组");

            if (minecraft.screen instanceof ConfigScreenBase)
            {
                screen = (ConfigScreenBase) minecraft.screen;
                screen.stepFadeForTest(1.0F);
            }
        }

        UiSounds.resetCountsForTest();
        phase = 2;
        waitTicks = 2;
    }

    private static void runRegistryListTests()
    {
        final ListKind[] kinds = new ListKind[] {ListKind.MOB_EFFECT, ListKind.POTION, ListKind.ENCHANTMENT,
                ListKind.SOUND_EVENT, ListKind.ATTRIBUTE};

        for (final ListKind kind : kinds)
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
    }

    private static void runStoreTests()
    {
        verify(store.schema().findGroup("xcore_general") != null, "通用分组自动注入");
        final ConfigSchema itemSchema = ConfigSchema.of("xcore_item_selftest").build();
        verify(itemSchema.findGroup("xcore_general") == null, "条目 schema 不注入通用分组");

        verify(store.set("store.bool", OptionValue.ofBoolean(true)), "写入布尔项");
        verify(store.set("store.number", OptionValue.ofInt(7)), "写入数值项");
        verify(store.set("store.list", OptionValue.ofList(ListValue.empty()
                .withEntries(Arrays.asList("minecraft:stone", "minecraft:dirt")))), "写入列表项");
        store.flush();

        String text = read(storeFile);
        verify(text.contains("\"store.bool\""), "稀疏写入布尔项");
        verify(text.contains("\"store.number\""), "稀疏写入数值项");
        verify(text.contains("\"store.list\""), "稀疏写入列表项");

        store.reset("store.bool");
        store.reset("store.number");
        store.set("store.list", OptionValue.ofList(ListValue.empty()));
        store.flush();
        text = read(storeFile);
        verify(!text.contains("\"store.bool\""), "恢复默认后移除布尔键");
        verify(!text.contains("\"store.number\""), "恢复默认后移除数值键");
        verify(!text.contains("\"store.list\""), "列表按整体值比较，恢复默认后移除键");

        write(storeFile, "{\"unknown.keep\":1,\"store.number\":\"oops\"}");
        reloaded = new JsonConfigStore(store.schema(), storeFile).load();
        verify(reloaded.get("store.number").asInt() == 5, "类型错误回落默认值");
        verify(reloaded.hasDiagnostics(), "类型错误产生诊断");
        final String joined = String.join("\n", reloaded.diagnostics());
        verify(joined.contains("类型不正确"), "诊断包含类型错误信息=" + joined);
        verify(joined.contains("unknown.keep"), "诊断包含未知项=" + joined);
        reloaded.set("store.bool", OptionValue.ofBoolean(true));
        reloaded.flush();
        text = read(storeFile);
        verify(text.contains("\"unknown.keep\""), "未知键保留写回");
        verify(text.contains("\"store.bool\""), "未知键存在时仍写入正常改动");
    }

    private static void phaseDrag(Minecraft minecraft)
    {
        if (minecraft.screen != screen)
        {
            fail("拖拽自检前界面已关闭");
            finish(minecraft);
            return;
        }

        if (screen.collapsed.contains("selftest"))
        {
            screen.collapsed.remove("selftest");
            screen.rebuild();
        }

        screen.focusGroupForTest("selftest");
        final double scale = screen.uiScaleForTest();
        final ConfigScreenBase.Row header = groupHeader(screen, "selftest");

        if (header == null)
        {
            fail("找不到分组标题行");
            finish(minecraft);
            return;
        }

        final boolean before = screen.collapsed.contains("selftest");
        final double hx = (screen.listLeft() + 30.0) * scale;
        final double hy = (screen.rowY(header) + header.h / 2.0) * scale;

        screen.handleClick(hx, hy, 0);
        screen.handleDrag(hx, hy + 24.0 * scale, 0, 0.0, 24.0 * scale);
        screen.handleRelease(hx, hy + 24.0 * scale, 0);
        verify(screen.collapsed.contains("selftest") == before, "拖动分组标题不触发折叠");

        screen.handleClick(hx, hy, 0);
        screen.handleRelease(hx, hy, 0);
        verify(screen.collapsed.contains("selftest") == before, "详情标题点击不折叠子项");

        final ConfigScreenBase.Row toggleRow = screen.findRow("selftest.toggle");

        if (toggleRow == null)
        {
            fail("找不到布尔选项行");
            finish(minecraft);
            return;
        }

        final double tx = (screen.controlRight() - 18.0) * scale;
        final double ty = (screen.rowY(toggleRow) + screen.baseHeight(toggleRow.spec) / 2.0) * scale;

        screen.handleClick(tx, ty, 0);
        screen.handleDrag(tx, ty + 24.0 * scale, 0, 0.0, 24.0 * scale);
        screen.handleRelease(tx, ty + 24.0 * scale, 0);
        verify(!uiStore.get("selftest.toggle").asBoolean(), "拖动开关不触发切换");

        final ConfigScreenBase.Row afterDrag = screen.findRow("selftest.toggle");
        final double ty2 = afterDrag == null ? ty
                : (screen.rowY(afterDrag) + screen.baseHeight(afterDrag.spec) / 2.0) * scale;
        screen.handleClick(tx, ty2, 0);
        screen.handleRelease(tx, ty2, 0);
        verify(uiStore.get("selftest.toggle").asBoolean(), "点击开关触发切换");
        uiStore.reset("selftest.toggle");
        uiStore.flush();
        runTwoColumnTests();

        phase = 3;
        waitTicks = 2;
    }

    private static void runTwoColumnTests()
    {
        screen.focusGroupForTest("selftest");
        verify("group:selftest".equals(screen.selectedComponentId), "二栏：选中分组 selftest");
        verify(!screen.componentRows.isEmpty(), "二栏：主列表有组件行 count=" + screen.componentRows.size());
        boolean onlySelftest = true;
        for (final ConfigScreenBase.Row row : screen.rows)
        {
            if (!row.header && row.group != null && !row.group.id().equals("selftest"))
            {
                onlySelftest = false;
            }
        }
        verify(onlySelftest, "二栏：详情面板只包含选中组件的子项");
        final int detailRows = screen.rows.size();
        final ConfigGroup general = screen.schema.findGroup("general");
        verify(general != null, "二栏：存在 general 分组");
        screen.selectComponent(general);
        verify("group:general".equals(screen.selectedComponentId), "二栏：点击另一个组件切换详情");
        boolean staleSelftest = false;
        for (final ConfigScreenBase.Row row : screen.rows)
        {
            if (!row.header && row.group != null && row.group.id().equals("selftest"))
            {
                staleSelftest = true;
            }
        }
        verify(!staleSelftest && detailRows > 0, "二栏：切换后详情行来自新组件");
        screen.selectComponent(screen.schema.findGroup("selftest"));
        verify(screen.rows.size() == detailRows, "二栏：切回后详情行数一致");

        screen.search = "number";
        screen.rebuild();
        boolean searchHasSelftest = false;
        boolean searchHasGeneral = false;
        for (final ConfigScreenBase.ComponentRow row : screen.componentRows)
        {
            if (row.kind == ConfigScreenBase.ComponentRow.GROUP && row.group != null)
            {
                searchHasSelftest |= row.group.id().equals("selftest");
                searchHasGeneral |= row.group.id().equals("general");
            }
        }
        verify(searchHasSelftest && !searchHasGeneral, "二栏：搜索只保留命中子项的组件");
        screen.search = "";
        screen.rebuild();

        screen.focusGroupForTest("selftest");
        final com.xiuming.xcore.layout.LayoutStore ls = screen.layoutStore();
        verify(ls != null, "布局：LayoutStore 可用");
        final java.util.List<String> orderBefore = new java.util.ArrayList<String>();
        for (final ConfigScreenBase.ComponentRow row : screen.componentRows)
        {
            if (row.kind == ConfigScreenBase.ComponentRow.GROUP && row.group != null)
            {
                orderBefore.add("group:" + row.group.id());
            }
        }
        verify(orderBefore.size() >= 2, "布局：至少两个组件 order=" + orderBefore);
        final String firstId = orderBefore.get(0);
        ls.move(firstId, null);
        boolean movedToEnd = false;
        final java.util.List<String> resolvedOrder = new java.util.ArrayList<String>();
        for (final com.xiuming.xcore.layout.ComponentSpec spec : ls.resolved().components(
                com.xiuming.xcore.layout.LayoutRegion.LIST))
        {
            if (spec.id().startsWith("group:"))
            {
                resolvedOrder.add(spec.id());
            }
        }
        movedToEnd = !resolvedOrder.isEmpty() && resolvedOrder.get(resolvedOrder.size() - 1).equals(firstId);
        verify(movedToEnd, "布局：move 到末尾后顺序生效 " + resolvedOrder);
        final java.nio.file.Path layoutFile = com.xiuming.xcore.client.ConfigUiState.uiFileForTest(screen.store)
                .resolveSibling("layout").resolve(screen.schema.ownerId() + ".json");
        verify(Files.isRegularFile(layoutFile), "布局：写入 layout/<owner>.json " + layoutFile);
        final com.xiuming.xcore.layout.FileLayoutStore reloadedLayout = com.xiuming.xcore.layout.Layouts.of(layoutFile,
                screen.schema);
        final java.util.List<String> reloadedOrder = new java.util.ArrayList<String>();
        for (final com.xiuming.xcore.layout.ComponentSpec spec : reloadedLayout.resolved().components(
                com.xiuming.xcore.layout.LayoutRegion.LIST))
        {
            if (spec.id().startsWith("group:"))
            {
                reloadedOrder.add(spec.id());
            }
        }
        verify(reloadedOrder.equals(resolvedOrder), "布局：重启重读后顺序保持 " + reloadedOrder);

        ls.setVisible("group:selftest", false);
        boolean hiddenListed = false;
        boolean stillVisible = false;
        for (final ConfigScreenBase.ComponentRow row : screen.componentRows)
        {
            if (row.kind == ConfigScreenBase.ComponentRow.HIDDEN_HEADER && row.hiddenCount >= 1)
            {
                hiddenListed = true;
            }
            if (row.kind == ConfigScreenBase.ComponentRow.GROUP && row.group != null
                    && row.group.id().equals("selftest"))
            {
                stillVisible = true;
            }
        }
        verify(hiddenListed && !stillVisible, "布局：隐藏后从主列表消失并可在已隐藏区计数");
        ls.setVisible("group:selftest", true);
        verify(screen.schema.findGroup("selftest").id().equals("selftest")
                && screen.selectedComponentId != null, "布局：恢复显示后组件可选");
        ls.setSpan("group:selftest", 2);
        verify(ls.resolved().placementOf("group:selftest").span() == 2, "布局：span 写入解析结果");
        ls.setPinned("group:selftest", true);
        verify(ls.resolved().placementOf("group:selftest").pinned(), "布局：置顶写入解析结果");

        uiStore.set("selftest.toggle", OptionValue.ofBoolean(true));
        uiStore.flush();
        screen.layoutEditing = true;
        screen.rebuild();
        final int[] holdBounds = screen.layoutResetAllBoundsForTest();
        final double scale = screen.uiScaleForTest();
        final double rx = (holdBounds[0] + holdBounds[2] / 2.0) * scale;
        final double ry = (holdBounds[1] + 10.0) * scale;
        screen.handleClickForTest(rx, ry, 0);
        screen.handleRelease(rx, ry, 0);
        try
        {
            Thread.sleep(600L);
        }
        catch (InterruptedException ignored)
        {
        }
        screen.tick();
        verify(uiStore.get("selftest.toggle").asBoolean(), "长按：不足 500ms 松手不触发重置");
        screen.handleClickForTest(rx, ry, 0);
        try
        {
            Thread.sleep(600L);
        }
        catch (InterruptedException ignored)
        {
        }
        screen.tick();
        verify(!uiStore.get("selftest.toggle").asBoolean(), "长按：按满 500ms 触发全部重置");
        screen.handleRelease(rx, ry, 0);

        ls.resetAll();
        verify(ls.resolved().components(com.xiuming.xcore.layout.LayoutRegion.LIST).size() > 0
                && !ls.isModified(), "布局：全部重置恢复默认");

        screen.handleKey(256, false);
        verify(!screen.layoutEditing && !screen.closingForTest(), "布局编辑：Esc 先退出编辑模式");

        if (screen.uiMode != com.xiuming.xcore.gui.UiMetrics.Mode.SPLIT)
        {
            screen.detailOpen = true;
            screen.rebuild();
            screen.handleKey(256, false);
            verify(!screen.detailOpen && !screen.closingForTest(), "窄屏：Esc 先退出详情再关界面");
        }
        screen.detailOpen = true;
        screen.rebuild();
    }

    private static void phaseClose(Minecraft minecraft)
    {
        if (minecraft.screen != screen)
        {
            fail("关闭自检前界面已关闭");
            finish(minecraft);
            return;
        }

        final float before = screen.fadeAlphaForTest();
        screen.detailOpen = false;
        screen.rebuild();
        screen.handleKey(256, false);
        verify(screen.closingForTest(), "ESC 进入关闭淡出");
        verify(UiSounds.countForTest("close") == 1, "关闭界面触发一次关闭音效");
        verify(minecraft.screen == screen, "淡出期间界面保留");
        final boolean handled = screen.handleKey(258, false);
        verify(handled, "关闭期间按键被拦截");
        verify(screen.keyboardFocusForTest() == null, "关闭期间不建立键盘焦点");
        screen.stepFadeForTest(0.05F);
        verify(screen.fadeAlphaForTest() > before, "关闭淡出向前推进");
        screen.stepFadeForTest(1.0F);
        verify(screen.fadeAlphaForTest() >= 0.999F, "关闭淡出可完成");
        phase = 4;
        waitTicks = 3;
    }

    private static void openCaptureTests(Minecraft minecraft) throws Exception
    {
        final Path dir = minecraft.gameDirectory.toPath().resolve("config").resolve("xcore");
        captureFile = dir.resolve("selftest-capture.json");
        Files.deleteIfExists(captureFile);
        Files.deleteIfExists(captureFile.resolveSibling(captureFile.getFileName() + ".bak"));

        final ConfigSchema captureSchema = ConfigSchema.of("xcore_capture_selftest")
                .group(ConfigGroup.section("capture", "xcore.selftest.group", 0)
                        .category("capture", "xcore.selftest.category"))
                .option(OptionSpec.of("capture.a", OptionKind.KEYBIND).defaultKeyBind("").group("capture")
                        .label("xcore.selftest.toggle").comment("xcore.selftest.toggle.comment").build())
                .option(OptionSpec.of("capture.b", OptionKind.KEYBIND).defaultKeyBind("G").group("capture")
                        .label("xcore.selftest.number").comment("xcore.selftest.number.comment").build())
                .option(OptionSpec.bool("capture.theme", true).group("capture")
                        .label("xcore.selftest.mode").comment("xcore.selftest.mode.comment").build())
                .themeOption("capture.theme")
                .build();

        captureStore = new JsonConfigStore(captureSchema, captureFile).load();
        XCore.configUi().open(captureStore, "xcore.selftest.title");
    }

    private static void runCaptureTests(Minecraft minecraft)
    {
        if (!(minecraft.screen instanceof ConfigScreenBase))
        {
            fail("按键捕获测试界面未打开");
            finish(minecraft);
            return;
        }

        screen = (ConfigScreenBase) minecraft.screen;
        screen.stepFadeForTest(1.0F);
        ConfigUiSettings.setKeyboardNavigation(true);
        verify(screen.keyboardNavigationEnabledForTest(), "捕获测试启用键盘导航");

        screen.focusGroupForTest("capture");
        if (screen.collapsed.contains("capture"))
        {
            screen.collapsed.remove("capture");
            screen.rebuild();
        }

        final List<String> targets = screen.keyboardTargetsForTest();
        verify(targets.contains("o:capture.a") && targets.contains("o:capture.b"),
                "捕获测试按键项可见: " + targets);
        focusByTab(screen, "o:capture.a");
        verify("o:capture.a".equals(screen.keyboardFocusForTest()), "聚焦按键 A");
        screen.handleKey(257, false);
        verify(KeyBinds.isCapturing(), "按键捕获开始后全局快捷键暂停");
        screen.handleKey(84, false);
        verify("T".equals(captureStore.get("capture.a").asString()),
                "捕获 T 写入 A: " + captureStore.get("capture.a").asString());
        verify(captureStore.get("capture.theme").asBoolean(), "捕获 T 不会切换主题");
        screen.handleKeyRelease(84);
        verify(!KeyBinds.isCapturing(), "按键捕获结束后全局快捷键恢复");

        focusByTab(screen, "o:capture.b");
        verify("o:capture.b".equals(screen.keyboardFocusForTest()), "聚焦按键 B");
        screen.handleKey(257, false);
        verify(KeyBinds.isCapturing(), "按键捕获 B 开始");
        screen.handleKey(84, false);
        verify("G".equals(captureStore.get("capture.b").asString()),
                "重复 T 被拒绝并恢复原绑定: " + captureStore.get("capture.b").asString());
        verify("T".equals(captureStore.get("capture.a").asString()), "A 的 T 绑定不受冲突影响");
        screen.handleKeyRelease(84);
        verify(!KeyBinds.isCapturing(), "按键捕获 B 结束");

        minecraft.setScreen(null);
        ConfigScreens.unregister(captureStore);
        captureStore = null;
    }

    private static void focusByTab(ConfigScreenBase target, String id)
    {
        for (int i = 0; i < 32 && !id.equals(target.keyboardFocusForTest()); i++)
        {
            target.handleKey(258, false);
        }
    }

    private static ConfigScreenBase.Row groupHeader(ConfigScreenBase target, String groupId)
    {
        for (final ConfigScreenBase.Row row : target.rows)
        {
            if (row.header && row.group != null && groupId.equals(row.group.id()))
            {
                return row;
            }
        }

        return null;
    }

    private static String read(Path path)
    {
        try
        {
            return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        }
        catch (Throwable error)
        {
            fail("读取文件失败: " + error);
            return "";
        }
    }

    private static void write(Path path, String text)
    {
        try
        {
            Files.write(path, text.getBytes(StandardCharsets.UTF_8));
        }
        catch (Throwable error)
        {
            fail("写入文件失败: " + error);
        }
    }

    private static void verify(boolean condition, String message)
    {
        if (condition)
        {
            System.out.println(TAG + " OK " + message);
        }
        else
        {
            fail(message);
        }
    }

    private static void fail(String message)
    {
        failures++;
        System.out.println(TAG + " FAIL " + message);
    }

    private static void finish(Minecraft minecraft)
    {
        if (done)
        {
            return;
        }

        try
        {
            if (minecraft != null && minecraft.screen instanceof ConfigScreenBase)
            {
                minecraft.setScreen(null);
            }

            if (settingsReady)
            {
                ConfigUiSettings.setKeyboardNavigation(originalKeyboard);
                ConfigUiSettings.setUiSounds(originalUiSounds);
            }

            ConfigScreens.unregister(uiStore);
            ConfigScreens.unregister(store);
            ConfigScreens.unregister(reloaded);

            if (captureStore != null)
            {
                ConfigScreens.unregister(captureStore);
                captureStore = null;
            }

            if (uiFile != null)
            {
                Files.deleteIfExists(uiFile);
                Files.deleteIfExists(uiFile.resolveSibling(uiFile.getFileName() + ".bak"));
            }

            if (storeFile != null)
            {
                Files.deleteIfExists(storeFile);
                Files.deleteIfExists(storeFile.resolveSibling(storeFile.getFileName() + ".bak"));
            }

            if (captureFile != null)
            {
                Files.deleteIfExists(captureFile);
                Files.deleteIfExists(captureFile.resolveSibling(captureFile.getFileName() + ".bak"));
            }
        }
        catch (Throwable error)
        {
            fail("清理失败: " + error);
        }

        System.out.println(TAG + (failures == 0 ? " PASS" : " FAIL(" + failures + ")"));
        done = true;
    }
}
