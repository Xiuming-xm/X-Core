package com.xiuming.xcore.impl;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.xiuming.xcore.log.LogLevel;
import com.xiuming.xcore.log.LogSink;

public class FileLogSink implements LogSink
{
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Map<String, BufferedWriter> writers = new ConcurrentHashMap<String, BufferedWriter>();
    private final Path root;

    public FileLogSink(Path root)
    {
        this.root = root;
    }

    @Override
    public boolean open(String ownerId, String header)
    {
        try
        {
            if (this.root == null)
            {
                return false;
            }

            Files.createDirectories(this.root);
            final Path file = this.root.resolve(safe(ownerId) + ".log");
            final BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);

            writer.write(header == null ? "" : header);
            writer.flush();
            this.writers.put(ownerId, writer);
            return true;
        }
        catch (Throwable ignored)
        {
            return false;
        }
    }

    @Override
    public void write(String ownerId, LogLevel level, String feature, String step, String text)
    {
        final BufferedWriter writer = this.writers.get(ownerId);

        if (writer == null)
        {
            return;
        }

        synchronized (writer)
        {
            try
            {
                writer.write('[');
                writer.write(LocalDateTime.now().format(TIME));
                writer.write("] [");
                writer.write(level.name());
                writer.write("] [");
                writer.write(blank(feature));
                writer.write("] ");
                writer.write(blank(step));
                writer.write(" | ");
                writer.write(text == null ? "" : text);
                writer.write(System.lineSeparator());
                writer.flush();
            }
            catch (IOException ignored)
            {

            }
        }
    }

    @Override
    public void flush(String ownerId)
    {
        final BufferedWriter writer = this.writers.get(ownerId);

        if (writer != null)
        {
            synchronized (writer)
            {
                try
                {
                    writer.flush();
                }
                catch (IOException ignored)
                {
                }
            }
        }
    }

    public void closeAll()
    {
        for (final BufferedWriter writer : this.writers.values())
        {
            try
            {
                writer.close();
            }
            catch (IOException ignored)
            {
            }
        }

        this.writers.clear();
    }

    private static String safe(String ownerId)
    {
        return String.valueOf(ownerId).replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static String blank(String value)
    {
        return value == null || value.isBlank() ? "-" : value;
    }
}
