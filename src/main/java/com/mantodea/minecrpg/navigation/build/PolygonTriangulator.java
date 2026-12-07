package com.mantodea.minecrpg.navigation.build;

import java.util.ArrayList;

/**
 * 2D 多边形三角化（含孔洞桥接）。
 *
 * 迁移自 Recast4j 的轮廓三角化思路（rcBuildPolyMesh 的 triangulateHull / delaunayHull）。
 *
 * Based on Recast4j. Original copyright and license notices are preserved (see THIRD_PARTY_NOTICES).
 *
 * Modified for MineCrpg:
 * - 使用耳切法替代 Delaunay 细分，减少 Minecraft 方格轮廓产生的细长三角形。
 * - 顶点使用全局顶点 id，多边形之间可直接共享索引，便于后续相邻边配对。
 * - 孔洞通过“右向射线 + 桥接”并入外环（迁移文档 3.4 孔洞处理）。
 */
public final class PolygonTriangulator {
    /**
     * @param positions 全局顶点二维坐标（x, z 连续存放，索引 = 顶点 id * 2）
     * @param outer     外环（逆时针）
     * @param holes     孔洞（顺时针）
     * @return 三角形三元组（全局顶点 id）
     */
    public ArrayList<int[]> triangulate(float[] positions, int[] outer, ArrayList<int[]> holes) {
        if (positions == null || outer == null || outer.length < 3)
            throw new IllegalArgumentException("Triangulation input is invalid");

        for (var index : outer)
            if (index < 0 || index * 2 + 1 >= positions.length)
                throw new IllegalArgumentException("Triangulation vertex id is out of range");

        var work = new ArrayList<Integer>(outer.length + 8);

        for (var index : outer)
            work.add(index);

        if (holes != null)
            for (var hole : holes) {
                if (hole == null || hole.length < 3)
                    continue;

                for (var index : hole)
                    if (index < 0 || index * 2 + 1 >= positions.length)
                        throw new IllegalArgumentException("Triangulation hole vertex id is out of range");

                work = bridgeHole(work, hole, positions);
            }

        return earClip(work, positions);
    }

    /**
     * 把一个孔洞并入外环：从孔洞最左顶点向右投射射线，找到可见的外环顶点后插入桥接边。
     */
    private ArrayList<Integer> bridgeHole(ArrayList<Integer> outer, int[] hole, float[] positions) {
        var holeStart = 0;

        for (var index = 1; index < hole.length; index++) {
            var candidateX = positions[hole[index] * 2];
            var bestX = positions[hole[holeStart] * 2];
            var candidateZ = positions[hole[index] * 2 + 1];
            var bestZ = positions[hole[holeStart] * 2 + 1];

            if (candidateX < bestX || (candidateX == bestX && candidateZ < bestZ))
                holeStart = index;
        }

        var holeVertex = hole[holeStart];
        var startX = positions[holeVertex * 2];
        var startZ = positions[holeVertex * 2 + 1];

        var closestDistance = Float.POSITIVE_INFINITY;
        var bridgeIndex = -1;

        for (var index = 0; index < outer.size(); index++) {
            var next = (index + 1) % outer.size();
            var ax = positions[outer.get(index) * 2];
            var az = positions[outer.get(index) * 2 + 1];
            var bx = positions[outer.get(next) * 2];
            var bz = positions[outer.get(next) * 2 + 1];

            var parallel = Math.abs(bz - az) <= 1.0E-6f;

            if (parallel) {
                if (Math.abs(az - startZ) > 1.0E-6f)
                    continue;

                var edgeMinX = Math.min(ax, bx);

                if (edgeMinX <= startX)
                    continue;

                if (edgeMinX - startX < closestDistance) {
                    closestDistance = edgeMinX - startX;
                    bridgeIndex = ax <= bx ? index : next;
                }

                continue;
            }

            var t = (startZ - az) / (bz - az);

            if (t < 0.0f || t > 1.0f)
                continue;

            var hitX = ax + (bx - ax) * t;

            if (hitX <= startX || hitX - startX >= closestDistance)
                continue;

            closestDistance = hitX - startX;
            bridgeIndex = ax >= bx ? index : next;
        }

        if (bridgeIndex < 0)
            return outer;

        var bridgeVertex = outer.get(bridgeIndex);
        var bridgeX = positions[bridgeVertex * 2];
        var bridgeZ = positions[bridgeVertex * 2 + 1];

        // 可见性修正：若存在外环顶点位于桥接三角形内部，选择其中 x 更大（更靠近射线）的顶点。
        var adjusted = bridgeVertex;

        for (var vertex : outer) {
            if (vertex == bridgeVertex)
                continue;

            var vx = positions[vertex * 2];
            var vz = positions[vertex * 2 + 1];

            if (vx <= startX || vx <= bridgeX)
                continue;

            if (pointInTriangle2D(vx, vz, startX, startZ, (startX + bridgeX) * 0.5f, startZ, bridgeX, bridgeZ)) {
                adjusted = vertex;
                bridgeX = vx;
                bridgeZ = vz;
            }
        }

        var adjustedIndex = outer.indexOf(adjusted);
        var merged = new ArrayList<Integer>(outer.size() + hole.length + 2);

        for (var index = 0; index <= adjustedIndex; index++)
            merged.add(outer.get(index));

        for (var index = 0; index < hole.length; index++)
            merged.add(hole[(holeStart + index) % hole.length]);

        merged.add(holeVertex);
        merged.add(adjusted);

        for (var index = adjustedIndex + 1; index < outer.size(); index++)
            merged.add(outer.get(index));

        return merged;
    }

