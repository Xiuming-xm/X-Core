package com.xiuming.xcore.client;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.Json;
import com.xiuming.xcore.config.JsonConfigStore;
import com.xiuming.xcore.log.Log;

final class ConfigUiState
{
    private static final Log LOG = Log.of("x-core");

    private static final Map<ConfigStore, Set<String>> MEMORY = Collections.synchronizedMap(new WeakHashMap<ConfigStore, Set<String>>());

    private static final Map<ConfigStore, Boolean> MEMORY_DEBUG = Collections.synchronizedMap(new WeakHashMap<ConfigStore, Boolean>());

    private static final Map<ConfigStore, Boolean> MEMORY_GRADIENT = Collections.synchronizedMap(new WeakHashMap<ConfigStore, Boolean>());
    private static final Map<ConfigStore, Float> MEMORY_GRADIENT_SPEED = Collections.synchronizedMap(new WeakHashMap<ConfigStore, Float>());

    private static final Map<ConfigStore, String> MEMORY_GRADIENT_TARGET = Collections.synchronizedMap(new WeakHashMap<ConfigStore, String>());

    private static final Map<ConfigStore, String> MEMORY_SELECTED = Collections.synchronizedMap(new WeakHashMap<ConfigStore, String>());

    private static final Map<ConfigStore, Map<String, Float>> MEMORY_DETAIL_SCROLL = Collections.synchronizedMap(new WeakHashMap<ConfigStore, Map<String, Float>>());

    private ConfigUiState()
    {
    }

    static final class State
    {
        final Set<String> collapsed = new LinkedHashSet<String>();
        boolean debug;
        boolean gradient;
        float gradientSpeed = 1.0F;

        String gradientTarget = "";

        String selected = "";

        final Map<String, Float> detailScroll = new LinkedHashMap<String, Float>();
    }

    static State load(ConfigStore store)
    {
        final State out = new State();

        if (store == null)
        {
            return out;
        }

        if (!(store instanceof JsonConfigStore))
        {
            final Set<String> remembered = MEMORY.get(store);

            if (remembered != null)
            {
                out.collapsed.addAll(remembered);
            }

            final Boolean debug = MEMORY_DEBUG.get(store);
            out.debug = debug != null && debug.booleanValue();
            final Boolean gradient = MEMORY_GRADIENT.get(store);
            out.gradient = gradient != null && gradient.booleanValue();
            final Float speed = MEMORY_GRADIENT_SPEED.get(store);
            out.gradientSpeed = speed == null ? 1.0F : saneSpeed(speed.floatValue());
            final String target = MEMORY_GRADIENT_TARGET.get(store);
            out.gradientTarget = target == null ? "" : target;
            final String selected = MEMORY_SELECTED.get(store);
            out.selected = selected == null ? "" : selected;
            final Map<String, Float> scroll = MEMORY_DETAIL_SCROLL.get(store);
            if (scroll != null)
            {
                out.detailScroll.putAll(scroll);
            }
            return out;
        }

        final Path file = uiFile((JsonConfigStore) store);

        if (file == null || !Files.isRegularFile(file))
        {
            return out;
        }

        try
        {
            final Object parsed = Json.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));

