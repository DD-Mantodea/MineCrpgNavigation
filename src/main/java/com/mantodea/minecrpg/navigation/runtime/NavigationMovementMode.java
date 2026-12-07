package com.mantodea.minecrpg.navigation.runtime;

/**
 * 导航移动模式。
 *
 * 迁移文档 九：同一条几何路径需要同时支持普通探索、回合制与战斗移动，
 * 行动点限制属于路径评估阶段，不进入静态 NavMesh 构建。
 */
public enum NavigationMovementMode {
    EXPLORATION,
    TURN_BASED,
    COMBAT
}
