package com.xiuming.xcore.client;

import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.xiuming.xcore.config.ConfigText;

import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ConfigTextBridge
{
    private static final Logger LOGGER = LoggerFactory.getLogger("X-Core");

    private static final String NAMESPACE = "xcore";

    private static volatile Map<String, String> fallback;

    private static final Map<String, Map<String, String>> PLUGIN_FALLBACK = new java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>();

    private ConfigTextBridge()
    {
    }

    public static void install()
    {
        ConfigText.install(key ->
        {

            final String value = fallbackMap().get(key);
            if (value != null)
            {
                return value;
            }

            final String plugin = pluginFallback(key);
            if (plugin != null)
            {
                return plugin;
            }

            try
            {
                final Language language = Language.getInstance();
                if (language != null && language.has(key))
                {
                    return language.getOrDefault(key);
                }
            }
            catch (Throwable t)
            {
                logFailureOnce("Language lookup failed", t);
            }

            return null;
        });

        LOGGER.info("[X-Core] ConfigTextBridge installed (Language + resource-pack fallback)");
    }

    private static Map<String, String> fallbackMap()
    {
        Map<String, String> result = fallback;
        if (result != null)
        {
            return result;
        }

        synchronized (ConfigTextBridge.class)
        {
            result = fallback;
            if (result != null)
            {
                return result;
            }

            result = Collections.emptyMap();
            try
            {
                final Minecraft mc = Minecraft.getInstance();
                final ResourceManager manager = mc.getResourceManager();
                final String lang = currentLanguageCode(mc);

                Map<String, String> chosen = loadLang(manager, "zh_cn");
                String source = chosen.isEmpty() ? "" : "zh_cn";
                if (chosen.isEmpty() && !"zh_cn".equals(lang))
                {
                    chosen = loadLang(manager, lang);
                    source = chosen.isEmpty() ? "" : lang;
                }
                if (chosen.isEmpty())
                {
                    chosen = loadLang(manager, "en_us");
                    source = chosen.isEmpty() ? "" : "en_us";
                }

                if (!chosen.isEmpty())
                {
                    result = chosen;
                    LOGGER.info("[X-Core] language fallback loaded: {} keys from lang={}", chosen.size(), source);
                }
                else
                {
                    LOGGER.warn("[X-Core] language fallback empty; config labels may show raw keys");
                }
            }
            catch (Throwable t)
            {
                logFailureOnce("language fallback load failed", t);
            }

            fallback = result;
            return result;
        }
    }

    private static String currentLanguageCode(Minecraft mc)
    {
        try
        {
            final String code = mc.options.languageCode;
            return code == null || code.isEmpty() ? "en_us" : code;
        }
        catch (Throwable ignored)
        {
            return "en_us";
        }
    }

    private static String pluginFallback(String key)
    {
        final int dot = key.indexOf('.');
        if (dot <= 0)
        {
            return null;
        }

        final String namespace = key.substring(0, dot);
        if (NAMESPACE.equals(namespace))
        {
            return null;
        }

        Map<String, String> map = PLUGIN_FALLBACK.get(namespace);
        if (map == null)
        {
            map = loadPluginLang(namespace);
            PLUGIN_FALLBACK.put(namespace, map);
        }

        return map.get(key);
    }

    private static Map<String, String> loadPluginLang(String namespace)
    {
        try
        {
            final Minecraft mc = Minecraft.getInstance();
            final ResourceManager manager = mc == null ? null : mc.getResourceManager();
            final String lang = currentLanguageCode(mc);
            Map<String, String> chosen = manager == null ? Collections.<String, String>emptyMap()
                    : loadLang(manager, namespace, "zh_cn");
            if (chosen.isEmpty() && !"zh_cn".equals(lang) && manager != null)
            {
                chosen = loadLang(manager, namespace, lang);
            }
            if (chosen.isEmpty() && manager != null)
            {
                chosen = loadLang(manager, namespace, "en_us");
            }
            if (chosen.isEmpty())
            {

                chosen = loadClasspathLang(namespace, "zh_cn");
            }
            if (chosen.isEmpty())
            {
                chosen = loadClasspathLang(namespace, "en_us");
            }
            return chosen;
        }
        catch (Throwable t)
        {
            logFailureOnce("failed to load plugin language for " + namespace, t);
            return Collections.emptyMap();
        }
    }

    private static Map<String, String> loadLang(ResourceManager manager, String namespace, String lang)
    {
        final ResourceLocation id = new ResourceLocation(namespace, "lang/" + lang + ".json");
        try
        {
            final List<Resource> stack = manager.getResourceStack(id);
            if (stack == null || stack.isEmpty())
            {
                return Collections.emptyMap();
            }

            final Resource resource = stack.get(stack.size() - 1);
            try (InputStream in = resource.open())
            {
                return LangJson.parse(in);
            }
        }
        catch (Throwable t)
        {
            logFailureOnce("failed to read " + id, t);
            return Collections.emptyMap();
        }
    }

    private static Map<String, String> loadClasspathLang(String namespace, String lang)
    {
        final String path = "/assets/" + namespace + "/lang/" + lang + ".json";
        try (InputStream in = ConfigTextBridge.class.getResourceAsStream(path))
        {
            if (in == null)
            {
                return Collections.emptyMap();
            }

            return LangJson.parse(in);
        }
        catch (Throwable t)
        {
            return Collections.emptyMap();
        }
    }

    private static Map<String, String> loadClasspathLang(String lang)
    {
        final String path = "/assets/" + NAMESPACE + "/lang/" + lang + ".json";
        try (InputStream in = ConfigTextBridge.class.getResourceAsStream(path))
        {
            if (in == null)
            {
                return Collections.emptyMap();
            }

            return LangJson.parse(in);
        }
        catch (Throwable t)
        {
            logFailureOnce("failed to read classpath " + path, t);
            return Collections.emptyMap();
        }
    }

    private static Map<String, String> loadLang(ResourceManager manager, String lang)
    {
        final Map<String, String> fromJar = loadClasspathLang(lang);
        if (!fromJar.isEmpty())
        {
            return fromJar;
        }

        final ResourceLocation id = new ResourceLocation(NAMESPACE, "lang/" + lang + ".json");
        final List<Resource> stack = manager.getResourceStack(id);
        if (stack == null || stack.isEmpty())
        {
            return Collections.emptyMap();
        }

        final Resource resource = stack.get(stack.size() - 1);
        try
        {
            return LangJson.parse(resource.open());
        }
        catch (Throwable t)
        {
            logFailureOnce("failed to parse " + id, t);
            return Collections.emptyMap();
        }
    }

    private static volatile boolean loggedFailure;

    private static void logFailureOnce(String what, Throwable t)
    {
        if (!loggedFailure)
        {
            loggedFailure = true;
            LOGGER.warn("[X-Core] ConfigTextBridge {}; config labels may show raw keys", what, t);
        }
    }
}
