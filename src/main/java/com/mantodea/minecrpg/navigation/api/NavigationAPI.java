package com.mantodea.minecrpg.navigation.api;

import com.mantodea.minecrpg.navigation.mesh.NavigationMesh;
import com.mantodea.minecrpg.navigation.mesh.NavigationMeshRegistry;
import com.mantodea.minecrpg.navigation.mesh.NavigationTile;
import com.mantodea.minecrpg.navigation.query.NavigationPath;
import com.mantodea.minecrpg.navigation.query.NavigationPoint;
import com.mantodea.minecrpg.navigation.query.NavigationQuery;
import com.mantodea.minecrpg.navigation.query.NavigationQueryFilter;
import com.mantodea.minecrpg.navigation.runtime.NavigationAgent;
import com.mantodea.minecrpg.navigation.runtime.NavigationAgentProfile;
import com.mantodea.minecrpg.navigation.runtime.NavigationController;

/**
 * 对外 API 门面。
 *
 * 迁移文档 6.4：吸收 PolyNav NavMeshAPI 的门面设计，避免外部直接接触内部算法。
 * 初版只提供内部稳定接口，是否开放给其他模组由后续版本决定。
 */
public final class NavigationAPI {
    private final NavigationMeshRegistry registry;

    private final NavigationController controller;

    public NavigationAPI(NavigationMeshRegistry registry) {
        if (registry == null)
            throw new IllegalArgumentException("Navigation mesh registry cannot be null");

        this.registry = registry;
        this.controller = new NavigationController();
    }

    public NavigationMeshRegistry registry() {
        return registry;
    }

    public NavigationController controller() {
        return controller;
    }

    public NavigationMesh getMeshAt(String dimensionId, NavigationAgentProfile profile) {
        return registry.mesh(dimensionId, profile.id());
    }

    public NavigationTile getTileAt(String dimensionId, NavigationAgentProfile profile, int tileX, int tileZ) {
        return registry.tileAt(dimensionId, profile.id(), tileX, tileZ);
    }

    public NavigationQuery queryFor(NavigationMesh mesh) {
        return controller.queryFor(mesh);
    }

    public NavigationPath findPath(
        String dimensionId,
        NavigationAgent agent,
        NavigationPoint target,
        NavigationQueryFilter filter
    ) {
        var mesh = getMeshAt(dimensionId, agent.profile());

        if (mesh == null)
            return NavigationPath.failure(0L);

        return controller.findPath(mesh, agent, target, filter);
    }

    public void register(String dimensionId, NavigationAgentProfile profile, NavigationMesh mesh) {
        registry.register(dimensionId, profile.id(), mesh);
    }
}
