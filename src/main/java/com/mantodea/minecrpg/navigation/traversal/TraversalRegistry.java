package com.mantodea.minecrpg.navigation.traversal;

import java.util.ArrayList;
import java.util.HashMap;

import com.mantodea.minecrpg.navigation.query.NavigationPoint;
import com.mantodea.minecrpg.navigation.runtime.NavigationAgent;

/**
 * 特殊通行注册表。
 *
 * 迁移文档 6.3 / 8.3：TraversalLink 通过稳定 ID 与定义关联，序列化后由注册表恢复。
 */
public final class TraversalRegistry {
    private final HashMap<String, TraversalDefinition> definitions = new HashMap<>();

    private final HashMap<Long, TraversalLink> links = new HashMap<>();

    public void registerDefinition(TraversalDefinition definition) {
        if (definition == null || definition.id() == null || definition.id().isBlank())
            throw new IllegalArgumentException("Traversal definition cannot be null or have a blank id");

        definitions.put(definition.id(), definition);
    }

    public TraversalDefinition definition(String id) {
        return id == null ? null : definitions.get(id);
    }

    public void addLink(TraversalLink link) {
        if (link == null)
            throw new IllegalArgumentException("Traversal link cannot be null");

        links.put(link.id(), link);
    }

    public TraversalLink link(long id) {
        return links.get(id);
    }

    public TraversalLink removeLink(long id) {
        return links.remove(id);
    }

    public ArrayList<TraversalLink> links() {
        return new ArrayList<>(links.values());
    }

    public void clearLinks() {
        links.clear();
    }

    public int linkCount() {
        return links.size();
    }

    public boolean canTraverse(NavigationAgent agent, TraversalLink link) {
        if (agent == null || link == null)
            return false;

        var definition = definition(link.definitionId());

        if (definition == null)
            return false;

        return definition.condition().test(agent, link) && definition.canTraverse(agent, link);
    }

    public float cost(NavigationAgent agent, TraversalLink link) {
        var definition = definition(link.definitionId());

        if (definition == null)
            return Float.POSITIVE_INFINITY;

        return definition.traversalCost(agent, link);
    }

    public TraversalTrajectory trajectory(NavigationAgent agent, TraversalLink link) {
        var definition = definition(link.definitionId());

        if (definition == null)
            return null;

        return definition.createTrajectory(agent, link);
    }

    /**
     * 查找与给定方向匹配的连接，用于把多边形走廊中的端口配对为特殊通行段。
     */
    public TraversalLink findMatching(NavigationPoint from, NavigationPoint to, float tolerance) {
        if (from == null || to == null)
            return null;

        for (var link : links.values())
            if (link.matchesDirection(from, to, tolerance))
                return link;

        return null;
    }

    @Override
    public String toString() {
        return "TraversalRegistry[definitions=" + definitions.size() + ", links=" + links.size() + "]";
    }
}
