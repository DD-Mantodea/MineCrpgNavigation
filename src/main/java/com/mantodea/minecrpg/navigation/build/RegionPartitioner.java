package com.mantodea.minecrpg.navigation.build;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * 区域划分器。
 *
 * 迁移自 Recast4j 的 RecastRegion（距离场、Watershed、Monotone、小区域合并）。
 *
 * Based on Recast4j. Original copyright and license notices are preserved (see THIRD_PARTY_NOTICES).
 *
 * Modified for MineCrpg:
 * - 输入输出均为项目自己的 CompactHeightfield。
 * - 初版只保留 Watershed 与 Monotone 两种划分（迁移文档 3.3），Layer 划分暂缓。
 * - 区域合并权重按邻接 Span 数计算，不引入 Recast 的上下文对象。
 */
public final class RegionPartitioner {
    /**
     * 迁移文档 3.3：Distance Field 构建。
     */
    public void buildDistanceField(CompactHeightfield heightfield) {
        if (heightfield == null)
            throw new IllegalArgumentException("Compact heightfield cannot be null");

        var spanCount = heightfield.spanCount();
        var distances = new int[spanCount];
        var queue = new ArrayDeque<Integer>();

        for (var index = 0; index < spanCount; index++) {
            var span = heightfield.span(index);

            if (!span.walkable()) {
                distances[index] = 0;

                continue;
            }

            distances[index] = Integer.MAX_VALUE;
        }

        for (var z = 0; z < heightfield.depth(); z++)
            for (var x = 0; x < heightfield.width(); x++) {
                var count = heightfield.columnCount(x, z);

                for (var index = 0; index < count; index++) {
                    var spanIndex = heightfield.spanIndex(x, z, index);
                    var span = heightfield.span(spanIndex);

                    if (!span.walkable())
                        continue;

                    var border = false;

                    for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                        var neighborIndex = span.connection(direction);

                        if (neighborIndex < 0 || !heightfield.span(neighborIndex).walkable()) {
                            border = true;

                            break;
                        }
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
            var span = heightfield.span(spanIndex);

            for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                var neighborIndex = span.connection(direction);

                if (neighborIndex < 0 || distances[neighborIndex] <= distance + 1)
                    continue;

                distances[neighborIndex] = distance + 1;

                queue.add(neighborIndex);
            }
        }

        var maxDistance = 0;

        for (var index = 0; index < spanCount; index++) {
            if (distances[index] == Integer.MAX_VALUE)
                distances[index] = 0;

            maxDistance = Math.max(maxDistance, distances[index]);
        }

        if (!heightfield.hasDistances())
            heightfield.allocateDistances();

        for (var index = 0; index < spanCount; index++)
            heightfield.setDistance(index, distances[index]);

        heightfield.setMaxDistance(maxDistance);
    }

    /**
     * 迁移文档 3.3：区域划分。
     */
    public void partition(CompactHeightfield heightfield, NavigationBuildConfig config) {
        if (heightfield == null || config == null)
            throw new IllegalArgumentException("Region partition input cannot be null");

        for (var index = 0; index < heightfield.spanCount(); index++)
            heightfield.span(index).setRegion(0);

        if (!heightfield.hasDistances() || heightfield.maxDistance() == 0)
            buildDistanceField(heightfield);

        switch (config.partitionType()) {
            case WATERSHED -> buildWatershedRegions(heightfield);
            case MONOTONE -> buildMonotoneRegions(heightfield);
        }

        mergeAndFilterRegions(heightfield, config.minRegionArea(), config.mergeRegionArea());
    }

