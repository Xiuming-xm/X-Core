package com.xiuming.xcore.path;

import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;

public final class MinecraftPathDriver
{
    private final LocalPlayer player;
    private ScriptedInput scripted;
    private Input original;
    private boolean wasSprinting;
    private boolean attached;

    public MinecraftPathDriver(LocalPlayer player)
    {
        if (player == null)
        {
            throw new IllegalArgumentException("player 不能为 null");
        }

        this.player = player;
    }

    public LocalPlayer player()
    {
        return this.player;
    }

    public boolean attached()
    {
        return this.attached;
    }

    public void attach()
    {
        if (this.attached)
        {
            return;
        }

        this.original = this.player.input;
        this.wasSprinting = this.player.isSprinting();
        this.scripted = this.original instanceof ScriptedInput ? (ScriptedInput) this.original : new ScriptedInput();
        this.scripted.reset();
        this.player.input = this.scripted;
        this.attached = true;
    }

    public void apply(MoveInput input)
    {
        if (!this.attached || input == null)
        {
            return;
        }

        this.scripted.set(input);

        if (input.sprint())
        {
            this.player.setSprinting(true);
        }

        final float referenceYaw = MinecraftPathViewControl.active()
                ? MinecraftPathViewControl.controlYaw() : this.player.getYRot();
        final float yaw = AngleUtil.alignToNearestTurn(referenceYaw, input.yaw());
        if (MinecraftPathViewControl.active())
        {
            MinecraftPathViewControl.setControlYaw(yaw);
            MinecraftPathViewControl.setControlPitch(input.pitch());
        }
        else
        {
            this.player.setYRot(yaw);
            this.player.setXRot(input.pitch());
        }
    }

    public void release()
    {
        if (!this.attached)
        {
            return;
        }

        this.scripted.reset();
        this.player.setSprinting(false);
    }

    public void detach()
    {
        if (!this.attached)
        {
            return;
        }

        this.scripted.reset();
        if (this.player.input == this.scripted)
        {
            this.player.input = this.original;
        }
        this.player.setSprinting(this.wasSprinting);
        this.attached = false;
    }

    public static final class ScriptedInput extends Input
    {
        @Override
        public void tick(boolean movingSlowly, float sneakingSpeed)
        {
        }

        private void set(MoveInput in)
        {
            this.forwardImpulse = in.forward();
            this.leftImpulse = in.strafe();
            this.up = in.forward() > 0.0F;
            this.down = in.forward() < 0.0F;
            this.left = in.strafe() > 0.0F;
            this.right = in.strafe() < 0.0F;
            this.jumping = in.jump();
            this.shiftKeyDown = in.sneak();
        }

        private void reset()
        {
            this.forwardImpulse = 0.0F;
            this.leftImpulse = 0.0F;
            this.up = false;
            this.down = false;
            this.left = false;
            this.right = false;
            this.jumping = false;
            this.shiftKeyDown = false;
        }
    }
}
