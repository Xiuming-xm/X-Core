package com.xiuming.xcore.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ComponentLayout
{

    public static final int VERSION = 1;

    private final int version;
    private final String ownerId;
    private final Map<String, ComponentPlacement> placements;
    private final List<String> orphans;

    public ComponentLayout(String ownerId, Map<String, ComponentPlacement> placements, List<String> orphans)
    {
        this(ownerId, VERSION, placements, orphans);
    }

    public ComponentLayout(String ownerId, int version, Map<String, ComponentPlacement> placements, List<String> orphans)
    {
        this.ownerId = ownerId == null ? "" : ownerId;
        this.version = version;
        this.placements = Collections.unmodifiableMap(new LinkedHashMap<String, ComponentPlacement>(
                placements == null ? Collections.<String, ComponentPlacement>emptyMap() : placements));
        this.orphans = Collections.unmodifiableList(new ArrayList<String>(
                orphans == null ? Collections.<String>emptyList() : orphans));
    }

    public static ComponentLayout empty(String ownerId)
    {
        return new ComponentLayout(ownerId, Collections.<String, ComponentPlacement>emptyMap(),
                Collections.<String>emptyList());
    }

    public int version()
    {
        return this.version;
    }

    public String ownerId()
    {
        return this.ownerId;
    }

    public Map<String, ComponentPlacement> placements()
    {
        return this.placements;
    }

    public ComponentPlacement placement(String id)
    {
        return this.placements.get(id);
    }

    public List<String> orphans()
    {
        return this.orphans;
    }

    public ComponentLayout with(String id, ComponentPlacement placement)
    {
        final Map<String, ComponentPlacement> copy = new LinkedHashMap<String, ComponentPlacement>(this.placements);
        copy.put(id, placement);
        return new ComponentLayout(this.ownerId, this.version, copy, this.orphans);
    }

    public ComponentLayout without(String id)
    {
        final Map<String, ComponentPlacement> copy = new LinkedHashMap<String, ComponentPlacement>(this.placements);
        copy.remove(id);
        return new ComponentLayout(this.ownerId, this.version, copy, this.orphans);
    }

    public ComponentLayout withOrphans(List<String> value)
    {
        return new ComponentLayout(this.ownerId, this.version, this.placements, value);
    }

    public boolean isEmpty()
    {
        return this.placements.isEmpty();
    }
}
