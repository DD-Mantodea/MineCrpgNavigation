package com.mantodea.minecrpg.navigation.query;

/**
 * 路径段类型。
 *
 * 迁移文档 4.4 / 九：普通地面路径与特殊通行路径必须区分，
 * 遇到 TraversalLink 时把路径拆成多个普通地面段。
 */
public enum NavigationSegmentType {
    GROUND,
    TRAVERSAL
}
