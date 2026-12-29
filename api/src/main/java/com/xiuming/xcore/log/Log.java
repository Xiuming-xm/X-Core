package com.xiuming.xcore.log;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public final class Log
{
    private static volatile LogSink sink = LogSink.NONE;
    private static volatile GateLevel gate = GateLevel.NORMAL;

    private final String ownerId;
    private final Set<String> onceKeys = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<String, String> lastStates = new ConcurrentHashMap<String, String>();
    private final AtomicBoolean opened = new AtomicBoolean(false);

    private Log(String ownerId)
    {
        this.ownerId = ownerId;
    }

    public static Log of(String ownerId)
    {
        return new Log(ownerId == null || ownerId.isBlank() ? "unknown" : ownerId);
    }

    public static void install(LogSink newSink, GateLevel newGate)
    {
        sink = newSink == null ? LogSink.NONE : newSink;
        gate = newGate == null ? GateLevel.NORMAL : newGate;
    }

    public static GateLevel gate()
    {
        return gate;
    }

    public static void setGate(GateLevel value)
    {
        gate = value == null ? GateLevel.NORMAL : value;
    }

    public String ownerId()
    {
        return this.ownerId;
    }

    public void open(String header)
    {
        if (this.opened.compareAndSet(false, true))
        {
            try
            {
                sink.open(this.ownerId, header);
            }
            catch (Throwable ignored)
            {

            }
        }
    }

    public void info(String feature, String step, String message, Object... args)
    {
        this.write(LogLevel.INFO, feature, step, message, null, args);
    }

    public void warn(String feature, String step, String message, Object... args)
    {
        this.write(LogLevel.WARN, feature, step, message, null, args);
    }

    public void debug(String feature, String step, String message, Object... args)
    {
        this.write(LogLevel.DEBUG, feature, step, message, null, args);
    }

    public void trace(String feature, String step, String message, Object... args)
    {
        this.write(LogLevel.TRACE, feature, step, message, null, args);
    }

    public void error(String feature, String step, String message, Object... args)
    {
        this.write(LogLevel.ERROR, feature, step, message, null, args);
    }

    public void error(String feature, String step, String message, Throwable throwable, Object... args)
    {
        this.write(LogLevel.ERROR, feature, step, message, throwable, args);
    }

    public void once(String key, String feature, String step, String message, Object... args)
    {
        if (this.onceKeys.add(key))
        {
            this.debug(feature, step, message, args);
        }
    }

    public void onStateChange(String key, String feature, String step, Object state, String message, Object... args)
    {
        if (this.stateChanged(key, state))
        {
            this.info(feature, step, message, args);
        }
    }

    public boolean stateChanged(String key, Object state)
    {
        final String now = String.valueOf(state);
        return !now.equals(this.lastStates.put(key, now));
    }

    public boolean isDebugEnabled()
    {
        return gate.allows(LogLevel.DEBUG);
    }

    public boolean isTraceEnabled()
    {
        return gate.allows(LogLevel.TRACE);
    }

    public void flush()
    {
        try
        {
            sink.flush(this.ownerId);
        }
        catch (Throwable ignored)
        {
        }
    }

    private void write(LogLevel level, String feature, String step, String message, Throwable throwable, Object... args)
    {
        try
        {
            if (!gate.allows(level))
            {
                return;
            }

            String text = format(message, args);

            if (throwable != null)
            {
                text = text + " | " + blame(throwable);
            }

            sink.write(this.ownerId, level, feature, step, text);
        }
        catch (Throwable ignored)
        {

        }
    }

    public static String blame(Throwable throwable)
    {
        try
        {
            final StackTraceElement[] frames = throwable.getStackTrace();
            final String type = throwable.getClass().getName();
            final String detail = throwable.getMessage() == null ? "" : throwable.getMessage();

            if (frames == null || frames.length == 0)
            {
                return "责任方=未知 异常=" + type + (detail.isEmpty() ? "" : " " + detail);
            }

            final String top = frames[0].getClassName();
            final String owner;

            if (top.startsWith("com.xiuming."))
            {
                owner = "X 系列模组";
            }
            else if (top.startsWith("net.minecraft.") || top.startsWith("com.mojang."))
            {
                owner = "原版 Minecraft";
            }
            else if (top.startsWith("net.fabricmc.") || top.startsWith("net.neoforged."))
            {
                owner = "加载器";
            }
            else
            {
                owner = "外部模组";
            }

            return "责任方=" + owner + " 异常=" + type + (detail.isEmpty() ? "" : ": " + detail) + " 顶层帧=" + top;
        }
        catch (Throwable ignored)
        {
            return "责任方=未知";
        }
    }

    private static String format(String message, Object[] args)
    {
        if (message == null)
        {
            return "";
        }

        if (args == null || args.length == 0)
        {
            return message;
        }

        final StringBuilder out = new StringBuilder(message.length() + 32);
        int cursor = 0;
        int argIndex = 0;

        while (cursor < message.length())
        {
            final int brace = message.indexOf("{}", cursor);

            if (brace < 0 || argIndex >= args.length)
            {
                out.append(message, cursor, message.length());
                break;
            }

            out.append(message, cursor, brace);
            out.append(String.valueOf(args[argIndex++]));
            cursor = brace + 2;
        }

        return out.toString();
    }
}
