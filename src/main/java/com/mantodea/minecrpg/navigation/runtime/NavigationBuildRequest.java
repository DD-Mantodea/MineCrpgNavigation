package com.mantodea.minecrpg.navigation.runtime;

import com.mantodea.minecrpg.navigation.build.NavigationBuildConfig;
import com.mantodea.minecrpg.navigation.geometry.GeometrySnapshot;
import com.mantodea.minecrpg.navigation.geometry.NavigationBounds;

/**
 * 构建请求。
 *
 * 迁移文档 6.2：异步任务参数使用不可变数据对象，绝不把 Minecraft World 交给后台线程。
 * 请求记录 Dimension、Tile 坐标、Agent Profile、几何版本与请求版本用于过期结果校验。
 */
public final class NavigationBuildRequest {
    private final GeometrySnapshot snapshot;
    private final NavigationBounds bounds;
    private final NavigationBuildConfig config;
    private final String agentProfileId;
    private final int tileX;
    private final int tileZ;
    private final int salt;
    private final long requestVersion;

    public NavigationBuildRequest(
        GeometrySnapshot snapshot,
        NavigationBounds bounds,
        NavigationBuildConfig config,
        String agentProfileId,
        int tileX,
        int tileZ,
        int salt,
        long requestVersion
    ) {
        if (snapshot == null || bounds == null || config == null)
            throw new IllegalArgumentException("Build request input cannot be null");

        if (agentProfileId == null || agentProfileId.isBlank())
            throw new IllegalArgumentException("Build request agent profile id cannot be blank");

        this.snapshot = snapshot;
        this.bounds = bounds;
        this.config = config;
        this.agentProfileId = agentProfileId;
        this.tileX = tileX;
        this.tileZ = tileZ;
        this.salt = salt;
        this.requestVersion = requestVersion;
    }

    public GeometrySnapshot snapshot() {
        return snapshot;
    }

    public NavigationBounds bounds() {
        return bounds;
    }

    public NavigationBuildConfig config() {
        return config;
    }

    public String agentProfileId() {
        return agentProfileId;
    }

    public int tileX() {
        return tileX;
    }

    public int tileZ() {
        return tileZ;
    }

    public int salt() {
        return salt;
    }

    public long requestVersion() {
        return requestVersion;
    }
}
