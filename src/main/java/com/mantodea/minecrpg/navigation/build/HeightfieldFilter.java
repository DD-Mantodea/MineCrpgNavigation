package com.mantodea.minecrpg.navigation.build;

/**
 * Heightfield 过滤器。
 *
 * 迁移自 Recast4j 的 RecastFilter（低矮障碍、悬崖边缘、净空不足）。
 *
 * Based on Recast4j. Original copyright and license notices are preserved (see THIRD_PARTY_NOTICES).
 *
 * Modified for MineCrpg:
 * - 输入输出均为项目自己的 Heightfield / Span。
 * - 参数统一从 NavigationBuildConfig 读取。
 * - 不做全局静态状态，便于多线程并行构建不同 Tile。
 */
public final class HeightfieldFilter {
    /**
     * 低矮障碍处理：紧贴可行走面、高度差不超过 walkableClimb 的障碍表面视为可踏上去的表面。
     *
     * 迁移文档 3.2 第 1 条。
     */
    public void filterLowHangingObstacles(Heightfield heightfield, NavigationBuildConfig config) {
        validate(heightfield, config);

        var walkableClimb = config.walkableClimb();

        for (var z = 0; z < heightfield.depth(); z++)
            for (var x = 0; x < heightfield.width(); x++) {
                var cell = heightfield.cell(x, z);

                Span previous = null;

                for (var index = 0; index < cell.spanCount(); index++) {
                    var span = cell.span(index);

                    if (!span.walkable()
                        && previous != null
                        && previous.walkable()
                        && span.max() - previous.max() <= walkableClimb
                    )
                        span.setArea(previous.area());

                    previous = span;
                }
            }
    }

    /**
     * 悬崖边缘处理：某一方向上不存在可衔接的邻接表面时，该 Span 不可行走。
     *
     * 迁移文档 3.2 第 2 条。
     */
    public void filterLedges(Heightfield heightfield, NavigationBuildConfig config) {
        validate(heightfield, config);

        var walkableClimb = config.walkableClimb();

        for (var z = 0; z < heightfield.depth(); z++)
            for (var x = 0; x < heightfield.width(); x++) {
                var cell = heightfield.cell(x, z);

                for (var index = 0; index < cell.spanCount(); index++) {
                    var span = cell.span(index);

                    if (!span.walkable())
                        continue;

                    if (isLedge(heightfield, x, z, span, walkableClimb))
                        span.setArea(NavigationBuildConfig.NULL_AREA);
                }
            }
    }

    private boolean isLedge(Heightfield heightfield, int x, int z, Span span, int walkableClimb) {
        for (var direction = 0; direction < CompactSpan.DIRECTION_COUNT; direction++) {
            var neighborX = x + neighborOffsetX(direction);
            var neighborZ = z + neighborOffsetZ(direction);

            if (!heightfield.inBounds(neighborX, neighborZ)) {
                // 世界边界：抬高超过一级爬升的 Span 视为无法跨越的边缘。
                if (span.min() > walkableClimb)
                    return true;

                continue;
            }

            var neighborCell = heightfield.cell(neighborX, neighborZ);
            var reachable = false;

            for (var index = 0; index < neighborCell.spanCount(); index++) {
                var neighbor = neighborCell.span(index);

                if (neighbor.max() >= span.max() - walkableClimb) {
                    reachable = true;

                    break;
                }
            }

            if (!reachable)
                return true;
        }

        return false;
    }

    /**
     * 净空处理：头顶空间小于 walkableHeight 的 Span 不可行走。
     *
     * 迁移文档 3.2 第 3 条。
     */
    public void filterLowClearance(Heightfield heightfield, NavigationBuildConfig config) {
        validate(heightfield, config);

        var walkableHeight = config.walkableHeight();

        for (var z = 0; z < heightfield.depth(); z++)
            for (var x = 0; x < heightfield.width(); x++) {
                var cell = heightfield.cell(x, z);

                for (var index = 0; index < cell.spanCount(); index++) {
                    var span = cell.span(index);

                    if (!span.walkable())
                        continue;

                    var ceiling = Integer.MAX_VALUE;

                    for (var above = index + 1; above < cell.spanCount(); above++) {
                        var candidate = cell.span(above);

                        if (candidate.min() >= span.max()) {
                            ceiling = candidate.min();

                            break;
                        }
                    }

                    var clearance = ceiling == Integer.MAX_VALUE ? walkableHeight : ceiling - span.max();

                    if (clearance < walkableHeight)
                        span.setArea(NavigationBuildConfig.NULL_AREA);
                }
            }
    }

    public static int neighborOffsetX(int direction) {
        return switch (direction) {
            case 0 -> 1;
            case 2 -> -1;
            default -> 0;
        };
    }

    public static int neighborOffsetZ(int direction) {
        return switch (direction) {
            case 1 -> 1;
            case 3 -> -1;
            default -> 0;
        };
    }

    private void validate(Heightfield heightfield, NavigationBuildConfig config) {
        if (heightfield == null || config == null)
            throw new IllegalArgumentException("Heightfield filter input cannot be null");
    }
}
