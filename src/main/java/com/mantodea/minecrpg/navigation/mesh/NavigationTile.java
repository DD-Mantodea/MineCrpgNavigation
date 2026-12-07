package com.mantodea.minecrpg.navigation.mesh;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.geometry.GeometryBounds;

/**
 * NavMesh Tile。
 *
 * 迁移文档 3.5 / 4.1 / 6.1：PolyMesh 的对应物，但额外携带
 * 世界坐标范围、Tile 坐标、Agent Profile 标识、几何版本、Salt 与 Detail Mesh。
 */
public final class NavigationTile {
    private final int tileX;
    private final int tileZ;
    private final int salt;
    private final GeometryBounds bounds;
    private final String agentProfileId;
    private final long geometryVersion;
    private final ArrayList<NavigationVertex> vertices;
    private final ArrayList<NavigationPolygon> polygons;
    private final ArrayList<NavigationPolygonDetail> details;

    public NavigationTile(
        int tileX,
        int tileZ,
        int salt,
        GeometryBounds bounds,
        String agentProfileId,
        long geometryVersion
    ) {
        if (bounds == null)
            throw new IllegalArgumentException("Navigation tile bounds cannot be null");

        if (agentProfileId == null || agentProfileId.isBlank())
            throw new IllegalArgumentException("Navigation tile agent profile id cannot be blank");

        if (salt < 0 || salt > NavigationPolygonRef.MAX_SALT)
            throw new IllegalArgumentException("Navigation tile salt is out of range");

        this.tileX = tileX;
        this.tileZ = tileZ;
        this.salt = salt;
        this.bounds = bounds;
        this.agentProfileId = agentProfileId;
        this.geometryVersion = geometryVersion;
        this.vertices = new ArrayList<>();
        this.polygons = new ArrayList<>();
        this.details = new ArrayList<>();
    }

    public int tileX() {
        return tileX;
    }

    public int tileZ() {
        return tileZ;
    }

    public int salt() {
        return salt;
    }

    public GeometryBounds bounds() {
        return bounds;
    }

    public String agentProfileId() {
        return agentProfileId;
    }

    public long geometryVersion() {
        return geometryVersion;
    }

    public ArrayList<NavigationVertex> vertices() {
        return vertices;
    }

    public ArrayList<NavigationPolygon> polygons() {
        return polygons;
    }

    public ArrayList<NavigationPolygonDetail> details() {
        return details;
    }

    public int vertexCount() {
        return vertices.size();
    }

    public int polygonCount() {
        return polygons.size();
    }

    public int addVertex(NavigationVertex vertex) {
        if (vertex == null)
            throw new IllegalArgumentException("Navigation vertex cannot be null");

        vertices.add(vertex);

        return vertices.size() - 1;
    }

    public void addPolygon(NavigationPolygon polygon) {
        if (polygon == null)
            throw new IllegalArgumentException("Navigation polygon cannot be null");

        polygons.add(polygon);
    }

    public void addDetail(NavigationPolygonDetail detail) {
        if (detail == null)
            throw new IllegalArgumentException("Navigation polygon detail cannot be null");

        details.add(detail);
    }

    public NavigationPolygonDetail detail(int polygonId) {
        for (var detail : details)
            if (detail.polygonId() == polygonId)
                return detail;

        return null;
    }

    public float[] vertexPosition(int vertexIndex) {
        if (vertexIndex < 0 || vertexIndex >= vertices.size())
            throw new IllegalArgumentException("Navigation vertex index is out of range");

        return vertices.get(vertexIndex).position();
    }

    public boolean contains(float x, float z) {
        return x >= bounds.minX() && x <= bounds.maxX() && z >= bounds.minZ() && z <= bounds.maxZ();
    }

    /**
     * 用实际 Tile 索引重写邻接引用。
     *
     * 构建阶段 Tile 尚未加入 NavigationMesh，引用统一以 Tile 索引 0 + 本 Tile Salt 生成；
     * 挂载到网格时必须重写，否则多 Tile 场景下的引用会指向错误的 Tile（迁移文档 4.1）。
     */
    public void repackLinks(int tileIndex) {
        for (var polygon : polygons) {
            var links = polygon.links();

            for (var index = 0; index < links.size(); index++) {
                var link = links.get(index);
                var targetPolygon = NavigationPolygonRef.polygonIndex(link.targetPolygonRef());
                var repacked = NavigationPolygonRef.pack(tileIndex, targetPolygon, salt);

                links.set(index, new NavigationLink(repacked, link.edgeIndex()));
            }
        }
    }

    @Override
    public String toString() {
        return "NavigationTile[" + tileX + ", " + tileZ + ", polygons=" + polygons.size() + ", vertices=" + vertices.size() + "]";
    }
}
