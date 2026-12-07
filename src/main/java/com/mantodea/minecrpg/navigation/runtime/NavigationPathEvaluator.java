package com.mantodea.minecrpg.navigation.runtime;

import com.mantodea.minecrpg.navigation.query.NavigationPath;
import com.mantodea.minecrpg.navigation.query.NavigationPoint;

/**
 * 路径评估器。
 *
 * 迁移文档 九：同一条几何路径同时支持探索、回合制与战斗移动，并在此处计算行动点消耗。
 */
public final class NavigationPathEvaluator {
    public NavigationPathEvaluation evaluate(
        NavigationPath path,
        NavigationAgent agent,
        NavigationMovementMode mode
    ) {
        if (path == null || agent == null || mode == null)
            throw new IllegalArgumentException("Path evaluation input cannot be null");

        var multiplier = switch (mode) {
            case EXPLORATION -> 1.0f;
            case TURN_BASED -> 1.0f;
            case COMBAT -> 1.5f;
        };

        var points = path.points();
        var accessible = !path.isEmpty() && path.status() != com.mantodea.minecrpg.navigation.query.NavigationQueryStatus.FAILURE;
        var movementPoints = 0.0f;
        var reachable = points.isEmpty() ? -1 : 0;

        for (var index = 1; index < points.size(); index++) {
            NavigationPoint previous = points.get(index - 1);
            NavigationPoint current = points.get(index);
            var step = previous.distance(current) * multiplier;

            if (mode != NavigationMovementMode.EXPLORATION
                && movementPoints + step > agent.movementBudget() + 1.0E-4f
            )
                break;

            movementPoints += step;
            reachable = index;
        }

        var remaining = mode == NavigationMovementMode.EXPLORATION
            ? Float.POSITIVE_INFINITY
            : Math.max(0.0f, agent.movementBudget() - movementPoints);

        return new NavigationPathEvaluation(
            accessible,
            path.totalDistance(),
            path.totalCost(),
            movementPoints,
            remaining,
            reachable,
            mode
        );
    }
}
