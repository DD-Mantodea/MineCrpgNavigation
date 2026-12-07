package com.mantodea.minecrpg.navigation.build;

/**
 * NavMesh 构建配置。
 *
 * 迁移文档 3.2 / 10.1：RecastConfig 的内部化名称。
 * 角色尺寸与分辨率在这里统一转换为体素参数，避免散落在构建流程各处。
 */
public final class NavigationBuildConfig {
    /** 不可行走区域标识。 */
    public static final int NULL_AREA = 0;

    /** 普通可行走地面。 */
    public static final int GROUND_AREA = 1;

    private final float agentHeight;
    private final float agentRadius;
    private final float agentMaxClimb;
    private final float agentMaxDrop;
    private final float agentMaxSlopeDegrees;
    private final float cellSize;
    private final float cellHeight;
    private final int walkableHeight;
    private final int walkableRadius;
    private final int walkableClimb;
    private final int walkableDrop;
    private final float maxSimplificationError;
    private final int maxEdgeLength;
    private final int maxVertsPerPoly;
    private final float detailSampleDistance;
    private final float detailSampleMaxError;
    private final int minRegionArea;
    private final int mergeRegionArea;
    private final RegionPartitionType partitionType;

    private NavigationBuildConfig(Builder builder) {
        agentHeight = builder.agentHeight;
        agentRadius = builder.agentRadius;
        agentMaxClimb = builder.agentMaxClimb;
        agentMaxDrop = builder.agentMaxDrop;
        agentMaxSlopeDegrees = builder.agentMaxSlopeDegrees;
        cellSize = builder.cellSize;
        cellHeight = builder.cellHeight;
        maxSimplificationError = builder.maxSimplificationError;
        maxEdgeLength = builder.maxEdgeLength;
        maxVertsPerPoly = builder.maxVertsPerPoly;
        detailSampleDistance = builder.detailSampleDistance;
        detailSampleMaxError = builder.detailSampleMaxError;
        minRegionArea = builder.minRegionArea;
        mergeRegionArea = builder.mergeRegionArea;
        partitionType = builder.partitionType;

        // 迁移文档 3.2：Agent 参数转换为体素参数，爬升属于普通地面连接参数。
        // 整改 N-04：上升与下降分别换算，允许配置不同的最大上升 / 下降高度。
        walkableHeight = Math.max(1, (int) Math.ceil(agentHeight / cellHeight));
        walkableRadius = Math.max(1, (int) Math.ceil(agentRadius / cellSize));
        walkableClimb = Math.max(0, (int) Math.floor(agentMaxClimb / cellHeight));
        walkableDrop = Math.max(0, (int) Math.floor(agentMaxDrop / cellHeight));
    }

    public static Builder builder() {
        return new Builder();
    }

    public static NavigationBuildConfig defaults() {
        return builder().build();
    }

    /**
     * 派生一个仅替换区域划分方式的配置（整改 N-09 测试用，也方便回迁时切换算法）。
     */
    public NavigationBuildConfig withPartitionType(RegionPartitionType type) {
        return builder()
            .agentHeight(agentHeight)
            .agentRadius(agentRadius)
            .agentMaxClimb(agentMaxClimb)
            .agentMaxDrop(agentMaxDrop)
            .agentMaxSlopeDegrees(agentMaxSlopeDegrees)
            .cellSize(cellSize)
            .cellHeight(cellHeight)
            .maxSimplificationError(maxSimplificationError)
            .maxEdgeLength(maxEdgeLength)
            .maxVertsPerPoly(maxVertsPerPoly)
            .detailSampleDistance(detailSampleDistance)
            .detailSampleMaxError(detailSampleMaxError)
            .minRegionArea(minRegionArea)
            .mergeRegionArea(mergeRegionArea)
            .partitionType(type)
            .build();
    }

    public float agentHeight() {
        return agentHeight;
    }

    public float agentRadius() {
        return agentRadius;
    }

    public float agentMaxClimb() {
        return agentMaxClimb;
    }

    public float agentMaxDrop() {
        return agentMaxDrop;
    }

    /**
     * 允许的最大下降高度（体素单位），与 {@link #walkableClimb()} 分开计算。
     */
    public int walkableDrop() {
        return walkableDrop;
    }

    public float agentMaxSlopeDegrees() {
        return agentMaxSlopeDegrees;
    }

    public float cellSize() {
        return cellSize;
    }

    public float cellHeight() {
        return cellHeight;
    }

    public int walkableHeight() {
        return walkableHeight;
    }

    public int walkableRadius() {
        return walkableRadius;
    }

    public int walkableClimb() {
        return walkableClimb;
    }

    public float maxSimplificationError() {
        return maxSimplificationError;
    }

    public int maxEdgeLength() {
        return maxEdgeLength;
    }

    public int maxVertsPerPoly() {
        return maxVertsPerPoly;
    }

    public float detailSampleDistance() {
        return detailSampleDistance;
    }

