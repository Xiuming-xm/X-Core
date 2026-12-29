package com.xiuming.xcore.client.script;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.xiuming.xcore.config.Json;
import com.xiuming.xcore.log.Log;
import com.xiuming.xcore.script.ScriptDef;

public final class ScriptStore
{
    private static final Log LOG = Log.of("xcore");
    private static final List<ScriptDef> SCRIPTS = new ArrayList<ScriptDef>();
    private static final Map<String, Map<String, Object>> UI = new LinkedHashMap<String, Map<String, Object>>();
    private static Path dir;
    private static Path importDir;
    private static Path exportDir;
    private static Path uiFile;
    private static boolean initialized;
    private static String lastNotice = "";

    private ScriptStore()
    {
    }

    public static synchronized void init(Path gameDir)
    {
        if (initialized)
        {
            return;
        }

        initialized = true;
        dir = gameDir.resolve("config").resolve("xcore").resolve("scripts");
        importDir = dir.resolve("import");
        exportDir = dir.resolve("export");
        uiFile = gameDir.resolve("config").resolve("xcore").resolve("scripts.ui.json");

        try
        {
            Files.createDirectories(dir);
            Files.createDirectories(importDir);
            Files.createDirectories(exportDir);
        }
        catch (IOException error)
        {
            LOG.warn("script", "init", "cannot create script dirs: {0}", error.getMessage());
        }

        reload();
        loadUi();
    }

    public static synchronized Path dir()
    {
        return dir;
    }

    public static synchronized Path importDir()
    {
        return importDir;
    }

    public static synchronized Path exportDir()
    {
        return exportDir;
    }

    public static synchronized void reload()
    {
        SCRIPTS.clear();

        if (dir == null)
        {
            return;
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.json"))
        {
            for (final Path file : stream)
            {
                loadFile(file);
            }
        }
        catch (IOException error)
        {
            LOG.warn("script", "reload", "cannot list scripts: {0}", error.getMessage());
        }

        SCRIPTS.sort(Comparator.comparing(ScriptDef::id));
    }

    @SuppressWarnings("unchecked")
    private static void loadFile(Path file)
    {
        try
        {
            final String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            final Object parsed = Json.parse(text);

            if (!(parsed instanceof Map))
            {
                LOG.warn("script", "load", "not an object: {0}", file.getFileName());
                return;
            }

            final ScriptDef def = ScriptDef.fromMap((Map<String, Object>) parsed);
            final String fileName = file.getFileName().toString();
            String base = fileName.substring(0, fileName.length() - 5);

            if (def.id().trim().isEmpty())
            {
                def.setId(base);
            }

            if (!fileName.equals(def.id() + ".json"))
            {
                LOG.warn("script", "load", "id {0} does not match file {1}", def.id(), fileName);
            }

            if (def.format() > ScriptDef.FORMAT)
            {
                LOG.warn("script", "load", "format {0} is newer than supported {1}: {2}", def.format(), ScriptDef.FORMAT, fileName);
            }

            if (find(def.id()) != null)
            {
                LOG.warn("script", "load", "duplicate script id {0}, skipped {1}", def.id(), fileName);
                return;
            }

            SCRIPTS.add(def);
        }
        catch (Throwable error)
        {
            LOG.warn("script", "load", "cannot load {0}: {1}", file.getFileName(), error.getMessage());
        }
    }

    public static synchronized List<ScriptDef> all()
    {
        return new ArrayList<ScriptDef>(SCRIPTS);
    }

    public static synchronized ScriptDef find(String id)
    {
        if (id == null)
        {
            return null;
        }

        for (final ScriptDef def : SCRIPTS)
        {
            if (id.equals(def.id()))
            {
                return def;
            }
        }

        return null;
    }

    public static synchronized ScriptDef createNew(String name)
    {
        return createNew(name, false);
    }

    public static synchronized ScriptDef createNewLegacy(String name)
    {
        return createNew(name, true);
    }

    private static synchronized ScriptDef createNew(String name, boolean legacy)
    {
        String id = "";

        if (name != null)
        {
            final StringBuilder sb = new StringBuilder();

            for (final char c : name.toLowerCase(java.util.Locale.ROOT).toCharArray())
            {
                if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9'))
                {
                    sb.append(c);
                }
                else if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '_')
                {
                    sb.append('_');
                }
            }

            id = sb.toString().replaceAll("_+$", "");
        }

        if (id.isEmpty() || !ScriptDef.validId(id))
        {
            id = "script";
        }

        String unique = id;
        int n = 2;

        while (find(unique) != null || Files.exists(dir.resolve(unique + ".json")))
        {
            unique = id + "_" + n++;
        }

        final ScriptDef def = legacy ? ScriptDef.create(unique, name == null || name.trim().isEmpty() ? unique : name)
                : ScriptDef.createFlow(unique, name == null || name.trim().isEmpty() ? unique : name);

        if (!write(def))
        {
            return null;
        }

        SCRIPTS.add(def);
        SCRIPTS.sort(Comparator.comparing(ScriptDef::id));
        return def;
    }

