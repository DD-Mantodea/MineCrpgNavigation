package com.mantodea.minecrpg.navigation.build;

import java.util.ArrayDeque;
import java.util.ArrayList;

/**
 * 紧凑高度场构建器。
 *
 * 迁移自 Recast4j 的 RecastCompact（rcBuildCompactHeightfield / rcErodeWalkableArea）。
 *
 * Based on Recast4j. Original copyright and license notices are preserved (see THIRD_PARTY_NOTICES).
 *
 * Modified for MineCrpg:
 * - 输出项目自己的 CompactHeightfield / CompactSpan。
 * - 角色半径侵蚀使用连接图上的多源 BFS，并保留连接关系供区域划分复用。
 * - 不引入 Recast 的 context / logging 体系。
 */
public final class CompactHeightfieldBuilder {
    /**
     * 迁移文档 3.2：普通高度场 -> 紧凑表示 -> 可行走 Span 记录与连接关系。
     */
    public CompactHeightfield build(Heightfield source, NavigationBuildConfig config) {
        if (source == null || config == null)
            throw new IllegalArgumentException("Compact heightfield input cannot be null");

        var compact = new CompactHeightfield(
            source.width(),
            source.depth(),
            source.boundsMin(),
            source.boundsMax(),
            source.cellSize(),
            source.cellHeight(),
            config.walkableHeight(),
            config.walkableRadius(),
            config.walkableClimb(),
            config.walkableDrop()
        );

        var walkableHeight = config.walkableHeight();

        for (var z = 0; z < source.depth(); z++)
            for (var x = 0; x < source.width(); x++) {
                var cell = source.cell(x, z);
                var start = compact.spanCount();
                var count = 0;

                for (var index = 0; index < cell.spanCount(); index++) {
                    var span = cell.span(index);

                    if (!span.walkable())
                        continue;

                    var y = span.max();
                    var clearance = walkableHeight;

                    for (var above = index + 1; above < cell.spanCount(); above++) {
                        var ceiling = cell.span(above);

                        if (ceiling.min() >= y) {
                            clearance = Math.min(walkableHeight, ceiling.min() - y);

                            break;
                        }
                    }

                    if (clearance <= 0)
                        continue;

                    compact.addSpan(new CompactSpan(y, Math.min(clearance, walkableHeight), span.area()));

                    count++;
                }

                compact.addCell(new CompactCell(count == 0 ? -1 : start, count));
            }

        buildConnections(compact, config);
        erodeWalkableArea(compact, config);

        return compact;
    }

    private void buildConnections(CompactHeightfield compact, NavigationBuildConfig config) {
        var walkableClimb = config.walkableClimb();
        var walkableDrop = config.walkableDrop();
        var candidates = new ArrayList<ConnectionCandidate>();

        for (var z = 0; z < compact.depth(); z++)
            for (var x = 0; x < compact.width(); x++) {
                var count = compact.columnCount(x, z);

                for (var index = 0; index < count; index++) {
                    var spanIndex = compact.spanIndex(x, z, index);
                    var span = compact.span(spanIndex);

                    if (!span.walkable())
                        continue;

                    for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                        var neighborX = x + HeightfieldFilter.neighborOffsetX(direction);
                        var neighborZ = z + HeightfieldFilter.neighborOffsetZ(direction);
                        var neighborCount = compact.columnCount(neighborX, neighborZ);

                        for (var neighborIndex = 0; neighborIndex < neighborCount; neighborIndex++) {
                            var neighborSpanIndex = compact.spanIndex(neighborX, neighborZ, neighborIndex);
                            var neighbor = compact.span(neighborSpanIndex);

                            if (!neighbor.walkable())
                                continue;

                            var rise = neighbor.y() - span.y();

                            // 整改 N-04：上升与下降使用各自的限制。
                            if (rise > walkableClimb || -rise > walkableDrop)
                                continue;

                            var heightDifference = Math.abs(rise);

                            var overlap = Math.min(span.y() + span.height(), neighbor.y() + neighbor.height())
                                - Math.max(span.y(), neighbor.y());

                            if (overlap <= 0)
                                continue;

                            candidates.add(new ConnectionCandidate(
                                spanIndex,
                                neighborSpanIndex,
                                direction,
                                overlap,
                                heightDifference
                            ));
                        }
                    }
                }
            }

