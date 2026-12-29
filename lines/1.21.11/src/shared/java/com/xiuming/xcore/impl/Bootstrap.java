package com.xiuming.xcore.impl;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import com.xiuming.xcore.XCore;
import com.xiuming.xcore.log.GateLevel;
import com.xiuming.xcore.log.Log;

public final class Bootstrap
{
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static volatile boolean started;
    private static volatile FileLogSink sink;

    private Bootstrap()
    {
    }

    public static void start(String loaderName, Path gameDir)
    {
        if (started)
        {
            return;
        }

        started = true;

        try
        {
            final Path logRoot = resolveLogRoot(gameDir);
            sink = new FileLogSink(logRoot);
            Log.install(sink, GateLevel.NORMAL);

            final Log core = Log.of("x-core");
            core.open(header(loaderName));
            core.info("启动", "装配", "X-Core {} (api {}) loader={} mc={} log={}",
                    Version.VERSION, XCore.API_VERSION, loaderName,
                    XCore.platform().minecraftVersion(), logRoot);
            core.flush();
        }
        catch (Throwable ignored)
        {

        }
    }

    public static void shutdown()
    {
        try
        {
            Log.of("x-core").flush();

            if (sink != null)
            {
                sink.closeAll();
            }
        }
        catch (Throwable ignored)
        {
        }
    }

    public static Path resolveLogRoot(Path gameDir)
    {
        final String override = System.getProperty("xcore.logDir");

        if (override != null && !override.isBlank())
        {
            return Path.of(override).resolve("X-Log");
        }

        return gameDir.resolve("X-Log");
    }

    private static String header(String loaderName)
    {
        final String nl = System.lineSeparator();
        final StringBuilder out = new StringBuilder(320);
        out.append("==================== X-Core 日志 ====================").append(nl);
        out.append("启动时间: ").append(LocalDateTime.now().format(TS)).append(nl);
        out.append("游戏版本: ").append(XCore.platform().minecraftVersion()).append(nl);
        out.append("加载器: ").append(loaderName).append(nl);
        out.append("X-Core: ").append(Version.VERSION).append(" (api ").append(XCore.API_VERSION).append(')').append(nl);
        out.append("=====================================================").append(nl);
        return out.toString();
    }
}
