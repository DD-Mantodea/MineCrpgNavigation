package com.mantodea.minecrpg.navigation.world;

import com.mantodea.minecrpg.navigation.geometry.GeometrySnapshot;
import com.mantodea.minecrpg.navigation.geometry.NavigationBounds;

/**
 * 世界几何输入。
 *
 * 迁移文档 3.1 / 10.1：InputGeomProvider 的重新设计。
 * 实现位于 Minecraft 适配层，算法层只接收不可变快照。
 */
public interface WorldGeometryProvider {
    GeometrySnapshot capture(NavigationBounds bounds);
}
