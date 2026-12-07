package com.mantodea.minecrpg.navigation.build;

import java.util.ArrayList;
import java.util.HashMap;

import com.mantodea.minecrpg.navigation.geometry.GeometryBounds;
import com.mantodea.minecrpg.navigation.mesh.NavigationLink;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygon;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygonRef;
import com.mantodea.minecrpg.navigation.mesh.NavigationTile;
import com.mantodea.minecrpg.navigation.mesh.NavigationVertex;

/**
 * 凸多边形构建器。
 *
 * 迁移自 Recast4j 的 RecastMesh（轮廓三角化、多边形合并、邻接生成）。
 *
 * Based on Recast4j. Original copyright and license notices are preserved (see THIRD_PARTY_NOTICES).
 *
 * Modified for MineCrpg:
 * - 输出 NavigationTile / NavigationPolygon。
 * - 顶点在 Tile 内全局去重，相邻区域共用索引，邻接关系由边配对直接得到。
 * - 合并阶段按区域分组，禁止跨区域合并，保证 CRPG 区域语义（迁移文档 3.5）。
 */
public final class PolygonMeshBuilder {
    private final PolygonTriangulator triangulator = new PolygonTriangulator();

    /**
     * 迁移文档 3.5：轮廓集合 -> 凸多边形 Tile。
     */
    public NavigationTile build(ContourSet contours, NavigationBuildConfig config) {
        if (contours == null || config == null)
            throw new IllegalArgumentException("Polygon mesh build input cannot be null");

        var clip = contours.clipBounds();
        var bounds = clip != null
            ? clip.geometryBounds()
            : new GeometryBounds(
                contours.boundsMin()[0],
                contours.boundsMin()[1],
                contours.boundsMin()[2],
                contours.boundsMax()[0],
                contours.boundsMax()[1],
                contours.boundsMax()[2]
            );

        var tile = new NavigationTile(
            contours.tileX(),
            contours.tileZ(),
            contours.salt(),
            bounds,
            contours.agentProfileId(),
            contours.geometryVersion()
        );

        var vertexLookup = new HashMap<VertexKey, Integer>();
        var loops = new ArrayList<ContourLoop>();

        for (var contour : contours.contours()) {
            if (contour.vertexCount() < 3)
                continue;

            var ids = new int[contour.vertexCount()];

            for (var index = 0; index < contour.vertexCount(); index++) {
                var vertex = contour.vertices().get(index);
                var worldX = contours.worldX(vertex.x());
                var worldY = contours.worldY(vertex.y());
                var worldZ = contours.worldZ(vertex.z());
                var key = VertexKey.of(worldX, worldY, worldZ);
                var existing = vertexLookup.get(key);

                if (existing == null) {
                    existing = tile.addVertex(new NavigationVertex(worldX, worldY, worldZ));

                    vertexLookup.put(key, existing);
                }

                ids[index] = existing;
            }

            loops.add(new ContourLoop(contour, ids));
        }

        if (loops.isEmpty())
            return tile;

        var positions = new float[tile.vertexCount() * 2];

        for (var index = 0; index < tile.vertexCount(); index++) {
            var position = tile.vertices().get(index).position();

            positions[index * 2] = position[0];
            positions[index * 2 + 1] = position[2];
        }

        // 轮廓里的共线顶点（含最大边长切分产生的点）会让耳切法退化成一整圈扇形三角化，
        // 扇形分区的对偶图是一条链，寻路会被迫绕向扇心。这里剔除共线点，保证开放区域得到少数凸多边形。
        for (var loop : loops) {
            loop.ids = stripCollinear(loop.ids, positions);

            if (loop.ids.length < 3)
                loop.ids = new int[0];
        }

        loops.removeIf(loop -> loop.ids.length < 3);

        if (loops.isEmpty())
            return tile;

        classifyLoops(loops, positions);
        normalizeOrientation(loops, positions);

        var polygonLoops = new ArrayList<int[]>();

        for (var loop : loops) {
            if (!loop.outer)
                continue;

            var holes = new ArrayList<int[]>();

            for (var hole : loops)
                if (hole.parent == loop)
                    holes.add(hole.ids);

            var triangles = triangulator.triangulate(positions, loop.ids, holes);
            var merged = mergeConvex(triangles, config.maxVertsPerPoly(), positions);

            for (var ids : merged) {
                if (hasDuplicates(ids))
                    continue;

                var candidates = clip != null
                    ? clipLoop(ids, tile, vertexLookup, clip)
                    : java.util.List.of(ids);

                for (var candidate : candidates) {
                    if (candidate.length < 3 || hasDuplicates(candidate))
                        continue;

                    if (Math.abs(signedAreaOnTile(candidate, tile)) <= 1.0E-4f)
                        continue;

                    tile.addPolygon(new NavigationPolygon(
                        tile.polygonCount(),
                        candidate,
                        loop.contour.areaType(),
                        0,
                        loop.contour.regionId()
                    ));

                    polygonLoops.add(candidate);
                }
            }
        }

        if (polygonLoops.isEmpty())
            return tile;

        linkPolygons(tile);

        return tile;
    }

