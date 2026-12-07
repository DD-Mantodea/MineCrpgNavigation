package com.mantodea.minecrpg.navigation.query;

import java.util.ArrayList;

/**
 * 单段导航路径。
 *
 * 迁移文档 4.4 / 九：普通地面段由 Funnel 生成，特殊通行段由 TraversalTrajectory 生成，
 * 二者通过 Segment Type 与 traversalId 区分。
 */
public final class NavigationPathSegment {
    private final ArrayList<NavigationPoint> points;
    private final NavigationSegmentType type;
    private final long traversalId;
    private final float distance;
    private final float cost;

    public NavigationPathSegment(
        ArrayList<NavigationPoint> points,
        NavigationSegmentType type,
        long traversalId,
        float cost
    ) {
        if (points == null || points.isEmpty())
            throw new IllegalArgumentException("Path segment requires at least one point");

        if (type == null)
            throw new IllegalArgumentException("Path segment type cannot be null");

        var copy = new ArrayList<NavigationPoint>(points.size());

        for (var point : points) {
            if (point == null)
                throw new IllegalArgumentException("Path segment cannot contain null points");

            copy.add(point);
        }

        this.points = copy;
        this.type = type;
        this.traversalId = traversalId;
        this.distance = measureDistance(copy);
        this.cost = cost;
    }

    public static NavigationPathSegment ground(ArrayList<NavigationPoint> points) {
        return new NavigationPathSegment(points, NavigationSegmentType.GROUND, 0L, measureDistance(points));
    }

    private static float measureDistance(ArrayList<NavigationPoint> points) {
        var distance = 0.0f;

        for (var index = 1; index < points.size(); index++)
            distance += points.get(index - 1).distance(points.get(index));

        return distance;
    }

    public ArrayList<NavigationPoint> points() {
        return new ArrayList<>(points);
    }

    public NavigationSegmentType type() {
        return type;
    }

    public long traversalId() {
        return traversalId;
    }

    public float distance() {
        return distance;
    }

    public float cost() {
        return cost;
    }

    public NavigationPoint start() {
        return points.get(0);
    }

    public NavigationPoint end() {
        return points.get(points.size() - 1);
    }

    @Override
    public String toString() {
        return "NavigationPathSegment[" + type + ", points=" + points.size() + ", distance=" + distance + "]";
    }
}