            if (parsed instanceof Map)
            {
                final Map<?, ?> root = (Map<?, ?>) parsed;
                final Object rawCollapsed = root.get("collapsed");

                if (rawCollapsed instanceof List)
                {
                    for (final Object item : (List<?>) rawCollapsed)
                    {
                        if (item != null)
                        {
                            out.collapsed.add(String.valueOf(item));
                        }
                    }
                }

                final Object rawDebug = root.get("debug");
                out.debug = rawDebug instanceof Boolean ? ((Boolean) rawDebug).booleanValue()
                        : (rawDebug != null && "true".equalsIgnoreCase(String.valueOf(rawDebug)));

                final Object rawGradient = root.get("gradient");
                out.gradient = rawGradient instanceof Boolean ? ((Boolean) rawGradient).booleanValue()
                        : (rawGradient != null && "true".equalsIgnoreCase(String.valueOf(rawGradient)));

                final Object rawSpeed = root.get("gradientSpeed");

                if (rawSpeed instanceof Number)
                {
                    out.gradientSpeed = saneSpeed(((Number) rawSpeed).floatValue());
                }
                else if (rawSpeed != null)
                {
                    try
                    {
                        out.gradientSpeed = saneSpeed(Float.parseFloat(String.valueOf(rawSpeed)));
                    }
                    catch (Throwable ignored)
                    {

                    }
                }

                final Object rawTarget = root.get("gradientTarget");

                if (rawTarget != null)
                {
                    final String target = String.valueOf(rawTarget);
                    out.gradientTarget = target.length() <= 128 ? target : "";
                }

                final Object rawSelected = root.get("selected");

                if (rawSelected != null)
                {
                    final String selected = String.valueOf(rawSelected);
                    out.selected = selected.length() <= 128 ? selected : "";
                }

                final Object rawDetailScroll = root.get("detailScroll");

                if (rawDetailScroll instanceof Map)
                {
                    for (final Map.Entry<?, ?> entry : ((Map<?, ?>) rawDetailScroll).entrySet())
                    {
                        final String id = String.valueOf(entry.getKey());

                        if (id.length() <= 128 && entry.getValue() instanceof Number)
                        {
                            out.detailScroll.put(id, Float.valueOf(((Number) entry.getValue()).floatValue()));
                        }
                    }
                }
            }
        }
        catch (Throwable error)
        {
            LOG.warn("界面", "读状态", "无法解析界面状态 {}，已回落空状态 | 原因={}", file, error.getMessage());
        }

        return out;
    }

    static Set<String> loadCollapsed(ConfigStore store)
    {
        return load(store).collapsed;
    }

    static void save(ConfigStore store, Set<String> collapsed, boolean debug, boolean gradient, float gradientSpeed)
    {
        save(store, collapsed, debug, gradient, gradientSpeed, null);
    }

    static void save(ConfigStore store, Set<String> collapsed, boolean debug, boolean gradient, float gradientSpeed,
            String gradientTarget)
    {
        final State state = load(store);
        save(store, collapsed, debug, gradient, gradientSpeed, gradientTarget, state.selected, state.detailScroll);
    }

    static void save(ConfigStore store, Set<String> collapsed, boolean debug, boolean gradient, float gradientSpeed,
            String gradientTarget, String selected, Map<String, Float> detailScroll)
    {
        if (store == null)
        {
            return;
        }

        final Set<String> copy = new LinkedHashSet<String>();
        copy.addAll(collapsed == null ? Collections.<String>emptySet() : collapsed);
        final float speed = saneSpeed(gradientSpeed);
        final String target = gradientTarget == null
                ? (gradientTarget(store) == null ? "" : gradientTarget(store))
                : (gradientTarget.length() <= 128 ? gradientTarget : "");
        final String selectedSafe = selected == null ? "" : (selected.length() <= 128 ? selected : "");
        final Map<String, Float> scrollCopy = new LinkedHashMap<String, Float>();

        if (detailScroll != null)
        {
            for (final Map.Entry<String, Float> entry : detailScroll.entrySet())
            {
                if (entry.getKey() != null && entry.getKey().length() <= 128 && entry.getValue() != null)
                {
                    scrollCopy.put(entry.getKey(), entry.getValue());
                }
            }
        }

        if (!(store instanceof JsonConfigStore))
        {
            MEMORY.put(store, copy);
            MEMORY_DEBUG.put(store, Boolean.valueOf(debug));
            MEMORY_GRADIENT.put(store, Boolean.valueOf(gradient));
            MEMORY_GRADIENT_SPEED.put(store, Float.valueOf(speed));
            MEMORY_GRADIENT_TARGET.put(store, target);
            MEMORY_SELECTED.put(store, selectedSafe);
            MEMORY_DETAIL_SCROLL.put(store, scrollCopy);
            return;
        }

        final Path file = uiFile((JsonConfigStore) store);

        if (file == null)
        {
            return;
        }

        try
        {
            final List<Object> list = new ArrayList<Object>();
            list.addAll(copy);
            final Map<String, Object> root = new java.util.LinkedHashMap<String, Object>();
            root.put("collapsed", list);
            root.put("debug", Boolean.valueOf(debug));
            root.put("gradient", Boolean.valueOf(gradient));
            root.put("gradientSpeed", Float.valueOf(speed));
            root.put("gradientTarget", target);
            root.put("selected", selectedSafe);
            final Map<String, Object> scrollOut = new LinkedHashMap<String, Object>();
            scrollOut.putAll(scrollCopy);
            root.put("detailScroll", scrollOut);
            Files.createDirectories(file.getParent());
            final Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, Json.write(root).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        }
        catch (Throwable error)
        {
            LOG.warn("界面", "写状态", "写入界面状态 {} 失败 | 原因={}", file, error.getMessage());
        }
    }

    static void saveSelection(ConfigStore store, String selected, Map<String, Float> detailScroll)
    {
        final State state = load(store);
        save(store, state.collapsed, state.debug, state.gradient, state.gradientSpeed, state.gradientTarget, selected,
                detailScroll);
    }

    static void saveCollapsed(ConfigStore store, Set<String> collapsed)
    {
        final State state = load(store);
        save(store, collapsed, state.debug, state.gradient, state.gradientSpeed);
    }

    static void saveDebug(ConfigStore store, boolean debug)
    {
        final State state = load(store);
        save(store, state.collapsed, debug, state.gradient, state.gradientSpeed);
    }

    static void saveGradientSpeed(ConfigStore store, float speed)
    {
        final State state = load(store);
        save(store, state.collapsed, state.debug, state.gradient, speed, state.gradientTarget);
    }

    static void saveGradient(ConfigStore store, boolean gradient, float speed)
    {
        final State state = load(store);
        save(store, state.collapsed, state.debug, gradient, speed, state.gradientTarget);
    }

    static void saveGradient(ConfigStore store, boolean gradient, float speed, String target)
    {
        final State state = load(store);
        save(store, state.collapsed, state.debug, gradient, speed, target);
    }

    private static String gradientTarget(ConfigStore store)
    {
        if (store == null)
        {
            return "";
        }

        if (!(store instanceof JsonConfigStore))
        {
            final String target = MEMORY_GRADIENT_TARGET.get(store);
            return target == null ? "" : target;
        }

        final Path file = uiFile((JsonConfigStore) store);

        if (file == null || !Files.isRegularFile(file))
        {
            return "";
        }

        try
        {
            final Object parsed = Json.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));

            if (parsed instanceof Map)
            {
                final Object raw = ((Map<?, ?>) parsed).get("gradientTarget");
                final String target = raw == null ? "" : String.valueOf(raw);
                return target.length() <= 128 ? target : "";
            }
        }
        catch (Throwable ignored)
        {

        }

        return "";
    }

    private static float saneSpeed(float value)
    {
        if (Float.isNaN(value) || Float.isInfinite(value))
        {
            return 1.0F;
        }
        return Math.max(0.1F, Math.min(3.0F, value));
    }

    static Path uiFileForTest(ConfigStore store)
    {
        return store instanceof JsonConfigStore ? uiFile((JsonConfigStore) store) : null;
    }

    private static Path uiFile(JsonConfigStore store)
    {
        final Path config = store.file();

        if (config == null || config.getParent() == null)
        {
            return null;
        }

        String name = config.getFileName().toString();

        if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".json"))
        {
            name = name.substring(0, name.length() - 5);
        }

        return config.getParent().resolve(name + ".ui.json");
    }
}
