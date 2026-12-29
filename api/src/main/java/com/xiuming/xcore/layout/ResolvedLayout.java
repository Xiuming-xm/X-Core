package com.xiuming.xcore.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ResolvedLayout
{
    private final Map<String, ComponentPlacement> placements;
    private final Map<String, ComponentSpec> specs;
    private final List<String> orphans;
    private final boolean modified;

    ResolvedLayout(Map<String, ComponentPlacement> placements, Map<String, ComponentSpec> specs, List<String> orphans,
            boolean modified)
    {
        this.placements = Collections.unmodifiableMap(new LinkedHashMap<String, ComponentPlacement>(placements));
        this.specs = Collections.unmodifiableMap(new LinkedHashMap<String, ComponentSpec>(specs));
        this.orphans = Collections.unmodifiableList(new ArrayList<String>(orphans));
        this.modified = modified;
    }

    public ComponentPlacement placementOf(String id)
    {
        return this.placements.get(id);
    }

    public Map<String, ComponentPlacement> placements()
    {
        return this.placements;
    }

    public ComponentSpec specOf(String id)
    {
        return this.specs.get(id);
    }

    public List<ComponentSpec> components(LayoutRegion region)
    {
        final List<ComponentSpec> out = new ArrayList<ComponentSpec>();

        for (final ComponentPlacement placement : this.placements.values())
        {
            if (placement.region() == region && placement.visible())
            {
                final ComponentSpec spec = this.specs.get(placement.id());

                if (spec != null)
                {
                    out.add(spec);
                }
            }
        }

        out.sort((a, b) -> Integer.compare(this.placements.get(a.id()).order(), this.placements.get(b.id()).order()));
        return out;
    }

    public List<ComponentSpec> allComponents(LayoutRegion region)
    {
        final List<ComponentSpec> out = new ArrayList<ComponentSpec>();

        for (final ComponentPlacement placement : this.placements.values())
        {
            if (placement.region() == region)
            {
                final ComponentSpec spec = this.specs.get(placement.id());

                if (spec != null)
                {
                    out.add(spec);
                }
            }
        }

        out.sort((a, b) -> Integer.compare(this.placements.get(a.id()).order(), this.placements.get(b.id()).order()));
        return out;
    }

    public List<ComponentSpec> pinned()
    {
        final List<ComponentSpec> out = new ArrayList<ComponentSpec>();

        for (final ComponentPlacement placement : this.placements.values())
        {
            if (placement.region() == LayoutRegion.LIST && placement.visible() && placement.pinned())
            {
                final ComponentSpec spec = this.specs.get(placement.id());

                if (spec != null)
                {
                    out.add(spec);
                }
            }
        }

        out.sort((a, b) -> Integer.compare(this.placements.get(a.id()).order(), this.placements.get(b.id()).order()));
        return out;
    }

    public List<ComponentSpec> children(String parentComponentId)
    {
        final List<ComponentSpec> out = new ArrayList<ComponentSpec>();

        for (final ComponentPlacement placement : this.placements.values())
        {
            if (placement.region() != LayoutRegion.DETAIL || !placement.visible())
            {
                continue;
            }

            final ComponentSpec spec = this.specs.get(placement.id());

            if (spec != null && parentComponentId != null && parentComponentId.equals(spec.parentId()))
            {
                out.add(spec);
            }
        }

        out.sort((a, b) -> Integer.compare(this.placements.get(a.id()).order(), this.placements.get(b.id()).order()));
        return out;
    }

    public List<String> orphans()
    {
        return this.orphans;
    }

    public boolean isModified()
    {
        return this.modified;
    }
}
