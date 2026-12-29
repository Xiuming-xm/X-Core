package com.xiuming.xcore.path;

import java.util.function.BooleanSupplier;

public final class PathSettings
{
    private final boolean allowWalk;
    private final boolean allowStepUp;
    private final boolean allowFall;
    private final boolean allowDiagonal;
    private final boolean allowFlight;
    private final boolean allowMining;
    private final boolean allowPartial;
    private final boolean allowGapJump;
    private final boolean allowTechniqueGapJump;
    private final int maxJumpDistance;
    private final long planningBudgetNanos;
    private final int maxFall;
    private final int maxNodes;
    private final long timeoutMillis;
    private final long wallTimeoutMillis;
    private final double heuristicWeight;
    private final double walkCost;
    private final double jumpCost;
    private final double fallCost;
    private final double flyCost;
    private final double waterExtraCost;
    private final double miningWeight;
    private final BooleanSupplier cancelWhen;

    private PathSettings(Builder b)
    {
        this.allowWalk = b.allowWalk;
        this.allowStepUp = b.allowStepUp;
        this.allowFall = b.allowFall;
        this.allowDiagonal = b.allowDiagonal;
        this.allowFlight = b.allowFlight;
        this.allowMining = b.allowMining;
        this.allowPartial = b.allowPartial;
        this.allowGapJump = b.allowGapJump;
        this.allowTechniqueGapJump = b.allowTechniqueGapJump;
        this.maxJumpDistance = Math.max(2, b.maxJumpDistance);
        this.planningBudgetNanos = Math.max(0L, b.planningBudgetNanos);
        this.maxFall = Math.max(1, b.maxFall);
        this.maxNodes = Math.max(1, b.maxNodes);
        this.timeoutMillis = Math.max(1L, b.timeoutMillis);
        this.wallTimeoutMillis = Math.max(1L, b.wallTimeoutMillis);
        this.heuristicWeight = positive(b.heuristicWeight, 1.0D);
        this.walkCost = positive(b.walkCost, PathCosts.WALK);
        this.jumpCost = positive(b.jumpCost, PathCosts.JUMP);
        this.fallCost = positive(b.fallCost, PathCosts.FALL_PER_BLOCK);
        this.flyCost = positive(b.flyCost, PathCosts.FLY);
        this.waterExtraCost = Math.max(0.0D, b.waterExtraCost);
        this.miningWeight = Math.max(0.0D, b.miningWeight);
        this.cancelWhen = b.cancelWhen == null ? () -> false : b.cancelWhen;
    }

    public static Builder builder()
    {
        return new Builder();
    }

    public static PathSettings defaults()
    {
        return new Builder().build();
    }

    private static double positive(double value, double fallback)
    {
        return value > 0.0D && !Double.isNaN(value) && !Double.isInfinite(value) ? value : fallback;
    }

    public boolean allowWalk()
    {
        return this.allowWalk;
    }

    public boolean allowStepUp()
    {
        return this.allowStepUp;
    }

    public boolean allowFall()
    {
        return this.allowFall;
    }

    public boolean allowDiagonal()
    {
        return this.allowDiagonal;
    }

    public boolean allowFlight()
    {
        return this.allowFlight;
    }

    public boolean allowMining()
    {
        return this.allowMining;
    }

    public boolean allowPartial()
    {
        return this.allowPartial;
    }

    public boolean allowGapJump()
    {
        return this.allowGapJump;
    }

    public boolean allowTechniqueGapJump()
    {
        return this.allowTechniqueGapJump;
    }

    public int maxJumpDistance()
    {
        return this.maxJumpDistance;
    }

    public long planningBudgetNanos()
    {
        return this.planningBudgetNanos;
    }

    public int maxFall()
    {
        return this.maxFall;
    }

    public int maxNodes()
    {
        return this.maxNodes;
    }

    public long timeoutMillis()
    {
        return this.timeoutMillis;
    }

    public long wallTimeoutMillis()
    {
        return this.wallTimeoutMillis;
    }

    public double heuristicWeight()
    {
        return this.heuristicWeight;
    }

    public double walkCost()
    {
        return this.walkCost;
    }

    public double jumpCost()
    {
        return this.jumpCost;
    }

    public double fallCost()
    {
        return this.fallCost;
    }

    public double flyCost()
    {
        return this.flyCost;
    }

    public double waterExtraCost()
    {
        return this.waterExtraCost;
    }

    public double miningWeight()
    {
        return this.miningWeight;
    }

    public boolean cancelled()
    {
        return this.cancelWhen.getAsBoolean();
    }

