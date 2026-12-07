package com.mantodea.minecrpg.navigation.query;

import java.util.ArrayList;

/**
 * Funnel 路径构建器。
 *
 * 迁移自 Recast4j Detour 的 findStraightPath 拉绳算法（Simple Stupid Funnel）。
 *
 * Based on Recast4j. Original copyright and license notices are preserved (see THIRD_PARTY_NOTICES).
 *
 * Modified for MineCrpg:
 * - 输出 NavigationPathSegment，普通地面路径与特殊通行路径分离（迁移文档 4.4）。
 * - 只处理连续地面区域的 Portal，不介入 Traversal。
 * - 终点作为退化 Portal（Left = Right = End）参与漏斗收紧，保证路径不会绕过最后一处通道约束（整改 N-01）。
 */
public final class FunnelPathBuilder {
    /** 与查询/几何阶段保持一致的 2D 容差。 */
    private static final float GEOMETRY_EPSILON = 1.0E-4f;

    private static final float AREA_EPSILON = 1.0E-6f;

    private static final float COLLINEAR_EPSILON = 1.0E-4f;

    /**
     * 迁移文档 4.4：根据端口序列生成拐点。
     */
    public NavigationPathSegment build(
        NavigationPoint start,
        NavigationPoint end,
        ArrayList<NavigationPortal> portals
    ) {
        if (start == null || end == null || portals == null)
            throw new IllegalArgumentException("Funnel input cannot be null");

        var points = new ArrayList<NavigationPoint>();

        points.add(start);

        if (portals.isEmpty()) {
            if (!start.equals(end))
                points.add(end);

            return NavigationPathSegment.ground(points);
        }

        // 终点必须作为最后一个退化 Portal 参与收紧，而不是在循环之后直接追加。
        var funnelPortals = new ArrayList<NavigationPortal>(portals.size() + 1);

        funnelPortals.addAll(portals);
        funnelPortals.add(new NavigationPortal(end, end));

        var apex = start;
        var left = start;
        var right = start;
        var apexIndex = 0;
        var leftIndex = 0;
        var rightIndex = 0;

        var portalIndex = 0;
        var guard = 0;

        while (portalIndex < funnelPortals.size()) {
            if (guard++ > funnelPortals.size() * 8 + 32)
                break;

            var portal = funnelPortals.get(portalIndex);

            var leftPoint = portal.left();
            var rightPoint = portal.right();

            // 收紧右边界
            if (area(apex, right, rightPoint) <= AREA_EPSILON) {
                if (apex.equals(right) || area(apex, left, rightPoint) > AREA_EPSILON) {
                    right = rightPoint;
                    rightIndex = portalIndex;
                } else {
                    appendPoint(points, left);

                    apex = left;
                    apexIndex = leftIndex;
                    left = apex;
                    right = apex;
                    leftIndex = apexIndex;
                    rightIndex = apexIndex;
                    portalIndex = apexIndex + 1;

                    continue;
                }
            }

            // 收紧左边界
            if (area(apex, left, leftPoint) >= -AREA_EPSILON) {
                if (apex.equals(left) || area(apex, right, leftPoint) < -AREA_EPSILON) {
                    left = leftPoint;
                    leftIndex = portalIndex;
                } else {
                    appendPoint(points, right);

                    apex = right;
                    apexIndex = rightIndex;
                    left = apex;
                    right = apex;
                    leftIndex = apexIndex;
                    rightIndex = apexIndex;
                    portalIndex = apexIndex + 1;

                    continue;
                }
            }

            portalIndex++;
        }

        // 数值退化时的兜底：漏斗已处理终点 Portal，这里只补齐被容差吞掉的终点。
        if (!points.isEmpty() && points.get(points.size() - 1).distance(end) > GEOMETRY_EPSILON)
            appendPoint(points, end);

        simplifyCollinear(points);

        return NavigationPathSegment.ground(points);
    }

    /**
     * 去掉落在前后两点连线上的中间拐点（例如零长度 Portal 正好位于直线上）。
     */
    private void simplifyCollinear(ArrayList<NavigationPoint> points) {
        if (points.size() < 3)
            return;

        var simplified = new ArrayList<NavigationPoint>(points.size());

        simplified.add(points.get(0));

        for (var index = 1; index < points.size() - 1; index++) {
            var previous = simplified.get(simplified.size() - 1);
            var current = points.get(index);
            var next = points.get(index + 1);

            if (Math.abs(area(previous, current, next)) <= COLLINEAR_EPSILON
                && isBetween(previous, current, next)
            )
                continue;

            simplified.add(current);
        }

        simplified.add(points.get(points.size() - 1));

        points.clear();
        points.addAll(simplified);
    }

    /**
     * 判断 current 是否落在 previous 与 next 之间（用于共线点判定）。
     */
    private boolean isBetween(NavigationPoint previous, NavigationPoint current, NavigationPoint next) {
        var dot = (current.x() - previous.x()) * (next.x() - current.x())
            + (current.z() - previous.z()) * (next.z() - current.z());

        return dot > 0.0f;
    }

    /**
     * 追加拐点，跳过与前一个点重合的退化拐点。
     */
    private void appendPoint(ArrayList<NavigationPoint> points, NavigationPoint point) {
        if (points.isEmpty()) {
            points.add(point);

            return;
        }

        if (points.get(points.size() - 1).distance(point) <= GEOMETRY_EPSILON)
            return;

        points.add(point);
    }

    /**
     * 2D 叉积（x, z 平面）。
     */
    private float area(NavigationPoint a, NavigationPoint b, NavigationPoint c) {
        return (b.x() - a.x()) * (c.z() - a.z()) - (c.x() - a.x()) * (b.z() - a.z());
    }
}