    /**
     * 去除连续重复顶点与共线顶点。
     */
    private int[] stripCollinear(int[] ids, float[] positions) {
        var result = new ArrayList<Integer>(ids.length);

        for (var id : ids)
            if (result.isEmpty() || result.get(result.size() - 1) != id)
                result.add(id);

        if (result.size() > 1 && result.get(0).equals(result.get(result.size() - 1)))
            result.remove(result.size() - 1);

        if (result.size() < 3)
            return ids;

        var kept = new ArrayList<Integer>(result.size());
        var count = result.size();

        for (var index = 0; index < count; index++) {
            var previous = result.get((index + count - 1) % count);
            var current = result.get(index);
            var next = result.get((index + 1) % count);

            var ax = positions[previous * 2];
            var az = positions[previous * 2 + 1];
            var bx = positions[current * 2];
            var bz = positions[current * 2 + 1];
            var cx = positions[next * 2];
            var cz = positions[next * 2 + 1];

            var cross = (bx - ax) * (cz - az) - (bz - az) * (cx - ax);

            if (Math.abs(cross) > 1.0E-7f)
                kept.add(current);
        }

        if (kept.size() < 3)
            return ids;

        var output = new int[kept.size()];

        for (var index = 0; index < kept.size(); index++)
            output[index] = kept.get(index);

        return output;
    }

    /**
     * 判断轮廓之间的包含关系：被更大轮廓包围的轮廓视为孔洞。
     */
    private void classifyLoops(ArrayList<ContourLoop> loops, float[] positions) {
        for (var loop : loops) {
            var area = signedArea(loop.ids, positions);

            loop.area = area;

            var probe = positions[loop.ids[0] * 2];
            var probeZ = positions[loop.ids[0] * 2 + 1];
            ContourLoop parent = null;
            var parentArea = Float.POSITIVE_INFINITY;

            for (var candidate : loops) {
                if (candidate == loop)
                    continue;

                // 只有同一 Region 的轮廓才可能构成孔洞；其他 Region 的轮廓在几何上被包含时
                // 仍然是一个独立的可用走区域，不能被当成孔洞（整改 N-09 连带修复）。
                if (candidate.contour.regionId() != loop.contour.regionId())
                    continue;

                var candidateArea = Math.abs(signedArea(candidate.ids, positions));

                if (candidateArea <= Math.abs(area) || candidateArea >= parentArea)
                    continue;

                if (pointInPolygon(probe, probeZ, candidate.ids, positions)) {
                    parent = candidate;
                    parentArea = candidateArea;
                }
            }

            loop.parent = parent;
            loop.outer = true;
        }

        for (var loop : loops)
            if (loop.parent != null)
                loop.outer = false;
    }

    /**
     * 外环统一逆时针、孔洞统一顺时针，保证耳切法的凸性判断成立。
     */
    private void normalizeOrientation(ArrayList<ContourLoop> loops, float[] positions) {
        for (var loop : loops) {
            var area = signedArea(loop.ids, positions);

            if (loop.outer && area < 0.0f)
                reverse(loop);
            else if (!loop.outer && area > 0.0f)
                reverse(loop);
        }
    }

    private void reverse(ContourLoop loop) {
        var ids = loop.ids;
        var reversed = new int[ids.length];

        for (var index = 0; index < ids.length; index++)
            reversed[index] = ids[ids.length - 1 - index];

        loop.ids = reversed;
    }

    private float signedArea(int[] ids, float[] positions) {
        var area = 0.0f;

        for (var index = 0; index < ids.length; index++) {
            var next = (index + 1) % ids.length;

            area += positions[ids[index] * 2] * positions[ids[next] * 2 + 1]
                - positions[ids[next] * 2] * positions[ids[index] * 2 + 1];
        }

        return area * 0.5f;
    }

