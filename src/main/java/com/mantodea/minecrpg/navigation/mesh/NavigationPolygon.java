package com.mantodea.minecrpg.navigation.mesh;

import java.util.ArrayList;

/**
 * 导航凸多边形。
 *
 * 迁移文档 3.5 / 4.1：保存顶点索引、区域类型、标记位与邻接关系。
 * regionId 用于关联 Detail Mesh 高度采样所在的区域。
 */
public final class NavigationPolygon {
    private final int id;
    private final int[] vertexIndices;
    private final int areaType;
    private final int flags;
    private final int regionId;
    private final ArrayList<NavigationLink> links;

    public NavigationPolygon(int id, int[] vertexIndices, int areaType, int flags, int regionId) {
        if (id < 0)
            throw new IllegalArgumentException("Navigation polygon id cannot be negative");

        if (vertexIndices == null || vertexIndices.length < 3)
            throw new IllegalArgumentException("Navigation polygon requires at least three vertices");

        this.id = id;
        this.vertexIndices = vertexIndices.clone();
        this.areaType = areaType;
        this.flags = flags;
        this.regionId = regionId;
        this.links = new ArrayList<>(vertexIndices.length);
    }

    public int id() {
        return id;
    }

    public int[] vertexIndices() {
        return vertexIndices.clone();
    }

    public int vertexCount() {
        return vertexIndices.length;
    }

    public int vertex(int index) {
        return vertexIndices[index];
    }

    public int areaType() {
        return areaType;
    }

    public int flags() {
        return flags;
    }

    public int regionId() {
        return regionId;
    }

    public int edgeCount() {
        return vertexIndices.length;
    }

    /**
     * 返回指定边的两个顶点索引。
     */
    public int[] edge(int edgeIndex) {
        if (edgeIndex < 0 || edgeIndex >= vertexIndices.length)
            throw new IllegalArgumentException("Navigation polygon edge index is out of range");

        var next = (edgeIndex + 1) % vertexIndices.length;

        return new int[] {vertexIndices[edgeIndex], vertexIndices[next]};
    }

    public ArrayList<NavigationLink> links() {
        return links;
    }

    public void addLink(NavigationLink link) {
        if (link == null)
            throw new IllegalArgumentException("Navigation link cannot be null");

        links.add(link);
    }

    public NavigationLink link(int edgeIndex) {
        for (var link : links)
            if (link.edgeIndex() == edgeIndex)
                return link;

        return null;
    }

    @Override
    public String toString() {
        return "NavigationPolygon[id=" + id + ", vertices=" + vertexIndices.length + ", area=" + areaType + "]";
    }
}
