package com.mantodea.minecrpg.navigation.geometry;

/**
 * 三角形网格。
 *
 * 迁移文档 3.1：Recast 的 TriMesh 不直接成为公共 API，统一由 GeometryMesh 表达。
 * 顶点使用连续 float 数组，索引使用 int[]（迁移文档 10.3）。
 */
public final class GeometryMesh {
    private final float[] vertices;
    private final int[] indices;
    private final GeometryBounds bounds;

    public GeometryMesh(float[] vertices, int[] indices, GeometryBounds bounds) {
        if (vertices == null || indices == null || bounds == null)
            throw new IllegalArgumentException("Geometry mesh input cannot be null");

        if (vertices.length == 0 || vertices.length % 3 != 0)
            throw new IllegalArgumentException("Geometry mesh vertices must be a non-empty multiple of three");

        if (indices.length == 0 || indices.length % 3 != 0)
            throw new IllegalArgumentException("Geometry mesh indices must be a non-empty multiple of three");

        var vertexCount = vertices.length / 3;

        for (var index : indices)
            if (index < 0 || index >= vertexCount)
                throw new IllegalArgumentException("Geometry mesh index is out of range");

        this.vertices = vertices.clone();
        this.indices = indices.clone();
        this.bounds = bounds;
    }

    public float[] vertices() {
        return vertices.clone();
    }

    public int[] indices() {
        return indices.clone();
    }

    public GeometryBounds bounds() {
        return bounds;
    }

    public int vertexCount() {
        return vertices.length / 3;
    }

    public int triangleCount() {
        return indices.length / 3;
    }

    public void copyVertex(int vertexIndex, float[] target) {
        if (target == null || target.length < 3)
            throw new IllegalArgumentException("Target array must hold three components");

        var offset = vertexIndex * 3;

        target[0] = vertices[offset];
        target[1] = vertices[offset + 1];
        target[2] = vertices[offset + 2];
    }

    /**
     * 将指定三角形复制为九个 float 分量，供体素化循环复用一个缓冲区。
     */
    public void copyTriangle(int triangleIndex, float[] target) {
        if (target == null || target.length < 9)
            throw new IllegalArgumentException("Target array must hold nine components");

        var base = triangleIndex * 3;

        for (var corner = 0; corner < 3; corner++) {
            var vertexIndex = indices[base + corner];
            var offset = vertexIndex * 3;

            target[corner * 3] = vertices[offset];
            target[corner * 3 + 1] = vertices[offset + 1];
            target[corner * 3 + 2] = vertices[offset + 2];
        }
    }

    public GeometryTriangle triangle(int triangleIndex) {
        if (triangleIndex < 0 || triangleIndex >= triangleCount())
            throw new IllegalArgumentException("Triangle index is out of range");

        var data = new float[9];

        copyTriangle(triangleIndex, data);

        return GeometryTriangle.fromArray(data);
    }
}
