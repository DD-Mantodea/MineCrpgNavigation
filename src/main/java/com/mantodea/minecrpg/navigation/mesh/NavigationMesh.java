package com.mantodea.minecrpg.navigation.mesh;

import java.util.ArrayList;

/**
 * 导航网格。
 *
 * 迁移文档 4.1：Tile 管理、多边形引用解析与 Salt 校验。
 * 已发布的网格视为只读数据（迁移文档 10.3）。
 */
public final class NavigationMesh {
    private final ArrayList<NavigationTile> tiles;

    private boolean frozen;

    public NavigationMesh() {
        tiles = new ArrayList<>();
    }

    public NavigationMesh(ArrayList<NavigationTile> source) {
        if (source == null)
            throw new IllegalArgumentException("Navigation mesh source cannot be null");

        tiles = new ArrayList<>(source.size());

        for (var tile : source) {
            if (tile == null)
                throw new IllegalArgumentException("Navigation mesh cannot contain null tiles");

            tile.repackLinks(tiles.size());

            tiles.add(tile);
        }
    }

    public void addTile(NavigationTile tile) {
        if (tile == null)
            throw new IllegalArgumentException("Navigation tile cannot be null");

        ensureMutable();

        tile.repackLinks(tiles.size());

        tiles.add(tile);
    }

    /**
     * 冻结网格（发布态）。冻结后所有结构修改都会抛出异常，集合访问返回独立副本。
     *
     * 整改 N-05：构建态允许修改，发布态必须只读且与构建对象隔离。
     */
    public void freeze() {
        for (var tile : tiles)
            tile.freeze();

        frozen = true;
    }

    public boolean frozen() {
        return frozen;
    }

    /**
     * 生成一份独立的冻结副本，用于发布快照的数据隔离。
     */
    public NavigationMesh frozenCopy() {
        var copy = new NavigationMesh();

        for (var tile : tiles)
            copy.tiles.add(tile.frozenCopy());

        copy.frozen = true;

        return copy;
    }

    private void ensureMutable() {
        if (frozen)
            throw new IllegalStateException("Navigation mesh is frozen and cannot be modified");
    }

    /**
     * 用同坐标的新 Tile 替换旧 Tile（旧引用因 Salt 变化自动失效）。
     *
     * 迁移文档 4.1 / 6.2：局部重建后以原子替换方式发布，并重建跨 Tile 邻接。
     * 调用方必须为新 Tile 分配新的 Salt，否则旧引用仍会解析到新数据。
     */
    public boolean replaceTile(NavigationTile tile) {
        if (tile == null)
            throw new IllegalArgumentException("Navigation tile cannot be null");

        ensureMutable();

        for (var index = 0; index < tiles.size(); index++) {
            var existing = tiles.get(index);

            if (existing.tileX() == tile.tileX() && existing.tileZ() == tile.tileZ()) {
                // 强制换 Salt：旧引用必须失效（整改 N-02）。
                tile.setSalt((existing.salt() + 1) % (NavigationPolygonRef.MAX_SALT + 1));

                tile.repackLinks(index);

                tiles.set(index, tile);
                rebuildCrossTileLinks();

                return true;
            }
        }

        return false;
    }

    /**
     * 移除 Tile 并重排剩余 Tile 的索引。
     */
    public NavigationTile removeTile(int tileX, int tileZ) {
        ensureMutable();
        for (var index = 0; index < tiles.size(); index++) {
            var tile = tiles.get(index);

            if (tile.tileX() == tileX && tile.tileZ() == tileZ) {
                tiles.remove(index);

                // 索引发生位移的 Tile 必须换 Salt，否则旧引用会解析到搬过来的另一块 Tile（整改 N-02）。
                for (var shifted = index; shifted < tiles.size(); shifted++)
                    tiles.get(shifted).bumpSalt();

                reindexTiles();
                rebuildCrossTileLinks();

                return tile;
            }
        }

        return null;
    }

