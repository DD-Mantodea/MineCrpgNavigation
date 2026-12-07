package com.mantodea.minecrpg.navigation.build;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * 轮廓构建器。
 *
 * 迁移自 Recast4j 的 RecastContour（边界提取、轮廓简化、边界误差与最大边长控制）。
 *
 * Based on Recast4j. Original copyright and license notices are preserved (see THIRD_PARTY_NOTICES).
 *
 * Modified for MineCrpg:
 * - 直接从 CompactHeightfield 的区域标识提取边界边，再组装为环。
 * - 简化使用 Douglas-Peucker，区域交界顶点不参与简化，保证相邻 Tile/区域的边可精确配对。
 * - 输出项目自己的 Contour / ContourVertex 中间数据。
 */
public final class ContourBuilder {
    /**
     * 迁移文档 3.4：从紧凑高度场提取区域边界轮廓。
     */
    public ContourSet build(CompactHeightfield heightfield, NavigationBuildConfig config) {
        if (heightfield == null || config == null)
            throw new IllegalArgumentException("Contour build input cannot be null");

        var set = new ContourSet(
            heightfield.boundsMin(),
            heightfield.boundsMax(),
            heightfield.cellSize(),
            heightfield.cellHeight(),
            heightfield.width(),
            heightfield.depth()
        );

        var edgesByRegion = new HashMap<Integer, ArrayList<BoundaryEdge>>();

        for (var z = 0; z < heightfield.depth(); z++)
            for (var x = 0; x < heightfield.width(); x++) {
                var count = heightfield.columnCount(x, z);

                for (var index = 0; index < count; index++) {
                    var spanIndex = heightfield.spanIndex(x, z, index);
                    var span = heightfield.span(spanIndex);

                    if (!span.walkable() || span.region() <= 0)
                        continue;

                    for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                        var neighborIndex = span.connection(direction);
                        var neighborRegion = neighborIndex >= 0 ? heightfield.span(neighborIndex).region() : 0;

                        if (neighborRegion == span.region())
                            continue;

                        var edge = createEdge(x, z, span.y(), direction, neighborRegion > 0);

                        edgesByRegion.computeIfAbsent(span.region(), key -> new ArrayList<>()).add(edge);
                    }
                }
            }

        for (var entry : edgesByRegion.entrySet()) {
            var regionId = entry.getKey();
            var areaType = areaTypeOf(heightfield, regionId);
            var edges = entry.getValue();

            for (var rawLoop : traceLoops(edges))
                if (rawLoop.size() >= 3) {
                    if (Boolean.getBoolean("navigation.debug.contours")) {
                        System.out.println("[contour] region=" + regionId + " raw=" + rawLoop.size());

                        for (var vertex : rawLoop)
                            System.out.println("    (" + vertex.x() + ", " + vertex.z() + ")");
                    }

                    var simplified = simplify(rawLoop, config);

                    if (simplified.size() < 3)
                        continue;

                    var contour = new Contour(regionId, areaType);

                    for (var vertex : simplified)
                        contour.addVertex(vertex);

                    set.addContour(contour);
                }
        }

