package com.xiuming.xcore.path;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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

        final int x0 = (int) Math.floor(minX);
        final int y0 = (int) Math.floor(minY);
        final int z0 = (int) Math.floor(minZ);
        final int x1 = (int) Math.floor(maxX);
        final int y1 = (int) Math.floor(maxY);
        final int z1 = (int) Math.floor(maxZ);
        for (int x = x0; x <= x1; x++)
        {
            for (int z = z0; z <= z1; z++)
            {
                if (!this.level.getChunkSource().hasChunk(x >> 4, z >> 4))
                {
                    continue;
                }

                for (int y = y0; y <= y1; y++)
                {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = this.level.getBlockState(pos);
                    final VoxelShape shape = state.getCollisionShape(this.level, pos);
                    if (shape.isEmpty())
                    {
                        continue;
                    }

                    for (final net.minecraft.world.phys.AABB box : shape.toAabbs())
                    {
                        out.add(new SimBox(pos.getX() + box.minX, pos.getY() + box.minY, pos.getZ() + box.minZ,
                                pos.getX() + box.maxX, pos.getY() + box.maxY, pos.getZ() + box.maxZ));
                    }
                }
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
