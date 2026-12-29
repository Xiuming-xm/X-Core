package com.xiuming.xcore.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ConfigScreens
{
    public static final class Entry
    {
        private final String modId;
        private final ConfigStore store;

        private Entry(String modId, ConfigStore store)
        {
            this.modId = modId;
            this.store = store;
        }

        public String modId()
        {
            return this.modId;
        }

        public ConfigStore store()
        {
            return this.store;
        }
    }

    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<String, Entry>();

    private ConfigScreens()
    {
    }

    public static synchronized void register(ConfigStore store)
    {
        if (store == null || store.schema() == null)
        {
            return;
        }

        final String ownerId = store.schema().ownerId();

        if (ownerId == null || ownerId.isEmpty())
        {
            return;
        }

        ENTRIES.put(ownerId, new Entry(ownerId, store));
    }

    public static synchronized void unregister(ConfigStore store)
    {
        if (store == null)
        {
            return;
        }

        if (store.schema() != null)
        {
            final Entry current = ENTRIES.get(store.schema().ownerId());

            if (current != null && current.store == store)
            {
                ENTRIES.remove(current.modId);
            }
        }
    }

    public static synchronized Entry find(String modId)
    {
        return modId == null ? null : ENTRIES.get(modId);
    }

    public static synchronized List<Entry> all()
    {
        return new ArrayList<Entry>(ENTRIES.values());
    }

    public static String displayName(ConfigStore store)
    {
        if (store == null || store.schema() == null)
        {
            return "";
        }

        return GeneralOptions.displayName(store.schema().ownerId());
    }

    public static synchronized void clear()
    {
        ENTRIES.clear();
    }
}
