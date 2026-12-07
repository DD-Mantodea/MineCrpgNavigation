package com.mantodea.minecrpg.navigation.runtime;

import com.mantodea.minecrpg.navigation.mesh.NavigationTile;

/**
 * 构建结果。
 *
 * 迁移文档 6.2：若目标区域在构建期间发生变化，结果标记为过期，不得直接发布。
 */
public final class NavigationBuildResult {
    private final NavigationTile tile;
    private final boolean stale;
    private final long requestVersion;

    public NavigationBuildResult(NavigationTile tile, boolean stale, long requestVersion) {
        if (tile == null)
            throw new IllegalArgumentException("Build result tile cannot be null");

        this.tile = tile;
        this.stale = stale;
        this.requestVersion = requestVersion;
    }

    public NavigationTile tile() {
        return tile;
    }

    public boolean stale() {
        return stale;
    }

    public long requestVersion() {
        return requestVersion;
    }
}
