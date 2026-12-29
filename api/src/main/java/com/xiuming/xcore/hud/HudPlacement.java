package com.xiuming.xcore.hud;

public final class HudPlacement
{

    public static final int MAX_OFFSET = 800;

    public static final int CROSSHAIR_GAP_X = 12;

    public static final int CROSSHAIR_GAP_Y = 24;

    public static final int SCREEN_MARGIN = 4;

    private final HudAnchor anchor;
    private final int offsetX;
    private final int offsetY;

    public HudPlacement(HudAnchor anchor, int offsetX, int offsetY)
    {
        this.anchor = anchor == null ? HudAnchor.CROSSHAIR_RIGHT : anchor;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
    }

    public HudAnchor anchor()
    {
        return this.anchor;
    }

    public int offsetX()
    {
        return this.offsetX;
    }

    public int offsetY()
    {
        return this.offsetY;
    }

    public HudPlacement withAnchor(HudAnchor value)
    {
        return new HudPlacement(value, this.offsetX, this.offsetY);
    }

    public HudPlacement withOffsets(int x, int y)
    {
        return new HudPlacement(this.anchor, x, y);
    }

    public int[] resolveOrigin(int screenWidth, int screenHeight, int panelWidth, int panelHeight)
    {
        return resolveOrigin(this.anchor, screenWidth, screenHeight, panelWidth, panelHeight,
                this.offsetX, this.offsetY);
    }

    public static int[] resolveOrigin(HudAnchor anchor, int screenWidth, int screenHeight,
                                      int panelWidth, int panelHeight, int offsetX, int offsetY)
    {
        return resolveOrigin(anchor, screenWidth, screenHeight, panelWidth, panelHeight,
                offsetX, offsetY, CROSSHAIR_GAP_X, CROSSHAIR_GAP_Y, SCREEN_MARGIN);
    }

    public static int[] resolveOrigin(HudAnchor anchor, int screenWidth, int screenHeight,
                                      int panelWidth, int panelHeight, int offsetX, int offsetY,
                                      int gapX, int gapY, int margin)
    {
        final HudAnchor a = anchor == null ? HudAnchor.CROSSHAIR_RIGHT : anchor;
        int x;
        int y;

        switch (a)
        {
            case TOP_LEFT ->
            {
                x = offsetX;
                y = offsetY;
            }
            case TOP_RIGHT ->
            {
                x = screenWidth - panelWidth - offsetX;
                y = offsetY;
            }
            case BOTTOM_LEFT ->
            {
                x = offsetX;
                y = screenHeight - panelHeight - offsetY;
            }
            case BOTTOM_RIGHT ->
            {
                x = screenWidth - panelWidth - offsetX;
                y = screenHeight - panelHeight - offsetY;
            }
            case CROSSHAIR_LEFT ->
            {
                x = screenWidth / 2 - gapX - panelWidth + offsetX;
                y = screenHeight / 2 + offsetY;
            }
            default ->
            {
                x = screenWidth / 2 + gapX + offsetX;
                y = screenHeight / 2 + offsetY;
            }
        }

        final int minX = margin;
        final int maxX = Math.max(minX, screenWidth - panelWidth - margin);
        final int minY = margin;
        final int maxY = Math.max(minY, screenHeight - panelHeight - margin);
        return new int[] { clamp(x, minX, maxX), clamp(y, minY, maxY) };
    }

    public HudPlacement withOrigin(int originX, int originY, int screenWidth, int screenHeight,
                                   int panelWidth, int panelHeight)
    {
        final int minX = SCREEN_MARGIN;
        final int maxX = Math.max(minX, screenWidth - panelWidth - SCREEN_MARGIN);
        final int minY = SCREEN_MARGIN;
        final int maxY = Math.max(minY, screenHeight - panelHeight - SCREEN_MARGIN);
        final int x = clamp(originX, minX, maxX);
        final int y = clamp(originY, minY, maxY);
        final int ox;
        final int oy;

        switch (this.anchor)
        {
            case TOP_LEFT ->
            {
                ox = x;
                oy = y;
            }
            case TOP_RIGHT ->
            {
                ox = screenWidth - panelWidth - x;
                oy = y;
            }
            case BOTTOM_LEFT ->
            {
                ox = x;
                oy = screenHeight - panelHeight - y;
            }
            case BOTTOM_RIGHT ->
            {
                ox = screenWidth - panelWidth - x;
                oy = screenHeight - panelHeight - y;
            }
            case CROSSHAIR_LEFT ->
            {
                ox = x - screenWidth / 2 + CROSSHAIR_GAP_X + panelWidth;
                oy = y - screenHeight / 2;
            }
            default ->
            {
                ox = x - screenWidth / 2 - CROSSHAIR_GAP_X;
                oy = y - screenHeight / 2;
            }
        }

        return new HudPlacement(this.anchor, clampOffset(ox), clampOffset(oy));
    }

    public static int clampOffset(int value)
    {
        return clamp(value, -MAX_OFFSET, MAX_OFFSET);
    }

    public static int clamp(int value, int min, int max)
    {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public boolean equals(Object other)
    {
        if (this == other)
        {
            return true;
        }

        if (!(other instanceof HudPlacement placement))
        {
            return false;
        }

        return this.anchor == placement.anchor
                && this.offsetX == placement.offsetX
                && this.offsetY == placement.offsetY;
    }

    @Override
    public int hashCode()
    {
        int result = this.anchor.hashCode();
        result = 31 * result + this.offsetX;
        result = 31 * result + this.offsetY;
        return result;
    }

    @Override
    public String toString()
    {
        return this.anchor.id() + "(" + this.offsetX + "," + this.offsetY + ")";
    }
}
