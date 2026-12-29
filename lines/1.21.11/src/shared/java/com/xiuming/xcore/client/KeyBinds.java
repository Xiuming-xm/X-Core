package com.xiuming.xcore.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.xiuming.xcore.config.KeybindSettings;
import com.xiuming.xcore.keybind.KeyBindRegistry;
import com.xiuming.xcore.keybind.KeyBindSpec;

import net.minecraft.client.Minecraft;

public final class KeyBinds implements KeyBindRegistry
{

    public static final long LONG_PRESS_MS = 250L;

    private static final Object CAPTURE_LOCK = new Object();
    private static int captureDepth;
    private static long captureEpoch;

    public static void captureBegin()
    {
        synchronized (CAPTURE_LOCK)
        {
            captureDepth++;
            captureEpoch++;
        }
    }

    public static void captureEnd()
    {
        synchronized (CAPTURE_LOCK)
        {
            if (captureDepth > 0)
            {
                captureDepth--;
            }
            captureEpoch++;
        }
    }

    public static boolean isCapturing()
    {
        synchronized (CAPTURE_LOCK)
        {
            return captureDepth > 0;
        }
    }

    private static long captureEpochNow()
    {
        synchronized (CAPTURE_LOCK)
        {
            return captureEpoch;
        }
    }

    public interface SettingsProvider
    {
        KeybindSettings settingsOf(String bindId);
    }

    public interface ChordProvider
    {
        String chordOf(String bindId);
    }

    private static final int[] MODIFIERS = {
            GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL,
            GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT,
            GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT,
            GLFW.GLFW_KEY_LEFT_SUPER, GLFW.GLFW_KEY_RIGHT_SUPER
    };

    static boolean extraModifiersBlock(int[] keys, boolean allowExtraKeys, IntPredicate isDown)
    {
        if (allowExtraKeys)
        {
            return false;
        }

        for (final int modifier : MODIFIERS)
        {
            if (isDown.test(modifier) && !contains(keys, modifier))
            {
                return true;
            }
        }

        return false;
    }

    private static final class Entry
    {
        private final KeyBindSpec spec;
        private final Runnable onPress;
        private String chord;
        private int[] keys = new int[0];
        private boolean down;
        private int tickCounter;
        private int[] downTick = new int[0];
        private boolean fired;
        private boolean suppressedUntilRelease;

        private Entry(KeyBindSpec spec, Runnable onPress)
        {
            this.spec = spec;
            this.onPress = onPress;
            this.chord = spec.defaultChord();
            this.keys = resolveChord(this.chord);
            this.downTick = new int[this.keys.length];
        }

