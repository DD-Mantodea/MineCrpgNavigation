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
 */
public final class FunnelPathBuilder {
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
            points.add(end);

            return NavigationPathSegment.ground(points);
        }

        var apex = start;
        var left = start;
        var right = start;
        var apexIndex = 0;
        var leftIndex = 0;
        var rightIndex = 0;

        var portalIndex = 0;
        var guard = 0;

        while (portalIndex < portals.size()) {
            if (guard++ > portals.size() * 4 + 16)
                break;

            var portal = portals.get(portalIndex);

            var leftPoint = portal.left();
            var rightPoint = portal.right();

            // 收紧右边界
            if (area(apex, right, rightPoint) <= 0.0f) {
                if (apex.equals(right) || area(apex, left, rightPoint) > 0.0f) {
                    right = rightPoint;
                    rightIndex = portalIndex;
                } else {
                    points.add(left);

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
            if (area(apex, left, leftPoint) >= 0.0f) {
                if (apex.equals(left) || area(apex, right, leftPoint) < 0.0f) {
                    left = leftPoint;
                    leftIndex = portalIndex;
                } else {
                    points.add(right);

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

        if (points.isEmpty() || !points.get(points.size() - 1).equals(end))
            points.add(end);

        return NavigationPathSegment.ground(points);
    }

    /**
     * 2D 叉积（x, z 平面）。
     */
    private float area(NavigationPoint a, NavigationPoint b, NavigationPoint c) {
        return (b.x() - a.x()) * (c.z() - a.z()) - (c.x() - a.x()) * (b.z() - a.z());
    }
}
