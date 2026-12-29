package com.xiuming.xcore.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class LayoutResolver
{
    private LayoutResolver()
    {
    }

    public static ResolvedLayout resolve(List<ComponentSpec> specs, ComponentLayout stored)
    {
        final List<ComponentSpec> ordered = new ArrayList<ComponentSpec>(specs);
        ordered.sort(Comparator.comparingInt(ComponentSpec::defaultOrder));

        final Map<String, ComponentSpec> specById = new LinkedHashMap<String, ComponentSpec>();
        final Map<String, Integer> defaultIndex = new HashMap<String, Integer>();

        for (int i = 0; i < ordered.size(); i++)
        {
            final ComponentSpec spec = ordered.get(i);
            specById.put(spec.id(), spec);
            defaultIndex.put(spec.id(), i);
        }

        final boolean compatible = stored != null && stored.version() == ComponentLayout.VERSION;
        final Map<String, ComponentPlacement> storedMap = compatible
                ? stored.placements() : Collections.<String, ComponentPlacement>emptyMap();
        final Map<String, ComponentPlacement> result = new LinkedHashMap<String, ComponentPlacement>();
        final List<String> orphans = new ArrayList<String>();
        final Set<String> validStored = new HashSet<String>();

        for (final Map.Entry<String, ComponentPlacement> entry : storedMap.entrySet())
        {
            final ComponentSpec spec = specById.get(entry.getKey());

            if (spec == null)
            {
                orphans.add(entry.getKey());
                continue;
            }

            validStored.add(spec.id());
            result.put(spec.id(), sanitize(spec, entry.getValue()));
        }

        for (final ComponentSpec spec : ordered)
        {
            if (!validStored.contains(spec.id()))
            {
                result.put(spec.id(), ComponentPlacement.defaults(spec));
            }
        }

        final Map<String, List<String>> buckets = new LinkedHashMap<String, List<String>>();

        for (final ComponentSpec spec : ordered)
        {
            final ComponentPlacement p = result.get(spec.id());

            if (p.region() == LayoutRegion.HIDDEN)
            {
                continue;
            }

            buckets.computeIfAbsent(bucketKey(spec, p.region()), k -> new ArrayList<String>()).add(spec.id());
        }

        for (final Map.Entry<String, List<String>> entry : buckets.entrySet())
        {
            final List<String> ids = entry.getValue();
            final List<String> storedIds = new ArrayList<String>();

            for (final String id : ids)
            {
                if (validStored.contains(id))
                {
                    storedIds.add(id);
                }
            }

            storedIds.sort((a, b) -> Integer.compare(result.get(a).order(), result.get(b).order()));

            final List<String> newIds = new ArrayList<String>();

            for (final String id : ids)
            {
                if (!validStored.contains(id))
                {
                    newIds.add(id);
                }
            }

            newIds.sort((a, b) -> Integer.compare(defaultIndex.get(a), defaultIndex.get(b)));

            final List<String> merged = new ArrayList<String>(storedIds);

            for (final String id : newIds)
            {
                int insertAt = 0;

                for (int i = 0; i < merged.size(); i++)
                {
                    if (defaultIndex.get(merged.get(i)) < defaultIndex.get(id))
                    {
                        insertAt = i + 1;
                    }
                }

                merged.add(insertAt, id);
            }

            for (int i = 0; i < merged.size(); i++)
            {
                final ComponentPlacement p = result.get(merged.get(i));

                if (p.order() != i)
                {
                    result.put(merged.get(i), p.withOrder(i));
                }
            }
        }

        boolean modified = stored != null && !compatible && !stored.isEmpty();

        if (!orphans.isEmpty())
        {
            modified = true;
        }

        for (final ComponentSpec spec : specs)
        {
            final ComponentPlacement current = result.get(spec.id());

            if (current != null && !sameAsDefault(spec, current))
            {
                modified = true;
                break;
            }
        }

        return new ResolvedLayout(result, specById, orphans, modified);
    }

    private static String bucketKey(ComponentSpec spec, LayoutRegion region)
    {
        if (spec.kind() == ComponentKind.OPTION && region == LayoutRegion.DETAIL)
        {
            return region.id() + "|" + String.valueOf(spec.parentId());
        }

        return region.id() + "|";
    }

    private static boolean sameAsDefault(ComponentSpec spec, ComponentPlacement p)
    {
        final ComponentPlacement d = ComponentPlacement.defaults(spec);
        return p.region() == d.region() && p.order() == d.order() && p.visible() == d.visible()
                && p.pinned() == d.pinned() && p.collapsed() == d.collapsed() && p.span() == d.span()
                && p.layer() == d.layer() && Math.abs(p.scale() - d.scale()) < 1.0E-6D
                && (p.hud() == null ? d.hud() == null : p.hud().equals(d.hud()));
    }

    private static ComponentPlacement sanitize(ComponentSpec spec, ComponentPlacement p)
    {
        if (p == null)
        {
            return ComponentPlacement.defaults(spec);
        }

        LayoutRegion region = p.region();

        if (spec.kind() == ComponentKind.OPTION)
        {
            region = region == LayoutRegion.HIDDEN ? LayoutRegion.HIDDEN : LayoutRegion.DETAIL;
        }
        else if (spec.kind() == ComponentKind.HUD)
        {
            region = LayoutRegion.HUD;
        }
        else if (region != LayoutRegion.LIST && region != LayoutRegion.HIDDEN)
        {
            region = LayoutRegion.LIST;
        }

        final int span = Math.max(1, Math.min(spec.maxSpan(), p.span()));
        boolean visible = p.visible();
        boolean pinned = spec.pinnable() && p.pinned();

        if (spec.locked())
        {
            visible = true;
            region = spec.kind() == ComponentKind.HUD ? LayoutRegion.HUD : LayoutRegion.LIST;
            pinned = false;
        }

        if (!spec.hideable())
        {
            visible = true;
        }

        final double scale = Math.max(spec.minScale(), Math.min(spec.maxScale(), p.scale()));
        final com.xiuming.xcore.hud.HudPlacement hudSource = p.hud() == null ? spec.defaultHud() : p.hud();
        return new ComponentPlacement(spec.id(), region, p.order(), visible, pinned, p.collapsed(), span,
                hudSource, scale, p.layer());
    }
}
