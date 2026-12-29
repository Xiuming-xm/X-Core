package com.xiuming.xcore.highlight;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class HighlightLabelSpec
{
    private final String scope;
    private final String iconItemKey;
    private final List<String> lines;
    private final int anchorX;
    private final int anchorY;
    private final int anchorZ;
    private final double offsetX;
    private final double offsetY;
    private final long durationMs;
    private final int alpha;
    private final long count;
    private final boolean distance;

    private HighlightLabelSpec(Builder b)
    {
        this.scope = b.scope;
        this.iconItemKey = b.iconItemKey;
        this.lines = Collections.unmodifiableList(new ArrayList<String>(b.lines));
        this.anchorX = b.anchorX;
        this.anchorY = b.anchorY;
        this.anchorZ = b.anchorZ;
        this.offsetX = b.offsetX;
        this.offsetY = b.offsetY;
        this.durationMs = b.durationMs;
        this.alpha = b.alpha;
        this.count = b.count;
        this.distance = b.distance;
    }

    public static Builder label(int x, int y, int z)
    {
        return new Builder(x, y, z);
    }

    public String scope()
    {
        return this.scope;
    }

    public String iconItemKey()
    {
        return this.iconItemKey;
    }

    public List<String> lines()
    {
        return this.lines;
    }

    public int anchorX()
    {
        return this.anchorX;
    }

    public int anchorY()
    {
        return this.anchorY;
    }

    public int anchorZ()
    {
        return this.anchorZ;
    }

    public double offsetX()
    {
        return this.offsetX;
    }

    public double offsetY()
    {
        return this.offsetY;
    }

    public long durationMs()
    {
        return this.durationMs;
    }

    public int alpha()
    {
        return this.alpha;
    }

    public long count()
    {
        return this.count;
    }

    public boolean showDistance()
    {
        return this.distance;
    }

    public boolean isEmpty()
    {
        return (this.iconItemKey == null || this.iconItemKey.isEmpty())
                && this.lines.isEmpty() && this.count < 0;
    }

    public static final class Builder
    {
        private final int anchorX;
        private final int anchorY;
        private final int anchorZ;
        private String scope = "xcore";
        private String iconItemKey;
        private final List<String> lines = new ArrayList<String>();
        private double offsetX = 0.0D;
        private double offsetY = 0.0D;
        private long durationMs = 0L;
        private int alpha = -1;
        private long count = -1L;
        private boolean distance = true;

        private Builder(int x, int y, int z)
        {
            this.anchorX = x;
            this.anchorY = y;
            this.anchorZ = z;
        }

        public Builder scope(String value)
        {
            this.scope = value == null || value.isEmpty() ? "xcore" : value;
            return this;
        }

        public Builder icon(String itemKey)
        {
            this.iconItemKey = itemKey;
            return this;
        }

        public Builder line(String text)
        {
            if (text != null && !text.isEmpty())
            {
                this.lines.add(text);
            }
            return this;
        }

        public Builder lines(List<String> values)
        {
            this.lines.clear();
            if (values != null)
            {
                for (final String value : values)
                {
                    if (value != null && !value.isEmpty())
                    {
                        this.lines.add(value);
                    }
                }
            }
            return this;
        }

        public Builder offset(double x, double y)
        {
            this.offsetX = x;
            this.offsetY = y;
            return this;
        }

        public Builder durationMs(long value)
        {
            this.durationMs = Math.max(0L, value);
            return this;
        }

        public Builder alpha(int value)
        {
            this.alpha = value < 0 ? -1 : Math.min(255, value);
            return this;
        }

        public Builder count(long value)
        {
            this.count = value < 0L ? -1L : value;
            return this;
        }

        public Builder distance(boolean value)
        {
            this.distance = value;
            return this;
        }

        public HighlightLabelSpec build()
        {
            return new HighlightLabelSpec(this);
        }
    }
}
