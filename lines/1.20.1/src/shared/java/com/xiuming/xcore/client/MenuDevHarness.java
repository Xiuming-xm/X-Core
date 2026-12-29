package com.xiuming.xcore.client;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

public final class MenuDevHarness
{
    private static String loader;
    private static int phase;
    private static int waitTicks;
    private static int totalTicks;
    private static Screen menuScreen;
    private static Object neoforgeContainer;
    private static Object neoforgeFactory;
    private static boolean done;

    private MenuDevHarness()
    {
    }

    public static void install(String loaderName)
    {
        if (!Boolean.getBoolean("xcore.selftest.menu"))
        {
            return;
        }

        loader = loaderName;
        System.out.println("[SELFTEST-MENU] install loader=" + loaderName);
    }

    public static void tick(Minecraft minecraft)
    {
        if (loader == null || done || minecraft == null)
        {
            return;
        }

        totalTicks++;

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
                    if (minecraft.player == null || minecraft.level == null
                            || minecraft.screen != null || minecraft.getOverlay() != null
                            || totalTicks < 20)
                    {
                        return;
                    }

                    testKey(minecraft);
                    phase = 1;
                    waitTicks = 2;
                    break;

                case 1:
                    if (!(minecraft.screen instanceof ConfigScreenBase))
                    {
                        fail("按键没有打开配置界面 screen=" + minecraft.screen);
                        return;
                    }

                    System.out.println("[SELFTEST-MENU] OK 按键打开配置界面");
                    shot(minecraft, "v11-" + loader + "-key-config");
                    minecraft.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
                    phase = 2;
                    waitTicks = 2;
                    break;

                case 2:
                    if (minecraft.screen != null)
                    {
                        fail("配置界面按 ESC 没有回到游戏 screen=" + minecraft.screen);
                        return;
                    }

                    System.out.println("[SELFTEST-MENU] OK 配置界面 ESC 回到游戏");
                    openMenu(minecraft);
                    phase = 3;
                    waitTicks = 2;
                    break;

                case 3:
                    if (menuScreen == null || minecraft.screen != menuScreen)
                    {
                        fail("模组菜单没有打开 screen=" + minecraft.screen);
                        return;
                    }

                    System.out.println("[SELFTEST-MENU] OK 模组菜单已打开 class="
                            + menuScreen.getClass().getName());

                    if ("fabric".equals(loader))
                    {
                        final Boolean has = (Boolean) menuScreen.getClass()
                                .getMethod("getModHasConfigScreen", String.class)
                                .invoke(menuScreen, "xcore");

                        if (!Boolean.TRUE.equals(has))
                        {
                            fail("Mod Menu 没有识别到 xcore 的配置界面");
                            return;
                        }

                        System.out.println("[SELFTEST-MENU] OK Mod Menu 识别到 xcore 配置界面");

                        menuScreen.mouseClicked(100.0D, 112.0D, 0);
                    }
                    else
                    {
                        final Object factory = neoforgeFactory();

                        if (factory == null)
                        {
                            fail("NeoForge 没有找到 xcore 的 IConfigScreenFactory");
                            return;
                        }

                        System.out.println("[SELFTEST-MENU] OK NeoForge 找到 xcore 配置工厂");
                    }

                    shot(minecraft, "v11-" + loader + "-menu-list");
                    openConfigFromMenu(minecraft);
                    phase = 4;
                    waitTicks = 2;
                    break;

                case 4:
                    if (!(minecraft.screen instanceof ConfigScreenBase))
                    {
                        fail("模组菜单没有打开配置界面 screen=" + minecraft.screen);
                        return;
                    }

                    System.out.println("[SELFTEST-MENU] OK 模组菜单打开配置界面");
                    shot(minecraft, "v11-" + loader + "-menu-config");
                    minecraft.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
                    phase = 5;
                    waitTicks = 2;
                    break;

                case 5:
                    if (minecraft.screen != menuScreen)
                    {
                        fail("配置界面按 ESC 没有回到模组菜单 screen=" + minecraft.screen);
                        return;
                    }

                    System.out.println("[SELFTEST-MENU] OK 配置界面 ESC 回到模组菜单");
                    shot(minecraft, "v11-" + loader + "-menu-return");
                    finish();
                    break;

                default:
                    finish();
                    break;
            }
        }
        catch (Throwable error)
        {
            System.out.println("[SELFTEST-MENU] FAIL exception " + error);
            error.printStackTrace(System.out);
            finish();
        }
    }

    private static void testKey(Minecraft minecraft) throws Exception
    {

        final String chord = DemoConfig.store().get("ui.open_config").asString();
        final int[] keys = KeyBinds.resolveChord(chord);
        System.out.println("[SELFTEST-MENU] open_config chord=" + chord + " keys=" + java.util.Arrays.toString(keys));

        if (!"X+O".equals(chord))
        {
            fail("ui.open_config 默认键不是 X+O chord=" + chord);
            return;
        }

        if (keys.length != 2 || keys[0] != GLFW.GLFW_KEY_X || keys[1] != GLFW.GLFW_KEY_O)
        {
            fail("X+O 没有解析成两个按键 keys=" + java.util.Arrays.toString(keys));
            return;
        }

        final int[] legacy = KeyBinds.resolveChord("LEFT_SHIFT");
        if (legacy.length != 1 || legacy[0] != GLFW.GLFW_KEY_LEFT_SHIFT)
        {
            fail("LEFT_SHIFT 旧写法没有解析 keys=" + java.util.Arrays.toString(legacy));
            return;
        }

        DemoFeatures.openConfigScreen();
        System.out.println("[SELFTEST-MENU] clicked own keybind action chord=" + chord);
    }

    private static void openMenu(Minecraft minecraft) throws Exception
    {
        if ("fabric".equals(loader))
        {
            try
            {
                Class.forName("com.terraformersmc.modmenu.gui.ModsScreen");
            }
            catch (ClassNotFoundException missing)
            {
                System.out.println("[SELFTEST-MENU] SKIP 未安装 Mod Menu");
                finish();
                return;
            }
        }

        final Class<?> menuClass = "fabric".equals(loader)
                ? Class.forName("com.terraformersmc.modmenu.gui.ModsScreen")
                : Class.forName("net.neoforged.neoforge.client.gui.ModListScreen");
        final Constructor<?> constructor = menuClass.getConstructor(Screen.class);
        menuScreen = (Screen) constructor.newInstance(new Object[] {null});
        minecraft.setScreen(menuScreen);
    }

    private static void openConfigFromMenu(Minecraft minecraft) throws Exception
    {
        if ("fabric".equals(loader))
        {
            menuScreen.getClass().getMethod("safelyOpenConfigScreen", String.class)
                    .invoke(menuScreen, "xcore");
            return;
        }

        final Object factory = neoforgeFactory();

        if (factory == null)
        {
            return;
        }

        final Class<?> factoryClass = Class.forName(
                "net.neoforged.neoforge.client.gui.IConfigScreenFactory");
        final Class<?> containerClass = Class.forName("net.neoforged.fml.ModContainer");
        final Object screen = factoryClass.getMethod("createScreen", containerClass, Screen.class)
                .invoke(factory, neoforgeContainer, menuScreen);
        minecraft.setScreen((Screen) screen);
    }

    private static Object neoforgeFactory() throws Exception
    {
        if (neoforgeFactory != null)
        {
            return neoforgeFactory;
        }

        final Class<?> modListClass = Class.forName("net.neoforged.fml.ModList");
        final Object modList = modListClass.getMethod("get").invoke(null);
        final Optional<?> containerOpt = (Optional<?>) modListClass
                .getMethod("getModContainerById", String.class)
                .invoke(modList, "xcore");

        if (!containerOpt.isPresent())
        {
            return null;
        }

        neoforgeContainer = containerOpt.get();
        final Class<?> containerClass = Class.forName("net.neoforged.fml.ModContainer");
        final Object modInfo = containerClass.getMethod("getModInfo").invoke(neoforgeContainer);
        final Class<?> modInfoClass = Class.forName("net.neoforged.neoforgespi.language.IModInfo");
        final Class<?> factoryClass = Class.forName(
                "net.neoforged.neoforge.client.gui.IConfigScreenFactory");
        final Optional<?> factoryOpt = (Optional<?>) factoryClass
                .getMethod("getForMod", modInfoClass)
                .invoke(null, modInfo);
        neoforgeFactory = factoryOpt.orElse(null);
        return neoforgeFactory;
    }

    private static void shot(Minecraft minecraft, String name)
    {
        try
        {

            minecraft.gameRenderer.render(minecraft.getFrameTime(), System.nanoTime(), true);
            Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.getMainRenderTarget(),
                    component -> { });
            System.out.println("[SELFTEST-MENU] shot " + name);
        }
        catch (Throwable error)
        {
            System.out.println("[SELFTEST-MENU] shot FAILED " + name + " " + error);
        }
    }

    private static void fail(String message)
    {
        System.out.println("[SELFTEST-MENU] FAIL " + message);
        finish();
    }

    private static void finish()
    {
        if (!done)
        {
            done = true;
            System.out.println("[SELFTEST-MENU] DONE");
        }
    }
}