    private boolean pointInTriangle2D(
        float px,
        float pz,
        float ax,
        float az,
        float bx,
        float bz,
        float cx,
        float cz
    ) {
        var first = (px - bx) * (az - bz) - (ax - bx) * (pz - bz);
        var second = (px - cx) * (bz - cz) - (bx - cx) * (pz - cz);
        var third = (px - ax) * (cz - az) - (cx - ax) * (pz - az);

        var epsilon = -1.0E-6f;

        return first >= epsilon && second >= epsilon && third >= epsilon;
    }

    private ArrayList<int[]> earClip(ArrayList<Integer> ids, float[] positions) {
        var triangles = new ArrayList<int[]>();
        var work = new ArrayList<Integer>(ids);
        var guard = 0;
        var limit = Math.max(64, work.size() * work.size() * 2);

        while (work.size() > 3 && guard++ < limit) {
            var selected = -1;
            var bestQuality = Float.NEGATIVE_INFINITY;

            for (var index = 0; index < work.size(); index++) {
                var previous = work.get((index + work.size() - 1) % work.size());
                var current = work.get(index);
                var next = work.get((index + 1) % work.size());

                if (!isConvex(previous, current, next, positions))
                    continue;

                if (containsAny(work, previous, current, next, positions))
                    continue;

                var quality = earQuality(previous, current, next, positions);

                if (quality > bestQuality) {
                    bestQuality = quality;
                    selected = index;
                }
            }

            if (selected < 0)
                break;

            var previous = work.get((selected + work.size() - 1) % work.size());
            var current = work.get(selected);
            var next = work.get((selected + 1) % work.size());

            if (!isDegenerate(previous, current, next, positions))
                triangles.add(new int[] {previous, current, next});

            work.remove(selected);
        }

        if (work.size() == 3)
            triangles.add(new int[] {work.get(0), work.get(1), work.get(2)});
        else if (work.size() > 3)
            for (var index = 1; index < work.size() - 1; index++)
                triangles.add(new int[] {work.get(0), work.get(index), work.get(index + 1)});

        return triangles;
    }

    /**
     * 耳的质量：面积与三边长平方和的比值。优先切“最胖”的耳，避免把凸多边形切成围绕单一顶点的扇形。
     */
    private float earQuality(int a, int b, int c, float[] positions) {
        var ax = positions[a * 2];
        var az = positions[a * 2 + 1];
        var bx = positions[b * 2];
        var bz = positions[b * 2 + 1];
        var cx = positions[c * 2];
        var cz = positions[c * 2 + 1];

        var area = Math.abs((bx - ax) * (cz - az) - (bz - az) * (cx - ax)) * 0.5f;
        var ab = (bx - ax) * (bx - ax) + (bz - az) * (bz - az);
        var bc = (cx - bx) * (cx - bx) + (cz - bz) * (cz - bz);
        var ca = (ax - cx) * (ax - cx) + (az - cz) * (az - cz);
        var lengthSquared = ab + bc + ca;

        if (lengthSquared <= 1.0E-9f)
            return Float.NEGATIVE_INFINITY;

        return area / lengthSquared;
    }

    private boolean isDegenerate(int a, int b, int c, float[] positions) {
        var ax = positions[a * 2];
        var az = positions[a * 2 + 1];
        var bx = positions[b * 2];
        var bz = positions[b * 2 + 1];
        var cx = positions[c * 2];
        var cz = positions[c * 2 + 1];

        var area = Math.abs((bx - ax) * (cz - az) - (bz - az) * (cx - ax)) * 0.5f;

        return area <= 1.0E-5f || a == b || b == c || a == c;
    }

    private boolean isConvex(int previous, int current, int next, float[] positions) {
        var ax = positions[previous * 2];
        var az = positions[previous * 2 + 1];
        var bx = positions[current * 2];
        var bz = positions[current * 2 + 1];
        var cx = positions[next * 2];
        var cz = positions[next * 2 + 1];

        var cross = (bx - ax) * (cz - az) - (bz - az) * (cx - ax);

        return cross > 1.0E-7f;
    }

    private boolean containsAny(
        ArrayList<Integer> work,
        int previous,
        int current,
        int next,
        float[] positions
    ) {
        for (var vertex : work) {
            if (vertex == previous || vertex == current || vertex == next)
                continue;

            if (pointInTriangle(vertex, previous, current, next, positions))
                return true;
        }

        return false;
    }

    private boolean pointInTriangle(
        int point,
        int a,
        int b,
        int c,
        float[] positions
    ) {
        var px = positions[point * 2];
        var pz = positions[point * 2 + 1];

        var ax = positions[a * 2];
        var az = positions[a * 2 + 1];
        var bx = positions[b * 2];
        var bz = positions[b * 2 + 1];
        var cx = positions[c * 2];
        var cz = positions[c * 2 + 1];

        var first = (px - bx) * (az - bz) - (ax - bx) * (pz - bz);
        var second = (px - cx) * (bz - cz) - (bx - cx) * (pz - cz);
        var third = (px - ax) * (cz - az) - (cx - ax) * (pz - az);

        var epsilon = -1.0E-6f;

        return first >= epsilon && second >= epsilon && third >= epsilon;
    }
}
