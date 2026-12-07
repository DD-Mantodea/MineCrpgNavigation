package com.mantodea.minecrpg.navigation.geometry;

/**
 * 单个三角形几何。
 *
 * 迁移文档 2.1：几何模块只描述纯三角形数据，不携带任何世界访问能力。
 */
public final class GeometryTriangle {
    private final float[] vertices;

    private GeometryTriangle(float[] vertices) {
        this.vertices = vertices;
    }

    public static GeometryTriangle of(float[] p0, float[] p1, float[] p2) {
        if (p0 == null || p1 == null || p2 == null || p0.length < 3 || p1.length < 3 || p2.length < 3)
            throw new IllegalArgumentException("Triangle points must contain three components");

        return new GeometryTriangle(
            new float[] {
                p0[0], p0[1], p0[2],
                p1[0], p1[1], p1[2],
                p2[0], p2[1], p2[2]
            }
        );
    }

    public static GeometryTriangle fromArray(float[] vertices) {
        if (vertices == null || vertices.length != 9)
            throw new IllegalArgumentException("Triangle array must contain exactly nine components");

        return new GeometryTriangle(vertices.clone());
    }

    public float[] vertices() {
        return vertices.clone();
    }

    public void copyVertices(float[] target) {
        if (target == null || target.length < 9)
            throw new IllegalArgumentException("Target array must hold nine components");

        System.arraycopy(vertices, 0, target, 0, 9);
    }

    /**
     * 返回三角形法线的 Y 分量。体素化阶段用它判断可行走坡度（迁移文档 3.1）。
     */
    public float normalY() {
        var ax = vertices[3] - vertices[0];
        var ay = vertices[4] - vertices[1];
        var az = vertices[5] - vertices[2];
        var bx = vertices[6] - vertices[0];
        var by = vertices[7] - vertices[1];
        var bz = vertices[8] - vertices[2];

        var nx = ay * bz - az * by;
        var ny = az * bx - ax * bz;
        var nz = ax * by - ay * bx;

        var length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);

        return length <= 1.0E-6f ? 0.0f : ny / length;
    }

    public GeometryBounds bounds() {
        var minX = Math.min(vertices[0], Math.min(vertices[3], vertices[6]));
        var minY = Math.min(vertices[1], Math.min(vertices[4], vertices[7]));
        var minZ = Math.min(vertices[2], Math.min(vertices[5], vertices[8]));
        var maxX = Math.max(vertices[0], Math.max(vertices[3], vertices[6]));
        var maxY = Math.max(vertices[1], Math.max(vertices[4], vertices[7]));
        var maxZ = Math.max(vertices[2], Math.max(vertices[5], vertices[8]));

        return new GeometryBounds(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
