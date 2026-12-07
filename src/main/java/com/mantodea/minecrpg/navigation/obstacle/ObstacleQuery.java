package com.mantodea.minecrpg.navigation.obstacle;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.geometry.GeometryBounds;

/**
 * 障碍物查询。
 *
 * 迁移文档 8.4：移动路径上的动态障碍检测，不修改静态几何快照。
 */
public final class ObstacleQuery {
    private final DynamicObstacleRegistry registry;

    public ObstacleQuery(DynamicObstacleRegistry registry) {
        if (registry == null)
            throw new IllegalArgumentException("Obstacle registry cannot be null");

        this.registry = registry;
    }

    public ArrayList<DynamicObstacle> along(float[] start, float[] end, float radius) {
        if (start == null || end == null || start.length < 3 || end.length < 3)
            throw new IllegalArgumentException("Obstacle query input cannot be null");

        var minX = Math.min(start[0], end[0]) - radius;
        var minY = Math.min(start[1], end[1]) - radius;
        var minZ = Math.min(start[2], end[2]) - radius;
        var maxX = Math.max(start[0], end[0]) + radius;
        var maxY = Math.max(start[1], end[1]) + radius;
        var maxZ = Math.max(start[2], end[2]) + radius;

        var cull = new GeometryBounds(minX, minY, minZ, maxX, maxY, maxZ);
        var result = new ArrayList<DynamicObstacle>();

        for (var obstacle : registry.overlapping(cull))
            if (intersects(obstacle.bounds(), start, end, radius))
                result.add(obstacle);

        return result;
    }

    public boolean blocked(float[] start, float[] end, float radius) {
        for (var obstacle : along(start, end, radius))
            if (obstacle.blocking())
                return true;

        return false;
    }

    private boolean intersects(GeometryBounds bounds, float[] start, float[] end, float radius) {
        var minX = bounds.minX() - radius;
        var minY = bounds.minY() - radius;
        var minZ = bounds.minZ() - radius;
        var maxX = bounds.maxX() + radius;
        var maxY = bounds.maxY() + radius;
        var maxZ = bounds.maxZ() + radius;

        var directionX = end[0] - start[0];
        var directionY = end[1] - start[1];
        var directionZ = end[2] - start[2];

        var enter = 0.0f;
        var exit = 1.0f;

        var slab = slab(start[0], directionX, minX, maxX, enter, exit);

        if (slab == null)
            return false;

        enter = slab[0];
        exit = slab[1];

        slab = slab(start[1], directionY, minY, maxY, enter, exit);

        if (slab == null)
            return false;

        enter = slab[0];
        exit = slab[1];

        slab = slab(start[2], directionZ, minZ, maxZ, enter, exit);

        return slab != null;
    }

    private float[] slab(float origin, float direction, float minimum, float maximum, float enter, float exit) {
        if (Math.abs(direction) <= 1.0E-6f)
            return origin >= minimum && origin <= maximum ? new float[] {enter, exit} : null;

        var first = (minimum - origin) / direction;
        var second = (maximum - origin) / direction;

        if (first > second) {
            var temporary = first;

            first = second;
            second = temporary;
        }

        var newEnter = Math.max(enter, first);
        var newExit = Math.min(exit, second);

        return newEnter <= newExit ? new float[] {newEnter, newExit} : null;
    }
}
