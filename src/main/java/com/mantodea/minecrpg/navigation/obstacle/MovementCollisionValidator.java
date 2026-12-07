package com.mantodea.minecrpg.navigation.obstacle;

import com.mantodea.minecrpg.navigation.query.NavigationPath;
import com.mantodea.minecrpg.navigation.query.NavigationPoint;

/**
 * 移动碰撞校验器。
 *
 * 迁移文档 8.4：移动时通过动态障碍查询和碰撞验证处理，静态 NavMesh 不因动态实体改变。
 */
public final class MovementCollisionValidator {
    private final ObstacleQuery query;

    public MovementCollisionValidator(DynamicObstacleRegistry registry) {
        this.query = new ObstacleQuery(registry);
    }

    public boolean isSegmentClear(float[] start, float[] end, float radius) {
        return !query.blocked(start, end, radius);
    }

    public boolean isPathClear(NavigationPath path, float radius) {
        if (path == null)
            throw new IllegalArgumentException("Navigation path cannot be null");

        var points = path.points();

        for (var index = 1; index < points.size(); index++) {
            NavigationPoint previous = points.get(index - 1);
            NavigationPoint current = points.get(index);

            if (!isSegmentClear(previous.toArray(), current.toArray(), radius))
                return false;
        }

        return true;
    }
}
