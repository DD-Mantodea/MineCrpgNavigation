package com.mantodea.minecrpg.navigation.query;

/**
 * A* 搜索节点。
 *
 * 迁移文档 4.3：Node / NodePool 的内部化，节点以多边形引用标识。
 */
public final class NavigationSearchNode {
    public static final int STATE_NONE = 0;
    public static final int STATE_OPEN = 1;
    public static final int STATE_CLOSED = 2;

    private final long polygonRef;
    private float cost;
    private float heuristic;
    private long parent;
    private int state;

    public NavigationSearchNode(long polygonRef) {
        this.polygonRef = polygonRef;
        this.parent = NavigationSearchPool.NO_PARENT;
        this.cost = Float.POSITIVE_INFINITY;
    }

    public long polygonRef() {
        return polygonRef;
    }

    public float cost() {
        return cost;
    }

    public float heuristic() {
        return heuristic;
    }

    public void setCost(float value) {
        cost = value;
    }

    public void setHeuristic(float value) {
        heuristic = value;
    }

    public long parent() {
        return parent;
    }

    public void setParent(long value) {
        parent = value;
    }

    public int state() {
        return state;
    }

    public void setState(int value) {
        state = value;
    }

    @Override
    public String toString() {
        return "NavigationSearchNode[ref=" + polygonRef + ", g=" + cost + ", h=" + heuristic + ", state=" + state + "]";
    }
}
