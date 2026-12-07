package com.mantodea.minecrpg.navigation.query;

import com.mantodea.minecrpg.navigation.mesh.NavigationPolygon;
import com.mantodea.minecrpg.navigation.mesh.NavigationTile;

/**
 * 多边形几何工具。
 *
 * 迁移文档 4.2：最近多边形、最近点、多边形高度、邻域查询共用的 2D 几何计算。
 * 全部基于 NavigationTile 的顶点数组，不引入 Minecraft Vec3。
 */
public final class NavigationPolygonGeometry {
    private static final float EPSILON = 1.0E-5f;

    private NavigationPolygonGeometry() {}

    public static float[] vertex(NavigationTile tile, NavigationPolygon polygon, int index) {
        var vertex = tile.vertices().get(polygon.vertex(index));

        return new float[] {vertex.x(), vertex.y(), vertex.z()};
    }

    public static float[] center(NavigationTile tile, NavigationPolygon polygon) {
        var x = 0.0f;
        var y = 0.0f;
        var z = 0.0f;

        for (var index = 0; index < polygon.vertexCount(); index++) {
            var vertex = vertex(tile, polygon, index);

            x += vertex[0];
            y += vertex[1];
            z += vertex[2];
        }

        var count = polygon.vertexCount();

        return new float[] {x / count, y / count, z / count};
    }

    /**
     * 判断点是否落在多边形水平投影内。
     */
    public static boolean contains2D(NavigationTile tile, NavigationPolygon polygon, float x, float z) {
        var orientation = signedArea2D(tile, polygon);

        if (Math.abs(orientation) <= EPSILON)
            return false;

        var sign = orientation > 0.0f ? 1.0f : -1.0f;

        for (var index = 0; index < polygon.vertexCount(); index++) {
            var first = vertex(tile, polygon, index);
            var second = vertex(tile, polygon, (index + 1) % polygon.vertexCount());

            var cross = (second[0] - first[0]) * (z - first[2]) - (second[2] - first[2]) * (x - first[0]);

            if (cross * sign < -EPSILON)
                return false;
        }

        return true;
    }

    public static float signedArea2D(NavigationTile tile, NavigationPolygon polygon) {
        var area = 0.0f;

        for (var index = 0; index < polygon.vertexCount(); index++) {
            var first = vertex(tile, polygon, index);
            var second = vertex(tile, polygon, (index + 1) % polygon.vertexCount());

            area += first[0] * second[2] - second[0] * first[2];
        }

        return area * 0.5f;
    }

    /**
     * 返回点到多边形水平投影的距离平方；点在多边形内时返回 0。
     */
    public static float distanceSquared2D(NavigationTile tile, NavigationPolygon polygon, float x, float z) {
        if (contains2D(tile, polygon, x, z))
            return 0.0f;

        var best = Float.POSITIVE_INFINITY;

        for (var index = 0; index < polygon.vertexCount(); index++) {
            var first = vertex(tile, polygon, index);
            var second = vertex(tile, polygon, (index + 1) % polygon.vertexCount());

            best = Math.min(best, distanceSquaredToSegment(x, z, first[0], first[2], second[0], second[2]));
        }

        return best;
    }

    /**
     * 返回多边形水平投影上的最近点。
     */
    public static float[] closestPoint2D(NavigationTile tile, NavigationPolygon polygon, float x, float z) {
        if (contains2D(tile, polygon, x, z))
            return new float[] {x, z};

        var bestDistance = Float.POSITIVE_INFINITY;
        var bestX = x;
        var bestZ = z;

        for (var index = 0; index < polygon.vertexCount(); index++) {
            var first = vertex(tile, polygon, index);
            var second = vertex(tile, polygon, (index + 1) % polygon.vertexCount());
            var candidate = closestPointOnSegment(x, z, first[0], first[2], second[0], second[2]);
            var distance = distanceSquaredToSegment(x, z, first[0], first[2], second[0], second[2]);

            if (distance < bestDistance) {
                bestDistance = distance;
                bestX = candidate[0];
                bestZ = candidate[1];
            }
        }

        return new float[] {bestX, bestZ};
    }

    public static float distanceSquaredToSegment(
        float x,
        float z,
        float startX,
        float startZ,
        float endX,
        float endZ
    ) {
        var dx = endX - startX;
        var dz = endZ - startZ;
        var lengthSquared = dx * dx + dz * dz;

        if (lengthSquared <= EPSILON)
            return (x - startX) * (x - startX) + (z - startZ) * (z - startZ);

        var t = ((x - startX) * dx + (z - startZ) * dz) / lengthSquared;

        t = Math.max(0.0f, Math.min(1.0f, t));

        var closestX = startX + dx * t;
        var closestZ = startZ + dz * t;
        var offsetX = x - closestX;
        var offsetZ = z - closestZ;

        return offsetX * offsetX + offsetZ * offsetZ;
    }

    public static float[] closestPointOnSegment(
        float x,
        float z,
        float startX,
        float startZ,
        float endX,
        float endZ
    ) {
        var dx = endX - startX;
        var dz = endZ - startZ;
        var lengthSquared = dx * dx + dz * dz;

        if (lengthSquared <= EPSILON)
            return new float[] {startX, startZ};

        var t = ((x - startX) * dx + (z - startZ) * dz) / lengthSquared;

        t = Math.max(0.0f, Math.min(1.0f, t));

        return new float[] {startX + dx * t, startZ + dz * t};
    }

    /**
     * 通过多边形所在平面计算指定位置的高度；平面退化时返回 NaN。
     */
    public static float planeHeight(NavigationTile tile, NavigationPolygon polygon, float x, float z) {
        var first = vertex(tile, polygon, 0);

        for (var index = 1; index < polygon.vertexCount() - 1; index++) {
            var second = vertex(tile, polygon, index);
            var third = vertex(tile, polygon, index + 1);

            var height = planeHeightOnTriangle(first, second, third, x, z);

            if (!Float.isNaN(height))
                return height;
        }

        return Float.NaN;
    }

    public static float planeHeightOnTriangle(
        float[] a,
        float[] b,
        float[] c,
        float x,
        float z
    ) {
        var denominator = (b[2] - c[2]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[2] - c[2]);

        if (Math.abs(denominator) <= EPSILON)
            return Float.NaN;

        var weightA = ((b[2] - c[2]) * (x - c[0]) + (c[0] - b[0]) * (z - c[2])) / denominator;
        var weightB = ((c[2] - a[2]) * (x - c[0]) + (a[0] - c[0]) * (z - c[2])) / denominator;
        var weightC = 1.0f - weightA - weightB;

        return weightA * a[1] + weightB * b[1] + weightC * c[1];
    }
}