        return set;
    }

    private int areaTypeOf(CompactHeightfield heightfield, int regionId) {
        for (var index = 0; index < heightfield.spanCount(); index++) {
            var span = heightfield.span(index);

            if (span.region() == regionId && span.walkable())
                return span.area();
        }

        return NavigationBuildConfig.GROUND_AREA;
    }

    /**
     * 生成某个单元格某一侧的边界边，方向保持逆时针（区域内部始终位于边的左侧）。
     */
    private BoundaryEdge createEdge(int x, int z, int y, int direction, boolean portal) {
        return switch (direction) {
            // +X 侧
            case 0 -> new BoundaryEdge(x + 1, z, x + 1, z + 1, y, portal);
            // +Z 侧
            case 1 -> new BoundaryEdge(x + 1, z + 1, x, z + 1, y, portal);
            // -X 侧
            case 2 -> new BoundaryEdge(x, z + 1, x, z, y, portal);
            // -Z 侧
            default -> new BoundaryEdge(x, z, x + 1, z, y, portal);
        };
    }

    private ArrayList<ArrayList<ContourVertex>> traceLoops(ArrayList<BoundaryEdge> edges) {
        var loops = new ArrayList<ArrayList<ContourVertex>>();

        for (var seed : edges) {
            if (seed.used)
                continue;

            var loop = new ArrayList<BoundaryEdge>();
            var current = seed;
            var guard = 0;

            while (current != null) {
                current.used = true;

                loop.add(current);

                if (current.endX == seed.startX && current.endZ == seed.startZ)
                    break;

                current = chooseNext(edges, current);

                if (guard++ > edges.size() + 4)
                    break;
            }

            if (loop.size() < 3)
                continue;

            var vertices = new ArrayList<ContourVertex>();

            for (var index = 0; index < loop.size(); index++) {
                var edge = loop.get(index);
                var previousEdge = loop.get((index + loop.size() - 1) % loop.size());
                var portal = edge.portal || previousEdge.portal;

                vertices.add(new ContourVertex(
                    edge.startX,
                    edge.startZ,
                    edge.y,
                    portal ? ContourVertex.FLAG_PORTAL : 0
                ));
            }

            loops.add(vertices);
        }

        var simpleLoops = new ArrayList<ArrayList<ContourVertex>>();

        for (var loop : loops)
            simpleLoops.addAll(splitAtRepeatedVertices(loop));

        return simpleLoops;
    }

    /**
     * 在自接触顶点处把轮廓拆成简单环。
     *
     * 4 连通区域在“对角相接”处会出现同一个角点被访问两次的捏合点，
     * 直接三角化会产生重复顶点的退化三角形，这里在捏合点拆环。
     */
    private ArrayList<ArrayList<ContourVertex>> splitAtRepeatedVertices(ArrayList<ContourVertex> loop) {
        var result = new ArrayList<ArrayList<ContourVertex>>();
        var pending = new ArrayList<ArrayList<ContourVertex>>();

        pending.add(loop);

        var guard = 0;

        while (!pending.isEmpty() && guard++ < 512) {
            var current = pending.remove(pending.size() - 1);

            if (current.size() < 3)
                continue;

            var seen = new java.util.HashMap<Long, Integer>();
            var first = -1;
            var second = -1;

            for (var index = 0; index < current.size(); index++) {
                var key = cornerKey(current.get(index));
                var previous = seen.put(key, index);

                if (previous != null) {
                    first = previous;
                    second = index;

                    break;
                }
            }

            if (first < 0) {
                result.add(current);

                continue;
            }

            var head = new ArrayList<ContourVertex>();
            var tail = new ArrayList<ContourVertex>();

            for (var index = first; index < second; index++)
                head.add(current.get(index));

            for (var index = second; index < current.size(); index++)
                tail.add(current.get(index));

            for (var index = 0; index < first; index++)
                tail.add(current.get(index));

            pending.add(head);
            pending.add(tail);
        }

        return result;
    }

    private long cornerKey(ContourVertex vertex) {
        var x = Math.round(vertex.x() * 1000.0f);
        var z = Math.round(vertex.z() * 1000.0f);

        return ((long) x << 32) | (z & 0xffffffffL);
    }

    /**
     * 在分叉顶点选择“最右转”的后续边，保证轮廓沿同一区域内部绕行。
     */
    private BoundaryEdge chooseNext(ArrayList<BoundaryEdge> edges, BoundaryEdge current) {
        var incoming = Math.atan2(current.endZ - current.startZ, current.endX - current.startX);

        BoundaryEdge best = null;

        var bestTurn = Double.POSITIVE_INFINITY;

        for (var candidate : edges) {
            if (candidate.used)
                continue;

            if (candidate.startX != current.endX || candidate.startZ != current.endZ)
                continue;

            var outgoing = Math.atan2(candidate.endZ - candidate.startZ, candidate.endX - candidate.startX);
            var turn = normalizeAngle(outgoing - incoming);

            if (turn < bestTurn) {
                bestTurn = turn;
                best = candidate;
            }
        }

        return best;
    }

    private double normalizeAngle(double angle) {
        var value = angle;

        while (value <= -Math.PI)
            value += Math.PI * 2.0;

        while (value > Math.PI)
            value -= Math.PI * 2.0;

        return value;
    }

    private ArrayList<ContourVertex> simplify(ArrayList<ContourVertex> raw, NavigationBuildConfig config) {
        var anchorIndices = new ArrayList<Integer>();

        for (var index = 0; index < raw.size(); index++) {
            var vertex = raw.get(index);

            // 区域交界顶点与真实转角都是不可删除的锚点：
            // 只按误差阈值简化会让 DP 把“环起点附近的一格台阶”拉成斜边，从而丢掉真正的转角。
            if (vertex.portal() || isCorner(raw, index))
                anchorIndices.add(index);
        }

        if (anchorIndices.size() < 2) {
            anchorIndices.clear();
            anchorIndices.add(0);
            anchorIndices.add(farthestIndex(raw, 0));
        }

        var tolerance = config.maxSimplificationError();
        var result = new ArrayList<ContourVertex>();

        for (var index = 0; index < anchorIndices.size(); index++) {
            var from = anchorIndices.get(index);
            var to = anchorIndices.get((index + 1) % anchorIndices.size());
            var range = simplifyRange(raw, from, to, tolerance);

            // 相邻分段共享端点，避免重复写入。
            if (!result.isEmpty() && range.size() > 1)
                range.remove(0);

            result.addAll(range);
        }

        result = splitLongEdges(result, config.maxEdgeLength());

        // 环的起终点重合，去掉重复的收尾顶点。
        if (result.size() > 1) {
            var first = result.get(0);
            var last = result.get(result.size() - 1);

            if (Math.abs(first.x() - last.x()) <= 1.0E-4f && Math.abs(first.z() - last.z()) <= 1.0E-4f)
                result.remove(result.size() - 1);
        }

        return result;
    }

    /**
     * 判断轮廓顶点是否发生明显转向，转角顶点必须保留。
     */
    private boolean isCorner(ArrayList<ContourVertex> raw, int index) {
        var previous = raw.get((index + raw.size() - 1) % raw.size());
        var current = raw.get(index);
        var next = raw.get((index + 1) % raw.size());

        var incomingX = current.x() - previous.x();
        var incomingZ = current.z() - previous.z();
        var outgoingX = next.x() - current.x();
        var outgoingZ = next.z() - current.z();

        var incomingLength = (float) Math.sqrt(incomingX * incomingX + incomingZ * incomingZ);
        var outgoingLength = (float) Math.sqrt(outgoingX * outgoingX + outgoingZ * outgoingZ);

        if (incomingLength <= 1.0E-5f || outgoingLength <= 1.0E-5f)
            return false;

        var dot = (incomingX * outgoingX + incomingZ * outgoingZ) / (incomingLength * outgoingLength);

        dot = Math.max(-1.0f, Math.min(1.0f, dot));

        return Math.acos(dot) > Math.toRadians(20.0);
    }

    private int farthestIndex(ArrayList<ContourVertex> raw, int origin) {
        var reference = raw.get(origin);
        var bestIndex = 0;

        var bestDistance = -1.0f;

        for (var index = 0; index < raw.size(); index++) {
            var distance = raw.get(index).distanceTo(reference);

            if (distance > bestDistance) {
                bestDistance = distance;
                bestIndex = index;
            }
        }

        return bestIndex;
    }

    private ArrayList<ContourVertex> simplifyRange(
        ArrayList<ContourVertex> raw,
        int from,
        int to,
        float tolerance
    ) {
        var line = new ArrayList<ContourVertex>();
        var index = from;

        while (true) {
            line.add(raw.get(index));

            if (index == to)
                break;

            index = (index + 1) % raw.size();
        }

        if (line.size() <= 2)
            return line;

        var keep = new boolean[line.size()];

        keep[0] = true;
        keep[line.size() - 1] = true;

        douglasPeucker(line, 0, line.size() - 1, tolerance * tolerance, keep);

        var result = new ArrayList<ContourVertex>();

        for (var position = 0; position < line.size(); position++)
            if (keep[position])
                result.add(line.get(position));

        return result;
    }

    private void douglasPeucker(
        ArrayList<ContourVertex> line,
        int first,
        int last,
        float toleranceSquared,
        boolean[] keep
    ) {
        if (last <= first + 1)
            return;

        var maximum = -1.0f;
        var maximumIndex = -1;

        for (var index = first + 1; index < last; index++) {
            var distance = distanceSquaredToSegment(line.get(index), line.get(first), line.get(last));

            if (distance > maximum) {
                maximum = distance;
                maximumIndex = index;
            }
        }

        if (maximumIndex >= 0 && maximum > toleranceSquared) {
            keep[maximumIndex] = true;

            douglasPeucker(line, first, maximumIndex, toleranceSquared, keep);
            douglasPeucker(line, maximumIndex, last, toleranceSquared, keep);
        }
    }

    private float distanceSquaredToSegment(ContourVertex point, ContourVertex start, ContourVertex end) {
        var dx = end.x() - start.x();
        var dz = end.z() - start.z();
        var lengthSquared = dx * dx + dz * dz;

        if (lengthSquared <= 1.0E-9f) {
            var px = point.x() - start.x();
            var pz = point.z() - start.z();

            return px * px + pz * pz;
        }

        var t = ((point.x() - start.x()) * dx + (point.z() - start.z()) * dz) / lengthSquared;

        t = Math.max(0.0f, Math.min(1.0f, t));

        var closestX = start.x() + dx * t;
        var closestZ = start.z() + dz * t;
        var offsetX = point.x() - closestX;
        var offsetZ = point.z() - closestZ;

        return offsetX * offsetX + offsetZ * offsetZ;
    }

    /**
     * 迁移文档 3.4：最大边长控制。只拆分非交界边，避免破坏区域间的顶点配对。
     */
    private ArrayList<ContourVertex> splitLongEdges(ArrayList<ContourVertex> points, int maxEdgeLength) {
        if (maxEdgeLength <= 0 || points.size() < 3)
            return points;

        var result = new ArrayList<ContourVertex>();

        for (var index = 0; index < points.size(); index++) {
            var current = points.get(index);
            var next = points.get((index + 1) % points.size());

            result.add(current);

            if (current.portal() || next.portal())
                continue;

            var distance = current.distanceTo(next);

            if (distance <= maxEdgeLength)
                continue;

            var pieces = (int) Math.ceil(distance / maxEdgeLength);

            for (var piece = 1; piece < pieces; piece++) {
                var t = piece / (float) pieces;
                var x = current.x() + (next.x() - current.x()) * t;
                var z = current.z() + (next.z() - current.z()) * t;

                result.add(new ContourVertex(x, z, current.y(), 0));
            }
        }

        return result;
    }

    private static final class BoundaryEdge {
        private final float startX;
        private final float startZ;
        private final float endX;
        private final float endZ;
        private final int y;
        private final boolean portal;
        private boolean used;

        private BoundaryEdge(float startX, float startZ, float endX, float endZ, int y, boolean portal) {
            this.startX = startX;
            this.startZ = startZ;
            this.endX = endX;
            this.endZ = endZ;
            this.y = y;
            this.portal = portal;
        }
    }
}
