package com.mantodea.minecrpg.navigation.build;

import com.mantodea.minecrpg.navigation.geometry.GeometrySnapshot;

/**
 * 体素化器。
 *
 * 迁移自 Recast4j 的三角形光栅化思路（RecastRasterization / RecastVoxelization）。
 *
 * Based on Recast4j. Original copyright and license notices are preserved (see THIRD_PARTY_NOTICES).
 *
 * Modified for MineCrpg:
 * - 使用 GeometrySnapshot / GeometryMesh 作为唯一几何输入。
 * - 以单元格裁剪替代原始增量遍历，保持“不可行走三角形也写入 Span”的语义。
 * - 输出项目自己的 Heightfield / Span 数据结构。
 */
public final class Voxelizer {
    private static final int MAX_DIMENSION = 4096;

    private static final float NORMAL_EPSILON = 1.0E-4f;

    /** 单元格内三角形投影面积下限（平方世界单位）。 */
    private static final float AREA_EPSILON = 1.0E-6f;

    /**
     * 把几何快照体素化为高度场（网格范围取快照包围盒）。
     *
     * 迁移文档 3.1：三角形几何输入 -> 边界计算 -> 三角形与体素相交 -> Rasterization -> 多层 Span。
     */
    public Heightfield build(GeometrySnapshot snapshot, NavigationBuildConfig config) {
        if (snapshot == null || config == null)
            throw new IllegalArgumentException("Voxelization input cannot be null");

        var bounds = snapshot.bounds();

        return buildInternal(snapshot, bounds.min(), bounds.max(), config);
    }

    /**
     * 按指定 Tile 范围体素化。
     *
     * 迁移文档 3.1 / 6.1：Tile 构建需要按 NavigationBounds 取网格范围，
     * 并允许与相邻 Tile 存在边界重叠区域（由调用方传入已扩张的范围）。
     */
    public Heightfield build(
        GeometrySnapshot snapshot,
        com.mantodea.minecrpg.navigation.geometry.NavigationBounds bounds,
        NavigationBuildConfig config
    ) {
        if (snapshot == null || bounds == null || config == null)
            throw new IllegalArgumentException("Voxelization input cannot be null");

        return buildInternal(snapshot, bounds.min(), bounds.max(), config);
    }

    private Heightfield buildInternal(
        GeometrySnapshot snapshot,
        float[] boundsMin,
        float[] boundsMax,
        NavigationBuildConfig config
    ) {
        var cellSize = config.cellSize();
        var cellHeight = config.cellHeight();

        var width = Math.max(1, (int) Math.ceil((boundsMax[0] - boundsMin[0]) / cellSize));
        var depth = Math.max(1, (int) Math.ceil((boundsMax[2] - boundsMin[2]) / cellSize));

        if (width > MAX_DIMENSION || depth > MAX_DIMENSION)
            throw new IllegalArgumentException("Voxelization grid exceeds maximum dimension: " + width + "x" + depth);

        var heightfield = new Heightfield(width, depth, boundsMin, boundsMax, cellSize, cellHeight);
        var walkableThreshold = (float) Math.cos(Math.toRadians(config.agentMaxSlopeDegrees()));
        var triangle = new float[9];

        for (var mesh : snapshot.meshes())
            for (var triangleIndex = 0; triangleIndex < mesh.triangleCount(); triangleIndex++) {
                mesh.copyTriangle(triangleIndex, triangle);

                rasterizeTriangle(heightfield, triangle, walkableThreshold);
            }

        return heightfield;
    }

    private void rasterizeTriangle(Heightfield heightfield, float[] triangle, float walkableThreshold) {
        var abx = triangle[3] - triangle[0];
        var aby = triangle[4] - triangle[1];
        var abz = triangle[5] - triangle[2];
        var acx = triangle[6] - triangle[0];
        var acy = triangle[7] - triangle[1];
        var acz = triangle[8] - triangle[2];

        var nx = aby * acz - abz * acy;
        var ny = abz * acx - abx * acz;
        var nz = abx * acy - aby * acx;
        var length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);

        if (length <= NORMAL_EPSILON)
            return;

        nx /= length;
        ny /= length;
        nz /= length;

        var area = ny >= walkableThreshold ? NavigationBuildConfig.GROUND_AREA : NavigationBuildConfig.NULL_AREA;

        var boundsMin = heightfield.boundsMin();
        var cellSize = heightfield.cellSize();
        var cellHeight = heightfield.cellHeight();

        var minX = Math.min(triangle[0], Math.min(triangle[3], triangle[6]));
        var maxX = Math.max(triangle[0], Math.max(triangle[3], triangle[6]));
        var minY = Math.min(triangle[1], Math.min(triangle[4], triangle[7]));
        var maxY = Math.max(triangle[1], Math.max(triangle[4], triangle[7]));
        var minZ = Math.min(triangle[2], Math.min(triangle[5], triangle[8]));
        var maxZ = Math.max(triangle[2], Math.max(triangle[5], triangle[8]));

        // 完全落在网格之外的三角形必须丢弃；否则边界钳制会把远处几何压到边缘格子里。
        var fieldMaxX = boundsMin[0] + heightfield.width() * cellSize;
        var fieldMaxZ = boundsMin[2] + heightfield.depth() * cellSize;

        if (maxX < boundsMin[0] || minX > fieldMaxX || maxZ < boundsMin[2] || minZ > fieldMaxZ)
            return;