    public double minimumStepCost()
    {
        double min = this.walkCost;

        if (this.allowFall)
        {
            min = Math.min(min, this.fallCost);
        }

        if (this.allowFlight)
        {
            min = Math.min(min, this.flyCost);
        }

        return min;
    }

    public double minimumHorizontalCost()
    {
        double min = Double.POSITIVE_INFINITY;
        if (this.allowWalk)
        {
            min = Math.min(min, this.walkCost);
            final int jumpSpan = Math.max(2, this.maxJumpDistance);
            if (this.allowGapJump)
            {

                final double cardinal = (this.jumpCost + this.walkCost * (double) (jumpSpan - 1)) / (double) jumpSpan;
                final double diagExact = this.jumpCost / (jumpSpan * Math.sqrt(2.0D))
                        + this.walkCost * (double) (jumpSpan - 1) / (double) jumpSpan;
                min = Math.min(min, Math.min(cardinal, diagExact));
            }
        }
        if (this.allowFlight)
        {
            min = Math.min(min, this.flyCost);
        }
        if (!Double.isFinite(min) || min <= 0.0D)
        {
            return this.walkCost;
        }
        return min;
    }

    public static final class Builder
    {
        private boolean allowWalk = true;
        private boolean allowStepUp = true;
        private boolean allowFall = true;
        private boolean allowDiagonal = true;
        private boolean allowFlight;
        private boolean allowMining;
        private boolean allowPartial = true;
        private boolean allowGapJump = true;
        private boolean allowTechniqueGapJump = false;
        private int maxJumpDistance = 4;
        private long planningBudgetNanos = 2000000L;
        private int maxFall = 3;
        private int maxNodes = 100000;
        private long timeoutMillis = 2000L;
        private long wallTimeoutMillis = 60000L;
        private double heuristicWeight = 1.0D;
        private double walkCost = PathCosts.WALK;
        private double jumpCost = PathCosts.JUMP;
        private double fallCost = PathCosts.FALL_PER_BLOCK;
        private double flyCost = PathCosts.FLY;
        private double waterExtraCost = PathCosts.WATER_EXTRA;
        private double miningWeight = 1.0D;
        private BooleanSupplier cancelWhen;

        public Builder allowWalk(boolean value)
        {
            this.allowWalk = value;
            return this;
        }

        public Builder allowStepUp(boolean value)
        {
            this.allowStepUp = value;
            return this;
        }

        public Builder allowFall(boolean value)
        {
            this.allowFall = value;
            return this;
        }

        public Builder allowDiagonal(boolean value)
        {
            this.allowDiagonal = value;
            return this;
        }

        public Builder allowFlight(boolean value)
        {
            this.allowFlight = value;
            return this;
        }

        public Builder allowMining(boolean value)
        {
            this.allowMining = value;
            return this;
        }

        public Builder allowPartial(boolean value)
        {
            this.allowPartial = value;
            return this;
        }

        public Builder allowGapJump(boolean value)
        {
            this.allowGapJump = value;
            return this;
        }

        public Builder allowTechniqueGapJump(boolean value)
        {
            this.allowTechniqueGapJump = value;
            return this;
        }

        public Builder maxJumpDistance(int value)
        {
            this.maxJumpDistance = value;
            return this;
        }

        public Builder planningBudgetNanos(long value)
        {
            this.planningBudgetNanos = value;
            return this;
        }

        public Builder maxFall(int value)
        {
            this.maxFall = value;
            return this;
        }

        public Builder maxNodes(int value)
        {
            this.maxNodes = value;
            return this;
        }

        public Builder timeoutMillis(long value)
        {
            this.timeoutMillis = value;
            return this;
        }

        public Builder wallTimeoutMillis(long value)
        {
            this.wallTimeoutMillis = value;
            return this;
        }

        public Builder heuristicWeight(double value)
        {
            this.heuristicWeight = value;
            return this;
        }

        public Builder walkCost(double value)
        {
            this.walkCost = value;
            return this;
        }

        public Builder jumpCost(double value)
        {
            this.jumpCost = value;
            return this;
        }

        public Builder fallCost(double value)
        {
            this.fallCost = value;
            return this;
        }

        public Builder flyCost(double value)
        {
            this.flyCost = value;
            return this;
        }

        public Builder waterExtraCost(double value)
        {
            this.waterExtraCost = value;
            return this;
        }

        public Builder miningWeight(double value)
        {
            this.miningWeight = value;
            return this;
        }

        public Builder cancelWhen(BooleanSupplier value)
        {
            this.cancelWhen = value;
            return this;
        }

        public PathSettings build()
        {
            return new PathSettings(this);
        }
    }
}
