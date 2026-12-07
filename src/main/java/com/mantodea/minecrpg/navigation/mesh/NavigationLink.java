package com.mantodea.minecrpg.navigation.mesh;

/**
 * 多边形邻接连接。
 *
 * 迁移文档 4.1：targetPolygonRef 指向相邻多边形，edgeIndex 表示当前多边形的哪条边与之相连。
 *
 * 链接分为两类（整改 N-02）：
 * - 内部链接（external = false）：目标多边形位于同一个 Tile，Tile 索引变化时需要重打包；
 * - 跨 Tile 链接（external = true）：目标多边形位于另一个 Tile，Tile 索引变化时只能清理后重建，
 *   不能按当前 Tile 的索引重打包。
 */
public final class NavigationLink {
    private final long targetPolygonRef;
    private final int edgeIndex;
    private final boolean external;

    public NavigationLink(long targetPolygonRef, int edgeIndex) {
        this(targetPolygonRef, edgeIndex, false);
    }

    public NavigationLink(long targetPolygonRef, int edgeIndex, boolean external) {
        if (!NavigationPolygonRef.isValid(targetPolygonRef))
            throw new IllegalArgumentException("Navigation link target cannot be invalid");

        if (edgeIndex < 0)
            throw new IllegalArgumentException("Navigation link edge index cannot be negative");

        this.targetPolygonRef = targetPolygonRef;
        this.edgeIndex = edgeIndex;
        this.external = external;
    }

    public static NavigationLink external(long targetPolygonRef, int edgeIndex) {
        return new NavigationLink(targetPolygonRef, edgeIndex, true);
    }

    public long targetPolygonRef() {
        return targetPolygonRef;
    }

    public int edgeIndex() {
        return edgeIndex;
    }

    public boolean external() {
        return external;
    }

    @Override
    public String toString() {
        return "NavigationLink[edge=" + edgeIndex + ", target=" + targetPolygonRef + ", external=" + external + "]";
    }
}
