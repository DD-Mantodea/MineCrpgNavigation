package com.mantodea.minecrpg.navigation.build;

import com.mantodea.minecrpg.navigation.geometry.GeometrySnapshot;
import com.mantodea.minecrpg.navigation.geometry.NavigationBounds;
import com.mantodea.minecrpg.navigation.mesh.NavigationTile;

/**
 * NavMesh 构建流水线。
 *
 * 迁移文档 2.2 数据流 / 10.1 命名映射（RecastBuilder -> NavigationBuildPipeline）：
 * 几何快照 -> 体素化 -> 高度场 -> 过滤 -> 紧凑高度场 -> 区域划分 -> 轮廓 -> 凸多边形 -> Detail Mesh -> Tile。
 *
 * 整条流水线只接触不可变几何数据与项目自己的数据结构，后台线程可安全执行（迁移文档 1.3 原则 B）。
 */
public final class NavigationBuildPipeline {
    private final Voxelizer voxelizer = new Voxelizer();

    private final HeightfieldFilter heightfieldFilter = new HeightfieldFilter();

    private final CompactHeightfieldBuilder compactHeightfieldBuilder = new CompactHeightfieldBuilder();

    private final RegionPartitioner regionPartitioner = new RegionPartitioner();

    private final ContourBuilder contourBuilder = new ContourBuilder();

    private final PolygonMeshBuilder polygonMeshBuilder = new PolygonMeshBuilder();

    private final DetailMeshBuilder detailMeshBuilder = new DetailMeshBuilder();

    /**
     * 执行完整构建。
     *
     * @param snapshot       主线程采集的不可变几何快照
     * @param bounds         本 Tile 的世界范围
     * @param config         构建配置
     * @param agentProfileId 构建该网格使用的 Agent Profile 标识
     * @param tileX          Tile X 坐标
     * @param tileZ          Tile Z 坐标
     * @param salt           Tile 版本号，用于多边形引用的有效性判定
     */
    public NavigationTile build(
        GeometrySnapshot snapshot,
        NavigationBounds bounds,
        NavigationBuildConfig config,
        String agentProfileId,
        int tileX,
        int tileZ,
        int salt
    ) {
        if (snapshot == null || bounds == null || config == null)
            throw new IllegalArgumentException("Navigation build input cannot be null");

        if (snapshot.isEmpty())
            throw new IllegalArgumentException("Geometry snapshot is empty");

        if (agentProfileId == null || agentProfileId.isBlank())
            throw new IllegalArgumentException("Agent profile id cannot be blank");

        // 迁移文档 3.1 / 6.1：分块构建时向四周扩张一个 margin，
        // 避免角色半径侵蚀把 Tile 核心边缘也削掉，导致相邻 Tile 之间出现无法跨越的缝隙。
        var margin = Math.max(config.cellSize(), config.walkableRadius() * config.cellSize());
        var buildBounds = new NavigationBounds(
            bounds.minX() - margin,
            bounds.minY(),
            bounds.minZ() - margin,
            bounds.maxX() + margin,
            bounds.maxY(),
            bounds.maxZ() + margin
        );

        var heightfield = voxelizer.build(snapshot, buildBounds, config);

        checkCancelled();

        heightfieldFilter.filterLowHangingObstacles(heightfield, config);
        heightfieldFilter.filterLedges(heightfield, config);
        heightfieldFilter.filterLowClearance(heightfield, config);

        checkCancelled();

        var compactHeightfield = compactHeightfieldBuilder.build(heightfield, config);

        checkCancelled();

        regionPartitioner.buildDistanceField(compactHeightfield);
        regionPartitioner.partition(compactHeightfield, config);

        checkCancelled();

        var contourSet = contourBuilder.build(compactHeightfield, config);

        contourSet.setTileIdentity(tileX, tileZ, salt, agentProfileId, snapshot.geometryVersion());
        contourSet.setClipBounds(bounds);

        checkCancelled();

        var tile = polygonMeshBuilder.build(contourSet, config);

        checkCancelled();

        return detailMeshBuilder.build(tile, compactHeightfield, config);
    }

    /**
     * 整改 N-06：在每个耗时阶段之间检查线程中断，使任务取消能真正终止构建。
     */
    private void checkCancelled() {
        if (Thread.currentThread().isInterrupted())
            throw new com.mantodea.minecrpg.navigation.runtime.NavigationTaskCancelledException(
                "Navigation build cancelled"
            );
    }
}