    /**
     * 迁移文档 3.3：Watershed 区域划分。
     */
    private void buildWatershedRegions(CompactHeightfield heightfield) {
        var spanCount = heightfield.spanCount();
        var order = new ArrayList<Integer>();

        for (var index = 0; index < spanCount; index++)
            if (heightfield.span(index).walkable())
                order.add(index);

        // 距离从大到小扩展：内部分水岭优先成为种子。
        order.sort((left, right) -> Integer.compare(heightfield.distance(right), heightfield.distance(left)));

        var regionId = 0;
        var queue = new ArrayDeque<Integer>();

        for (var seed : order) {
            var seedSpan = heightfield.span(seed);

            if (seedSpan.region() != 0)
                continue;

            regionId++;

            seedSpan.setRegion(regionId);

            queue.add(seed);

            while (!queue.isEmpty()) {
                var spanIndex = queue.poll();
                var span = heightfield.span(spanIndex);
                var spanDistance = heightfield.distance(spanIndex);

                for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                    var neighborIndex = span.connection(direction);

                    if (neighborIndex < 0)
                        continue;

                    var neighbor = heightfield.span(neighborIndex);

                    if (!neighbor.walkable() || neighbor.region() != 0)
                        continue;

                    if (heightfield.distance(neighborIndex) > spanDistance)
                        continue;

                    neighbor.setRegion(regionId);

                    queue.add(neighborIndex);
                }
            }
        }
    }

    /**
     * 迁移文档 3.3：Monotone 区域划分。
     */
    private void buildMonotoneRegions(CompactHeightfield heightfield) {
        var regionId = 0;

        // 第一轮：邻域无人认领的 Span 成为新区域。
        for (var z = 0; z < heightfield.depth(); z++)
            for (var x = 0; x < heightfield.width(); x++) {
                var count = heightfield.columnCount(x, z);

                for (var index = 0; index < count; index++) {
                    var spanIndex = heightfield.spanIndex(x, z, index);
                    var span = heightfield.span(spanIndex);

                    if (!span.walkable() || span.region() != 0)
                        continue;

                    var claimed = false;

                    for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                        var neighborIndex = span.connection(direction);

                        if (neighborIndex >= 0 && heightfield.span(neighborIndex).region() != 0) {
                            claimed = true;

                            break;
                        }
                    }

                    if (!claimed) {
                        regionId++;

                        span.setRegion(regionId);
                    }
                }
            }

        // 第二轮：反复扩散，直到没有未分配 Span。
        var assigned = true;

        while (assigned) {
            assigned = false;

            for (var z = 0; z < heightfield.depth(); z++)
                for (var x = 0; x < heightfield.width(); x++) {
                    var count = heightfield.columnCount(x, z);

                    for (var index = 0; index < count; index++) {
                        var spanIndex = heightfield.spanIndex(x, z, index);
                        var span = heightfield.span(spanIndex);

                        if (!span.walkable() || span.region() != 0)
                            continue;

                        for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                            var neighborIndex = span.connection(direction);

                            if (neighborIndex < 0)
                                continue;

                            var neighbor = heightfield.span(neighborIndex);

                            if (neighbor.region() == 0)
                                continue;

                            span.setRegion(neighbor.region());

                            assigned = true;

                            break;
                        }
                    }
                }
        }
    }

    /**
     * 迁移文档 3.3：区域合并与小区域清理。
     */
    public void mergeAndFilterRegions(CompactHeightfield heightfield, int minRegionArea, int mergeRegionArea) {
        if (heightfield == null)
            throw new IllegalArgumentException("Compact heightfield cannot be null");

        if (mergeRegionArea > 0)
            mergeSmallRegions(heightfield, mergeRegionArea);

        if (minRegionArea > 0)
            removeSmallRegions(heightfield, minRegionArea);
    }

    private void mergeSmallRegions(CompactHeightfield heightfield, int mergeRegionArea) {
        var guard = 0;

        while (guard++ < 4096) {
            var maxRegion = 0;

            for (var index = 0; index < heightfield.spanCount(); index++)
                maxRegion = Math.max(maxRegion, heightfield.span(index).region());

            if (maxRegion == 0)
                return;

            var sizes = new int[maxRegion + 1];

            for (var index = 0; index < heightfield.spanCount(); index++) {
                var span = heightfield.span(index);

                if (span.walkable() && span.region() > 0)
                    sizes[span.region()]++;
            }

            var smallest = -1;

            for (var region = 1; region <= maxRegion; region++)
                if (sizes[region] > 0 && sizes[region] < mergeRegionArea && (smallest < 0 || sizes[region] < sizes[smallest]))
                    smallest = region;

            if (smallest < 0)
                return;

            var borders = new HashMap<Integer, Integer>();

            for (var index = 0; index < heightfield.spanCount(); index++) {
                var span = heightfield.span(index);

                if (!span.walkable() || span.region() != smallest)
                    continue;

                for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                    var neighborIndex = span.connection(direction);

                    if (neighborIndex < 0)
                        continue;

                    var neighbor = heightfield.span(neighborIndex);

                    if (!neighbor.walkable() || neighbor.region() == 0 || neighbor.region() == smallest)
                        continue;

                    borders.merge(neighbor.region(), 1, Integer::sum);
                }
            }

            if (borders.isEmpty())
                return;

            var target = -1;
            var bestBorder = -1;

            for (var entry : borders.entrySet()) {
                var border = entry.getValue();
                var region = entry.getKey();

                if (border > bestBorder || (border == bestBorder && target >= 0 && sizes[region] < sizes[target])) {
                    bestBorder = border;
                    target = region;
                }
            }

            for (var index = 0; index < heightfield.spanCount(); index++) {
                var span = heightfield.span(index);

                if (span.region() == smallest)
                    span.setRegion(target);
            }
        }
    }

    private void removeSmallRegions(CompactHeightfield heightfield, int minRegionArea) {
        var maxRegion = 0;

        for (var index = 0; index < heightfield.spanCount(); index++)
            maxRegion = Math.max(maxRegion, heightfield.span(index).region());

        if (maxRegion == 0)
            return;

        var sizes = new int[maxRegion + 1];

        for (var index = 0; index < heightfield.spanCount(); index++) {
            var span = heightfield.span(index);

            if (span.walkable() && span.region() > 0)
                sizes[span.region()]++;
        }

        for (var index = 0; index < heightfield.spanCount(); index++) {
            var span = heightfield.span(index);

            if (!span.walkable() || span.region() == 0)
                continue;

            if (sizes[span.region()] < minRegionArea) {
                span.setArea(NavigationBuildConfig.NULL_AREA);
                span.setRegion(0);
            }
        }
    }

    /**
     * 区域数量统计，供调试与测试使用。
     */
    public int countRegions(CompactHeightfield heightfield) {
        var maxRegion = 0;

        for (var index = 0; index < heightfield.spanCount(); index++)
            maxRegion = Math.max(maxRegion, heightfield.span(index).region());

        return maxRegion;
    }

    /**
     * 统计“同一 Region 内部存在多个连通分量”的 Region 数量（整改 N-09）。
     *
     * 每个 Region 必须由 4 连通的可行走 Span 组成；出现多个分量说明区域合并破坏了连通性。
     */
    public int countDisconnectedRegions(CompactHeightfield heightfield) {
        var maxRegion = countRegions(heightfield);

        if (maxRegion == 0)
            return 0;

        var visited = new boolean[heightfield.spanCount()];
        var components = new int[maxRegion + 1];
        var stack = new ArrayDeque<Integer>();

        for (var start = 0; start < heightfield.spanCount(); start++) {
            var span = heightfield.span(start);

            if (visited[start] || !span.walkable() || span.region() <= 0)
                continue;

            var region = span.region();

            components[region]++;

            stack.push(start);
            visited[start] = true;

            while (!stack.isEmpty()) {
                var current = stack.pop();
                var currentSpan = heightfield.span(current);

                for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
                    var neighbor = currentSpan.connection(direction);

                    if (neighbor < 0 || visited[neighbor])
                        continue;

                    var neighborSpan = heightfield.span(neighbor);

                    if (!neighborSpan.walkable() || neighborSpan.region() != region)
                        continue;

                    visited[neighbor] = true;
                    stack.push(neighbor);
                }
            }
        }

        var disconnected = 0;

        for (var region = 1; region <= maxRegion; region++)
            if (components[region] > 1)
                disconnected++;

        return disconnected;
    }

    /**
     * 统计未分配 Region 的可行走 Span 数量（整改 N-09）。
     */
    public int countUnassignedWalkable(CompactHeightfield heightfield) {
        var unassigned = 0;

        for (var index = 0; index < heightfield.spanCount(); index++) {
            var span = heightfield.span(index);

            if (span.walkable() && span.region() <= 0)
                unassigned++;
        }

        return unassigned;
    }

    /**
     * 区域编号签名，用于验证划分结果的可重复性。
     */
    public String regionSignature(CompactHeightfield heightfield) {
        var builder = new StringBuilder();

        for (var index = 0; index < heightfield.spanCount(); index++) {
            var span = heightfield.span(index);

            if (span.walkable())
                builder.append(span.region()).append(',');

            builder.append(';');
        }

        return builder.toString();
    }
}
