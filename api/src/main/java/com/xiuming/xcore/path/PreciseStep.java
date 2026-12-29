package com.xiuming.xcore.path;

public final class PreciseStep
{
    private final MoveInput input;
    private final MoveState stateAfter;
    private final int tick;

    public PreciseStep(MoveInput input, MoveState stateAfter, int tick)
    {
        this.input = input;
        this.stateAfter = stateAfter;
        this.tick = tick;
    }

    public MoveInput input() { return this.input; }

    public MoveState stateAfter() { return this.stateAfter; }

    public int tick() { return this.tick; }
}
