package com.mantodea.minecrpg.navigation.traversal;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.query.NavigationPoint;
import com.mantodea.minecrpg.navigation.runtime.NavigationAgent;

/**
 * 跳跃通行示例定义。
 *
 * 迁移文档 8.3：跳跃属于特殊通行，不参与普通地面 Funnel，轨迹由定义生成。
 */
public final class JumpTraversalDefinition implements TraversalDefinition {
    public static final String ID = "jump";

    private final float maximumDistance;

    public JumpTraversalDefinition(float maximumDistance) {
        if (!Float.isFinite(maximumDistance) || maximumDistance <= 0.0f)
            throw new IllegalArgumentException("Jump maximum distance must be finite and positive");

        this.maximumDistance = maximumDistance;
    }

    public JumpTraversalDefinition() {
        this(3.0f);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean canTraverse(NavigationAgent agent, TraversalLink link) {
        if (agent == null || link == null)
            return false;

        if (link.length() > maximumDistance)
            return false;

        var rise = link.end().y() - link.start().y();

        return rise <= agent.profile().maxClimb() * 1.5f;
    }

    @Override
    public float traversalCost(NavigationAgent agent, TraversalLink link) {
        return link.length() * 1.75f;
    }

    @Override
    public TraversalTrajectory createTrajectory(NavigationAgent agent, TraversalLink link) {
        var points = new ArrayList<NavigationPoint>();

        var steps = 8;
        var height = Math.max(0.35f, link.length() * 0.25f);

        for (var step = 0; step <= steps; step++) {
            var t = step / (float) steps;
            var point = link.start().lerp(link.end(), t);
            var arc = 4.0f * t * (1.0f - t) * height;

            points.add(new NavigationPoint(point.x(), point.y() + arc, point.z()));
        }

        return new TraversalTrajectory(points, Math.max(0.4f, link.length() * 0.35f));
    }
}
