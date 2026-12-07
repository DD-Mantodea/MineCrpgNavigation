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
    private int salt;
    private final GeometryBounds bounds;
    private final String agentProfileId;
    private final long geometryVersion;
    private final ArrayList<NavigationVertex> vertices;
    private final ArrayList<NavigationPolygon> polygons;
    private final ArrayList<NavigationPolygonDetail> details;

    private boolean frozen;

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

    /**
     * 设置 Salt。
     *
     * 整改 N-02：Tile 索引发生位移或被替换时必须换 Salt，使旧引用无法解析到新数据。
     */
    public void setSalt(int value) {
        ensureMutable();

        if (value < 0 || value > NavigationPolygonRef.MAX_SALT)
            throw new IllegalArgumentException("Navigation tile salt is out of range");

        salt = value;
    }

    /**
     * Salt 自增（到达上限后回绕）。
     */
    public void bumpSalt() {
        ensureMutable();

        salt = (salt + 1) % (NavigationPolygonRef.MAX_SALT + 1);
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

    /**
     * 发布态只读视图：冻结后返回独立副本，外部修改不会影响 Tile（整改 N-05）。
     */
    public ArrayList<NavigationVertex> vertices() {
        return frozen ? new ArrayList<>(vertices) : vertices;
    }

    public ArrayList<NavigationPolygon> polygons() {
        return frozen ? new ArrayList<>(polygons) : polygons;
    }

    public ArrayList<NavigationPolygonDetail> details() {
        return frozen ? new ArrayList<>(details) : details;
    }

    /**
     * 冻结 Tile 与其中全部多边形。
     */
    public void freeze() {
        for (var polygon : polygons)
            polygon.freeze();

        frozen = true;
    }

    public boolean frozen() {
        return frozen;
    }

    /**
     * 生成一份独立的冻结副本，用于发布快照的数据隔离。
     */
    public NavigationTile frozenCopy() {
        var copy = new NavigationTile(tileX, tileZ, salt, bounds, agentProfileId, geometryVersion);

        copy.vertices.addAll(vertices);

        for (var polygon : polygons)
            copy.polygons.add(polygon.copy());

        for (var detail : details)
            copy.details.add(new NavigationPolygonDetail(detail.polygonId(), detail.vertices(), detail.indices()));

        copy.freeze();

        return copy;
    }

    private void ensureMutable() {
        if (frozen)
            throw new IllegalStateException("Navigation tile is frozen and cannot be modified");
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

        ensureMutable();

        vertices.add(vertex);

        return vertices.size() - 1;
    }

    public void addPolygon(NavigationPolygon polygon) {
        if (polygon == null)
            throw new IllegalArgumentException("Navigation polygon cannot be null");

        ensureMutable();

        polygons.add(polygon);
    }

    public void addDetail(NavigationPolygonDetail detail) {
        if (detail == null)
            throw new IllegalArgumentException("Navigation polygon detail cannot be null");

        ensureMutable();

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
     * 用实际 Tile 索引重写内部邻接引用。
     *
     * 构建阶段 Tile 尚未加入 NavigationMesh，内部引用统一以 Tile 索引 0 + 本 Tile Salt 生成；
     * 挂载到网格时必须重写，否则多 Tile 场景下的引用会指向错误的 Tile（迁移文档 4.1）。
     *
     * 整改 N-02：跨 Tile 链接的目标索引与 Salt 属于另一个 Tile，这里必须原样保留，
     * 由 NavigationMesh 在索引稳定后统一清理并重建。
     */
    public void repackLinks(int tileIndex) {
        ensureMutable();

        for (var polygon : polygons) {
            var links = polygon.links();

            for (var index = 0; index < links.size(); index++) {
                var link = links.get(index);

                if (link.external())
                    continue;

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
