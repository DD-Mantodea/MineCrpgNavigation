package com.mantodea.minecrpg.navigation.runtime;

import com.mantodea.minecrpg.navigation.build.NavigationBuildConfig;
import com.mantodea.minecrpg.navigation.build.RegionPartitionType;

/**
 * Agent 导航档案。
 *
 * 迁移文档 8.2：定义导航空间适配所需的稳定角色参数，
 * 不包含当前移动力、临时 Buff、行动点等动态状态。
 */
public final class NavigationAgentProfile {
    private final String id;
    private final float height;
    private final float radius;
    private final float maxClimb;
    private final float maxDrop;
    private final float maxSlopeDegrees;
    private final boolean canTraverseWater;
    private final float cellSize;
    private final float cellHeight;
    private final float maxSimplificationError;
    private final int maxEdgeLength;
    private final int maxVertsPerPoly;

    public NavigationAgentProfile(
        String id,
        float height,
        float radius,
        float maxClimb,
        float maxSlopeDegrees,
        boolean canTraverseWater,
        float cellSize,
        float cellHeight,
        float maxSimplificationError,
        int maxEdgeLength,
        int maxVertsPerPoly
    ) {
        this(
            id,
            height,
            radius,
            maxClimb,
            maxClimb * 2.0f,
            maxSlopeDegrees,
            canTraverseWater,
            cellSize,
            cellHeight,
            maxSimplificationError,
            maxEdgeLength,
            maxVertsPerPoly
        );
    }

    public NavigationAgentProfile(
        String id,
        float height,
        float radius,
        float maxClimb,
        float maxDrop,
        float maxSlopeDegrees,
        boolean canTraverseWater,
        float cellSize,
        float cellHeight,
        float maxSimplificationError,
        int maxEdgeLength,
        int maxVertsPerPoly
    ) {
        if (id == null || id.isBlank())
            throw new IllegalArgumentException("Agent profile id cannot be blank");

        if (!Float.isFinite(height) || height <= 0.0f)
            throw new IllegalArgumentException("Agent height must be finite and positive");

        if (!Float.isFinite(radius) || radius <= 0.0f)
            throw new IllegalArgumentException("Agent radius must be finite and positive");

        if (!Float.isFinite(maxClimb) || maxClimb < 0.0f)
            throw new IllegalArgumentException("Agent maximum climb must be finite and non-negative");

        if (!Float.isFinite(maxDrop) || maxDrop < 0.0f)
            throw new IllegalArgumentException("Agent maximum drop must be finite and non-negative");

        if (!Float.isFinite(maxSlopeDegrees) || maxSlopeDegrees < 0.0f || maxSlopeDegrees >= 90.0f)
            throw new IllegalArgumentException("Agent maximum slope must be within [0, 90)");

        if (!Float.isFinite(cellSize) || cellSize <= 0.0f || !Float.isFinite(cellHeight) || cellHeight <= 0.0f)
            throw new IllegalArgumentException("Build resolution must be finite and positive");

        this.id = id;
        this.height = height;
        this.radius = radius;
        this.maxClimb = maxClimb;
        this.maxDrop = maxDrop;
        this.maxSlopeDegrees = maxSlopeDegrees;
        this.canTraverseWater = canTraverseWater;
        this.cellSize = cellSize;
        this.cellHeight = cellHeight;
        this.maxSimplificationError = maxSimplificationError;
        this.maxEdgeLength = maxEdgeLength;
        this.maxVertsPerPoly = maxVertsPerPoly;
    }

    /**
     * BG3 风格人类体型默认档案：身高 1.8、半径 0.4、可直接爬升一格、可安全下降两格。
     */
    public static NavigationAgentProfile humanoid(String id) {
        return new NavigationAgentProfile(
            id,
            1.8f,
            0.4f,
            1.05f,
            2.05f,
            45.0f,
            true,
            0.25f,
            0.2f,
            1.3f,
            12,
            6
        );
    }

    public String id() {
        return id;
    }

    public float height() {
        return height;
    }

    public float radius() {
        return radius;
    }

    public float maxClimb() {
        return maxClimb;
    }

    public float maxDrop() {
        return maxDrop;
    }

    public float maxSlopeDegrees() {
        return maxSlopeDegrees;
    }

    public boolean canTraverseWater() {
        return canTraverseWater;
    }

    public float cellSize() {
        return cellSize;
    }

    public float cellHeight() {
        return cellHeight;
    }

    /**
     * 由稳定的角色参数派生构建配置（迁移文档 3.2 / 8.2）。
     */
    public NavigationBuildConfig buildConfig() {
        return NavigationBuildConfig.builder()
            .agentHeight(height)
            .agentRadius(radius)
            .agentMaxClimb(maxClimb)
            .agentMaxDrop(maxDrop)
            .agentMaxSlopeDegrees(maxSlopeDegrees)
            .cellSize(cellSize)
            .cellHeight(cellHeight)
            .maxSimplificationError(maxSimplificationError)
            .maxEdgeLength(maxEdgeLength)
            .maxVertsPerPoly(maxVertsPerPoly)
            .partitionType(RegionPartitionType.WATERSHED)
            .build();
    }

    @Override
    public String toString() {
        return "NavigationAgentProfile[" + id + ", height=" + height + ", radius=" + radius + "]";
    }
}
