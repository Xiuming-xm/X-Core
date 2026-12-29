package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.highlight.HighlightLabelSink;
import com.xiuming.xcore.highlight.HighlightLabelSpec;

import net.minecraft.client.Minecraft;

public final class HighlightLabels implements HighlightLabelSink
{
    public static final HighlightLabels INSTANCE = new HighlightLabels();
    public static final int MAX_LABELS = 1024;
    private static final long TICK_MS = 50L;
    public static final String CONFIG_ENABLED = "highlight.label.enabled";
    public static final String CONFIG_DURATION = "highlight.label.duration_ms";
    public static final String CONFIG_ALPHA = "highlight.label.alpha";

    private static final class Entry
    {
        final HighlightLabelSpec spec;
        final long expiresAtTick;

        Entry(HighlightLabelSpec spec, long expiresAtTick)
        {
            this.spec = spec;
            this.expiresAtTick = expiresAtTick;
        }
    }

    private final List<Entry> entries = new ArrayList<Entry>();
    private long clockTicks;
    private String lastWorldKey = "";

    private HighlightLabels()
    {
    }

    public static boolean isEnabled()
    {
        final ConfigStore store = DemoConfig.store();

        try
        {
            return store != null && store.get(CONFIG_ENABLED).asBoolean();
        }
        catch (Throwable ignored)
        {
            return false;
        }
    }

    public static long defaultDurationMs()
    {
        final ConfigStore store = DemoConfig.store();

        try
        {
            return store == null ? 3000L : Math.max(1L, Math.round(store.get(CONFIG_DURATION).asDouble()));
        }
        catch (Throwable ignored)
        {
            return 3000L;
        }
    }

    public static int defaultAlpha()
    {
        final ConfigStore store = DemoConfig.store();

        try
        {
            return store == null ? 220 : Math.max(0, Math.min(255, (int) Math.round(store.get(CONFIG_ALPHA).asDouble())));
        }
        catch (Throwable ignored)
        {
            return 220;
        }
    }

    @Override
    public void submit(HighlightLabelSpec spec)
    {
        if (spec == null || spec.isEmpty() || !isEnabled())
        {
            return;
        }

        final long durationMs = spec.durationMs() > 0L ? spec.durationMs() : defaultDurationMs();
        final long ttl = Math.max(1L, (durationMs + TICK_MS - 1L) / TICK_MS);
        final long expiresAt = this.clockTicks + ttl;

        for (int i = 0; i < this.entries.size(); i++)
        {
            final Entry entry = this.entries.get(i);

            if (sameAnchor(entry.spec, spec))
            {
                this.entries.set(i, new Entry(spec, expiresAt));
                return;
            }
        }

        if (this.entries.size() >= MAX_LABELS)
        {
            this.entries.remove(0);
        }

        this.entries.add(new Entry(spec, expiresAt));
    }

    private static boolean sameAnchor(HighlightLabelSpec a, HighlightLabelSpec b)
    {
        return a.anchorX() == b.anchorX() && a.anchorY() == b.anchorY() && a.anchorZ() == b.anchorZ()
                && a.scope().equals(b.scope());
    }

    @Override
    public void clear()
    {
        this.entries.clear();
    }

    @Override
    public void clearScope(String scope)
    {
        if (scope == null)
        {
            return;
        }

        final Iterator<Entry> it = this.entries.iterator();

        while (it.hasNext())
        {
            if (scope.equals(it.next().spec.scope()))
            {
                it.remove();
            }
        }
    }

    public void tick(Minecraft minecraft)
    {
        this.clockTicks++;

        if (!isEnabled())
        {
            if (!this.entries.isEmpty())
            {
                this.entries.clear();
            }

            this.lastWorldKey = "";
            return;
        }

        final String worldKey;

        try
        {
            worldKey = minecraft == null || minecraft.level == null
                    ? "" : minecraft.level.dimension().identifier().toString();
        }
        catch (Throwable ignored)
        {
            return;
        }

        if (!worldKey.equals(this.lastWorldKey))
        {
            this.entries.clear();
            this.lastWorldKey = worldKey;
        }

        if (this.entries.isEmpty())
        {
            return;
        }

        final Iterator<Entry> it = this.entries.iterator();

        while (it.hasNext())
        {
            if (it.next().expiresAtTick <= this.clockTicks)
            {
                it.remove();
            }
        }
    }

    public List<HighlightLabelSpec> snapshot()
    {
        final int size = this.entries.size();

        if (size == 0)
        {
            return java.util.Collections.emptyList();
        }

        final List<HighlightLabelSpec> out = new ArrayList<HighlightLabelSpec>(size);

        for (int i = 0; i < size; i++)
        {
            out.add(this.entries.get(i).spec);
        }

        return out;
    }

    public int size()
    {
        return this.entries.size();
    }

    public long clockTicks()
    {
        return this.clockTicks;
    }
}
