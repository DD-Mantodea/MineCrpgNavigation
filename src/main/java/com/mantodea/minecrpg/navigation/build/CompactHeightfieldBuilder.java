package com.mantodea.minecrpg.navigation.build;

import java.util.ArrayDeque;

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
            config.walkableClimb()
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
        erodeWalkableArea(compact, config.walkableRadius());

        return compact;
    }

    private void buildConnections(CompactHeightfield compact, NavigationBuildConfig config) {
        var walkableClimb = config.walkableClimb();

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

                            if (Math.abs(neighbor.y() - span.y()) > walkableClimb)
                                continue;

                            var overlap = Math.min(span.y() + span.height(), neighbor.y() + neighbor.height())
                                - Math.max(span.y(), neighbor.y());

                            if (overlap <= 0)
                                continue;

                            span.setConnection(direction, neighborSpanIndex);

                            break;
                        }
                    }
                }
            }
    }

    /**
     * 迁移文档 3.2：角色半径导致的可行走区域侵蚀。
     *
     * 以“缺少任一方向连接”的 Span 为边界源做多源 BFS，距离小于 walkableRadius 的 Span 不可行走。
     */
    private void erodeWalkableArea(CompactHeightfield compact, int walkableRadius) {
        if (walkableRadius <= 0)
            return;

        var distances = new int[compact.spanCount()];

        for (var index = 0; index < distances.length; index++)
            distances[index] = Integer.MAX_VALUE;

        var queue = new ArrayDeque<Integer>();

        for (var z = 0; z < compact.depth(); z++)
            for (var x = 0; x < compact.width(); x++) {
                var count = compact.columnCount(x, z);

                for (var index = 0; index < count; index++) {
                    var spanIndex = compact.spanIndex(x, z, index);
                    var span = compact.span(spanIndex);

                    if (!span.walkable())
                        continue;

                    var border = false;

                    for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++)
                        if (span.connection(direction) < 0) {
                            border = true;

                            break;
                        }

                    if (border) {
                        distances[spanIndex] = 0;

                        queue.add(spanIndex);
                    }
                }
            }

        while (!queue.isEmpty()) {
            var spanIndex = queue.poll();
            var distance = distances[spanIndex];
            var span = compact.span(spanIndex);

            for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                var neighborIndex = span.connection(direction);

                if (neighborIndex < 0 || distances[neighborIndex] <= distance + 1)
                    continue;

                distances[neighborIndex] = distance + 1;

                queue.add(neighborIndex);
            }
        }

        compact.allocateDistances();

        for (var z = 0; z < compact.depth(); z++)
            for (var x = 0; x < compact.width(); x++) {
                var count = compact.columnCount(x, z);

                for (var index = 0; index < count; index++) {
                    var spanIndex = compact.spanIndex(x, z, index);
                    var span = compact.span(spanIndex);
                    var distance = distances[spanIndex];

                    compact.setDistance(spanIndex, distance == Integer.MAX_VALUE ? 0 : distance);

                    if (!span.walkable())
                        continue;

                    if (distance < walkableRadius)
                        span.setArea(NavigationBuildConfig.NULL_AREA);
                }
            }
    }
}
