package com.mantodea.minecrpg.navigation.mesh;

import java.util.ArrayList;

/**
 * 导航多边形细节网格。
 *
 * 迁移文档 3.5：Detail Mesh 为多边形内部提供更准确的表面高度，
 * Minecraft 的楼梯、半砖、斜面依赖该数据表达真实落脚高度。
 */
public final class NavigationPolygonDetail {
    private final int polygonId;
    private final float[] vertices;
    private final int[] indices;

    public NavigationPolygonDetail(int polygonId, float[] vertices, int[] indices) {
        if (polygonId < 0)
            throw new IllegalArgumentException("Detail polygon id cannot be negative");

        if (vertices == null || indices == null)
            throw new IllegalArgumentException("Detail mesh input cannot be null");

        if (vertices.length % 3 != 0 || indices.length % 3 != 0)
            throw new IllegalArgumentException("Detail mesh data must be triangle oriented");

        for (var index : indices)
            if (index < 0 || index * 3 >= vertices.length)
                throw new IllegalArgumentException("Detail mesh index is out of range");

        this.polygonId = polygonId;
        this.vertices = vertices.clone();
        this.indices = indices.clone();
    }

    public int polygonId() {
        return polygonId;
    }

    public float[] vertices() {
        return vertices.clone();
    }

    public int[] indices() {
        return indices.clone();
    }

    public int triangleCount() {
        return indices.length / 3;
    }

    /**
     * 返回指定三角形的高度，本地坐标落在三角形之外时返回 NaN。
     */
    public float sampleHeight(float x, float z) {
        for (var triangle = 0; triangle < triangleCount(); triangle++) {
            var a = indices[triangle * 3] * 3;
            var b = indices[triangle * 3 + 1] * 3;
            var c = indices[triangle * 3 + 2] * 3;

            var height = barycentricHeight(
                x, z,
                vertices[a], vertices[a + 1], vertices[a + 2],
                vertices[b], vertices[b + 1], vertices[b + 2],
                vertices[c], vertices[c + 1], vertices[c + 2]
            );

            if (!Float.isNaN(height))
                return height;
        }

        return Float.NaN;
    }

    private float barycentricHeight(
        float x,
        float z,
        float ax,
        float ay,
        float az,
        float bx,
        float by,
        float bz,
        float cx,
        float cy,
        float cz
    ) {
        var denominator = (bz - cz) * (ax - cx) + (cx - bx) * (az - cz);

        if (Math.abs(denominator) <= 1.0E-6f)
            return Float.NaN;

        var weightA = ((bz - cz) * (x - cx) + (cx - bx) * (z - cz)) / denominator;
        var weightB = ((cz - az) * (x - cx) + (ax - cx) * (z - cz)) / denominator;
        var weightC = 1.0f - weightA - weightB;

        var epsilon = -1.0E-4f;

        if (weightA < epsilon || weightB < epsilon || weightC < epsilon)
            return Float.NaN;

        return weightA * ay + weightB * by + weightC * cy;
    }

    @Override
    public String toString() {
        return "NavigationPolygonDetail[polygon=" + polygonId + ", triangles=" + triangleCount() + "]";
    }
}
