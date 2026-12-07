package com.mantodea.minecrpg.navigation.world;

/**
 * 方块碰撞箱（世界坐标）。
 *
 * 迁移文档 3.1：VoxelShape / BlockState 只能由 Minecraft 适配层访问，
 * 转换后的纯数据通过该类型交给几何采集器。
 */
public final class GeometryBox {
    private final float minX;
    private final float minY;
    private final float minZ;
    private final float maxX;
    private final float maxY;
    private final float maxZ;

    public GeometryBox(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        if (maxX < minX || maxY < minY || maxZ < minZ)
            throw new IllegalArgumentException("Geometry box minimum cannot exceed maximum");

        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }

    public float minX() {
        return minX;
    }

    public float minY() {
        return minY;
    }

    public float minZ() {
        return minZ;
    }

    public float maxX() {
        return maxX;
    }

    public float maxY() {
        return maxY;
    }

    public float maxZ() {
        return maxZ;
    }

    @Override
    public String toString() {
        return "GeometryBox[" + minX + ", " + minY + ", " + minZ + " -> " + maxX + ", " + maxY + ", " + maxZ + "]";
    }
}
