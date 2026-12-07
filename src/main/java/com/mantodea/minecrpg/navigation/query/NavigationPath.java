package com.mantodea.minecrpg.navigation.query;

import java.util.ArrayList;

/**
 * 导航路径。
 *
 * 迁移文档 4.4 / 九：路径由若干普通地面段与特殊通行段组成；
 * 几何长度、寻路代价与行动点消耗是三个不同概念，这里只保存长度与代价，行动点由 NavigationPathEvaluator 计算。
 */
public final class NavigationPath {
    private final ArrayList<NavigationPathSegment> segments;
    private final float totalCost;
    private final float totalDistance;
    private final NavigationQueryStatus status;
    private final long version;

    public NavigationPath(
        ArrayList<NavigationPathSegment> segments,
        NavigationQueryStatus status,
        long version
    ) {
        this(segments, sumCost(segments), status, version);
    }

    public NavigationPath(
        ArrayList<NavigationPathSegment> segments,
        float totalCost,
        NavigationQueryStatus status,
        long version
    ) {
        if (segments == null || status == null)
            throw new IllegalArgumentException("Navigation path input cannot be null");

        var copy = new ArrayList<NavigationPathSegment>(segments.size());

        for (var segment : segments) {
            if (segment == null)
                throw new IllegalArgumentException("Navigation path cannot contain null segments");

            copy.add(segment);
        }

        this.segments = copy;
        this.totalCost = totalCost;
        this.totalDistance = sumDistance(copy);
        this.status = status;
        this.version = version;
    }

    public static NavigationPath failure(long version) {
        return new NavigationPath(new ArrayList<>(), 0.0f, NavigationQueryStatus.FAILURE, version);
    }

    public static NavigationPath empty(NavigationQueryStatus status, long version) {
        return new NavigationPath(new ArrayList<>(), 0.0f, status, version);
    }

    private static float sumCost(ArrayList<NavigationPathSegment> segments) {
        var cost = 0.0f;

        for (var segment : segments)
            cost += segment.cost();

        return cost;
    }

    private static float sumDistance(ArrayList<NavigationPathSegment> segments) {
        var distance = 0.0f;

        for (var segment : segments)
            distance += segment.distance();

        return distance;
    }

    public ArrayList<NavigationPathSegment> segments() {
        return new ArrayList<>(segments);
    }

    public ArrayList<NavigationPoint> points() {
        var points = new ArrayList<NavigationPoint>();

        for (var segment : segments)
            for (var point : segment.points())
                if (points.isEmpty() || !points.get(points.size() - 1).equals(point))
                    points.add(point);

        return points;
    }

    public float totalCost() {
        return totalCost;
    }

    public float totalDistance() {
        return totalDistance;
    }

    public NavigationQueryStatus status() {
        return status;
    }

    public long version() {
        return version;
    }

    public boolean isEmpty() {
        return segments.isEmpty();
    }

    public boolean reachesGoal() {
        return status == NavigationQueryStatus.SUCCESS;
    }

    public NavigationPoint start() {
        return segments.isEmpty() ? null : segments.get(0).start();
    }

    public NavigationPoint end() {
        return segments.isEmpty() ? null : segments.get(segments.size() - 1).end();
    }

    @Override
    public String toString() {
        return "NavigationPath[" + status + ", segments=" + segments.size() + ", distance=" + totalDistance + ", cost=" + totalCost + "]";
    }
}