    public float detailSampleMaxError() {
        return detailSampleMaxError;
    }

    public int minRegionArea() {
        return minRegionArea;
    }

    public int mergeRegionArea() {
        return mergeRegionArea;
    }

    public RegionPartitionType partitionType() {
        return partitionType;
    }

    public static final class Builder {
        private float agentHeight = 1.8f;
        private float agentRadius = 0.4f;
        private float agentMaxClimb = 0.5f;
        private float agentMaxDrop = 2.0f;
        private float agentMaxSlopeDegrees = 45.0f;
        private float cellSize = 0.25f;
        private float cellHeight = 0.2f;
        private float maxSimplificationError = 1.3f;
        private int maxEdgeLength = 12;
        private int maxVertsPerPoly = 6;
        private float detailSampleDistance = 6.0f;
        private float detailSampleMaxError = 1.0f;
        private int minRegionArea = 8;
        private int mergeRegionArea = 20;
        private RegionPartitionType partitionType = RegionPartitionType.WATERSHED;

        public Builder agentHeight(float value) {
            agentHeight = value;

            return this;
        }

        public Builder agentRadius(float value) {
            agentRadius = value;

            return this;
        }

        public Builder agentMaxClimb(float value) {
            agentMaxClimb = value;

            return this;
        }

        /**
         * 允许的最大下降高度（整改 N-04：与爬升分开配置）。
         */
        public Builder agentMaxDrop(float value) {
            agentMaxDrop = value;

            return this;
        }

        public Builder agentMaxSlopeDegrees(float value) {
            agentMaxSlopeDegrees = value;

            return this;
        }

        public Builder cellSize(float value) {
            cellSize = value;

            return this;
        }

        public Builder cellHeight(float value) {
            cellHeight = value;

            return this;
        }

        public Builder maxSimplificationError(float value) {
            maxSimplificationError = value;

            return this;
        }

        public Builder maxEdgeLength(int value) {
            maxEdgeLength = value;

            return this;
        }

        public Builder maxVertsPerPoly(int value) {
            maxVertsPerPoly = value;

            return this;
        }

        public Builder detailSampleDistance(float value) {
            detailSampleDistance = value;

            return this;
        }

        public Builder detailSampleMaxError(float value) {
            detailSampleMaxError = value;

            return this;
        }

        public Builder minRegionArea(int value) {
            minRegionArea = value;

            return this;
        }

        public Builder mergeRegionArea(int value) {
            mergeRegionArea = value;

            return this;
        }

        public Builder partitionType(RegionPartitionType value) {
            partitionType = value;

            return this;
        }

        public NavigationBuildConfig build() {
            if (!Float.isFinite(agentHeight) || agentHeight <= 0.0f)
                throw new IllegalArgumentException("Agent height must be finite and positive");

            if (!Float.isFinite(agentRadius) || agentRadius <= 0.0f)
                throw new IllegalArgumentException("Agent radius must be finite and positive");

            if (!Float.isFinite(agentMaxClimb) || agentMaxClimb < 0.0f)
                throw new IllegalArgumentException("Agent maximum climb must be finite and non-negative");

            if (!Float.isFinite(agentMaxDrop) || agentMaxDrop < 0.0f)
                throw new IllegalArgumentException("Agent maximum drop must be finite and non-negative");

            if (!Float.isFinite(agentMaxSlopeDegrees) || agentMaxSlopeDegrees < 0.0f || agentMaxSlopeDegrees >= 90.0f)
                throw new IllegalArgumentException("Agent maximum slope must be within [0, 90)");

            if (!Float.isFinite(cellSize) || cellSize <= 0.0f)
                throw new IllegalArgumentException("Cell size must be finite and positive");

            if (!Float.isFinite(cellHeight) || cellHeight <= 0.0f)
                throw new IllegalArgumentException("Cell height must be finite and positive");

            if (!Float.isFinite(maxSimplificationError) || maxSimplificationError < 0.0f)
                throw new IllegalArgumentException("Maximum simplification error must be finite and non-negative");

            if (maxEdgeLength < 0)
                throw new IllegalArgumentException("Maximum edge length cannot be negative");

            if (maxVertsPerPoly < 3 || maxVertsPerPoly > 12)
                throw new IllegalArgumentException("Maximum vertices per polygon must be within [3, 12]");

            if (!Float.isFinite(detailSampleDistance) || detailSampleDistance < 0.0f)
                throw new IllegalArgumentException("Detail sample distance must be finite and non-negative");

            if (!Float.isFinite(detailSampleMaxError) || detailSampleMaxError < 0.0f)
                throw new IllegalArgumentException("Detail sample maximum error must be finite and non-negative");

            if (minRegionArea < 0 || mergeRegionArea < 0)
                throw new IllegalArgumentException("Region area thresholds cannot be negative");

            if (partitionType == null)
                throw new IllegalArgumentException("Partition type cannot be null");

            return new NavigationBuildConfig(this);
        }
    }
}
