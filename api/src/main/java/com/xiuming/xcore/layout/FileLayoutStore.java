package com.xiuming.xcore.layout;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.xiuming.xcore.hud.HudPlacement;

public final class FileLayoutStore implements LayoutStore
{
    private final Path file;
    private final String ownerId;
    private final List<ComponentSpec> specs;
    private final Map<String, ComponentSpec> specById = new LinkedHashMap<String, ComponentSpec>();
    private final List<Runnable> listeners = new ArrayList<Runnable>();
    private Map<String, ComponentPlacement> stored = new LinkedHashMap<String, ComponentPlacement>();
    private List<String> orphans = new ArrayList<String>();
    private ResolvedLayout resolved;

    public FileLayoutStore(Path file, String ownerId, List<ComponentSpec> specs)
    {
        this.file = file;
        this.ownerId = ownerId == null ? "" : ownerId;
        this.specs = new ArrayList<ComponentSpec>(specs == null ? java.util.Collections.<ComponentSpec>emptyList() : specs);

        for (final ComponentSpec spec : this.specs)
        {
            this.specById.put(spec.id(), spec);
        }

        this.load();
    }

    private void load()
    {
        if (this.file != null && Files.isRegularFile(this.file))
        {
            try
            {
                final String text = new String(Files.readAllBytes(this.file), StandardCharsets.UTF_8);
                final ComponentLayout parsed = LayoutJson.decode(text, this.ownerId);

                if (parsed.version() == ComponentLayout.VERSION)
                {
                    this.stored = new LinkedHashMap<String, ComponentPlacement>(parsed.placements());
                    this.orphans = new ArrayList<String>(parsed.orphans());
                }
            }
            catch (Throwable error)
            {
                this.backupBroken();
                this.stored = new LinkedHashMap<String, ComponentPlacement>();
                this.orphans = new ArrayList<String>();
            }
        }

        this.rebuild(false);
    }

    private void backupBroken()
    {
        if (this.file == null)
        {
            return;
        }

        try
        {
            final Path bak = this.file.resolveSibling(this.file.getFileName().toString() + ".bak");
            Files.copy(this.file, bak, StandardCopyOption.REPLACE_EXISTING);
        }
        catch (Throwable ignored)
        {
        }
    }

    private void rebuild(boolean save)
    {
        final ResolvedLayout next = LayoutResolver.resolve(this.specs, this.buildLayout());
        final Map<String, ComponentPlacement> compact = new LinkedHashMap<String, ComponentPlacement>();

        for (final ComponentPlacement p : next.placements().values())
        {
            final ComponentPlacement def = ComponentPlacement.defaults(this.specById.get(p.id()));

            if (p.region() == LayoutRegion.HIDDEN || !samePlacement(p, def))
            {
                compact.put(p.id(), p);
            }
        }

        this.stored = compact;
        this.orphans = new ArrayList<String>(next.orphans());
        this.resolved = next;

        if (save)
        {
            this.persist();
            this.notifyListeners();
        }
    }

    private static boolean samePlacement(ComponentPlacement a, ComponentPlacement b)
    {
        return a.region() == b.region() && a.order() == b.order() && a.visible() == b.visible()
                && a.pinned() == b.pinned() && a.collapsed() == b.collapsed() && a.span() == b.span()
                && a.layer() == b.layer() && Math.abs(a.scale() - b.scale()) < 1.0E-6D
                && (a.hud() == null ? b.hud() == null : a.hud().equals(b.hud()));
    }

    private ComponentLayout buildLayout()
    {
        return new ComponentLayout(this.ownerId, ComponentLayout.VERSION, this.stored, this.orphans);
    }

    private void persist()
    {
        if (this.file == null)
        {
            return;
        }

        try
        {
            final Path parent = this.file.getParent();

            if (parent != null)
            {
                Files.createDirectories(parent);
            }

            final Path tmp = this.file.resolveSibling(this.file.getFileName().toString() + ".tmp");
            Files.write(tmp, LayoutJson.encode(this.buildLayout()).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING);
        }
        catch (IOException ignored)
        {
        }
    }

    private void notifyListeners()
    {
        final List<Runnable> copy = new ArrayList<Runnable>(this.listeners);

        for (final Runnable listener : copy)
        {
            try
            {
                listener.run();
            }
            catch (Throwable ignored)
            {
            }
        }
    }

    @Override
    public String ownerId()
    {
        return this.ownerId;
    }

    @Override
    public ResolvedLayout resolved()
    {
        return this.resolved;
    }

