package com.mantodea.minecrpg.navigation.query;

import com.mantodea.minecrpg.navigation.build.NavigationBuildConfig;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygon;

/**
 * 默认查询过滤器。
 *
 * 迁移文档 4.3：以区域类型代价为基础，可在其上加角色能力与地形代价判断。
 */
public final class DefaultNavigationQueryFilter implements NavigationQueryFilter {
    private final float[] areaCosts;

    public DefaultNavigationQueryFilter() {
        areaCosts = new float[8];

        areaCosts[NavigationBuildConfig.GROUND_AREA] = 1.0f;
    }

    public DefaultNavigationQueryFilter(float[] areaCosts) {
        if (areaCosts == null || areaCosts.length == 0)
            throw new IllegalArgumentException("Area costs cannot be empty");

        this.areaCosts = areaCosts.clone();
    }

    @Override
    public boolean canTraverse(NavigationPolygon polygon) {
        return polygon != null && polygon.areaType() != NavigationBuildConfig.NULL_AREA;
    }

    @Override
    public float getTraversalCost(
        NavigationPolygon previous,
        NavigationPolygon current,
        NavigationPolygon next,
        float[] previousPosition,
        float[] currentPosition,
        float[] nextPosition
    ) {
        var cost = 1.0f;

        if (current.areaType() >= 0 && current.areaType() < areaCosts.length) {
            cost = areaCosts[current.areaType()];

            if (cost <= 0.0f)
                cost = 1.0f;
        }

        if (previousPosition == null || currentPosition == null || nextPosition == null)
            return cost;

        var distance = distance(previousPosition, currentPosition) * 0.5f
            + distance(currentPosition, nextPosition) * 0.5f;

        return distance * cost;
    }

    private float distance(float[] left, float[] right) {
        var dx = left[0] - right[0];
        var dy = left[1] - right[1];
        var dz = left[2] - right[2];

        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
