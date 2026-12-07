package com.mantodea.minecrpg.navigation.geometry;

/**
 * 导航采集范围。
 *
 * 迁移文档 3.1 / 6.1：世界几何采集按 Tile 范围进行，Tile 具有独立世界坐标范围，
 * 并允许与相邻 Tile 存在边界重叠区域。
 */
public final class NavigationBounds {
    private final float minX;
    private final float minY;
    private final float minZ;
    private final float maxX;
    private final float maxY;
    private final float maxZ;

    public NavigationBounds(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        if (!Float.isFinite(minX)
            || !Float.isFinite(minY)
            || !Float.isFinite(minZ)
            || !Float.isFinite(maxX)
            || !Float.isFinite(maxY)
            || !Float.isFinite(maxZ)
        )
            throw new IllegalArgumentException("Navigation bounds cannot contain non-finite values");

        if (maxX <= minX || maxY <= minY || maxZ <= minZ)
            throw new IllegalArgumentException("Navigation bounds must have positive extents");

        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }

    public static NavigationBounds of(float[] min, float[] max) {
        if (min == null || max == null || min.length < 3 || max.length < 3)
            throw new IllegalArgumentException("Navigation bounds vectors must contain three components");

        return new NavigationBounds(min[0], min[1], min[2], max[0], max[1], max[2]);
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

    public GeometryBounds geometryBounds() {
        return new GeometryBounds(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public boolean contains(float x, float z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    public boolean overlaps(GeometryBounds bounds) {
        if (bounds == null)
            throw new IllegalArgumentException("Bounds cannot be null");

        return bounds.overlaps(geometryBounds());
    }

    public NavigationBounds expanded(float amount) {
        if (!Float.isFinite(amount))
            throw new IllegalArgumentException("Expansion amount must be finite");

        return new NavigationBounds(
            minX - amount,
            minY - amount,
            minZ - amount,
            maxX + amount,
            maxY + amount,
            maxZ + amount
        );
    }

    @Override
    public String toString() {
        return "NavigationBounds[" + minX + ", " + minY + ", " + minZ + " -> " + maxX + ", " + maxY + ", " + maxZ + "]";
    }
}
