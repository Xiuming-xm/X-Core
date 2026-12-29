package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.List;

import com.xiuming.xcore.path.MoveProfileCalibrator;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class PlayerMotionProbe
{
    private static final int WALK_TICKS = 8;
    private static final int SPRINT_TICKS = 12;
    private static final int JUMP_AIR_TICKS = 10;
    private static final int TOTAL_TICKS = WALK_TICKS + SPRINT_TICKS + 1 + JUMP_AIR_TICKS;

    private MinecraftPathDriver driver;
    private MinecraftMoveSimulation simulation;
    private MoveProfile baseProfile;
    private MoveProfile calibratedProfile;
    private final List<MotionSample> samples = new ArrayList<MotionSample>();
    private MoveInput currentInput;
    private MoveState beforeState;
    private int step;
    private float startYaw;
    private float startPitch;
    private boolean running;
    private boolean success;
    private String message = "";
    private String signature = "";

    public boolean running() { return this.running; }

    public boolean success() { return this.success; }

    public String message() { return this.message; }

    public MoveProfile profile() { return this.calibratedProfile; }

    public String signature() { return this.signature; }

    public boolean isCurrent(Minecraft mc)
    {
        return this.calibratedProfile != null && mc != null && mc.player != null
                && this.signature.equals(signature(mc.player));
    }

    public static String signature(LocalPlayer player)
    {
        if (player == null)
        {
            return "";
        }
        final MobEffectInstance speed = player.getEffect(MobEffects.MOVEMENT_SPEED);
        final MobEffectInstance slow = player.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        final MobEffectInstance jump = player.getEffect(MobEffects.JUMP);
        final MobEffectInstance levitation = player.getEffect(MobEffects.LEVITATION);
        return player.getAttributeValue(Attributes.MOVEMENT_SPEED) + "|"
                + player.getAttributeValue(Attributes.JUMP_STRENGTH) + "|"
                + player.getAttributeValue(Attributes.GRAVITY) + "|"
                + player.maxUpStep() + "|"
                + (speed == null ? -1 : speed.getAmplifier()) + "|"
                + (slow == null ? -1 : slow.getAmplifier()) + "|"
                + (jump == null ? -1 : jump.getAmplifier()) + "|"
                + (levitation == null ? -1 : levitation.getAmplifier()) + "|"
                + player.getAbilities().flying;
    }

    public boolean canStart(Minecraft mc)
    {
        return !this.running && safeGround(mc);
    }

    public boolean start(Minecraft mc)
    {
        if (this.running)
        {
            return false;
        }
        this.success = false;
        this.message = "";
        this.calibratedProfile = null;
        this.signature = "";
        if (mc == null || mc.player == null || mc.level == null)
        {
            this.message = "没有玩家或世界";
            return false;
        }
        if (!safeGround(mc))
        {
            this.message = "需要站在 2 格内无障碍的平地才能测量移动数据";
            return false;
        }
        final LocalPlayer player = mc.player;
        this.driver = new MinecraftPathDriver(player);
        this.driver.attach();
        this.simulation = new MinecraftMoveSimulation(player);
        this.baseProfile = this.simulation.profile();
        this.samples.clear();
        this.step = 0;
        this.startYaw = player.getYRot();
        this.startPitch = player.getXRot();
        this.signature = signature(player);
        this.beforeState = this.simulation.initialState();
        this.currentInput = inputFor(0, this.startYaw);
        this.driver.apply(this.currentInput);
        this.running = true;
        return true;
    }

    public void tick(Minecraft mc)
    {
        if (!this.running)
        {
            return;
        }
        if (mc == null || mc.player == null || mc.level == null || this.simulation == null
                || !this.driver.attached())
        {
            this.cancel(mc);
            return;
        }
        final MoveState after = this.simulation.initialState();
        this.samples.add(new MotionSample(this.currentInput, this.beforeState, after));
        this.step++;
        if (this.step >= TOTAL_TICKS)
        {
            this.finish(mc);
            return;
        }
        this.beforeState = after;
        this.currentInput = inputFor(this.step, this.startYaw);
        this.driver.apply(this.currentInput);
    }

    public void cancel(Minecraft mc)
    {
        if (this.driver != null)
        {
            this.driver.detach();
        }
        if (mc != null && mc.player != null)
        {
            mc.player.setYRot(this.startYaw);
            mc.player.setXRot(this.startPitch);
        }
        this.running = false;
        this.success = false;
        if (this.message.isEmpty())
        {
            this.message = "测量被取消";
        }
    }

    private void finish(Minecraft mc)
    {
        if (this.driver != null)
        {
            this.driver.detach();
        }
        if (mc != null && mc.player != null)
        {
            mc.player.setYRot(this.startYaw);
            mc.player.setXRot(this.startPitch);

            final MoveProfileCalibrator.Result result = MoveProfileCalibrator.calibrate(
                    this.simulation.world(), this.baseProfile, this.samples);
            if (result.success())
            {
                this.simulation.setMeasuredProfile(result.profile());
                this.calibratedProfile = result.profile();
                this.success = true;
                this.message = "测量成功 residual=" + String.format("%.4f", result.residual())
                        + " samples=" + result.samples();
            }
            else
            {
                this.message = "测量失败：" + result.reason() + " residual="
                        + String.format("%.4f", result.residual());
            }
        }
        this.running = false;
    }

    private static MoveInput inputFor(int step, float yaw)
    {
        if (step < WALK_TICKS)
        {
            return new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, false);
        }
        if (step < WALK_TICKS + SPRINT_TICKS)
        {
            return new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, true);
        }
        if (step == WALK_TICKS + SPRINT_TICKS)
        {
            return new MoveInput(yaw, 0.0F, 1.0F, 0.0F, true, false, true);
        }
        return new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, true);
    }

    private static boolean safeGround(Minecraft mc)
    {
        if (mc == null || mc.player == null || mc.level == null)
        {
            return false;
        }
        final LocalPlayer p = mc.player;
        final Level level = mc.level;
        if (!p.onGround() || p.isInWater() || p.isInLava() || p.onClimbable() || p.isSpectator()
                || p.isPassenger() || p.getAbilities().flying || p.isSleeping())
        {
            return false;
        }
        final double yaw = Math.toRadians(p.getYRot());
        final double fx = -Math.sin(yaw);
        final double fz = Math.cos(yaw);
        final int footY = (int) Math.floor(p.getY());
        for (int forward = 0; forward <= 4; forward++)
        {
            for (int side = -1; side <= 1; side++)
            {
                final double sx = -fz * (double) side;
                final double sz = fx * (double) side;
                final int bx = (int) Math.floor(p.getX() + fx * forward + sx * 0.6D);
                final int bz = (int) Math.floor(p.getZ() + fz * forward + sz * 0.6D);
                final BlockPos foot = new BlockPos(bx, footY, bz);
                if (!level.getBlockState(foot).isAir() || !level.getBlockState(foot.above()).isAir())
                {
                    return false;
                }
                final BlockPos below = foot.below();
                if (level.getBlockState(below).getCollisionShape(level, below).isEmpty())
                {
                    return false;
                }
            }
        }
        return true;
    }
}
