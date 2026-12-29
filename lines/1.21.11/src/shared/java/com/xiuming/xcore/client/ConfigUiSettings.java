package com.xiuming.xcore.client;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.Json;
import com.xiuming.xcore.config.OptionKind;
import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.log.Log;

public final class ConfigUiSettings
{
    private static final Log LOG = Log.of("x-core");
    private static final String DEVELOPER_CODE_HASH = "447e9e53c7b61d2cab2162aa4cde7af9457134df48e5d88385bfc447c07a84d2";

    private static Path file;
    private static ConfigStore owner;
    private static boolean initialized;
    private static boolean applyingOwner;
    private static boolean dark = true;
    private static double uiScale = 1.0D;
    private static int textSize = 100;
    private static boolean uiSounds = true;
    private static boolean keyboardNavigation;
    private static boolean developerVerified;

    private ConfigUiSettings()
    {
    }

    public static synchronized void init(Path gameDir, ConfigStore ownerStore)
    {
        if (initialized)
        {
            return;
        }

        owner = ownerStore;
        file = gameDir.resolve("config").resolve("xcore").resolve("ui.json");
        final boolean exists = Files.isRegularFile(file);

        if (exists)
        {
            loadFile();
        }
        else
        {
            seedFromOwner();
        }

        initialized = true;
        applyToOwner();

        if (owner != null)
        {
            owner.addListener((id, oldValue, newValue) -> {
                if (applyingOwner)
                {
                    return;
                }

                final String themeId = owner.schema() == null ? null : owner.schema().themeOptionId();

                if (themeId != null && themeId.equals(id))
                {
                    final OptionSpec spec = owner.schema().find(themeId);

                    if (spec != null)
                    {
                        final boolean nextDark = spec.kind() == OptionKind.BOOLEAN
                                ? newValue.asBoolean() : newValue.asEnumIndex() == 0;
                        setFromOwner(nextDark, uiScale, textSize);
                    }
                }
                else if ("display.scale".equals(id))
                {
                    setFromOwner(dark, newValue.asDouble(), textSize);
                }
                else if ("display.text_size".equals(id))
                {
                    setFromOwner(dark, uiScale, newValue.asInt());
                }
                else if ("ui.sounds".equals(id))
                {
                    setUiSounds(newValue.asBoolean());
                }
                else if ("ui.keyboard".equals(id))
                {
                    setKeyboardNavigation(newValue.asBoolean());
                }
            });
        }

        save();
    }

    public static boolean initialized()
    {
        return initialized;
    }

    public static boolean isDark()
    {
        return dark;
    }

    public static double uiScale()
    {
        return uiScale;
    }

    public static int textSize()
    {
        return textSize;
    }

    public static boolean uiSounds()
    {
        return uiSounds;
    }

    public static boolean keyboardNavigation()
    {
        return keyboardNavigation;
    }

    public static boolean developerVerified()
    {
        return developerVerified;
    }

    public static synchronized void setDark(boolean value)
    {
        if (dark == value)
        {
            return;
        }

        dark = value;
        afterChange();
    }

    public static synchronized void setUiScale(double value)
    {
        final double next = Math.max(0.5D, Math.min(2.0D, value));

        if (Math.abs(uiScale - next) < 1.0E-6D)
        {
            return;
        }

        uiScale = next;
        afterChange();
    }

    public static synchronized void setTextSize(int value)
    {
        final int next = Math.max(100, Math.min(150, value));

        if (textSize == next)
        {
            return;
        }

        textSize = next;
        afterChange();
    }

    public static synchronized void setUiSounds(boolean value)
    {
        if (uiSounds == value)
        {
            return;
        }

        uiSounds = value;
        afterChange();
    }

    public static synchronized void setKeyboardNavigation(boolean value)
    {
        if (keyboardNavigation == value)
        {
            return;
        }

        keyboardNavigation = value;
        afterChange();
    }

    public static boolean verifyDeveloperCode(String input)
    {
        if (input == null)
        {
            return false;
        }

        return DEVELOPER_CODE_HASH.equalsIgnoreCase(sha256(input.trim()));
    }

    public static synchronized void unlockDeveloper()
    {
        if (developerVerified)
        {
            return;
        }

        developerVerified = true;
        save();
    }

    private static void afterChange()
    {
        applyToOwner();
        save();
    }

    private static void setFromOwner(boolean nextDark, double nextScale, int nextText)
    {
        final boolean changed = dark != nextDark || Math.abs(uiScale - nextScale) >= 1.0E-6D || textSize != nextText;

        if (!changed)
        {
            return;
        }

        dark = nextDark;
        uiScale = Math.max(0.5D, Math.min(2.0D, nextScale));
        textSize = Math.max(100, Math.min(150, nextText));
        save();
    }

