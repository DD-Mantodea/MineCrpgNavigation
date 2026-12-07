package com.mantodea.minecrpg.navigation.geometry;

import java.util.ArrayList;

/**
 * 几何快照构建器。
 *
 * 迁移文档 8.1：Minecraft 适配层把方块碰撞形状转换为三角形，再汇总成一张不可变快照。
 * 该构建器不包含任何 Minecraft 依赖，方便在库内单独验证。
 */
public final class GeometrySnapshotBuilder {
    private static final int INITIAL_CAPACITY = 1024;

    private float[] vertices = new float[INITIAL_CAPACITY];

    private int[] indices = new int[INITIAL_CAPACITY];

    private int vertexCount;

    private int indexCount;

    private float minX = Float.POSITIVE_INFINITY;
    private float minY = Float.POSITIVE_INFINITY;
    private float minZ = Float.POSITIVE_INFINITY;

    private float maxX = Float.NEGATIVE_INFINITY;
    private float maxY = Float.NEGATIVE_INFINITY;
    private float maxZ = Float.NEGATIVE_INFINITY;

    public void addTriangle(float[] p0, float[] p1, float[] p2) {
        if (p0 == null || p1 == null || p2 == null || p0.length < 3 || p1.length < 3 || p2.length < 3)
            throw new IllegalArgumentException("Triangle points must contain three components");

        ensureVertexCapacity(vertexCount + 9);
        ensureIndexCapacity(indexCount + 3);

        var base = vertexCount / 3;

        appendVertex(p0);
        appendVertex(p1);
        appendVertex(p2);

        indices[indexCount++] = base;
        indices[indexCount++] = base + 1;
        indices[indexCount++] = base + 2;
    }

    public void addQuad(float[] p0, float[] p1, float[] p2, float[] p3) {
        addTriangle(p0, p1, p2);
        addTriangle(p0, p2, p3);
    }

    /**
     * 合并一个已构建网格，用于把 Section 级缓存拼成 Tile 级几何快照。
     */
    public void addMesh(GeometryMesh mesh) {
        if (mesh == null)
            throw new IllegalArgumentException("Geometry mesh cannot be null");

        var meshVertices = mesh.vertices();
        var meshIndices = mesh.indices();

        ensureVertexCapacity(vertexCount + meshVertices.length);
        ensureIndexCapacity(indexCount + meshIndices.length);

        var base = vertexCount / 3;

        System.arraycopy(meshVertices, 0, vertices, vertexCount, meshVertices.length);

        vertexCount += meshVertices.length;

        for (var index : meshIndices)
            indices[indexCount++] = base + index;

        var meshBounds = mesh.bounds();

        minX = Math.min(minX, meshBounds.minX());
        minY = Math.min(minY, meshBounds.minY());
        minZ = Math.min(minZ, meshBounds.minZ());
        maxX = Math.max(maxX, meshBounds.maxX());
        maxY = Math.max(maxY, meshBounds.maxY());
        maxZ = Math.max(maxZ, meshBounds.maxZ());
    }

    /**
     * 追加一个立方体碰撞箱。只写入顶面与四个侧面：底面不参与导航几何。
     */
    public void addBox(float boxMinX, float boxMinY, float boxMinZ, float boxMaxX, float boxMaxY, float boxMaxZ) {
        if (boxMaxX < boxMinX || boxMaxY < boxMinY || boxMaxZ < boxMinZ)
            throw new IllegalArgumentException("Box minimum cannot exceed maximum");

        var a = new float[] {boxMinX, boxMinY, boxMinZ};
        var b = new float[] {boxMaxX, boxMinY, boxMinZ};
        var c = new float[] {boxMaxX, boxMinY, boxMaxZ};
        var d = new float[] {boxMinX, boxMinY, boxMaxZ};

        var e = new float[] {boxMinX, boxMaxY, boxMinZ};
        var f = new float[] {boxMaxX, boxMaxY, boxMinZ};
        var g = new float[] {boxMaxX, boxMaxY, boxMaxZ};
        var h = new float[] {boxMinX, boxMaxY, boxMaxZ};

        // 全部面按外法线绕序写入：顶面 +Y，其余四个侧面朝外。
        addQuad(e, h, g, f);
        addQuad(b, a, e, f);
        addQuad(b, f, g, c);
        addQuad(d, c, g, h);
        addQuad(a, d, h, e);
    }

    private void appendVertex(float[] point) {
        vertices[vertexCount++] = point[0];
        vertices[vertexCount++] = point[1];
        vertices[vertexCount++] = point[2];

        minX = Math.min(minX, point[0]);
        minY = Math.min(minY, point[1]);
        minZ = Math.min(minZ, point[2]);
        maxX = Math.max(maxX, point[0]);
        maxY = Math.max(maxY, point[1]);
        maxZ = Math.max(maxZ, point[2]);
    }

    private void ensureVertexCapacity(int required) {
        if (required <= vertices.length)
            return;

        var next = new float[Math.max(required, vertices.length * 2)];

        System.arraycopy(vertices, 0, next, 0, vertexCount);

        vertices = next;
    }

    private void ensureIndexCapacity(int required) {
        if (required <= indices.length)
            return;

        var next = new int[Math.max(required, indices.length * 2)];

        System.arraycopy(indices, 0, next, 0, indexCount);

        indices = next;
    }

    public boolean isEmpty() {
        return indexCount == 0;
    }

    public GeometrySnapshot build(long geometryVersion) {
        if (indexCount == 0)
            return GeometrySnapshot.empty(geometryVersion);

        var vertexData = new float[vertexCount];
        var indexData = new int[indexCount];

        System.arraycopy(vertices, 0, vertexData, 0, vertexCount);
        System.arraycopy(indices, 0, indexData, 0, indexCount);

        var bounds = new GeometryBounds(minX, minY, minZ, maxX, maxY, maxZ);
        var mesh = new GeometryMesh(vertexData, indexData, bounds);
        var meshes = new ArrayList<GeometryMesh>(1);

        meshes.add(mesh);

        return new GeometrySnapshot(meshes, bounds, geometryVersion);
    }
}