        private void ensureChord(String value)
        {
            final String next = value == null ? "" : value;

            if (!next.equals(this.chord))
            {
                this.chord = next;
                this.keys = resolveChord(next);
                this.downTick = new int[this.keys.length];
                this.down = false;
                this.fired = false;
                this.suppressedUntilRelease = false;
            }
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<String, Entry>();
    private volatile SettingsProvider settingsProvider = id -> KeybindSettings.defaults();
    private volatile ChordProvider chordProvider = id -> null;

    @Override
    public void register(KeyBindSpec spec, Runnable onPress)
    {
        if (spec == null || onPress == null)
        {
            throw new IllegalArgumentException("spec/callback 不能为空");
        }

        if (this.entries.containsKey(spec.id()))
        {
            throw new IllegalStateException("快捷键 id 重复: " + spec.id());
        }

        this.entries.put(spec.id(), new Entry(spec, onPress));
    }

    public boolean isRegistered(String id)
    {
        return id != null && this.entries.containsKey(id);
    }

    public void setSettingsProvider(SettingsProvider provider)
    {
        this.settingsProvider = provider == null ? id -> KeybindSettings.defaults() : provider;
    }

    public void setChordProvider(ChordProvider provider)
    {
        this.chordProvider = provider == null ? id -> null : provider;
    }

    @Override
    public boolean isDown(String id)
    {
        final Entry entry = this.entries.get(id);
        return entry != null && entry.down;
    }

    public void tick(Minecraft minecraft)
    {
        if (minecraft == null || minecraft.getWindow() == null)
        {
            return;
        }

        final com.mojang.blaze3d.platform.Window handle = minecraft.getWindow();
        final boolean inGui = minecraft.screen != null;
        final long epoch = captureEpochNow();

        if (isCapturing() || this.seenCaptureEpoch != epoch)
        {
            this.seenCaptureEpoch = epoch;
            this.suppressHeld(handle);
            return;
        }

        final Set<Integer> firedThisTick = new HashSet<Integer>();
        int tick = ++tickSeed;

        for (final Entry entry : this.entries.values())
        {
            final KeybindSettings settings = this.safeSettings(entry.spec.id());

            boolean contextOk = settings.context() == KeybindSettings.Context.ANY
                    || (settings.context() == KeybindSettings.Context.GUI) == inGui;

            if (inGui && !entry.spec.allowInGui())
            {
                contextOk = false;
            }

            if (!contextOk)
            {
                entry.down = false;
                entry.fired = false;
                continue;
            }

            entry.ensureChord(this.chordOf(entry.spec));

            if (entry.keys.length == 0)
            {
                continue;
            }

            entry.tickCounter = tick;
            boolean allDown = true;
            boolean anyDown = false;

            for (int i = 0; i < entry.keys.length; i++)
            {
                final boolean keyDown = isDown(handle, entry.keys[i]);
                anyDown = anyDown || keyDown;

                if (keyDown && entry.downTick[i] == 0)
                {
                    entry.downTick[i] = tick;
                }
                else if (!keyDown)
                {
                    entry.downTick[i] = 0;
                }

                allDown &= keyDown;
            }

            if (entry.suppressedUntilRelease)
            {
                if (anyDown)
                {
                    entry.down = true;
                    entry.fired = true;
                    continue;
                }

                entry.suppressedUntilRelease = false;
                entry.down = false;
                entry.fired = false;
            }

            if (allDown && extraModifiersBlock(entry.keys, settings.allowExtraKeys(),
                    key -> isDown(handle, key)))
            {
                allDown = false;
            }

            if (allDown && settings.orderSensitive())
            {
                for (int i = 1; i < entry.keys.length; i++)
                {
                    if (entry.downTick[i - 1] > entry.downTick[i] && entry.downTick[i] > 0)
                    {
                        allDown = false;
                        break;
                    }
                }
            }

            final int mainKey = entry.keys[entry.keys.length - 1];

            if (settings.exclusive() && firedThisTick.contains(Integer.valueOf(mainKey)))
            {
                continue;
            }

            if (allDown && !entry.down)
            {
                entry.down = true;
                entry.fired = false;

                if (settings.activateOn() != KeybindSettings.ActivateOn.RELEASE)
                {
                    fire(entry);
                    this.afterFire(settings, mainKey, firedThisTick);
                }
            }
            else if (!allDown && entry.down)
            {
                entry.down = false;

                if (settings.activateOn() != KeybindSettings.ActivateOn.PRESS)
                {
                    fire(entry);
                    this.afterFire(settings, mainKey, firedThisTick);
                }
            }
        }
    }

    private long seenCaptureEpoch;

    private void suppressHeld(com.mojang.blaze3d.platform.Window handle)
    {
        for (final Entry entry : this.entries.values())
        {
            entry.ensureChord(this.chordOf(entry.spec));
            boolean any = false;

            for (final int key : entry.keys)
            {
                if (isDown(handle, key))
                {
                    any = true;
                    break;
                }
            }

            entry.suppressedUntilRelease = any;
            entry.down = false;
            entry.fired = false;
        }
    }

    private int tickSeed;

    private KeybindSettings safeSettings(String id)
    {
        try
        {
            final KeybindSettings settings = this.settingsProvider.settingsOf(id);
            return settings == null ? KeybindSettings.defaults() : settings;
        }
        catch (Throwable ignored)
        {
            return KeybindSettings.defaults();
        }
    }

    int[] keysForTest(String id)
    {
        final Entry entry = this.entries.get(id);
        return entry == null ? new int[0] : entry.keys.clone();
    }

    private String chordOf(KeyBindSpec spec)
    {
        try
        {
            final String chord = this.chordProvider.chordOf(spec.id());
            return chord == null ? spec.defaultChord() : chord;
        }
        catch (Throwable ignored)
        {
            return spec.defaultChord();
        }
    }

    private void afterFire(KeybindSettings settings, int mainKey, Set<Integer> fired)
    {
        if (settings.exclusive())
        {
            fired.add(Integer.valueOf(mainKey));
        }
    }

    private static boolean contains(int[] values, int value)
    {
        for (final int item : values)
        {
            if (item == value)
            {
                return true;
            }
        }

        return false;
    }

    private static void fire(Entry entry)
    {
        entry.fired = true;

        try
        {
            entry.onPress.run();
        }
        catch (Throwable ignored)
        {

        }
    }

    private static boolean isDown(com.mojang.blaze3d.platform.Window handle, int key)
    {
        if (key <= -100)
        {
            return org.lwjgl.glfw.GLFW.glfwGetMouseButton(handle.handle(), -100 - key) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        }

        return InputConstants.isKeyDown(handle, key);
    }

    public static int[] resolveChord(String chord)
    {
        if (chord == null || chord.trim().isEmpty())
        {
            return new int[0];
        }

        final String normalized = chord.trim().replace(',', '+');
        final String[] parts = normalized.split("\\+");
        final int[] keys = new int[parts.length];
        int count = 0;

        for (final String part : parts)
        {
            final int key = resolveKey(part);

            if (key != GLFW.GLFW_KEY_UNKNOWN)
            {
                keys[count++] = key;
            }
        }

        if (count == keys.length)
        {
            return keys;
        }

        final int[] out = new int[count];
        System.arraycopy(keys, 0, out, 0, count);
        return out;
    }

    public static int resolveKey(String chord)
    {
        if (chord == null)
        {
            return GLFW.GLFW_KEY_UNKNOWN;
        }

        String key = chord.trim().toUpperCase(Locale.ROOT);

        if (key.isEmpty())
        {
            return GLFW.GLFW_KEY_UNKNOWN;
        }

        if ("CTRL".equals(key) || "CONTROL".equals(key))
        {
            return GLFW.GLFW_KEY_LEFT_CONTROL;
        }

        if ("SHIFT".equals(key))
        {
            return GLFW.GLFW_KEY_LEFT_SHIFT;
        }

        if ("ALT".equals(key))
        {
            return GLFW.GLFW_KEY_LEFT_ALT;
        }

        if ("SUPER".equals(key) || "LEFT_SUPER".equals(key) || "LEFT_WIN".equals(key) || "LWIN".equals(key))
        {
            return GLFW.GLFW_KEY_LEFT_SUPER;
        }

        if ("RIGHT_SUPER".equals(key) || "RIGHT_WIN".equals(key) || "RWIN".equals(key))
        {
            return GLFW.GLFW_KEY_RIGHT_SUPER;
        }

        if ("LEFT_SHIFT".equals(key))
        {
            return GLFW.GLFW_KEY_LEFT_SHIFT;
        }

        if ("RIGHT_SHIFT".equals(key))
        {
            return GLFW.GLFW_KEY_RIGHT_SHIFT;
        }

        if ("LEFT_CONTROL".equals(key) || "LEFT_CTRL".equals(key))
        {
            return GLFW.GLFW_KEY_LEFT_CONTROL;
        }

        if ("RIGHT_CONTROL".equals(key) || "RIGHT_CTRL".equals(key))
        {
            return GLFW.GLFW_KEY_RIGHT_CONTROL;
        }

        if ("LEFT_ALT".equals(key))
        {
            return GLFW.GLFW_KEY_LEFT_ALT;
        }

        if ("RIGHT_ALT".equals(key))
        {
            return GLFW.GLFW_KEY_RIGHT_ALT;
        }

        if (key.startsWith("KEY_"))
        {
            try
            {
                final int code = Integer.parseInt(key.substring(4));

                if (code >= 0)
                {
                    return code;
                }
            }
            catch (NumberFormatException ignored)
            {

            }
        }

        if (key.startsWith("MOUSE"))
        {
            try
            {
                final int button = Integer.parseInt(key.substring(5));

                if (button >= 0 && button <= 7)
                {
                    return -100 - button;
                }
            }
            catch (NumberFormatException ignored)
            {

            }
        }

        if (key.length() == 1)
        {
            final char c = key.charAt(0);

            if (c >= 'A' && c <= 'Z')
            {
                return GLFW.GLFW_KEY_A + (c - 'A');
            }

            if (c >= '0' && c <= '9')
            {
                return GLFW.GLFW_KEY_0 + (c - '0');
            }
        }

        if (key.startsWith("F") && key.length() <= 3)
        {
            try
            {
                final int index = Integer.parseInt(key.substring(1));

                if (index >= 1 && index <= 25)
                {
                    return GLFW.GLFW_KEY_F1 + index - 1;
                }
            }
            catch (NumberFormatException ignored)
            {

            }
        }

        try
        {
            final InputConstants.Key resolved = InputConstants.getKey("key.keyboard." + key.toLowerCase(Locale.ROOT).replace('_', '.'));
            return resolved == null ? GLFW.GLFW_KEY_UNKNOWN : resolved.getValue();
        }
        catch (Throwable ignored)
        {
            return GLFW.GLFW_KEY_UNKNOWN;
        }
    }
}