    private static void seedFromOwner()
    {
        if (owner == null || owner.schema() == null)
        {
            return;
        }

        final String themeId = owner.schema().themeOptionId();

        if (themeId != null)
        {
            final OptionSpec spec = owner.schema().find(themeId);

            if (spec != null)
            {
                dark = spec.kind() == OptionKind.BOOLEAN ? owner.get(themeId).asBoolean()
                        : owner.get(themeId).asEnumIndex() == 0;
            }
        }

        if (owner.schema().find("display.scale") != null)
        {
            uiScale = Math.max(0.5D, Math.min(2.0D, owner.get("display.scale").asDouble()));
        }

        if (owner.schema().find("display.text_size") != null)
        {
            textSize = Math.max(100, Math.min(150, owner.get("display.text_size").asInt()));
        }

        if (owner.schema().find("ui.sounds") != null)
        {
            uiSounds = owner.get("ui.sounds").asBoolean();
        }

        if (owner.schema().find("ui.keyboard") != null)
        {
            keyboardNavigation = owner.get("ui.keyboard").asBoolean();
        }
    }

    private static void applyToOwner()
    {
        if (owner == null || owner.schema() == null)
        {
            return;
        }

        applyingOwner = true;

        try
        {
            final String themeId = owner.schema().themeOptionId();

            if (themeId != null)
            {
                final OptionSpec spec = owner.schema().find(themeId);

                if (spec != null)
                {
                    if (spec.kind() == OptionKind.BOOLEAN)
                    {
                        owner.set(themeId, OptionValue.ofBoolean(dark));
                    }
                    else if (spec.kind() == OptionKind.ENUM)
                    {
                        owner.set(themeId, OptionValue.ofEnum(dark ? 0 : 1));
                    }
                }
            }

            if (owner.schema().find("display.scale") != null)
            {
                owner.set("display.scale", OptionValue.ofNumber(OptionKind.DOUBLE, uiScale));
            }

            if (owner.schema().find("display.text_size") != null)
            {
                owner.set("display.text_size", OptionValue.ofInt(textSize));
            }

            if (owner.schema().find("ui.sounds") != null)
            {
                owner.set("ui.sounds", OptionValue.ofBoolean(uiSounds));
            }

            if (owner.schema().find("ui.keyboard") != null)
            {
                owner.set("ui.keyboard", OptionValue.ofBoolean(keyboardNavigation));
            }

            owner.flush();
        }
        finally
        {
            applyingOwner = false;
        }
    }

    private static void loadFile()
    {
        try
        {
            final String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            final Object parsed = Json.parse(text);

            if (!(parsed instanceof Map))
            {
                throw new IllegalArgumentException("root is not object");
            }

            final Map<?, ?> root = (Map<?, ?>) parsed;
            final Object theme = root.get("theme");

            if (theme != null)
            {
                dark = !"light".equalsIgnoreCase(String.valueOf(theme));
            }

            if (root.get("uiScale") instanceof Number)
            {
                uiScale = Math.max(0.5D, Math.min(2.0D, ((Number) root.get("uiScale")).doubleValue()));
            }

            if (root.get("textSize") instanceof Number)
            {
                textSize = Math.max(100, Math.min(150, ((Number) root.get("textSize")).intValue()));
            }

            if (root.get("uiSounds") instanceof Boolean)
            {
                uiSounds = ((Boolean) root.get("uiSounds")).booleanValue();
            }

            if (root.get("keyboardNavigation") instanceof Boolean)
            {
                keyboardNavigation = ((Boolean) root.get("keyboardNavigation")).booleanValue();
            }

            developerVerified = Boolean.TRUE.equals(root.get("developerVerified"));
        }
        catch (Throwable error)
        {
            LOG.warn("配置界面", "读盘", "无法解析 {}，使用默认界面设置 | 原因={}", file, error.getMessage());
        }
    }

    private static void save()
    {
        if (!initialized || file == null)
        {
            return;
        }

        try
        {
            final Map<String, Object> root = new LinkedHashMap<String, Object>();
            root.put("theme", dark ? "dark" : "light");
            root.put("uiScale", Double.valueOf(uiScale));
            root.put("textSize", Integer.valueOf(textSize));
            root.put("uiSounds", Boolean.valueOf(uiSounds));
            root.put("keyboardNavigation", Boolean.valueOf(keyboardNavigation));
            root.put("developerVerified", Boolean.valueOf(developerVerified));
            Files.createDirectories(file.getParent());
            final Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, Json.write(root).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        }
        catch (Throwable error)
        {
            LOG.warn("配置界面", "写盘", "保存界面设置失败 | 原因={}", error.getMessage());
        }
    }

    private static String sha256(String text)
    {
        try
        {
            final byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            final StringBuilder out = new StringBuilder(digest.length * 2);

            for (final byte b : digest)
            {
                out.append(String.format("%02x", Integer.valueOf(b & 0xFF)));
            }

            return out.toString();
        }
        catch (Throwable ignored)
        {
            return "";
        }
    }
}
