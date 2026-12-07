package com.mantodea.minecrpg.navigation.build;

import java.util.ArrayList;
import java.util.HashMap;

import com.mantodea.minecrpg.navigation.mesh.NavigationPolygon;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygonDetail;
import com.mantodea.minecrpg.navigation.mesh.NavigationTile;

/**
 * Detail Mesh 构建器。
 *
 * 迁移自 Recast4j 的 RecastMeshDetail（高度补丁采样、按采样间距切分、细节三角形生成）。
 *
 * Based on Recast4j. Original copyright and license notices are preserved (see THIRD_PARTY_NOTICES).
 *
 * Modified for MineCrpg:
 * - 以采样间距为网格切分多边形并裁剪到多边形内部，避免超大扇形三角形导致内部高度丢失。
 * - 顶点高度取自 CompactHeightfield 的 Span 表面，楼梯、半砖、平台内部高度因此可被准确查询。
 * - 输出 NavigationPolygonDetail（迁移文档 3.5）。
 */
public final class DetailMeshBuilder {
    private static final float QUANTIZE_SCALE = 1000.0f;

    private static final int MAX_CELLS_PER_AXIS = 64;

    /**
     * 迁移文档 3.5：为 Tile 内每个多边形补充 Detail Mesh。
     */
    public NavigationTile build(NavigationTile tile, CompactHeightfield heightfield, NavigationBuildConfig config) {
        if (tile == null || heightfield == null || config == null)
            throw new IllegalArgumentException("Detail mesh build input cannot be null");

        var sampleDistance = Math.max(config.cellSize(), config.detailSampleDistance() * config.cellSize());

        for (var polygon : tile.polygons()) {
            var patch = new HeightPatch(heightfield, tile, polygon);
            var loop = polygonLoop(tile, polygon);

            var minX = Float.POSITIVE_INFINITY;
            var maxX = Float.NEGATIVE_INFINITY;
            var minZ = Float.POSITIVE_INFINITY;
            var maxZ = Float.NEGATIVE_INFINITY;

            for (var vertex : loop) {
                minX = Math.min(minX, vertex[0]);
                maxX = Math.max(maxX, vertex[0]);
                minZ = Math.min(minZ, vertex[2]);
                maxZ = Math.max(maxZ, vertex[2]);
            }

            var cellsX = (int) Math.ceil((maxX - minX) / sampleDistance);
            var cellsZ = (int) Math.ceil((maxZ - minZ) / sampleDistance);

            cellsX = Math.max(1, Math.min(MAX_CELLS_PER_AXIS, cellsX));
            cellsZ = Math.max(1, Math.min(MAX_CELLS_PER_AXIS, cellsZ));

            var stepX = (maxX - minX) / cellsX;
            var stepZ = (maxZ - minZ) / cellsZ;

            var vertices = new ArrayList<float[]>();
            var triangles = new ArrayList<int[]>();
            var lookup = new HashMap<VertexKey, Integer>();

            for (var cellX = 0; cellX < cellsX; cellX++)
                for (var cellZ = 0; cellZ < cellsZ; cellZ++) {
                    var cellMinX = minX + cellX * stepX;
                    var cellMaxX = cellMinX + stepX;
                    var cellMinZ = minZ + cellZ * stepZ;
                    var cellMaxZ = cellMinZ + stepZ;

                    var clipped = clip(loop, cellMinX, cellMaxX, cellMinZ, cellMaxZ);

                    if (clipped.size() < 3)
                        continue;

                    var heights = new float[clipped.size()];

                    for (var index = 0; index < clipped.size(); index++) {
                        var vertex = clipped.get(index);
                        var sampled = patch.sample(vertex[0], vertex[2]);

                        heights[index] = Float.isNaN(sampled) ? vertex[1] : sampled;
                    }

                    for (var index = 1; index < clipped.size() - 1; index++) {
                        var first = addVertex(clipped.get(0), heights[0], vertices, lookup);
                        var second = addVertex(clipped.get(index), heights[index], vertices, lookup);
                        var third = addVertex(clipped.get(index + 1), heights[index + 1], vertices, lookup);

                        if (first == second || second == third || first == third)
                            continue;

                        triangles.add(new int[] {first, second, third});
                    }
                }

            if (triangles.isEmpty())
                continue;

            var data = new float[vertices.size() * 3];
            var indices = new int[triangles.size() * 3];

            for (var index = 0; index < vertices.size(); index++) {
                var vertex = vertices.get(index);

                data[index * 3] = vertex[0];
                data[index * 3 + 1] = vertex[1];
                data[index * 3 + 2] = vertex[2];
            }

            for (var index = 0; index < triangles.size(); index++) {
                var triangle = triangles.get(index);

                indices[index * 3] = triangle[0];
                indices[index * 3 + 1] = triangle[1];
                indices[index * 3 + 2] = triangle[2];
            }

            tile.addDetail(new NavigationPolygonDetail(polygon.id(), data, indices));
        }

        return tile;
    }

