package com.xiuming.xcore.gui;

public final class HoldToConfirm
{
    private final long requiredMs;
    private boolean pressing;
    private long startedAt;
    private boolean completed;

    public HoldToConfirm()
    {
        this(UiMetrics.HOLD_CONFIRM_MS);
    }

    public HoldToConfirm(long requiredMs)
    {
        this.requiredMs = Math.max(1L, requiredMs);
    }

    public long requiredMs()
    {
        return this.requiredMs;
    }

    public void press(long nowMs)
    {
        this.pressing = true;
        this.startedAt = nowMs;
        this.completed = false;
    }

    public float progress(long nowMs)
    {
        if (!this.pressing)
        {
            return this.completed ? 1.0F : 0.0F;
        }

        final long elapsed = Math.max(0L, nowMs - this.startedAt);
        final float value = elapsed / (float) this.requiredMs;

        if (value >= 1.0F)
        {
            this.completed = true;
            return 1.0F;
        }

        return value;
    }

    public boolean reached(long nowMs)
    {
        return this.progress(nowMs) >= 1.0F;
    }

    public boolean pressing()
    {
        return this.pressing;
    }

    public boolean release(long nowMs)
    {
        final boolean done = this.pressing && this.progress(nowMs) >= 1.0F;
        this.pressing = false;
        this.completed = done;
        return done;
    }

    public void cancel()
    {
        this.pressing = false;
        this.completed = false;
        this.startedAt = 0L;
    }
}
