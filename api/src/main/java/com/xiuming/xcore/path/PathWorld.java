package com.xiuming.xcore.path;

public interface PathWorld
{

    int minY();

    int maxY();

    boolean isLoaded(int x, int z);

    boolean isPassable(int x, int y, int z);

    boolean isSolid(int x, int y, int z);

    default boolean isStandSurface(int x, int y, int z)
    {
        return this.isSolid(x, y, z);
    }

    default boolean isLiquid(int x, int y, int z)
    {
        return false;
    }

    default boolean playerCanFly()
    {
        return false;
    }

    default boolean canMine(int x, int y, int z)
    {
        return this.isSolid(x, y, z);
    }

    default double miningCost(int x, int y, int z)
    {
        return this.canMine(x, y, z) ? 1.0D : 0.0D;
    }
}