    private ArrayList<float[]> polygonLoop(NavigationTile tile, NavigationPolygon polygon) {
        var loop = new ArrayList<float[]>(polygon.vertexCount());

        for (var index = 0; index < polygon.vertexCount(); index++) {
            var vertex = tile.vertices().get(polygon.vertex(index));

            loop.add(new float[] {vertex.x(), vertex.y(), vertex.z()});
        }

        return loop;
    }

    /**
     * 把多边形裁剪到网格单元内（Sutherland-Hodgman，保留高度插值）。
     */
    private ArrayList<float[]> clip(ArrayList<float[]> loop, float minX, float maxX, float minZ, float maxZ) {
        var result = new ArrayList<>(loop);

        result = clipAxis(result, 0, minX, true);
        result = clipAxis(result, 0, maxX, false);

        if (result.size() < 3)
            return result;

        result = clipAxis(result, 2, minZ, true);

        if (result.size() < 3)
            return result;

        return clipAxis(result, 2, maxZ, false);
    }

    private ArrayList<float[]> clipAxis(ArrayList<float[]> loop, int axis, float value, boolean keepGreater) {
        var output = new ArrayList<float[]>(loop.size() + 4);

        for (var index = 0; index < loop.size(); index++) {
            var previous = loop.get((index + loop.size() - 1) % loop.size());
            var current = loop.get(index);
            var previousInside = keepGreater ? previous[axis] >= value : previous[axis] <= value;
            var currentInside = keepGreater ? current[axis] >= value : current[axis] <= value;

            if (previousInside != currentInside) {
                var delta = current[axis] - previous[axis];

                if (Math.abs(delta) > 1.0E-9f) {
                    var t = (value - previous[axis]) / delta;

                    output.add(new float[] {
                        previous[0] + (current[0] - previous[0]) * t,
                        previous[1] + (current[1] - previous[1]) * t,
                        previous[2] + (current[2] - previous[2]) * t
                    });
                }
            }

            if (currentInside)
                output.add(current);
        }

        return output;
    }

    private int addVertex(
        float[] vertex,
        float height,
        ArrayList<float[]> vertices,
        HashMap<VertexKey, Integer> lookup
    ) {
        var key = new VertexKey(
            Math.round(vertex[0] * QUANTIZE_SCALE),
            Math.round(height * QUANTIZE_SCALE),
            Math.round(vertex[2] * QUANTIZE_SCALE)
        );

        var existing = lookup.get(key);

        if (existing != null)
            return existing;

        var index = vertices.size();

        vertices.add(new float[] {vertex[0], height, vertex[2]});
        lookup.put(key, index);

        return index;
    }

    private record VertexKey(long x, long y, long z) {}

    /**
     * 多边形高度补丁：以 CompactHeightfield 的 Span 表面为数据源，按多边形高度选择层。
     */
    private static final class HeightPatch {
        private static final int PADDING = 2;