    private boolean pointInPolygon(float x, float z, int[] ids, float[] positions) {
        var inside = false;
        var previous = ids.length - 1;

        for (var index = 0; index < ids.length; index++) {
            var currentX = positions[ids[index] * 2];
            var currentZ = positions[ids[index] * 2 + 1];
            var previousX = positions[ids[previous] * 2];
            var previousZ = positions[ids[previous] * 2 + 1];

            var intersects = (currentZ > z) != (previousZ > z)
                && x < (previousX - currentX) * (z - currentZ) / (previousZ - currentZ) + currentX;

            if (intersects)
                inside = !inside;

            previous = index;
        }

        return inside;
    }

    /**
     * 迁移文档 3.5：多边形合并。只沿共享边合并且要求结果为凸多边形，
     * 顶点数不超过 maxVertsPerPoly。
     */
    private ArrayList<int[]> mergeConvex(ArrayList<int[]> polygons, int maxVertsPerPoly, float[] positions) {
        var result = new ArrayList<int[]>();

        for (var polygon : polygons)
            result.add(polygon);

        var merged = true;

        while (merged) {
            merged = false;

            outer:
            for (var leftIndex = 0; leftIndex < result.size(); leftIndex++) {
                var left = result.get(leftIndex);

                for (var rightIndex = leftIndex + 1; rightIndex < result.size(); rightIndex++) {
                    var right = result.get(rightIndex);
                    var candidate = tryMerge(left, right, maxVertsPerPoly, positions);

                    if (candidate == null)
                        continue;

                    result.set(leftIndex, candidate);
                    result.remove(rightIndex);

                    merged = true;

                    break outer;
                }
            }
        }

        return result;
    }

    private int[] tryMerge(int[] left, int[] right, int maxVertsPerPoly, float[] positions) {
        if (left.length + right.length - 2 > maxVertsPerPoly)
            return null;

        for (var leftEdge = 0; leftEdge < left.length; leftEdge++) {
            var first = left[leftEdge];
            var second = left[(leftEdge + 1) % left.length];

            for (var rightEdge = 0; rightEdge < right.length; rightEdge++) {
                if (right[rightEdge] != second || right[(rightEdge + 1) % right.length] != first)
                    continue;

                var merged = new int[left.length + right.length - 2];
                var cursor = 0;

                merged[cursor++] = first;

                for (var index = 1; index < right.length - 1; index++)
                    merged[cursor++] = right[(rightEdge + 1 + index) % right.length];

                merged[cursor++] = second;

                for (var index = 1; index < left.length - 1; index++)
                    merged[cursor++] = left[(leftEdge + 1 + index) % left.length];

                if (cursor != merged.length)
                    return null;

                if (!isConvexLoop(merged, positions))
                    return null;

                if (hasDuplicates(merged))
                    return null;

                return merged;
            }
        }

        return null;
    }

    private boolean isConvexLoop(int[] loop, float[] positions) {
        for (var index = 0; index < loop.length; index++) {
            var previous = loop[(index + loop.length - 1) % loop.length];
            var current = loop[index];
            var next = loop[(index + 1) % loop.length];

            var ax = positions[previous * 2];
            var az = positions[previous * 2 + 1];
            var bx = positions[current * 2];
            var bz = positions[current * 2 + 1];
            var cx = positions[next * 2];
            var cz = positions[next * 2 + 1];

            var cross = (bx - ax) * (cz - az) - (bz - az) * (cx - ax);

            if (cross <= 1.0E-7f)
                return false;
        }

        return true;
    }

    private boolean hasDuplicates(int[] loop) {
        for (var left = 0; left < loop.length; left++)
            for (var right = left + 1; right < loop.length; right++)
                if (loop[left] == loop[right])
                    return true;

        return false;
    }

