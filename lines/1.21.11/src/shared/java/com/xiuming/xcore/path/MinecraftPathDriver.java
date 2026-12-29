package com.xiuming.xcore.path;

import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec2;

public final class MinecraftPathDriver
{
    private final LocalPlayer player;
    private ScriptedInput scripted;
    private ClientInput original;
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

    public static final class ScriptedInput extends ClientInput
    {
        @Override
        public void tick()
        {
        }

        private void set(MoveInput in)
        {
            this.keyPresses = new net.minecraft.world.entity.player.Input(
                    in.forward() > 0.0F,
                    in.forward() < 0.0F,
                    in.strafe() > 0.0F,
                    in.strafe() < 0.0F,
                    in.jump(),
                    in.sneak(),
                    in.sprint());
            this.moveVector = new Vec2(in.strafe(), in.forward());
        }

        private void reset()
        {
            this.keyPresses = net.minecraft.world.entity.player.Input.EMPTY;
            this.moveVector = new Vec2(0.0F, 0.0F);
        }
    }
}
