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

    private boolean frozen;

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

    /**
     * 返回多边形邻接。
     *
     * 整改 N-05：发布态（frozen）返回只读视图，外部无法绕过 NavMesh 管理直接改链。
     */
    public ArrayList<NavigationLink> links() {
        return frozen ? readOnlyLinks() : links;
    }

    /**
     * 返回指定边上的全部链接（整改 N-07：一条边界边可以同时连接多个相邻多边形）。
     */
    public ArrayList<NavigationLink> linksForEdge(int edgeIndex) {
        var result = new ArrayList<NavigationLink>();

        for (var link : links)
            if (link.edgeIndex() == edgeIndex)
                result.add(link);

        return result;
    }

    public void addLink(NavigationLink link) {
        if (link == null)
            throw new IllegalArgumentException("Navigation link cannot be null");

        if (frozen)
            throw new IllegalStateException("Navigation polygon is frozen and cannot be modified");

        // 同一条边允许存在多个目标（跨 Tile 接缝一对多），但同一目标 + 边只保留一条。
        for (var existing : links)
            if (existing.edgeIndex() == link.edgeIndex()
                && existing.targetPolygonRef() == link.targetPolygonRef()
                && existing.external() == link.external()
            )
                return;

        links.add(link);
    }

    /**
     * 冻结多边形（发布态）；冻结后禁止修改。
     */
    public void freeze() {
        frozen = true;
    }

    public boolean frozen() {
        return frozen;
    }

    /**
     * 深拷贝一个可变副本（用于发布快照的数据隔离）。
     */
    public NavigationPolygon copy() {
        var copy = new NavigationPolygon(id, vertexIndices, areaType, flags, regionId);

        copy.links.addAll(links);

        return copy;
    }

    public NavigationLink link(int edgeIndex) {
        for (var link : links)
            if (link.edgeIndex() == edgeIndex)
                return link;

        return null;
    }

    /**
     * 返回指定边上的第一个链接中与给定高度最接近者，供射线等需要挑选下游多边形的场景使用。
     */
    public NavigationLink linkForHeight(int edgeIndex, float height, java.util.function.ToDoubleFunction<Long> polygonHeight) {
        NavigationLink best = null;
        var bestDistance = Double.POSITIVE_INFINITY;

        for (var link : links) {
            if (link.edgeIndex() != edgeIndex)
                continue;

            var distance = Math.abs(polygonHeight.applyAsDouble(link.targetPolygonRef()) - height);

            if (distance < bestDistance) {
                bestDistance = distance;
                best = link;
            }
        }

        return best;
    }

    private ArrayList<NavigationLink> readOnlyLinks() {
        return readOnlyView(links);
    }

    /**
     * 包内可变视图：仅 NavMesh 自身的邻接重建使用（发布态禁止调用）。
     */
    ArrayList<NavigationLink> mutableLinks() {
        if (frozen)
            throw new IllegalStateException("Navigation polygon is frozen and cannot be modified");

        return links;
    }

    /**
     * 返回内部链接列表的独立副本（冻结后对外只暴露副本，保证发布态不可被外部改写）。
     */
    private static ArrayList<NavigationLink> readOnlyView(ArrayList<NavigationLink> source) {
        return new ArrayList<>(source);
    }

    @Override
    public String toString() {
        return "NavigationPolygon[id=" + id + ", vertices=" + vertexIndices.length + ", area=" + areaType + "]";
    }
}
