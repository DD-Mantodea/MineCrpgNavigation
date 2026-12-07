package com.mantodea.minecrpg.navigation.traversal;

import com.mantodea.minecrpg.navigation.runtime.NavigationAgent;

/**
 * 特殊通行条件。
 *
 * 迁移文档 8.3：角色能力、交互条件与资源条件都是可组合的判定。
 */
public interface TraversalCondition {
    boolean test(NavigationAgent agent, TraversalLink link);

    static TraversalCondition alwaysTrue() {
        return (agent, link) -> true;
    }

    static TraversalCondition allOf(TraversalCondition... conditions) {
        return (agent, link) -> {
            for (var condition : conditions)
                if (condition != null && !condition.test(agent, link))
                    return false;

            return true;
        };
    }

    static TraversalCondition anyOf(TraversalCondition... conditions) {
        return (agent, link) -> {
            for (var condition : conditions)
                if (condition != null && condition.test(agent, link))
                    return true;

            return false;
        };
    }

    static TraversalCondition not(TraversalCondition condition) {
        return (agent, link) -> condition != null && !condition.test(agent, link);
    }
}