    @Override
    public boolean isModified()
    {
        return this.resolved.isModified();
    }

    private ComponentPlacement current(String id)
    {
        final ComponentPlacement p = this.resolved == null ? null : this.resolved.placementOf(id);
        return p == null ? null : p;
    }

    private void put(String id, ComponentPlacement placement)
    {
        this.stored.put(id, placement);
        this.rebuild(true);
    }

    @Override
    public void move(String id, String beforeId)
    {
        final ComponentPlacement moving = this.current(id);

        if (moving == null || id.equals(beforeId))
        {
            return;
        }

        final LayoutRegion region = moving.region();
        final List<ComponentSpec> ordered = this.resolved.allComponents(region);
        final List<String> ids = new ArrayList<String>();

        for (final ComponentSpec spec : ordered)
        {
            ids.add(spec.id());
        }

        if (!ids.remove(id))
        {
            return;
        }

        int index = beforeId == null ? ids.size() : ids.indexOf(beforeId);

        if (index < 0)
        {
            index = ids.size();
        }

        ids.add(index, id);

        for (int i = 0; i < ids.size(); i++)
        {
            final ComponentPlacement p = this.current(ids.get(i));

            if (p != null)
            {
                this.stored.put(ids.get(i), p.withOrder(i));
            }
        }

        this.rebuild(true);
    }

    @Override
    public void setRegion(String id, LayoutRegion region)
    {
        final ComponentPlacement p = this.current(id);

        if (p == null || region == null)
        {
            return;
        }

        int max = -1;

        for (final ComponentPlacement other : this.resolved.placements().values())
        {
            if (!other.id().equals(id) && other.region() == region)
            {
                max = Math.max(max, other.order());
            }
        }

        this.put(id, p.withRegion(region).withOrder(max + 1));
    }

    @Override
    public void setVisible(String id, boolean visible)
    {
        final ComponentPlacement p = this.current(id);

        if (p == null)
        {
            return;
        }

        final LayoutRegion target = visible
                ? (p.region() == LayoutRegion.HIDDEN
                        ? (p.id().startsWith("option:") ? LayoutRegion.DETAIL : LayoutRegion.LIST)
                        : p.region())
                : LayoutRegion.HIDDEN;
        int order = p.order();

        if (!visible || p.region() == LayoutRegion.HIDDEN)
        {
            int max = -1;

            for (final ComponentPlacement other : this.resolved.placements().values())
            {
                if (!other.id().equals(id) && other.region() == target)
                {
                    max = Math.max(max, other.order());
                }
            }

            order = max + 1;
        }

        this.put(id, p.withRegion(target).withVisible(visible).withOrder(order));
    }

    @Override
    public void setPinned(String id, boolean pinned)
    {
        final ComponentPlacement p = this.current(id);

        if (p != null)
        {
            this.put(id, p.withPinned(pinned));
        }
    }

    @Override
    public void setCollapsed(String id, boolean collapsed)
    {
        final ComponentPlacement p = this.current(id);

        if (p != null)
        {
            this.put(id, p.withCollapsed(collapsed));
        }
    }

    @Override
    public void setSpan(String id, int span)
    {
        final ComponentPlacement p = this.current(id);

        if (p != null)
        {
            this.put(id, p.withSpan(span));
        }
    }

    @Override
    public void setHud(String id, HudPlacement placement, double scale, int layer)
    {
        final ComponentPlacement p = this.current(id);

        if (p != null)
        {
            this.put(id, p.withHud(placement, scale, layer));
        }
    }

    @Override
    public void reset(String id)
    {
        final ComponentSpec spec = this.specById.get(id);

        if (spec == null)
        {
            return;
        }

        this.stored.remove(id);
        this.rebuild(true);
    }

    @Override
    public void resetAll()
    {
        this.stored = new LinkedHashMap<String, ComponentPlacement>();
        this.orphans = new ArrayList<String>();
        this.rebuild(true);
    }

    @Override
    public void addListener(Runnable listener)
    {
        if (listener != null && !this.listeners.contains(listener))
        {
            this.listeners.add(listener);
        }
    }

    @Override
    public void removeListener(Runnable listener)
    {
        this.listeners.remove(listener);
    }

    public List<ComponentSpec> defaultOrder()
    {
        final List<ComponentSpec> copy = new ArrayList<ComponentSpec>(this.specs);
        copy.sort(Comparator.comparingInt(ComponentSpec::defaultOrder));
        return copy;
    }
}
