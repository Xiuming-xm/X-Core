package com.xiuming.xcore.highlight;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class HighlightSpec
{
    private final String scope;
    private final HighlightKind kind;
    private final double x;
    private final double y;
    private final double z;
    private final float sizeX;
    private final float sizeY;
    private final float sizeZ;
    private final int argb;
    private final float lineWidth;
    private final boolean throughWalls;
    private final boolean depthWrite;
    private final float pulse;
    private final float fill;
    private final float lineOpacity;
    private final HighlightFace face;
    private final List<double[]> boxes;

    private HighlightSpec(Builder b)
    {
        this.scope = b.scope;
        this.kind = b.kind;
        this.x = b.x;
        this.y = b.y;
        this.z = b.z;
        this.sizeX = b.sizeX;
        this.sizeY = b.sizeY;
        this.sizeZ = b.sizeZ;
        this.argb = b.argb;
        this.lineWidth = b.lineWidth;
        this.throughWalls = b.throughWalls;
        this.depthWrite = b.depthWrite;
        this.pulse = b.pulse;
        this.fill = b.fill;
        this.lineOpacity = b.lineOpacity;
        this.face = b.face;
        if (b.boxes != null && !b.boxes.isEmpty())
        {
            final List<double[]> copy = new ArrayList<double[]>(b.boxes.size());
            for (final double[] box : b.boxes)
            {
                if (box != null && box.length >= 6)
                {
                    copy.add(new double[] {box[0], box[1], box[2], box[3], box[4], box[5]});
                }
            }
            this.boxes = Collections.unmodifiableList(copy);
        }
        else
        {
            this.boxes = Collections.singletonList(
                    new double[] {this.x, this.y, this.z, this.sizeX, this.sizeY, this.sizeZ});
        }
    }

    public static Builder box(double x, double y, double z, float sizeX, float sizeY, float sizeZ)
    {
        return new Builder(HighlightKind.BOX, x, y, z).size(sizeX, sizeY, sizeZ);
    }

    public static Builder boxFace(double x, double y, double z, float sizeX, float sizeY, float sizeZ,
            HighlightFace face)
    {
        return box(x, y, z, sizeX, sizeY, sizeZ).face(face);
    }

    public static Builder shapes(List<double[]> worldBoxes)
    {
        if (worldBoxes == null || worldBoxes.isEmpty())
        {
            throw new IllegalArgumentException("worldBoxes 不能为空");
        }
        final double[] first = worldBoxes.get(0);
        double minX = first[0], minY = first[1], minZ = first[2];
        double maxX = first[0] + first[3], maxY = first[1] + first[4], maxZ = first[2] + first[5];
        for (int i = 1; i < worldBoxes.size(); i++)
        {
            final double[] b = worldBoxes.get(i);
            minX = Math.min(minX, b[0]); minY = Math.min(minY, b[1]); minZ = Math.min(minZ, b[2]);
            maxX = Math.max(maxX, b[0] + b[3]); maxY = Math.max(maxY, b[1] + b[4]); maxZ = Math.max(maxZ, b[2] + b[5]);
        }
        return new Builder(HighlightKind.BOX, minX, minY, minZ)
                .size((float) (maxX - minX), (float) (maxY - minY), (float) (maxZ - minZ))
                .boxes(worldBoxes);
    }

    public static Builder beam(double x, double y, double z, float width, float height)
    {
        return new Builder(HighlightKind.BEAM, x, y, z).size(width, height, width);
    }

    public static Builder line(double x, double y, double z, float sizeX, float sizeY, float sizeZ)
    {
        return new Builder(HighlightKind.LINE, x, y, z).size(sizeX, sizeY, sizeZ);
    }

    public static Builder quad(double x, double y, double z, float sizeX, float sizeZ)
    {
        return new Builder(HighlightKind.QUAD, x, y, z).size(sizeX, 1.0F, sizeZ);
    }

    public static Builder segment(double x1, double y1, double z1, double x2, double y2, double z2)
    {
        return new Builder(HighlightKind.LINE, x1, y1, z1)
                .size((float) (x2 - x1), (float) (y2 - y1), (float) (z2 - z1));
    }

    public String scope()
    {
        return this.scope;
    }

    public HighlightKind kind()
    {
        return this.kind;
    }

    public double x()
    {
        return this.x;
    }

    public double y()
    {
        return this.y;
    }

    public double z()
    {
        return this.z;
    }

    public float sizeX()
    {
        return this.sizeX;
    }

    public float sizeY()
    {
        return this.sizeY;
    }

    public float sizeZ()
    {
        return this.sizeZ;
    }

    public int argb()
    {
        return this.argb;
    }

    public float lineWidth()
    {
        return this.lineWidth;
    }

    public boolean throughWalls()
    {
        return this.throughWalls;
    }

    public boolean depthWrite()
    {
        return this.depthWrite;
    }

    public float pulse()
    {
        return this.pulse;
    }

    public float fill()
    {
        return this.fill;
    }

    public float lineOpacity()
    {
        return this.lineOpacity;
    }

    public HighlightFace face()
    {
        return this.face;
    }

    public List<double[]> boxes()
    {
        return this.boxes;
    }

    public boolean multiBox()
    {
        return this.boxes.size() > 1;
    }

    public static final class Builder
    {
        private final HighlightKind kind;
        private final double x;
        private final double y;
        private final double z;
        private String scope = "default";
        private float sizeX = 1.0F;
        private float sizeY = 1.0F;
        private float sizeZ = 1.0F;
        private int argb = 0xFF4C9AFF;
        private float lineWidth = 2.0F;
        private boolean throughWalls = true;
        private boolean depthWrite = false;
        private float pulse = 0.0F;
        private float fill = 0.0F;
        private float lineOpacity = 1.0F;
        private HighlightFace face;
        private List<double[]> boxes;

        private Builder(HighlightKind kind, double x, double y, double z)
        {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        private Builder size(float sizeX, float sizeY, float sizeZ)
        {
            this.sizeX = sizeX;
            this.sizeY = sizeY;
            this.sizeZ = sizeZ;
            return this;
        }

        public Builder scope(String value)
        {
            this.scope = value == null ? "default" : value;
            return this;
        }

        public Builder color(int value)
        {
            this.argb = value;
            return this;
        }

        public Builder lineWidth(float value)
        {
            this.lineWidth = Math.max(0.5F, Math.min(10.0F, value));
            return this;
        }

        public Builder throughWalls(boolean value)
        {
            this.throughWalls = value;
            return this;
        }

        public Builder depthWrite(boolean value)
        {
            this.depthWrite = value;
            return this;
        }

        public Builder pulse(float value)
        {
            this.pulse = Math.max(0.0F, Math.min(1.0F, value));
            return this;
        }

        public Builder fill(float value)
        {
            this.fill = Math.max(0.0F, Math.min(1.0F, value));
            return this;
        }

        public Builder lineOpacity(float value)
        {
            this.lineOpacity = Math.max(0.0F, Math.min(1.0F, value));
            return this;
        }

        public Builder face(HighlightFace value)
        {
            this.face = value;
            return this;
        }

        public Builder boxes(List<double[]> values)
        {
            this.boxes = values;
            return this;
        }

        public HighlightSpec build()
        {
            return new HighlightSpec(this);
        }
    }
}
