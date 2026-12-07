package com.mantodea.minecrpg.navigation.runtime;

/**
 * 路径评估结果。
 *
 * 迁移文档 九：几何长度、寻路代价与行动点消耗是不同概念，该结果显式区分它们。
 */
public final class NavigationPathEvaluation {
    private final boolean accessible;
    private final float distance;
    private final float cost;
    private final float movementPoints;
    private final float remainingMovement;
    private final int reachablePointIndex;
    private final NavigationMovementMode mode;

    public NavigationPathEvaluation(
        boolean accessible,
        float distance,
        float cost,
        float movementPoints,
        float remainingMovement,
        int reachablePointIndex,
        NavigationMovementMode mode
    ) {
        this.accessible = accessible;
        this.distance = distance;
        this.cost = cost;
        this.movementPoints = movementPoints;
        this.remainingMovement = remainingMovement;
        this.reachablePointIndex = reachablePointIndex;
        this.mode = mode;
    }

    public boolean accessible() {
        return accessible;
    }

    public float distance() {
        return distance;
    }

    public float cost() {
        return cost;
    }

    public float movementPoints() {
        return movementPoints;
    }

    public float remainingMovement() {
        return remainingMovement;
    }

    /**
     * 在移动力限制下可达的最后一个路径点索引；-1 表示完全无法移动。
     */
    public int reachablePointIndex() {
        return reachablePointIndex;
    }

    public NavigationMovementMode mode() {
        return mode;
    }

    @Override
    public String toString() {
        return "NavigationPathEvaluation[accessible=" + accessible + ", distance=" + distance + ", points=" + movementPoints + "]";
    }
}
