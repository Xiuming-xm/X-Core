package com.xiuming.xcore.script;

public final class ScriptPos
{
    public final double x;
    public final double y;
    public final double z;

    public ScriptPos(double x, double y, double z)
    {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static ScriptPos of(double x, double y, double z)
    {
        return new ScriptPos(x, y, z);
    }

    public static ScriptPos block(int x, int y, int z)
    {
        return new ScriptPos(x, y, z);
    }

    public ScriptPos add(double dx, double dy, double dz)
    {
        return new ScriptPos(this.x + dx, this.y + dy, this.z + dz);
    }

    public double distanceTo(ScriptPos other)
    {
        final double dx = this.x - other.x;
        final double dy = this.y - other.y;
        final double dz = this.z - other.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public int blockX()
    {
        return (int) Math.floor(this.x);
    }

    public int blockY()
    {
        return (int) Math.floor(this.y);
    }

    public int blockZ()
    {
        return (int) Math.floor(this.z);
    }

    public boolean sameBlock(int bx, int by, int bz)
    {
        return this.blockX() == bx && this.blockY() == by && this.blockZ() == bz;
    }

    public static ScriptPos parse(String text)
    {
        if (text == null)
        {
            return null;
        }

        final String[] parts = text.trim().split("[\\s,]+");

        if (parts.length != 3)
        {
            return null;
        }

        try
        {
            return new ScriptPos(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]));
        }
        catch (NumberFormatException error)
        {
            return null;
        }
    }

    @Override
    public String toString()
    {
        return ScriptValues.text(this.x) + " " + ScriptValues.text(this.y) + " " + ScriptValues.text(this.z);
    }

    @Override
    public boolean equals(Object other)
    {
        if (!(other instanceof ScriptPos))
        {
            return false;
        }

        final ScriptPos p = (ScriptPos) other;
        return this.x == p.x && this.y == p.y && this.z == p.z;
    }

    @Override
    public int hashCode()
    {
        long h = Double.doubleToLongBits(this.x);
        h = h * 31 + Double.doubleToLongBits(this.y);
        h = h * 31 + Double.doubleToLongBits(this.z);
        return (int) (h ^ (h >>> 32));
    }
}
