package com.mantodea.minecrpg.navigation.obstacle;

import java.util.ArrayList;
import java.util.HashMap;

import com.mantodea.minecrpg.navigation.geometry.GeometryBounds;

/**
 * 动态障碍物注册表。
 *
 * 迁移文档 8.4：动态实体不修改静态 NavMesh，只在移动校验阶段参与查询。
 */
public final class DynamicObstacleRegistry {
    private final HashMap<Integer, DynamicObstacle> obstacles = new HashMap<>();

    public void add(DynamicObstacle obstacle) {
        if (obstacle == null)
            throw new IllegalArgumentException("Dynamic obstacle cannot be null");

        obstacles.put(obstacle.id(), obstacle);
    }

    public DynamicObstacle remove(int id) {
        return obstacles.remove(id);
    }

    public DynamicObstacle get(int id) {
        return obstacles.get(id);
    }

    public ArrayList<DynamicObstacle> all() {
        return new ArrayList<>(obstacles.values());
    }

    public ArrayList<DynamicObstacle> overlapping(GeometryBounds bounds) {
        var result = new ArrayList<DynamicObstacle>();

        if (bounds == null)
            throw new IllegalArgumentException("Query bounds cannot be null");

        for (var obstacle : obstacles.values())
            if (obstacle.active() && obstacle.bounds().overlaps(bounds))
                result.add(obstacle);

        return result;
    }

    public int size() {
        return obstacles.size();
    }

    public void clear() {
        obstacles.clear();
    }
}
