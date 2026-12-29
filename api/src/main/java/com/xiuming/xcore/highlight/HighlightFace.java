package com.xiuming.xcore.highlight;

public enum HighlightFace
{
    DOWN(0, false),
    UP(0, true),
    NORTH(2, false),
    SOUTH(2, true),
    WEST(1, false),
    EAST(1, true);

    private final int axis;
    private final boolean positive;

    HighlightFace(int axis, boolean positive)
    {
        this.axis = axis;
        this.positive = positive;
    }

    public int axis()
    {
        return this.axis;
    }

    public boolean positive()
    {
        return this.positive;
    }
}
