package com.xiuming.xcore.path;

public final class MoveInput
{
    private final float yaw;
    private final float pitch;
    private final float forward;
    private final float strafe;
    private final boolean jump;
    private final boolean sneak;
    private final boolean sprint;

    public MoveInput(float yaw, float pitch, float forward, float strafe, boolean jump, boolean sneak, boolean sprint)
    {
        this.yaw = yaw;
        this.pitch = pitch;
        this.forward = clamp(forward);
        this.strafe = clamp(strafe);
        this.jump = jump;
        this.sneak = sneak;
        this.sprint = sprint;
    }

    private static float clamp(float value)
    {
        return value < -1.0F ? -1.0F : (value > 1.0F ? 1.0F : value);
    }

    public static MoveInput idle(float yaw)
    {
        return new MoveInput(yaw, 0.0F, 0.0F, 0.0F, false, false, false);
    }

    static MoveInput standby(MoveState live)
    {
        if (!live.inWater() && !live.inLava())
        {

            final double vx = live.vx();
            final double vz = live.vz();
            final double speed = Math.hypot(vx, vz);
            if (live.onGround() && speed > 0.06D)
            {
                final float yaw = (float) Math.toDegrees(Math.atan2(vx, -vz));
                final float forward = Math.min(0.65F, (float) speed * 2.5F);
                return new MoveInput(yaw, 0.0F, forward, 0.0F, false, true, false);
            }
            return idle(live.yaw());
        }
        final double vy = live.vy();
        if (vy <= -0.005D)
        {

            return new MoveInput(live.yaw(), 0.0F, 0.0F, 0.0F, true, false, false);
        }
        if (vy >= 0.03D)
        {

            return new MoveInput(live.yaw(), 0.0F, 0.0F, 0.0F, false, true, false);
        }
        return idle(live.yaw());
    }

    public static MoveInput walk(float yaw)
    {
        return new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, false);
    }

    public static MoveInput sprintWalk(float yaw)
    {
        return new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, true);
    }

    public static MoveInput jumpWalk(float yaw, boolean sprint)
    {
        return new MoveInput(yaw, 0.0F, 1.0F, 0.0F, true, false, sprint);
    }

    public static MoveInput sneakWalk(float yaw)
    {
        return new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, true, false);
    }

    public float yaw() { return this.yaw; }
    public float pitch() { return this.pitch; }
    public float forward() { return this.forward; }
    public float strafe() { return this.strafe; }
    public boolean jump() { return this.jump; }
    public boolean sneak() { return this.sneak; }
    public boolean sprint() { return this.sprint; }

    public MoveInput withYaw(float yaw)
    {
        return new MoveInput(yaw, this.pitch, this.forward, this.strafe, this.jump, this.sneak, this.sprint);
    }

    public MoveInput withForward(float forward)
    {
        return new MoveInput(this.yaw, this.pitch, forward, this.strafe, this.jump, this.sneak, this.sprint);
    }

    @Override
    public String toString()
    {
        return "MoveInput[yaw=" + this.yaw + ",fwd=" + this.forward + ",strafe=" + this.strafe
                + ",jump=" + this.jump + ",sneak=" + this.sneak + ",sprint=" + this.sprint + "]";
    }
}