    public static synchronized ScriptDef createWithId(String id, String name)
    {
        return createWithId(id, name, false);
    }

    public static synchronized ScriptDef createLegacyWithId(String id, String name)
    {
        return createWithId(id, name, true);
    }

    private static synchronized ScriptDef createWithId(String id, String name, boolean legacy)
    {
        if (id == null || !ScriptDef.validId(id) || find(id) != null || Files.exists(dir.resolve(id + ".json")))
        {
            return null;
        }

        final ScriptDef def = legacy ? ScriptDef.create(id, name == null || name.trim().isEmpty() ? id : name)
                : ScriptDef.createFlow(id, name == null || name.trim().isEmpty() ? id : name);

        if (!write(def))
        {
            return null;
        }

        SCRIPTS.add(def);
        SCRIPTS.sort(Comparator.comparing(ScriptDef::id));
        return def;
    }

    public static synchronized boolean save(ScriptDef def)
    {
        if (def == null)
        {
            return false;
        }

        if (!write(def))
        {
            return false;
        }

        if (find(def.id()) == null)
        {
            SCRIPTS.add(def);
        }

        SCRIPTS.sort(Comparator.comparing(ScriptDef::id));
        return true;
    }

    private static boolean write(ScriptDef def)
    {
        try
        {
            Files.createDirectories(dir);
            final Path target = dir.resolve(def.id() + ".json");
            final Path tmp = dir.resolve(def.id() + ".json.tmp");
            Files.write(tmp, Json.write(def.toMap()).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            return true;
        }
        catch (IOException error)
        {
            lastNotice = ScriptUi.tr("xcore.script.text.7b1be8c492") + error.getMessage();
            LOG.warn("script", "save", "cannot save {0}: {1}", def.id(), error.getMessage());
            return false;
        }
    }

    public static synchronized boolean rename(ScriptDef def, String newId)
    {
        if (def == null || newId == null || !ScriptDef.validId(newId))
        {
            lastNotice = ScriptUi.tr("xcore.script.text.42516795d5");
            return false;
        }

        if (newId.equals(def.id()))
        {
            return true;
        }

        if (find(newId) != null || Files.exists(dir.resolve(newId + ".json")))
        {
            lastNotice = ScriptUi.tr("xcore.script.text.1c6f2e2c89") + newId;
            return false;
        }

        final String oldId = def.id();

        try
        {
            Files.move(dir.resolve(oldId + ".json"), dir.resolve(newId + ".json"), StandardCopyOption.REPLACE_EXISTING);
        }
        catch (IOException error)
        {
            lastNotice = ScriptUi.tr("xcore.script.text.d49bbe7d67") + error.getMessage();
            return false;
        }

        def.setId(newId);

        if (def.name().equals(oldId))
        {
            def.setName(newId);
        }

        if (UI.containsKey(oldId))
        {
            UI.put(newId, UI.remove(oldId));
            saveUi();
        }

        write(def);
        SCRIPTS.sort(Comparator.comparing(ScriptDef::id));
        return true;
    }

    public static synchronized boolean delete(String id)
    {
        final ScriptDef def = find(id);

        if (def == null)
        {
            return false;
        }

        try
        {
            Files.deleteIfExists(dir.resolve(id + ".json"));
        }
        catch (IOException error)
        {
            lastNotice = ScriptUi.tr("xcore.script.text.5a5a8a09cc") + error.getMessage();
            return false;
        }

        SCRIPTS.remove(def);
        UI.remove(id);
        saveUi();
        return true;
    }

    public static synchronized List<String> importFiles()
    {
        final List<String> out = new ArrayList<String>();

        if (importDir == null)
        {
            return out;
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(importDir, "*.json"))
        {
            for (final Path file : stream)
            {
                out.add(file.getFileName().toString());
            }
        }
        catch (IOException error)
        {
            LOG.warn("script", "import", "cannot list imports: {0}", error.getMessage());
        }

        out.sort(String::compareTo);
        return out;
    }

    @SuppressWarnings("unchecked")
    public static synchronized String importFile(String fileName)
    {
        try
        {
            final Path file = importDir.resolve(fileName);
            final String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            final Object parsed = Json.parse(text);

            if (!(parsed instanceof Map))
            {
                return ScriptUi.tr("xcore.script.text.e62e8f7a92");
            }

            final ScriptDef def = ScriptDef.fromMap((Map<String, Object>) parsed);

            if (def.format() > ScriptDef.FORMAT)
            {
                return ScriptUi.tr("xcore.script.text.e781f61ebd") + def.format() + ScriptUi.tr("xcore.script.text.5ed56e3d1c") + ScriptDef.FORMAT + ScriptUi.tr("xcore.script.text.c2f8267ea4");
            }

            if (def.nodes().isEmpty())
            {
                return ScriptUi.tr("xcore.script.text.e35b14ae27");
            }

            String id = ScriptDef.validId(def.id()) ? def.id() : "imported";

            if (find(id) != null || Files.exists(dir.resolve(id + ".json")))
            {
                final String base = id;
                int n = 2;

                while (find(base + "_" + n) != null || Files.exists(dir.resolve(base + "_" + n + ".json")))
                {
                    n++;
                }

                id = base + "_" + n;
            }

            def.setId(id);
            final ScriptDef created = def.structured() ? createWithId(id, def.name().trim().isEmpty() ? id : def.name())
                    : createLegacyWithId(id, def.name().trim().isEmpty() ? id : def.name());

            if (created == null)
            {
                return ScriptUi.tr("xcore.script.text.3f5c5a135d") + id;
            }

            created.setDescription(def.description());
            created.setEnabled(false);
            created.setTriggerKey(def.triggerKey());
            created.setTriggerSettings(def.triggerSettings());
            created.setStopKey(def.stopKey());
            created.stocks().addAll(def.stocks());
            created.machines().addAll(def.machines());
            created.variables().addAll(def.variables());

            if (def.structured())
            {
                created.setFlow(def.flow().copy());
            }
            else
            {
                created.nodes().clear();
                created.nodes().addAll(def.nodes());
            }

            write(created);
            return ScriptUi.tr("xcore.script.text.b3099af7be") + fileName + " → " + id;
        }
        catch (Throwable error)
        {
            return ScriptUi.tr("xcore.script.text.aeec838ca4") + error.getMessage();
        }
    }

    public static synchronized String exportScript(ScriptDef def)
    {
        if (def == null)
        {
            return ScriptUi.tr("xcore.script.text.de1dbd4254");
        }

        try
        {
            Files.createDirectories(exportDir);
            final Path target = exportDir.resolve(def.id() + ".json");
            Files.write(target, Json.write(def.toMap()).getBytes(StandardCharsets.UTF_8));
            return ScriptUi.tr("xcore.script.text.14beb552b0") + target;
        }
        catch (IOException error)
        {
            return ScriptUi.tr("xcore.script.text.38ab583870") + error.getMessage();
        }
    }

    public static synchronized String lastNotice()
    {
        return lastNotice;
    }

    public static synchronized Map<String, Object> uiFor(String scriptId)
    {
        Map<String, Object> map = UI.get(scriptId);

        if (map == null)
        {
            map = new LinkedHashMap<String, Object>();
            UI.put(scriptId, map);
        }

        return map;
    }

    public static synchronized double uiNumber(String scriptId, String key, double fallback)
    {
        final Object value = uiFor(scriptId).get(key);

        if (value instanceof Number)
        {
            return ((Number) value).doubleValue();
        }

        return fallback;
    }

    public static synchronized void setUi(String scriptId, String key, Object value)
    {
        if (value == null)
        {
            uiFor(scriptId).remove(key);
        }
        else
        {
            uiFor(scriptId).put(key, value);
        }

        saveUi();
    }

    private static void loadUi()
    {
        UI.clear();

        try
        {
            if (uiFile == null || !Files.isRegularFile(uiFile))
            {
                return;
            }

            final Object parsed = Json.parse(new String(Files.readAllBytes(uiFile), StandardCharsets.UTF_8));

            if (parsed instanceof Map)
            {
                for (final Map.Entry<?, ?> e : ((Map<?, ?>) parsed).entrySet())
                {
                    if (e.getValue() instanceof Map)
                    {
                        @SuppressWarnings("unchecked")
                        final Map<String, Object> map = (Map<String, Object>) e.getValue();
                        UI.put(String.valueOf(e.getKey()), new LinkedHashMap<String, Object>(map));
                    }
                }
            }
        }
        catch (Throwable error)
        {
            LOG.warn("script", "ui", "cannot load ui sidecar: {0}", error.getMessage());
        }
    }

    public static synchronized void saveUi()
    {
        if (uiFile == null)
        {
            return;
        }

        try
        {
            Files.createDirectories(uiFile.getParent());
            Files.write(uiFile, Json.write(UI).getBytes(StandardCharsets.UTF_8));
        }
        catch (IOException error)
        {
            LOG.warn("script", "ui", "cannot save ui sidecar: {0}", error.getMessage());
        }
    }
}
