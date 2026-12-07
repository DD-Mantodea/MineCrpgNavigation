package com.mantodea.minecrpg.navigation.traversal;

import com.mantodea.minecrpg.navigation.runtime.NavigationAgent;

/**
 * 特殊通行定义。
 *
 * 迁移文档 8.3：定义负责连接、方向、能力条件、交互条件、消耗、轨迹、执行规则与失败处理。
 * Detour 风格的 Off-Mesh Connection 只作为搜索图连接，不能替代本接口。
 */
public interface TraversalDefinition {
    String id();

    default TraversalCondition condition() {
        return TraversalCondition.alwaysTrue();
    }

    boolean canTraverse(NavigationAgent agent, TraversalLink link);

    float traversalCost(NavigationAgent agent, TraversalLink link);

    TraversalTrajectory createTrajectory(NavigationAgent agent, TraversalLink link);
}