    /**
     * 重排所有 Tile 的引用索引（Tile 顺序变化后必须调用）。
     */
    public void reindexTiles() {
        ensureMutable();

        for (var index = 0; index < tiles.size(); index++)
            tiles.get(index).repackLinks(index);
    }

    /**
     * 重建跨 Tile 邻接。
     *
     * 迁移文档 4.1：Tile 之间的邻接关系。相邻 Tile 在公共切面上各自裁剪出边界边，
     * 这些边不一定共享顶点，按一维区间重叠配对，再把双向链接写回多边形。
     */
    public void rebuildCrossTileLinks() {
        ensureMutable();

        clearCrossTileLinks();

        for (var leftIndex = 0; leftIndex < tiles.size(); leftIndex++)
            for (var rightIndex = leftIndex + 1; rightIndex < tiles.size(); rightIndex++) {
                var left = tiles.get(leftIndex);
                var right = tiles.get(rightIndex);

                linkSeam(leftIndex, left, rightIndex, right);
            }
    }

    private void clearCrossTileLinks() {
        for (var tile : tiles)
            for (var polygon : tile.polygons()) {
                var links = polygon.mutableLinks();

                for (var index = links.size() - 1; index >= 0; index--)
                    if (links.get(index).external())
                        links.remove(index);
            }
    }

    private void linkSeam(int leftIndex, NavigationTile left, int rightIndex, NavigationTile right) {
        var leftBounds = left.bounds();
        var rightBounds = right.bounds();

        if (Math.abs(leftBounds.maxX() - rightBounds.minX()) <= SEAM_EPSILON)
            linkAxis(leftIndex, left, rightIndex, right, true, leftBounds.maxX());
        else if (Math.abs(rightBounds.maxX() - leftBounds.minX()) <= SEAM_EPSILON)
            linkAxis(rightIndex, right, leftIndex, left, true, rightBounds.maxX());
        else if (Math.abs(leftBounds.maxZ() - rightBounds.minZ()) <= SEAM_EPSILON)
            linkAxis(leftIndex, left, rightIndex, right, false, leftBounds.maxZ());
        else if (Math.abs(rightBounds.maxZ() - leftBounds.minZ()) <= SEAM_EPSILON)
            linkAxis(rightIndex, right, leftIndex, left, false, rightBounds.maxZ());
    }

    private void linkAxis(
        int leftIndex,
        NavigationTile left,
        int rightIndex,
        NavigationTile right,
        boolean xSeam,
        float seam
    ) {
        var leftEdges = boundaryEdges(left, xSeam, seam);
        var rightEdges = boundaryEdges(right, xSeam, seam);

        if (leftEdges.isEmpty() || rightEdges.isEmpty())
            return;

        // 整改 N-07：一条边界边可以与多个相邻多边形建立有效邻接（一对多接缝），
        // 这里遍历全部候选，按区间重叠与高度差筛选，双向写回；addLink 负责去重。
        for (var leftEdge : leftEdges) {
            var leftPolygon = left.polygons().get(leftEdge.polygonIndex);

            for (var rightEdge : rightEdges) {
                if (Math.abs(leftEdge.height - rightEdge.height) > SEAM_HEIGHT_TOLERANCE)
                    continue;

                var overlap = Math.min(leftEdge.maximum, rightEdge.maximum)
                    - Math.max(leftEdge.minimum, rightEdge.minimum);

                if (overlap <= SEAM_MIN_OVERLAP)
                    continue;

                var rightPolygon = right.polygons().get(rightEdge.polygonIndex);

                leftPolygon.addLink(NavigationLink.external(
                    NavigationPolygonRef.pack(rightIndex, rightEdge.polygonIndex, right.salt()),
                    leftEdge.edgeIndex
                ));

                rightPolygon.addLink(NavigationLink.external(
                    NavigationPolygonRef.pack(leftIndex, leftEdge.polygonIndex, left.salt()),
                    rightEdge.edgeIndex
                ));
            }
        }
    }