        // 整改 N-03：连接必须成对建立。
        // 先枚举全部候选，再按“重叠大 -> 高度差小 -> 索引小”的确定性顺序贪心配对；
        // 每一对同时写入正向与反向连接，因此结果不依赖 Span 遍历顺序，也不存在单向连接。
        candidates.sort((left, right) -> {
            if (left.overlap != right.overlap)
                return Float.compare(right.overlap, left.overlap);

            if (left.heightDifference != right.heightDifference)
                return Float.compare(left.heightDifference, right.heightDifference);

            if (left.spanIndex != right.spanIndex)
                return Integer.compare(left.spanIndex, right.spanIndex);

            return Integer.compare(left.neighborIndex, right.neighborIndex);
        });

        for (var candidate : candidates) {
            var span = compact.span(candidate.spanIndex);
            var neighbor = compact.span(candidate.neighborIndex);

            if (span.connection(candidate.direction) >= 0)
                continue;

            var opposite = (candidate.direction + 2) % CompactSpan.DIRECTION_COUNT;

            if (neighbor.connection(opposite) >= 0)
                continue;

            span.setConnection(candidate.direction, candidate.neighborIndex);
            neighbor.setConnection(opposite, candidate.spanIndex);
        }
    }

    /**
     * 连接一致性校验：返回不合法或非双向的连接数量（供自检使用）。
     */
    public int countAsymmetricConnections(CompactHeightfield compact) {
        var invalid = 0;

        for (var spanIndex = 0; spanIndex < compact.spanCount(); spanIndex++) {
            var span = compact.span(spanIndex);

            for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                var neighborIndex = span.connection(direction);

                if (neighborIndex < 0)
                    continue;

                if (neighborIndex >= compact.spanCount()
                    || !compact.span(neighborIndex).walkable()
                ) {
                    invalid++;

                    continue;
                }

                var rise = compact.span(neighborIndex).y() - span.y();

                if (rise > compact.walkableClimb() || -rise > compact.walkableDrop()) {
                    invalid++;

                    continue;
                }

                var opposite = (direction + 2) % CompactSpan.DIRECTION_COUNT;

                if (compact.span(neighborIndex).connection(opposite) != spanIndex)
                    invalid++;
            }
        }

        return invalid;
    }

    private record ConnectionCandidate(
        int spanIndex,
        int neighborIndex,
        int direction,
        float overlap,
        int heightDifference
    ) {}

    /**
     * 迁移文档 3.2：角色半径导致的可行走区域侵蚀。
     *
     * 整改 N-08：距离场不再使用四方向 BFS（曼哈顿距离），而是在 Span 连接图上做
     * “正交 1 + 对角 √2”的最短路（对角步进要求两个正交方向至少有一条连通，避免穿角）。
     * 距离小于 walkableRadius 的 Span 不可行走。
     */
    private void erodeWalkableArea(CompactHeightfield compact, NavigationBuildConfig config) {
        var walkableRadius = config.walkableRadius();

        if (walkableRadius <= 0)
            return;

        var distances = computeErosionDistances(compact, config);

        compact.allocateDistances();

        for (var z = 0; z < compact.depth(); z++)
            for (var x = 0; x < compact.width(); x++) {
                var count = compact.columnCount(x, z);

                for (var index = 0; index < count; index++) {
                    var spanIndex = compact.spanIndex(x, z, index);
                    var span = compact.span(spanIndex);
                    var distance = distances[spanIndex];

                    compact.setDistance(spanIndex, Float.isInfinite(distance) ? 0 : Math.round(distance));

                    if (!span.walkable())
                        continue;

                    if (distance < walkableRadius)
                        span.setArea(NavigationBuildConfig.NULL_AREA);
                }
            }

        // 整改 N-03：侵蚀会把 Span 标记为不可行走，此时任何指向它的连接都必须同步清除，
        // 否则 CompactHeightfield 会残留“连接目标不可行走”的非法连接。
        sanitizeConnections(compact);
    }

    /**
     * 计算侵蚀用距离场（单位：单元格）。
     *
     * 公开用于自检与诊断；正常构建由 {@link #erodeWalkableArea} 内部调用。
     */
    public float[] computeErosionDistances(CompactHeightfield compact, NavigationBuildConfig config) {
        var spanCount = compact.spanCount();
        var coordinates = new int[spanCount * 2];

        for (var z = 0; z < compact.depth(); z++)
            for (var x = 0; x < compact.width(); x++) {
                var count = compact.columnCount(x, z);

                for (var index = 0; index < count; index++) {
                    var spanIndex = compact.spanIndex(x, z, index);

                    coordinates[spanIndex * 2] = x;
                    coordinates[spanIndex * 2 + 1] = z;
                }
            }

        var distances = new float[spanCount];

        java.util.Arrays.fill(distances, Float.POSITIVE_INFINITY);

        var queue = new java.util.PriorityQueue<DistanceEntry>((left, right) -> Float.compare(left.distance, right.distance));

        for (var spanIndex = 0; spanIndex < spanCount; spanIndex++) {
            var span = compact.span(spanIndex);

            if (!span.walkable())
                continue;

            var border = false;

            for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++)
                if (span.connection(direction) < 0) {
                    border = true;

                    break;
                }

            if (!border)
                continue;

            distances[spanIndex] = 0.0f;
            queue.add(new DistanceEntry(spanIndex, 0.0f));
        }

        while (!queue.isEmpty()) {
            var entry = queue.poll();

            if (entry.distance > distances[entry.spanIndex] + 1.0E-4f)
                continue;

            var span = compact.span(entry.spanIndex);
            var x = coordinates[entry.spanIndex * 2];
            var z = coordinates[entry.spanIndex * 2 + 1];

            // 正交步进
            for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                var neighborIndex = span.connection(direction);

                if (neighborIndex < 0)
                    continue;

                relax(distances, queue, neighborIndex, entry.distance + 1.0f);
            }

            // 对角步进：只有存在正交通路时才允许，避免穿过拐角
            for (var offsetX = -1; offsetX <= 1; offsetX += 2)
                for (var offsetZ = -1; offsetZ <= 1; offsetZ += 2) {
                    var directionX = offsetX > 0 ? 0 : 2;
                    var directionZ = offsetZ > 0 ? 1 : 3;
                    var horizontalIndex = span.connection(directionX);
                    var verticalIndex = span.connection(directionZ);

                    if (horizontalIndex < 0 && verticalIndex < 0)
                        continue;

                    var diagonalX = x + offsetX;
                    var diagonalZ = z + offsetZ;
                    var diagonalCount = compact.columnCount(diagonalX, diagonalZ);

                    for (var index = 0; index < diagonalCount; index++) {
                        var diagonalIndex = compact.spanIndex(diagonalX, diagonalZ, index);
                        var diagonal = compact.span(diagonalIndex);

                        if (!diagonal.walkable())
                            continue;

                        var rise = diagonal.y() - span.y();

                        if (rise > config.walkableClimb() || -rise > config.walkableDrop())
                            continue;

                        var reachable = false;

                        if (horizontalIndex >= 0) {
                            var horizontal = compact.span(horizontalIndex);

                            reachable = horizontal.walkable()
                                && horizontal.connection(directionZ) == diagonalIndex;
                        }

                        if (!reachable && verticalIndex >= 0) {
                            var vertical = compact.span(verticalIndex);

                            reachable = vertical.walkable()
                                && vertical.connection(directionX) == diagonalIndex;
                        }

                        if (reachable)
                            relax(distances, queue, diagonalIndex, entry.distance + DIAGONAL_COST);
                    }
                }
        }

        return distances;
    }

    private void relax(
        float[] distances,
        java.util.PriorityQueue<DistanceEntry> queue,
        int spanIndex,
        float distance
    ) {
        if (distance >= distances[spanIndex] - 1.0E-4f)
            return;

        distances[spanIndex] = distance;

        queue.add(new DistanceEntry(spanIndex, distance));
    }

    private static final float DIAGONAL_COST = 1.41421356f;

    private record DistanceEntry(int spanIndex, float distance) {}

    private void sanitizeConnections(CompactHeightfield compact) {
        for (var index = 0; index < compact.spanCount(); index++) {
            var span = compact.span(index);

            if (!span.walkable())
                span.clearConnections();
        }

        for (var index = 0; index < compact.spanCount(); index++) {
            var span = compact.span(index);

            if (!span.walkable())
                continue;

            for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                var neighborIndex = span.connection(direction);

                if (neighborIndex >= 0 && !compact.span(neighborIndex).walkable())
                    span.setConnection(direction, -1);
            }
        }
    }
}
