package com.xiuming.xcore.client;

import java.nio.file.Path;

import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.JsonConfigStore;
import com.xiuming.xcore.log.Log;

public final class DemoConfig
{
    private static final Log LOG = Log.of("xcore");
    private static ConfigStore store;

    private DemoConfig()
    {
    }

    public static synchronized void init(Path gameDir)
    {
        if (store != null)
        {
            return;
        }

        final Path file = gameDir.resolve("config").resolve("xcore").resolve("xcore_demo.json");
        final JsonConfigStore created = new JsonConfigStore(DemoSchema.create(), file);
        created.load();
        store = created;
        ConfigUiSettings.init(gameDir, store);

        LOG.info("config", "load", "demo schema ready, file={0}", file);
    }

    public static ConfigStore store()
    {
        if (store == null)
        {
            throw new IllegalStateException("DemoConfig.init 未调用");
        }

        return store;
    }
}
