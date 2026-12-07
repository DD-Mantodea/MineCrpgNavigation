package com.mantodea.minecrpg.navigation.traversal;

import com.mantodea.minecrpg.navigation.query.NavigationPoint;

/**
 * 特殊通行连接。
 *
 * 迁移文档 6.4 / 8.3：连接两个导航位置，具体条件、代价与轨迹由 TraversalDefinition 决定。
 */
public final class TraversalLink {
    private final long id;
    private final NavigationPoint start;
    private final NavigationPoint end;
    private final String definitionId;

    public TraversalLink(long id, NavigationPoint start, NavigationPoint end, String definitionId) {
        if (start == null || end == null)
            throw new IllegalArgumentException("Traversal link endpoints cannot be null");

        if (definitionId == null || definitionId.isBlank())
            throw new IllegalArgumentException("Traversal definition id cannot be blank");

        if (id <= 0)
            throw new IllegalArgumentException("Traversal link id must be positive");

        this.id = id;
        this.start = start;
        this.end = end;
        this.definitionId = definitionId;
    }

    public long id() {
        return id;
    }

    public NavigationPoint start() {
        return start;
    }

    public NavigationPoint end() {
        return end;
    }

    public String definitionId() {
        return definitionId;
    }

    public float length() {
        return start.distance(end);
    }

    /**
     * 判断给定方向是否与该连接一致（用于路径中从 start 走向 end）。
     */
    public boolean matchesDirection(NavigationPoint from, NavigationPoint to, float tolerance) {
        return from.distance(start) <= tolerance && to.distance(end) <= tolerance;
    }

    @Override
    public String toString() {
        return "TraversalLink[" + id + ", " + definitionId + ", " + start + " -> " + end + "]";
    }
}
