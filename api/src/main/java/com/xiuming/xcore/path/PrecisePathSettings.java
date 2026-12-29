package com.xiuming.xcore.path;

import java.util.function.BooleanSupplier;

public final class PrecisePathSettings
{
    private final int maxNodes;
    private final int maxTicks;
    private final long timeoutMillis;
    private final long wallTimeoutMillis;
    private final long planningBudgetNanos;
    private final double heuristicWeight;
    private final double speedPerTick;
    private final boolean allowSprint;
    private final boolean allowJump;
    private final boolean allowSneak;
    private final boolean allowStrafe;
    private final boolean accelerate;
    private final boolean runJump;
    private final double maxFall;
    private final float[] yawOffsets;
    private final float[] jumpYawOffsets;
    private final BooleanSupplier cancelWhen;

    private PrecisePathSettings(Builder b)
    {
        this.maxNodes = Math.max(1, b.maxNodes);
        this.maxTicks = Math.max(1, b.maxTicks);
        this.timeoutMillis = Math.max(1L, b.timeoutMillis);
        this.wallTimeoutMillis = Math.max(1L, b.wallTimeoutMillis);
        this.planningBudgetNanos = Math.max(0L, b.planningBudgetNanos);
        this.heuristicWeight = positive(b.heuristicWeight, 1.5D);
        this.speedPerTick = positive(b.speedPerTick, 0.3D);
        this.allowSprint = b.allowSprint;
        this.allowJump = b.allowJump;
        this.allowSneak = b.allowSneak;
        this.allowStrafe = b.allowStrafe;
        this.accelerate = b.accelerate;
        this.runJump = b.runJump;
        this.maxFall = FallSafety.normalizeMaxFall(b.maxFall);
        this.yawOffsets = b.yawOffsets.clone();
        this.jumpYawOffsets = b.jumpYawOffsets.clone();
        this.cancelWhen = b.cancelWhen == null ? () -> false : b.cancelWhen;
    }

    private static double positive(double value, double fallback)
    {
        return value > 0.0D && !Double.isNaN(value) && !Double.isInfinite(value) ? value : fallback;
    }

    public static Builder builder()
    {
        return new Builder();
    }

    public static PrecisePathSettings defaults()
    {
        return new Builder().build();
    }

    public Builder toBuilder()
    {
        return new Builder(this);
    }

    public int maxNodes() { return this.maxNodes; }

    public int maxTicks() { return this.maxTicks; }

    public long timeoutMillis() { return this.timeoutMillis; }

    public long wallTimeoutMillis() { return this.wallTimeoutMillis; }

    public double maxFall() { return this.maxFall; }

    public long planningBudgetNanos() { return this.planningBudgetNanos; }

    public double heuristicWeight() { return this.heuristicWeight; }

    public double speedPerTick() { return this.speedPerTick; }

    public boolean allowSprint() { return this.allowSprint; }

    public boolean allowJump() { return this.allowJump; }

    public boolean allowSneak() { return this.allowSneak; }

    public boolean allowStrafe() { return this.allowStrafe; }

    public boolean accelerate() { return this.accelerate; }

    public boolean runJump() { return this.runJump; }

    public float[] yawOffsets() { return this.yawOffsets.clone(); }

    public float[] jumpYawOffsets() { return this.jumpYawOffsets.clone(); }

    public BooleanSupplier cancelWhen() { return this.cancelWhen; }

    public static final class Builder
    {
        private int maxNodes = 6000;
        private int maxTicks = 400;
        private long timeoutMillis = 800L;
        private long wallTimeoutMillis = 60000L;
        private long planningBudgetNanos = 2000000L;
        private double heuristicWeight = 1.5D;
        private double speedPerTick = 0.3D;
        private boolean allowSprint = true;
        private boolean allowJump = true;
        private boolean allowSneak = true;
        private boolean allowStrafe = false;
        private boolean accelerate = false;
        private boolean runJump = true;
        private double maxFall = 3.0D;
        private float[] yawOffsets = new float[] {0.0F, 30.0F, -30.0F, 60.0F, -60.0F, 90.0F, -90.0F};
        private float[] jumpYawOffsets = new float[] {0.0F};
        private BooleanSupplier cancelWhen;

        private Builder()
        {
        }

        private Builder(PrecisePathSettings settings)
        {
            this.maxNodes = settings.maxNodes;
            this.maxTicks = settings.maxTicks;
            this.timeoutMillis = settings.timeoutMillis;
            this.wallTimeoutMillis = settings.wallTimeoutMillis;
            this.planningBudgetNanos = settings.planningBudgetNanos;
            this.heuristicWeight = settings.heuristicWeight;
            this.speedPerTick = settings.speedPerTick;
            this.allowSprint = settings.allowSprint;
            this.allowJump = settings.allowJump;
            this.allowSneak = settings.allowSneak;
            this.allowStrafe = settings.allowStrafe;
            this.accelerate = settings.accelerate;
            this.runJump = settings.runJump;
            this.maxFall = settings.maxFall;
            this.yawOffsets = settings.yawOffsets.clone();
            this.jumpYawOffsets = settings.jumpYawOffsets.clone();
            this.cancelWhen = settings.cancelWhen;
        }

        public Builder maxNodes(int value) { this.maxNodes = value; return this; }
        public Builder maxTicks(int value) { this.maxTicks = value; return this; }
        public Builder timeoutMillis(long value) { this.timeoutMillis = value; return this; }

        public Builder wallTimeoutMillis(long value) { this.wallTimeoutMillis = value; return this; }

        public Builder maxFall(double value) { this.maxFall = value; return this; }

        public Builder planningBudgetNanos(long value) { this.planningBudgetNanos = value; return this; }
        public Builder heuristicWeight(double value) { this.heuristicWeight = value; return this; }
        public Builder speedPerTick(double value) { this.speedPerTick = value; return this; }
        public Builder allowSprint(boolean value) { this.allowSprint = value; return this; }
        public Builder allowJump(boolean value) { this.allowJump = value; return this; }
        public Builder allowSneak(boolean value) { this.allowSneak = value; return this; }
        public Builder allowStrafe(boolean value) { this.allowStrafe = value; return this; }
        public Builder accelerate(boolean value) { this.accelerate = value; return this; }
        public Builder runJump(boolean value) { this.runJump = value; return this; }
        public Builder yawOffsets(float... values) { this.yawOffsets = values == null || values.length == 0 ? new float[] {0.0F} : values; return this; }
        public Builder jumpYawOffsets(float... values) { this.jumpYawOffsets = values == null || values.length == 0 ? new float[] {0.0F} : values; return this; }
        public Builder cancelWhen(BooleanSupplier value) { this.cancelWhen = value; return this; }

        public PrecisePathSettings build()
        {
            return new PrecisePathSettings(this);
        }
    }
}
