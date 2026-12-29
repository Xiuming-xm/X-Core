package com.xiuming.xcore.path;

public final class SimBox
{
    private final double minX;
    private final double minY;
    private final double minZ;
    private final double maxX;
    private final double maxY;
    private final double maxZ;

    public SimBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ)
    {
        this.minX = Math.min(minX, maxX);
        this.minY = Math.min(minY, maxY);
        this.minZ = Math.min(minZ, maxZ);
        this.maxX = Math.max(minX, maxX);
        this.maxY = Math.max(minY, maxY);
        this.maxZ = Math.max(minZ, maxZ);
    }

    public double minX() { return this.minX; }
    public double minY() { return this.minY; }
    public double minZ() { return this.minZ; }
    public double maxX() { return this.maxX; }
    public double maxY() { return this.maxY; }
    public double maxZ() { return this.maxZ; }

    public double min(int axis)
    {
        return axis == 0 ? this.minX : (axis == 1 ? this.minY : this.minZ);
    }

    public double max(int axis)
    {
        return axis == 0 ? this.maxX : (axis == 1 ? this.maxY : this.maxZ);
    }

    public SimBox offset(double dx, double dy, double dz)
    {
        return new SimBox(this.minX + dx, this.minY + dy, this.minZ + dz,
                this.maxX + dx, this.maxY + dy, this.maxZ + dz);
    }

    public SimBox expandTowards(double dx, double dy, double dz)
    {
        double x0 = this.minX + Math.min(dx, 0.0D);
        double y0 = this.minY + Math.min(dy, 0.0D);
        double z0 = this.minZ + Math.min(dz, 0.0D);
        double x1 = this.maxX + Math.max(dx, 0.0D);
        double y1 = this.maxY + Math.max(dy, 0.0D);
        double z1 = this.maxZ + Math.max(dz, 0.0D);
        return new SimBox(x0, y0, z0, x1, y1, z1);
    }

    public SimBox expand(double dx, double dy, double dz)
    {
        return new SimBox(this.minX - dx, this.minY - dy, this.minZ - dz,
                this.maxX + dx, this.maxY + dy, this.maxZ + dz);
    }

    public SimBox deflate(double amount)
    {
        return this.expand(-amount, -amount, -amount);
    }

    public boolean intersects(SimBox other)
    {
        return this.minX < other.maxX && this.maxX > other.minX
                && this.minY < other.maxY && this.maxY > other.minY
                && this.minZ < other.maxZ && this.maxZ > other.minZ;
    }

    @Override
    public String toString()
    {
        return "SimBox[" + this.minX + "," + this.minY + "," + this.minZ + " -> "
                + this.maxX + "," + this.maxY + "," + this.maxZ + "]";
    }
}
