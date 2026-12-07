# THIRD_PARTY_NOTICES

迁移文档 12.3 要求：记录原始项目、仓库、文件、许可证、迁移时间、修改内容与对应的 MineCrpg 文件。
本文件在使用本库时必须随源码一起保留。

---

## 1. Recast4j

- 原始项目：Recast4j（Recast & Detour 的 Java 移植）
- 原始仓库：https://github.com/recast4j/recast4j
- 原始许可证：Zlib License（见 `LICENSE-Recast4j.txt`）
- 迁移时间：2026-12-08
- 迁移方式：**算法迁移**。保留原始算法语义，按迁移文档 10.1 重命名类型、适配集合类型（统一 ArrayList）、
  拆出 Minecraft 无关的几何输入，并接入项目自己的 `NavigationBuildPipeline`。

| MineCrpg 文件 | 原始来源 | 修改内容 |
| --- | --- | --- |
| `build/Voxelizer.java` | `recast/RecastVoxelization.java`、`RecastRasterization.java` | 改为按单元格裁剪三角形；输入为 `GeometrySnapshot`；输出 `Heightfield` |
| `build/Heightfield.java`、`build/Span.java`、`build/HeightfieldCell.java` | `recast/Heightfield.java`、`Span.java` | 使用 ArrayList 列结构；合并规则改为“最高表面决定区域类型” |
| `build/HeightfieldFilter.java` | `recast/RecastFilter.java` | 三个过滤器拆分到项目配置；无全局 context |
| `build/CompactHeightfield.java`、`CompactCell.java`、`CompactSpan.java`、`CompactHeightfieldBuilder.java` | `recast/RecastCompact.java`、`CompactHeightfield.java` | 侵蚀改为连接图多源 BFS；保留距离场 |
| `build/RegionPartitioner.java` | `recast/RecastRegion.java` | 只保留 Watershed / Monotone；小区域合并按邻接 Span 数加权 |
| `build/ContourBuilder.java`、`Contour.java`、`ContourSet.java`、`ContourVertex.java` | `recast/RecastContour.java` | 边界边提取 + 环组装；转角与区域交界顶点不参与简化；自接触拆环 |
| `build/PolygonMeshBuilder.java`、`PolygonTriangulator.java` | `recast/RecastMesh.java` | 质量优先耳切 + 凸多边形合并；邻接由边配对生成；剔除共线与退化多边形 |
| `build/DetailMeshBuilder.java` | `recast/RecastMeshDetail.java` | 采样网格裁剪 + 高度补丁采样；输出 `NavigationPolygonDetail` |
| `mesh/*`、`query/*`、`storage/*` | `detour/`（`NavMesh`、`MeshTile`、`Poly`、`Link`、`NavMeshQuery`、`BVNode`、`NodePool`、`NodeQueue`、`findStraightPath`） | 重新设计引用编码（Tile + Polygon + Salt）、Tile 数据结构、空间索引与路径数据结构 |

未迁移的 Recast4j 模块（迁移文档五）：Detour Tile Cache（暂缓）、Detour Dynamic（不迁移）、Detour Crowd（不迁移）、Detour Extras（仅参考跳跃轨迹思想）、Demo 与工具（不迁移）。

---

## 2. PolyNav

- 原始项目：PolyNav
- 原始仓库：https://github.com/neuror1ston/PolyNav
- 原始许可证：Fair Source License（限制商业使用与商业衍生产品，需要作者书面许可）
- 迁移时间：2026-12-08
- 迁移方式：**仅吸收工程设计思想，未复制任何 Java 实现**。

吸收内容及对应实现：

| 设计思想（PolyNav） | MineCrpg 实现 |
| --- | --- |
| NavMeshManager 集中管理区域网格 | `mesh/NavigationMeshRegistry`（按维度 / Agent Profile / Tile 组织） |
| AsyncPathProcessor 异步任务与主线程发布 | `runtime/NavigationTaskScheduler` + `NavigationMainThreadDispatcher` |
| NavMeshStorage 的 magic number / 版本 / 数量化二进制 | `storage/NavigationMeshSerializer`（格式版本 + Tile/顶点/多边形/Detail/邻接） |
| NavMeshAPI 门面 | `api/NavigationAPI` |
| PathRenderer 路径调试数据 | `debug/NavigationDebugRenderer` + `NavigationDebugData` |

明确不迁移（迁移文档七）：`NavNode` / `NavEdge` / 离散节点 NavMesh、`NavMeshPathfinder`（节点 A*）、`FunnelSmoother` 的 Minecraft 碰撞平滑、`NavMeshNavigation` / `NavMeshMoveControl`、门 / 跳跃硬编码扫描。

---

## 3. 运行时依赖

本库**不依赖** Recast4j、PolyNav、NeoForge、Minecraft 或任何第三方运行时库。
`MinecraftGeometryBridge` 的实现由 MineCrpg 侧提供（唯一允许接触 `Level` / `BlockState` / `VoxelShape` 的边界）。
