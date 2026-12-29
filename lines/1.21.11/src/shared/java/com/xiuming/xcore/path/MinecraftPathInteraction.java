package com.xiuming.xcore.path;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class MinecraftPathInteraction implements PathInteraction
{
    private final Minecraft mc;
    private PathPos target;
    private Direction face;

    public MinecraftPathInteraction(Minecraft mc)
    {
        this.mc = mc;
    }

    @Override
    public boolean beginBreak(PathPos pos)
    {
        if (this.mc == null || this.mc.player == null || this.mc.level == null || this.mc.gameMode == null || pos == null)
        {
            return false;
        }
        final BlockPos bp = new BlockPos(pos.x(), pos.y(), pos.z());
        final BlockState state = this.mc.level.getBlockState(bp);
        if (state.isAir())
        {
            return true;
        }
        if (state.getDestroySpeed(this.mc.level, bp) < 0.0F
                || MinecraftPathBreakRules.isProtected(state)
                || !MinecraftPathBreakRules.canBreakNow(this.mc.player))
        {
            return false;
        }
        final Vec3 center = Vec3.atCenterOf(bp);
        if (!withinReach(center) || !hasLineOfSight(center))
        {
            return false;
        }
        final Direction dir = faceToward(this.mc.player.getEyePosition(), center);
        this.target = pos;
        this.face = dir;
        aim(center);
        return this.mc.gameMode.startDestroyBlock(bp, dir);
    }

    @Override
    public boolean tickBreak(PathPos pos)
    {
        if (this.mc == null || this.mc.player == null || this.mc.level == null || this.mc.gameMode == null || pos == null)
        {
            return false;
        }
        final BlockPos bp = new BlockPos(pos.x(), pos.y(), pos.z());
        if (this.mc.level.getBlockState(bp).isAir())
        {
            this.stopBreak();
            return true;
        }
        if (!MinecraftPathBreakRules.canBreakNow(this.mc.player))
        {
            this.stopBreak();
            return false;
        }
        if (this.target == null || !this.target.equals(pos))
        {
            if (!this.beginBreak(pos))
            {
                return false;
            }
            return this.mc.level.getBlockState(bp).isAir();
        }
        final Vec3 center = Vec3.atCenterOf(bp);
        if (!withinReach(center))
        {
            this.stopBreak();
            return false;
        }
        aim(center);
        if (this.face == null)
        {
            this.face = faceToward(this.mc.player.getEyePosition(), center);
        }

        this.mc.gameMode.continueDestroyBlock(bp, this.face);
        return this.mc.level.getBlockState(bp).isAir();
    }

    @Override
    public void stopBreak()
    {
        if (this.mc != null && this.mc.gameMode != null && this.target != null)
        {
            this.mc.gameMode.stopDestroyBlock();
        }
        this.target = null;
    }

    private boolean withinReach(Vec3 targetPoint)
    {
        final double reach = this.mc.player.isCreative() ? 5.0D : 4.5D;
        return this.mc.player.getEyePosition().distanceTo(targetPoint) <= reach + 0.01D;
    }

    private boolean hasLineOfSight(Vec3 targetPoint)
    {
        final Vec3 eye = this.mc.player.getEyePosition();
        if (eye.distanceToSqr(targetPoint) < 0.25D)
        {
            return true;
        }
        final BlockHitResult hit = this.mc.level.clip(new ClipContext(eye, targetPoint, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this.mc.player));
        if (hit.getType() == HitResult.Type.MISS)
        {
            return true;
        }
        return hit.getBlockPos().equals(new BlockPos((int) Math.floor(targetPoint.x),
                (int) Math.floor(targetPoint.y), (int) Math.floor(targetPoint.z)));
    }

    private void aim(Vec3 targetPoint)
    {
        final Vec3 eye = this.mc.player.getEyePosition();
        final double dx = targetPoint.x - eye.x;
        final double dy = targetPoint.y - eye.y;
        final double dz = targetPoint.z - eye.z;
        final double horizontal = Math.sqrt(dx * dx + dz * dz);
        final float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
        final float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        if (MinecraftPathViewControl.active())
        {
            MinecraftPathViewControl.setControlYaw(yaw);
            MinecraftPathViewControl.setControlPitch(pitch);
        }
        else
        {
            this.mc.player.setYRot(yaw);
            this.mc.player.setXRot(pitch);
            this.mc.player.setYHeadRot(yaw);
        }
    }

    private static Direction faceToward(Vec3 eye, Vec3 center)
    {
        final double dx = eye.x - center.x;
        final double dy = eye.y - center.y;
        final double dz = eye.z - center.z;
        final double ax = Math.abs(dx);
        final double ay = Math.abs(dy);
        final double az = Math.abs(dz);
        if (ax >= ay && ax >= az)
        {
            return dx > 0.0D ? Direction.EAST : Direction.WEST;
        }
        if (ay >= ax && ay >= az)
        {
            return dy > 0.0D ? Direction.UP : Direction.DOWN;
        }
        return dz > 0.0D ? Direction.SOUTH : Direction.NORTH;
    }
}