        var startX = clamp((int) Math.floor((minX - boundsMin[0]) / cellSize), 0, heightfield.width() - 1);
        var endX = clamp((int) Math.floor((maxX - boundsMin[0]) / cellSize), 0, heightfield.width() - 1);
        var startZ = clamp((int) Math.floor((minZ - boundsMin[2]) / cellSize), 0, heightfield.depth() - 1);
        var endZ = clamp((int) Math.floor((maxZ - boundsMin[2]) / cellSize), 0, heightfield.depth() - 1);

        var source = new float[16];
        var target = new float[16];

        var vertical = Math.abs(ny) <= NORMAL_EPSILON;
        var planeScale = vertical ? 0.0f : 1.0f / ny;

        for (var cellZ = startZ; cellZ <= endZ; cellZ++)
            for (var cellX = startX; cellX <= endX; cellX++) {
                // 每个单元格都从原始三角形重新裁剪：source / target 经过四次交换后引用复原，
                // 但内容已被上一次裁剪覆盖。
                source[0] = triangle[0];
                source[1] = triangle[2];
                source[2] = triangle[3];
                source[3] = triangle[5];
                source[4] = triangle[6];
                source[5] = triangle[8];

                var cellMinX = boundsMin[0] + cellX * cellSize;
                var cellMaxX = cellMinX + cellSize;
                var cellMinZ = boundsMin[2] + cellZ * cellSize;
                var cellMaxZ = cellMinZ + cellSize;

                var count = clipPolygon(source, 3, target, 0, cellMinX, true);

                if (count == 0)
                    continue;

                var swap = source;
                source = target;
                target = swap;

                count = clipPolygon(source, count, target, 0, cellMaxX, false);

                if (count == 0)
                    continue;

                swap = source;
                source = target;
                target = swap;

                count = clipPolygon(source, count, target, 1, cellMinZ, true);

                if (count == 0)
                    continue;

                swap = source;
                source = target;
                target = swap;

                count = clipPolygon(source, count, target, 1, cellMaxZ, false);

                if (count == 0)
                    continue;

                swap = source;
                source = target;
                target = swap;

                // 非垂直三角形只在单元格边线上“擦到”时不生成 Span：
                // 这种零面积接触会让相邻格的墙体 Span 被顶面薄片升级为可行走（实测导致悬崖过滤失效）。
                if (!vertical) {
                    var doubleArea = 0.0f;

                    for (var vertex = 0; vertex < count; vertex++) {
                        var next = (vertex + 1) % count;

                        doubleArea += source[vertex * 2] * source[next * 2 + 1]
                            - source[next * 2] * source[vertex * 2 + 1];
                    }

                    if (Math.abs(doubleArea) * 0.5f <= AREA_EPSILON)
                        continue;
                }

                var clippedMinY = vertical ? minY : Float.POSITIVE_INFINITY;
                var clippedMaxY = vertical ? maxY : Float.NEGATIVE_INFINITY;

                if (!vertical)
                    for (var vertex = 0; vertex < count; vertex++) {
                        var worldX = source[vertex * 2];
                        var worldZ = source[vertex * 2 + 1];
                        var height = triangle[1] - (nx * (worldX - triangle[0]) + nz * (worldZ - triangle[2])) * planeScale;

                        clippedMinY = Math.min(clippedMinY, height);
                        clippedMaxY = Math.max(clippedMaxY, height);
                    }

                clippedMinY = Math.max(clippedMinY, minY);
                clippedMaxY = Math.min(clippedMaxY, maxY);

                if (clippedMaxY < clippedMinY)
                    continue;

                var spanMin = (int) Math.floor((clippedMinY - boundsMin[1]) / cellHeight);
                var spanMax = (int) Math.ceil((clippedMaxY - boundsMin[1]) / cellHeight);

                if (spanMin < 0)
                    spanMin = 0;

                // 水平面正好落在体素边界时允许零厚度 Span，保证表面高度不被抬高一个 cellHeight。
                if (spanMax < spanMin)
                    spanMax = spanMin;

                heightfield.addSpan(cellX, cellZ, spanMin, spanMax, area);
            }
    }

    private int clipPolygon(float[] source, int count, float[] target, int axis, float value, boolean keepGreater) {
        var resultCount = 0;
        var other = 1 - axis;

        for (var index = 0; index < count; index++) {
            var previous = (index + count - 1) % count;
            var previousValue = source[previous * 2 + axis];
            var currentValue = source[index * 2 + axis];
            var previousInside = keepGreater ? previousValue >= value : previousValue <= value;
            var currentInside = keepGreater ? currentValue >= value : currentValue <= value;

            if (previousInside != currentInside) {
                var delta = currentValue - previousValue;

                if (Math.abs(delta) <= 1.0E-9f)
                    continue;

                var t = (value - previousValue) / delta;

                target[resultCount * 2 + axis] = value;
                target[resultCount * 2 + other] = source[previous * 2 + other]
                    + (source[index * 2 + other] - source[previous * 2 + other]) * t;
                resultCount++;
            }

            if (currentInside) {
                target[resultCount * 2] = source[index * 2];
                target[resultCount * 2 + 1] = source[index * 2 + 1];
                resultCount++;
            }
        }

        return resultCount;
    }

    private static int clamp(int value, int min, int max) {
        return value < min ? min : Math.min(value, max);
    }
}
