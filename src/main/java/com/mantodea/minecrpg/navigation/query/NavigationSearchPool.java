package com.mantodea.minecrpg.navigation.query;

import java.util.HashMap;

/**
 * 查询节点池。
 *
 * 迁移文档 4.3：复用搜索节点，避免每次查询创建大量对象。
 */
public final class NavigationSearchPool {
    public static final long NO_PARENT = 0L;

    private final HashMap<Long, NavigationSearchNode> nodes = new HashMap<>();

    public NavigationSearchNode node(long polygonRef) {
        var node = nodes.get(polygonRef);

        if (node == null) {
            node = new NavigationSearchNode(polygonRef);

            nodes.put(polygonRef, node);
        }

        return node;
    }

    public NavigationSearchNode find(long polygonRef) {
        return nodes.get(polygonRef);
    }

    public void clear() {
        for (var node : nodes.values()) {
            node.setCost(Float.POSITIVE_INFINITY);
            node.setHeuristic(0.0f);
            node.setParent(NO_PARENT);
            node.setState(NavigationSearchNode.STATE_NONE);
        }
    }

    public int size() {
        return nodes.size();
    }
}
