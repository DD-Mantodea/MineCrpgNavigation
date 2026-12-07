package com.mantodea.minecrpg.navigation.query;

import com.mantodea.minecrpg.navigation.mesh.NavigationPolygon;

/**
 * 查询过滤器。
 *
 * 迁移文档 4.3：QueryFilter 的重新设计。
 * 实现方可按角色能力、地形代价、危险程度、移动模式、行动点与特殊通行条件进行裁剪。
 */
public interface NavigationQueryFilter {
    /**
     * 是否允许进入该多边形。
     */
    boolean canTraverse(NavigationPolygon polygon);

    /**
     * 计算经过 current 的代价。
     *
     * @param previous        上一多边形，起点时为 null
     * @param current         当前多边形
     * @param next            下一多边形
     * @param previousPosition 上一位置
     * @param currentPosition  当前位置
     * @param nextPosition     下一位置
     */
    float getTraversalCost(
        NavigationPolygon previous,
        NavigationPolygon current,
        NavigationPolygon next,
        float[] previousPosition,
        float[] currentPosition,
        float[] nextPosition
    );
}
