package com.xiuming.xcore.path;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class MinecraftPathWorld implements PathWorld
{
    private final Level level;
    private final Player player;

    public MinecraftPathWorld(Level level, Player player)
    {
        if (level == null)
        {
            throw new IllegalArgumentException("level 不能为 null");
        }

        this.level = level;
        this.player = player;
    }

    public static MinecraftPathWorld of(Player player)
    {
        return new MinecraftPathWorld(player.level(), player);
    }

    public static PathTarget entityTarget(Entity entity)
    {
        if (entity == null)
        {
            throw new IllegalArgumentException("entity 不能为 null");
        }

        return () -> new PathPos((int) Math.floor(entity.getX()), (int) Math.floor(entity.getY()),
                (int) Math.floor(entity.getZ()));
    }

    @Override
    public int minY()
    {
        return this.level.getMinBuildHeight();
    }

    @Override
    public int maxY()
    {
        return this.level.getMaxBuildHeight();
    }

    @Override
    public boolean isLoaded(int x, int z)
    {
        return this.level.getChunkSource().hasChunk(x >> 4, z >> 4);
    }

    @Override
    public boolean isPassable(int x, int y, int z)
    {
        if (!this.isLoaded(x, z))
        {
            return false;
        }

        final BlockState state = this.level.getBlockState(new BlockPos(x, y, z));
        return state.getCollisionShape(this.level, new BlockPos(x, y, z)).isEmpty();
    }

    @Override
    public boolean isSolid(int x, int y, int z)
    {
        if (!this.isLoaded(x, z))
        {
            return false;
        }

        final BlockState state = this.level.getBlockState(new BlockPos(x, y, z));
        return !state.getCollisionShape(this.level, new BlockPos(x, y, z)).isEmpty();
    }

    @Override
    public boolean isStandSurface(int x, int y, int z)
    {
        if (!this.isLoaded(x, z))
        {
            return false;
        }

        final BlockPos pos = new BlockPos(x, y, z);
        final VoxelShape shape = this.level.getBlockState(pos).getCollisionShape(this.level, pos);
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) <= 1.0D + 1.0E-3D;
    }

    @Override
    public boolean isLiquid(int x, int y, int z)
    {
        if (!this.isLoaded(x, z))
        {
            return false;
        }

        return !this.level.getBlockState(new BlockPos(x, y, z)).getFluidState().isEmpty();
    }

    @Override
    public boolean playerCanFly()
    {
        return this.player != null && (this.player.getAbilities().mayfly
                || this.player.getAbilities().flying || this.player.isSpectator());
    }

    @Override
    public boolean canMine(int x, int y, int z)
    {
        if (!this.isLoaded(x, z))
        {
            return false;
        }

        final BlockPos pos = new BlockPos(x, y, z);
        final BlockState state = this.level.getBlockState(pos);
        return !state.isAir() && !MinecraftPathBreakRules.isProtected(state)
                && MinecraftPathBreakRules.canBreakNow(this.player)
                && state.getDestroySpeed(this.level, pos) >= 0.0F;
    }

    @Override
    public double miningCost(int x, int y, int z)
    {
        if (!this.canMine(x, y, z))
        {
            return 0.0D;
        }

        final BlockPos pos = new BlockPos(x, y, z);
        final float hardness = this.level.getBlockState(pos).getDestroySpeed(this.level, pos);
        return Math.max(0.25D, Math.min(50.0D, hardness * 1.5D));
    }
}
