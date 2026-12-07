package com.mantodea.minecrpg.navigation.mesh;

/**
 * 导航顶点。
 *
 * 迁移文档 10.3：几何顶点使用连续数组存储于 Tile 中，该类型只用于对外表达单个顶点。
 */
public final class NavigationVertex {
    private final float x;
    private final float y;
    private final float z;

    public NavigationVertex(float x, float y, float z) {
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z))
            throw new IllegalArgumentException("Navigation vertex must be finite");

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

    public float[] position() {
        return new float[] {x, y, z};
    }

    public float distanceSquared(NavigationVertex other) {
        if (other == null)
            throw new IllegalArgumentException("Navigation vertex cannot be null");

        var dx = x - other.x;
        var dy = y - other.y;
        var dz = z - other.z;

        return dx * dx + dy * dy + dz * dz;
    }

    @Override
    public String toString() {
        return "NavigationVertex[" + x + ", " + y + ", " + z + "]";
    }
}
