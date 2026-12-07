package com.mantodea.minecrpg.navigation.traversal;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.query.NavigationPoint;
import com.mantodea.minecrpg.navigation.runtime.NavigationAgent;

/**
 * 梯子通行示例定义。
 *
 * 迁移文档 7.5：梯子属于特殊通行对象，由 TraversalProvider 注册，不做方块类型硬编码扫描。
 */
public final class LadderTraversalDefinition implements TraversalDefinition {
    public static final String ID = "ladder";

    private final float costMultiplier;

    public LadderTraversalDefinition(float costMultiplier) {
        if (!Float.isFinite(costMultiplier) || costMultiplier <= 0.0f)
            throw new IllegalArgumentException("Ladder cost multiplier must be finite and positive");

        this.costMultiplier = costMultiplier;
    }

    public LadderTraversalDefinition() {
        this(1.5f);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean canTraverse(NavigationAgent agent, TraversalLink link) {
        return agent != null && link != null && link.length() > 0.25f;
    }

    @Override
    public float traversalCost(NavigationAgent agent, TraversalLink link) {
        return link.length() * costMultiplier;
    }

    @Override
    public TraversalTrajectory createTrajectory(NavigationAgent agent, TraversalLink link) {
        var points = new ArrayList<NavigationPoint>();
        var distance = link.length();
        var steps = Math.max(2, (int) Math.ceil(distance / 0.5f));

        for (var step = 0; step <= steps; step++)
            points.add(link.start().lerp(link.end(), step / (float) steps));

        return new TraversalTrajectory(points, Math.max(0.5f, distance * 0.6f));
    }
}