    /**
     * 收集落在切面上的多边形边，并记录其在切面方向上的区间与高度。
     */
    private ArrayList<SeamEdge> boundaryEdges(NavigationTile tile, boolean xSeam, float seam) {
        var edges = new ArrayList<SeamEdge>();

        for (var polygonIndex = 0; polygonIndex < tile.polygonCount(); polygonIndex++) {
            var polygon = tile.polygons().get(polygonIndex);

            for (var edgeIndex = 0; edgeIndex < polygon.edgeCount(); edgeIndex++) {
                var first = tile.vertices().get(polygon.vertex(edgeIndex));
                var second = tile.vertices().get(polygon.vertex((edgeIndex + 1) % polygon.edgeCount()));

                var firstDistance = xSeam ? Math.abs(first.x() - seam) : Math.abs(first.z() - seam);
                var secondDistance = xSeam ? Math.abs(second.x() - seam) : Math.abs(second.z() - seam);

                if (firstDistance > SEAM_EPSILON || secondDistance > SEAM_EPSILON)
                    continue;

                var firstCoordinate = xSeam ? first.z() : first.x();
                var secondCoordinate = xSeam ? second.z() : second.x();

                edges.add(new SeamEdge(
                    polygonIndex,
                    edgeIndex,
                    Math.min(firstCoordinate, secondCoordinate),
                    Math.max(firstCoordinate, secondCoordinate),
                    (first.y() + second.y()) * 0.5f
                ));
            }
        }

        return edges;
    }

    private static final float SEAM_EPSILON = 0.01f;

    private static final float SEAM_HEIGHT_TOLERANCE = 2.0f;

    /** 接缝最小有效重叠宽度，排除只在容差内接触的情况。 */
    private static final float SEAM_MIN_OVERLAP = 0.01f;

    private record SeamEdge(int polygonIndex, int edgeIndex, float minimum, float maximum, float height) {}

    public ArrayList<NavigationTile> tiles() {
        return frozen ? new ArrayList<>(tiles) : tiles;
    }

    public NavigationTile tile(int index) {
        return tiles.get(index);
    }

    public int tileCount() {
        return tiles.size();
    }

    public NavigationTile tileAt(int tileX, int tileZ) {
        for (var tile : tiles)
            if (tile.tileX() == tileX && tile.tileZ() == tileZ)
                return tile;

        return null;
    }

    public long polygonRef(int tileIndex, int polygonIndex) {
        var tile = tiles.get(tileIndex);

        return NavigationPolygonRef.pack(tileIndex, polygonIndex, tile.salt());
    }

    /**
     * 按引用解析所属 Tile，Salt 不匹配时返回 null（迁移文档 4.1 引用有效性管理）。
     */
    public NavigationTile tileByRef(long ref) {
        if (!NavigationPolygonRef.isValid(ref))
            return null;

        var tileIndex = NavigationPolygonRef.tileIndex(ref);

        if (tileIndex < 0 || tileIndex >= tiles.size())
            return null;

        var tile = tiles.get(tileIndex);

        if (tile.salt() != NavigationPolygonRef.salt(ref))
            return null;

        return tile;
    }

    public NavigationPolygon polygon(long ref) {
        var tile = tileByRef(ref);

        if (tile == null)
            return null;

        var polygonIndex = NavigationPolygonRef.polygonIndex(ref);

        if (polygonIndex < 0 || polygonIndex >= tile.polygonCount())
            return null;

        return tile.polygons().get(polygonIndex);
    }

    public float[] polygonVertex(long ref, int index) {
        var tile = tileByRef(ref);

        if (tile == null)
            return null;

        var polygon = polygon(ref);

        if (polygon == null)
            return null;

        var vertexIndex = polygon.vertex(index);
        var position = new float[3];

        var vertex = tile.vertices().get(vertexIndex);

        position[0] = vertex.x();
        position[1] = vertex.y();
        position[2] = vertex.z();

        return position;
    }

    public int totalPolygonCount() {
        var total = 0;

        for (var tile : tiles)
            total += tile.polygonCount();

        return total;
    }

    @Override
    public String toString() {
        return "NavigationMesh[tiles=" + tiles.size() + ", polygons=" + totalPolygonCount() + "]";
    }
}
