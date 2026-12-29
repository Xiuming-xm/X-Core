package com.xiuming.xcore.layout;

import com.xiuming.xcore.hud.HudPlacement;

public interface LayoutStore
{
    String ownerId();

    ResolvedLayout resolved();

    boolean isModified();

    void move(String id, String beforeId);

    void setRegion(String id, LayoutRegion region);

    void setVisible(String id, boolean visible);

    void setPinned(String id, boolean pinned);

    void setCollapsed(String id, boolean collapsed);

    void setSpan(String id, int span);

    void setHud(String id, HudPlacement placement, double scale, int layer);

    void reset(String id);

    void resetAll();

    void addListener(Runnable listener);

    void removeListener(Runnable listener);
}
