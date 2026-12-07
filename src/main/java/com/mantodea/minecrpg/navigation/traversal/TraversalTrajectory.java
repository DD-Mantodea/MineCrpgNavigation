package com.mantodea.minecrpg.navigation.traversal;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.query.NavigationPoint;

/**
 * 特殊通行轨迹。
 *
 * 迁移文档 8.3：轨迹负责执行规则与表现，移动执行器只负责按轨迹推进。
 */
public final class TraversalTrajectory {
    private final ArrayList<NavigationPoint> points;
    private final float durationSeconds;

    public TraversalTrajectory(ArrayList<NavigationPoint> points, float durationSeconds) {
        if (points == null || points.size() < 2)
            throw new IllegalArgumentException("Traversal trajectory requires at least two points");

        if (!Float.isFinite(durationSeconds) || durationSeconds <= 0.0f)
            throw new IllegalArgumentException("Traversal trajectory duration must be finite and positive");

        var copy = new ArrayList<NavigationPoint>(points.size());

        for (var point : points) {
            if (point == null)
                throw new IllegalArgumentException("Traversal trajectory cannot contain null points");

            copy.add(point);
        }

        this.points = copy;
        this.durationSeconds = durationSeconds;
    }

    public ArrayList<NavigationPoint> points() {
        return new ArrayList<>(points);
    }

    public float durationSeconds() {
        return durationSeconds;
    }

    /**
     * 按进度采样轨迹上的位置，t 会被限制在 [0, 1]。
     */
    public NavigationPoint sample(float t) {
        var progress = Math.max(0.0f, Math.min(1.0f, t));

        if (progress <= 0.0f)
            return points.get(0);

        if (progress >= 1.0f)
            return points.get(points.size() - 1);

        var lengths = new float[points.size() - 1];
        var total = 0.0f;

        for (var index = 0; index < lengths.length; index++) {
            lengths[index] = points.get(index).distance(points.get(index + 1));
            total += lengths[index];
        }

        if (total <= 0.0f)
            return points.get(0);

        var target = total * progress;
        var accumulated = 0.0f;

        for (var index = 0; index < lengths.length; index++) {
            if (accumulated + lengths[index] >= target) {
                var local = lengths[index] <= 0.0f ? 0.0f : (target - accumulated) / lengths[index];

                return points.get(index).lerp(points.get(index + 1), local);
            }

            accumulated += lengths[index];
        }

        return points.get(points.size() - 1);
    }

    @Override
    public String toString() {
        return "TraversalTrajectory[points=" + points.size() + ", duration=" + durationSeconds + "]";
    }
}
