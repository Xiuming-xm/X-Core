package com.xiuming.xcore.path;

public final class MotionSample
{
    private final MoveInput input;
    private final MoveState before;
    private final MoveState after;

    public MotionSample(MoveInput input, MoveState before, MoveState after)
    {
        if (input == null || before == null || after == null)
        {
            throw new IllegalArgumentException("input/before/after 不能为 null");
        }
        this.input = input;
        this.before = before;
        this.after = after;
    }

    public MoveInput input() { return this.input; }

    public MoveState before() { return this.before; }

    public MoveState after() { return this.after; }
}