    /**
     * 迁移文档 4.1：多边形邻接关系。相邻多边形共享同一条边（顶点索引相同）即建立连接。
     */
    private void linkPolygons(NavigationTile tile) {
        var edgeMap = new HashMap<Long, ArrayList<int[]>>();

        for (var polygonIndex = 0; polygonIndex < tile.polygonCount(); polygonIndex++) {
            var polygon = tile.polygons().get(polygonIndex);

            for (var edgeIndex = 0; edgeIndex < polygon.edgeCount(); edgeIndex++) {
                var edge = polygon.edge(edgeIndex);
                var minimum = Math.min(edge[0], edge[1]);
                var maximum = Math.max(edge[0], edge[1]);
                var key = ((long) minimum << 32) | (maximum & 0xffffffffL);

                edgeMap.computeIfAbsent(key, ignored -> new ArrayList<>())
                    .add(new int[] {polygonIndex, edgeIndex});
            }
        }

        for (var entry : edgeMap.entrySet()) {
            var candidates = entry.getValue();

            if (candidates.size() < 2)
                continue;

            for (var left = 0; left < candidates.size(); left++)
                for (var right = left + 1; right < candidates.size(); right++) {
                    var first = candidates.get(left);
                    var second = candidates.get(right);

                    if (first[0] == second[0])
                        continue;

                    addLink(tile, first[0], first[1], second[0]);
                    addLink(tile, second[0], second[1], first[0]);
                }
        }
    }

    private void addLink(NavigationTile tile, int polygonIndex, int edgeIndex, int targetPolygonIndex) {
        var polygon = tile.polygons().get(polygonIndex);

        if (polygon.link(edgeIndex) != null)
            return;

        polygon.addLink(new NavigationLink(
            NavigationPolygonRef.pack(0, targetPolygonIndex, tile.salt()),
            edgeIndex
        ));
    }

    /**
     * 把多边形裁剪到核心 Tile 范围。
     *
     * 迁移文档 3.1 / 6.1：分块构建时高度场向外扩张了一个 margin，
     * 这里把多边形裁回核心范围，使相邻 Tile 的多边形恰好相接。
     */
    private ArrayList<int[]> clipLoop(
        int[] ids,
        NavigationTile tile,
        HashMap<VertexKey, Integer> vertexLookup,
        com.mantodea.minecrpg.navigation.geometry.NavigationBounds bounds
    ) {
        var loop = new ArrayList<float[]>(ids.length);

        for (var id : ids) {
            var vertex = tile.vertices().get(id);

            loop.add(new float[] {vertex.x(), vertex.y(), vertex.z()});
        }

        loop = clipAxis(loop, 0, bounds.minX(), true);

        if (loop.size() < 3)
            return new ArrayList<>();

        loop = clipAxis(loop, 0, bounds.maxX(), false);

        if (loop.size() < 3)
            return new ArrayList<>();

        loop = clipAxis(loop, 2, bounds.minZ(), true);

        if (loop.size() < 3)
            return new ArrayList<>();

        loop = clipAxis(loop, 2, bounds.maxZ(), false);

        if (loop.size() < 3)
            return new ArrayList<>();

        var result = new ArrayList<int[]>(1);
        var clipped = new ArrayList<Integer>(loop.size());

        for (var point : loop) {
            var key = VertexKey.of(point[0], point[1], point[2]);
            var existing = vertexLookup.get(key);

            if (existing == null) {
                existing = tile.addVertex(new NavigationVertex(point[0], point[1], point[2]));

                vertexLookup.put(key, existing);
            }

            if (clipped.isEmpty() || clipped.get(clipped.size() - 1).intValue() != existing)
                clipped.add(existing);
        }

        if (clipped.size() > 1 && clipped.get(0).equals(clipped.get(clipped.size() - 1)))
            clipped.remove(clipped.size() - 1);

        if (clipped.size() < 3)
            return result;

        var output = new int[clipped.size()];

        for (var index = 0; index < clipped.size(); index++)
            output[index] = clipped.get(index);

        result.add(output);

        return result;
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

    private float signedAreaOnTile(int[] ids, NavigationTile tile) {
        var area = 0.0f;

        for (var index = 0; index < ids.length; index++) {
            var first = tile.vertices().get(ids[index]);
            var second = tile.vertices().get(ids[(index + 1) % ids.length]);

            area += first.x() * second.z() - second.x() * first.z();
        }

        return area * 0.5f;
    }

    private record VertexKey(long x, long y, long z) {
        private static final float SCALE = 10000.0f;

        private static VertexKey of(float x, float y, float z) {
            return new VertexKey(
                Math.round(x * SCALE),
                Math.round(y * SCALE),
                Math.round(z * SCALE)
            );
        }
    }

    private static final class ContourLoop {
        private final Contour contour;
        private int[] ids;
        private float area;
        private ContourLoop parent;
        private boolean outer;

        private ContourLoop(Contour contour, int[] ids) {
            this.contour = contour;
            this.ids = ids;
        }
    }
}
