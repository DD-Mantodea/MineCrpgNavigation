package com.mantodea.minecrpg.navigation.geometry;

/**
 * 轴对齐包围盒。
 *
 * 迁移文档 2.1 / 3.1：几何采集、Tile 裁剪、空间查询统一使用该类型；
 * 不导入任何 Minecraft 类型（迁移文档 10.4）。
 */
public final class GeometryBounds {
    private final float minX;
    private final float minY;
    private final float minZ;
    private final float maxX;
    private final float maxY;
    private final float maxZ;

    public GeometryBounds(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        if (!Float.isFinite(minX)
            || !Float.isFinite(minY)
            || !Float.isFinite(minZ)
            || !Float.isFinite(maxX)
            || !Float.isFinite(maxY)
            || !Float.isFinite(maxZ)
        )
            throw new IllegalArgumentException("Geometry bounds cannot contain non-finite values");

        if (maxX < minX || maxY < minY || maxZ < minZ)
            throw new IllegalArgumentException("Geometry bounds minimum cannot exceed maximum");

        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }

    public static GeometryBounds of(float[] min, float[] max) {
        if (min == null || max == null || min.length < 3 || max.length < 3)
            throw new IllegalArgumentException("Geometry bounds vectors must contain three components");

        return new GeometryBounds(min[0], min[1], min[2], max[0], max[1], max[2]);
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

    public float[] min() {
        return new float[] {minX, minY, minZ};
    }

    public float[] max() {
        return new float[] {maxX, maxY, maxZ};
    }

    public float widthX() {
        return maxX - minX;
    }

    public float heightY() {
        return maxY - minY;
    }

    public float depthZ() {
        return maxZ - minZ;
    }

    public boolean overlaps(GeometryBounds other) {
        if (other == null)
            throw new IllegalArgumentException("Bounds cannot be null");

        return minX <= other.maxX
            && maxX >= other.minX
            && minY <= other.maxY
            && maxY >= other.minY
            && minZ <= other.maxZ
            && maxZ >= other.minZ;
    }

    public boolean contains(float x, float y, float z) {
        return x >= minX
            && x <= maxX
            && y >= minY
            && y <= maxY
            && z >= minZ
            && z <= maxZ;
    }

    public GeometryBounds union(GeometryBounds other) {
        if (other == null)
            throw new IllegalArgumentException("Bounds cannot be null");

        return new GeometryBounds(
            Math.min(minX, other.minX),
            Math.min(minY, other.minY),
            Math.min(minZ, other.minZ),
            Math.max(maxX, other.maxX),
            Math.max(maxY, other.maxY),
            Math.max(maxZ, other.maxZ)
        );
    }

    public GeometryBounds expand(float amount) {
        if (!Float.isFinite(amount) || amount < 0.0f)
            throw new IllegalArgumentException("Expansion amount must be finite and non-negative");

        return new GeometryBounds(
            minX - amount,
            minY - amount,
            minZ - amount,
            maxX + amount,
            maxY + amount,
            maxZ + amount
        );
    }

    public float centerX() {
        return (minX + maxX) * 0.5f;
    }

    public float centerY() {
        return (minY + maxY) * 0.5f;
    }

    public float centerZ() {
        return (minZ + maxZ) * 0.5f;
    }

    @Override
    public String toString() {
        return "GeometryBounds[" + minX + ", " + minY + ", " + minZ + " -> " + maxX + ", " + maxY + ", " + maxZ + "]";
    }
}
