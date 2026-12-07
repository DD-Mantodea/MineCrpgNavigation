package com.mantodea.minecrpg.navigation.query;

/**
 * 导航路径点 / 空间位置。
 *
 * 迁移文档 10.1：NavPathPoint 的内部化名称。
 * 独立于 Minecraft Vec3，避免算法模块依赖世界类型（迁移文档 10.4）。
 */
public final class NavigationPoint {
    private final float x;
    private final float y;
    private final float z;

    public NavigationPoint(float x, float y, float z) {
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z))
            throw new IllegalArgumentException("Navigation point must be finite");

        this.x = x;
        this.y = y;
        this.z = z;
    }

    public float x() {
        return x;
    }

    public float y() {
        return y;
    }

    public float z() {
        return z;
    }

    public float[] toArray() {
        return new float[] {x, y, z};
    }

    public NavigationPoint withY(float value) {
        return new NavigationPoint(x, value, z);
    }

    public float distance(NavigationPoint other) {
        if (other == null)
            throw new IllegalArgumentException("Navigation point cannot be null");

        return (float) Math.sqrt(distanceSquared(other));
    }

    public float distanceSquared(NavigationPoint other) {
        var dx = x - other.x;
        var dy = y - other.y;
        var dz = z - other.z;

        return dx * dx + dy * dy + dz * dz;
    }

    public float horizontalDistance(NavigationPoint other) {
        var dx = x - other.x;
        var dz = z - other.z;

        return (float) Math.sqrt(dx * dx + dz * dz);
    }

    public NavigationPoint lerp(NavigationPoint other, float t) {
        return new NavigationPoint(
            x + (other.x - x) * t,
            y + (other.y - y) * t,
            z + (other.z - z) * t
        );
    }

    @Override
    public boolean equals(Object other) {
        if (this == other)
            return true;

        if (other instanceof NavigationPoint point)
            return Float.floatToIntBits(x) == Float.floatToIntBits(point.x)
                && Float.floatToIntBits(y) == Float.floatToIntBits(point.y)
                && Float.floatToIntBits(z) == Float.floatToIntBits(point.z);

        return false;
    }

    @Override
    public int hashCode() {
        var result = Float.floatToIntBits(x);

        result = 31 * result + Float.floatToIntBits(y);
        result = 31 * result + Float.floatToIntBits(z);

        return result;
    }

    @Override
    public String toString() {
        return "NavigationPoint[" + x + ", " + y + ", " + z + "]";
    }
}
