package com.mantodea.minecrpg.navigation.mesh;

/**
 * 多边形邻接连接。
 *
 * 迁移文档 4.1：targetPolygonRef 指向相邻多边形，edgeIndex 表示当前多边形的哪条边与之相连。
 */
public final class NavigationLink {
    private final long targetPolygonRef;
    private final int edgeIndex;

    public NavigationLink(long targetPolygonRef, int edgeIndex) {
        if (!NavigationPolygonRef.isValid(targetPolygonRef))
            throw new IllegalArgumentException("Navigation link target cannot be invalid");

        if (edgeIndex < 0)
            throw new IllegalArgumentException("Navigation link edge index cannot be negative");

        this.targetPolygonRef = targetPolygonRef;
        this.edgeIndex = edgeIndex;
    }

    public long targetPolygonRef() {
        return targetPolygonRef;
    }

    public int edgeIndex() {
        return edgeIndex;
    }

    @Override
    public String toString() {
        return "NavigationLink[edge=" + edgeIndex + ", target=" + targetPolygonRef + "]";
    }
}
