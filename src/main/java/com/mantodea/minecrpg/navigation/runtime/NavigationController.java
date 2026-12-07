package com.mantodea.minecrpg.navigation.runtime;

import java.util.HashMap;

import com.mantodea.minecrpg.navigation.mesh.NavigationMesh;
import com.mantodea.minecrpg.navigation.query.NavigationPath;
import com.mantodea.minecrpg.navigation.query.NavigationPoint;
import com.mantodea.minecrpg.navigation.query.NavigationQuery;
import com.mantodea.minecrpg.navigation.query.NavigationQueryFilter;

/**
 * 导航控制器。
 *
 * 迁移文档 6.4：对外统一入口，避免调用方直接接触内部算法。
 * 与 Minecraft Entity 解耦，Agent 属于 RPG 运行时。
 */
public final class NavigationController {
    private final HashMap<NavigationMesh, NavigationQuery> queries = new HashMap<>();

    public NavigationQuery queryFor(NavigationMesh mesh) {
        if (mesh == null)
            throw new IllegalArgumentException("Navigation mesh cannot be null");

        var query = queries.get(mesh);

        if (query == null) {
            query = new NavigationQuery(mesh);

            queries.put(mesh, query);
        }

        return query;
    }

    public NavigationPath findPath(
        NavigationMesh mesh,
        NavigationAgent agent,
        NavigationPoint target,
        NavigationQueryFilter filter
    ) {
        if (agent == null || target == null)
            throw new IllegalArgumentException("Navigation controller input cannot be null");

        var query = queryFor(mesh);
        var height = agent.profile().height();
        var extents = new float[] {Math.max(2.0f, agent.profile().radius() * 4.0f), Math.max(2.0f, height), Math.max(2.0f, agent.profile().radius() * 4.0f)};

        return query.findPath(agent.position().toArray(), target.toArray(), extents, filter, agent);
    }

    public void clear() {
        queries.clear();
    }
}
