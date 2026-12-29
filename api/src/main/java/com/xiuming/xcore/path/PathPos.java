package com.xiuming.xcore.path;

public final class PathPos
{
    private final int x;
    private final int y;
    private final int z;

    public PathPos(int x, int y, int z)
    {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static PathPos of(int x, int y, int z)
    {
        return new PathPos(x, y, z);
    }

    public int x()
    {
        return this.x;
    }

    public int y()
    {
        return this.y;
    }

    public int z()
    {
        return this.z;
    }

    public PathPos offset(int dx, int dy, int dz)
    {
        return new PathPos(this.x + dx, this.y + dy, this.z + dz);
    }

    public double distanceTo(PathPos other)
    {
        final double dx = (double) other.x - this.x;
        final double dy = (double) other.y - this.y;
        final double dz = (double) other.z - this.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    @Override
    public boolean equals(Object other)
    {
        if (this == other)
        {
            return true;
        }

        if (!(other instanceof PathPos))
        {
            return false;
        }

        final PathPos pos = (PathPos) other;
        return this.x == pos.x && this.y == pos.y && this.z == pos.z;
    }

    @Override
    public int hashCode()
    {
        int result = this.x;
        result = 31 * result + this.y;
        result = 31 * result + this.z;
        return result;
    }

    @Override
    public String toString()
    {
        return this.x + "," + this.y + "," + this.z;
    }
}
