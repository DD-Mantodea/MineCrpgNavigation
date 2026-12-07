package com.mantodea.minecrpg.navigation.mesh;

/**
 * 多边形引用。
 *
 * 迁移文档 4.1：保留 Detour 的“引用 + Salt”思想，但使用项目自己的 long 编码，
 * 至少包含 Tile 索引、Polygon 索引与 Salt（Tile 版本）。
 */
public final class NavigationPolygonRef {
    public static final long INVALID = 0L;

    private static final int POLYGON_BITS = 18;
    private static final int TILE_BITS = 16;
    private static final int SALT_BITS = 12;

    public static final int MAX_POLYGON_COUNT = 1 << POLYGON_BITS;
    public static final int MAX_TILE_COUNT = 1 << TILE_BITS;
    public static final int MAX_SALT = (1 << SALT_BITS) - 1;

    private static final int POLYGON_SHIFT = 0;
    private static final int TILE_SHIFT = POLYGON_BITS;
    private static final int SALT_SHIFT = POLYGON_BITS + TILE_BITS;

    private static final long POLYGON_MASK = (1L << POLYGON_BITS) - 1L;
    private static final long TILE_MASK = (1L << TILE_BITS) - 1L;
    private static final long SALT_MASK = (1L << SALT_BITS) - 1L;

    private NavigationPolygonRef() {}

    public static long pack(int tileIndex, int polygonIndex, int salt) {
        if (tileIndex < 0 || tileIndex >= MAX_TILE_COUNT)
            throw new IllegalArgumentException("Tile index is out of range: " + tileIndex);

        if (polygonIndex < 0 || polygonIndex >= MAX_POLYGON_COUNT)
            throw new IllegalArgumentException("Polygon index is out of range: " + polygonIndex);

        return ((long) (salt & MAX_SALT) << SALT_SHIFT)
            | ((long) tileIndex << TILE_SHIFT)
            | ((long) polygonIndex << POLYGON_SHIFT);
    }

    public static boolean isValid(long ref) {
        return ref != INVALID;
    }

    public static int tileIndex(long ref) {
        return (int) ((ref >>> TILE_SHIFT) & TILE_MASK);
    }

    public static int polygonIndex(long ref) {
        return (int) ((ref >>> POLYGON_SHIFT) & POLYGON_MASK);
    }

    public static int salt(long ref) {
        return (int) ((ref >>> SALT_SHIFT) & SALT_MASK);
    }

    public static long withSalt(long ref, int salt) {
        return pack(tileIndex(ref), polygonIndex(ref), salt);
    }

    @Override
    public String toString() {
        return "NavigationPolygonRef";
    }
}
