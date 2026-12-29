package com.xiuming.xcore.path;

import java.util.List;

public interface SimWorld
{
    int minY();

    int maxY();

    boolean isLoaded(int chunkX, int chunkZ);

    void addCollisionBoxes(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, List<SimBox> out);

    double blockFriction(int x, int y, int z);

    double blockSpeedFactor(int x, int y, int z);

    double blockJumpFactor(int x, int y, int z);

    boolean isClimbable(int x, int y, int z);

    boolean isScaffolding(int x, int y, int z);

    boolean isWater(int x, int y, int z);

    boolean isLava(int x, int y, int z);

    double fluidHeight(int x, int y, int z);

    boolean isWeb(int x, int y, int z);

    boolean isSweetBerryBush(int x, int y, int z);

    boolean isPowderSnow(int x, int y, int z);

    boolean isHoney(int x, int y, int z);

    boolean isSlime(int x, int y, int z);
}
