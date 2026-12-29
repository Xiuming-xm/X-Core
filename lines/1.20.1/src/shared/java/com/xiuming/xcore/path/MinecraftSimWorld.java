package com.xiuming.xcore.path;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class MinecraftSimWorld implements SimWorld
{
    private final Level level;

    public MinecraftSimWorld(Level level)
    {
        if (level == null)
        {
            throw new IllegalArgumentException("level 不能为 null");
        }

        this.level = level;
    }

    public static MinecraftSimWorld of(Level level)
    {
        return new MinecraftSimWorld(level);
    }

    public Level level()
    {
        return this.level;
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
    public boolean isLoaded(int chunkX, int chunkZ)
    {
        return this.level.getChunkSource().hasChunk(chunkX, chunkZ);
    }

    @Override
    public void addCollisionBoxes(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
            List<SimBox> out)
    {
        if (maxX - minX <= 0.0D || maxY - minY <= 0.0D || maxZ - minZ <= 0.0D)
        {
            return;
        }

        final Iterable<VoxelShape> shapes = this.level.getBlockCollisions(null,
                new AABB(minX, minY, minZ, maxX, maxY, maxZ));
        for (final VoxelShape shape : shapes)
        {
            if (shape == null || shape.isEmpty())
            {
                continue;
            }

            for (final AABB box : shape.toAabbs())
            {
                out.add(new SimBox(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ));
            }
        }
    }

    @Override
    public double blockFriction(int x, int y, int z)
    {
        return this.state(x, y, z).getBlock().getFriction();
    }

    @Override
    public double blockSpeedFactor(int x, int y, int z)
    {
        final BlockState state = this.state(x, y, z);
        return state.is(Blocks.SOUL_SAND) || state.is(Blocks.HONEY_BLOCK) ? 0.4D : 1.0D;
    }

    @Override
    public double blockJumpFactor(int x, int y, int z)
    {
        return this.state(x, y, z).is(Blocks.HONEY_BLOCK) ? 0.5D : 1.0D;
    }

    @Override
    public boolean isClimbable(int x, int y, int z)
    {
        return this.state(x, y, z).is(BlockTags.CLIMBABLE);
    }

    @Override
    public boolean isScaffolding(int x, int y, int z)
    {
        return this.state(x, y, z).is(Blocks.SCAFFOLDING);
    }

    @Override
    public boolean isWater(int x, int y, int z)
    {
        return this.state(x, y, z).getFluidState().is(FluidTags.WATER);
    }

    @Override
    public boolean isLava(int x, int y, int z)
    {
        return this.state(x, y, z).getFluidState().is(FluidTags.LAVA);
    }

    @Override
    public double fluidHeight(int x, int y, int z)
    {
        final BlockPos pos = new BlockPos(x, y, z);
        final BlockState state = this.level.getBlockState(pos);
        if (state.getFluidState().isEmpty())
        {
            return 0.0D;
        }

        return (double) state.getFluidState().getHeight(this.level, pos);
    }

    @Override
    public boolean isWeb(int x, int y, int z)
    {
        return this.state(x, y, z).is(Blocks.COBWEB);
    }

    @Override
    public boolean isSweetBerryBush(int x, int y, int z)
    {
        return this.state(x, y, z).is(Blocks.SWEET_BERRY_BUSH);
    }

    @Override
    public boolean isPowderSnow(int x, int y, int z)
    {
        return this.state(x, y, z).is(Blocks.POWDER_SNOW);
    }

    @Override
    public boolean isHoney(int x, int y, int z)
    {
        return this.state(x, y, z).is(Blocks.HONEY_BLOCK);
    }

    @Override
    public boolean isSlime(int x, int y, int z)
    {
        return this.state(x, y, z).is(Blocks.SLIME_BLOCK);
    }

    private BlockState state(int x, int y, int z)
    {
        return this.level.getBlockState(new BlockPos(x, y, z));
    }
}
