package com.mantodea.minecrpg.navigation.traversal;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.geometry.NavigationBounds;
import com.mantodea.minecrpg.navigation.runtime.NavigationAgentProfile;

/**
 * 特殊通行提供者。
 *
 * 迁移文档 7.5 / 8.3：门、梯子、跳跃点等由高级系统注册，通用几何扫描器不硬编码任何对象类型。
 */
public interface TraversalProvider {
    ArrayList<TraversalLink> findLinks(NavigationBounds bounds, NavigationAgentProfile profile);
}