        private final float[] boundsMin;
        private final float cellSize;
        private final float cellHeight;
        private final int minCellX;
        private final int minCellZ;
        private final int width;
        private final int depth;
        private final int[] values;

        private HeightPatch(CompactHeightfield heightfield, NavigationTile tile, NavigationPolygon polygon) {
            boundsMin = heightfield.boundsMin();
            cellSize = heightfield.cellSize();
            cellHeight = heightfield.cellHeight();

            var referenceHeight = 0.0f;

            for (var index = 0; index < polygon.vertexCount(); index++) {
                var vertex = tile.vertices().get(polygon.vertex(index));

                referenceHeight += vertex.y();
            }

            referenceHeight /= polygon.vertexCount();

            var minX = Float.POSITIVE_INFINITY;
            var maxX = Float.NEGATIVE_INFINITY;
            var minZ = Float.POSITIVE_INFINITY;
            var maxZ = Float.NEGATIVE_INFINITY;

            for (var index = 0; index < polygon.vertexCount(); index++) {
                var vertex = tile.vertices().get(polygon.vertex(index));

                minX = Math.min(minX, vertex.x());
                maxX = Math.max(maxX, vertex.x());
                minZ = Math.min(minZ, vertex.z());
                maxZ = Math.max(maxZ, vertex.z());
            }

            var startX = cellX(minX) - PADDING;
            var startZ = cellZ(minZ) - PADDING;
            var endX = cellX(maxX) + PADDING;
            var endZ = cellZ(maxZ) + PADDING;

            startX = Math.max(startX, 0);
            startZ = Math.max(startZ, 0);
            endX = Math.min(endX, heightfield.width() - 1);
            endZ = Math.min(endZ, heightfield.depth() - 1);

            minCellX = startX;
            minCellZ = startZ;
            width = Math.max(0, endX - startX + 1);
            depth = Math.max(0, endZ - startZ + 1);
            values = new int[width * depth];

            for (var index = 0; index < values.length; index++)
                values[index] = -1;

            for (var z = startZ; z <= endZ; z++)
                for (var x = startX; x <= endX; x++) {
                    var count = heightfield.columnCount(x, z);
                    var best = -1;
                    var bestDistance = Float.POSITIVE_INFINITY;

                    for (var index = 0; index < count; index++) {
                        var span = heightfield.span(heightfield.spanIndex(x, z, index));

                        if (!span.walkable())
                            continue;

                        var height = heightfield.worldY(span.y());
                        var distance = Math.abs(height - referenceHeight);

                        if (distance < bestDistance) {
                            bestDistance = distance;
                            best = span.y();
                        }
                    }

                    if (best >= 0)
                        values[(x - startX) + (z - startZ) * width] = best;
                }
        }

        private int cellX(float worldX) {
            return (int) Math.floor((worldX - boundsMin[0]) / cellSize);
        }

        private int cellZ(float worldZ) {
            return (int) Math.floor((worldZ - boundsMin[2]) / cellSize);
        }

        private float sample(float worldX, float worldZ) {
            var x = cellX(worldX) - minCellX;
            var z = cellZ(worldZ) - minCellZ;

            if (x < 0 || z < 0 || x >= width || z >= depth)
                return Float.NaN;

            var value = values[x + z * width];

            if (value >= 0)
                return boundsMin[1] + value * cellHeight;

            for (var radius = 1; radius <= 2; radius++)
                for (var offsetZ = -radius; offsetZ <= radius; offsetZ++)
                    for (var offsetX = -radius; offsetX <= radius; offsetX++) {
                        var neighborX = x + offsetX;
                        var neighborZ = z + offsetZ;

                        if (neighborX < 0 || neighborZ < 0 || neighborX >= width || neighborZ >= depth)
                            continue;

                        var neighbor = values[neighborX + neighborZ * width];

                        if (neighbor >= 0)
                            return boundsMin[1] + neighbor * cellHeight;
                    }

            return Float.NaN;
        }
    }
}
