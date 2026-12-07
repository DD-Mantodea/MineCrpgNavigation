# MineCrpgNavigation

MineCrpg 导航引擎迁移库 —— 独立、可编译、可验证，验证通过后整体并入 `MineCrpg`。

- 目标项目：MineCrpg
- 目标环境：Java 21（Minecraft 1.21.1 / NeoForge 的运行时语言级别）
- 包名：`com.mantodea.minecrpg.navigation`
- 依赖：**无**（不依赖 Recast4j、PolyNav、NeoForge、Minecraft）
- 迁移依据：`../引擎迁移.md`

## 为什么做成独立库

迁移文档要求把 Recast4j 的算法与 PolyNav 的工程设计内部化，而不是在 MineCrpg 里直接依赖外部导航库。
本仓库先把整个导航引擎做成一个纯 Java 库：可以单独编译、单独跑自检、单独审查许可证，
确认无误后再把 `src/main/java/com/mantodea/minecrpg/navigation/**` 整体拷进 MineCrpg 的源码树。

## 构建与验证

### 方式一：JDK 直接编译（无需 Gradle，推荐用于本机验证）

```powershell
pwsh -File scripts/verify.ps1
```

脚本会用 `JAVA_HOME`（或 `E:\JDK\jdk21`）编译全部源码并运行自检。

### 方式二：Gradle

```powershell
./gradlew build
./gradlew navigationSelfTest
```

Gradle 构建从 MineCrpg 复制而来（wrapper 版本一致），仅保留 `java-library` 插件。

### 自检覆盖（42 项）

`com.mantodea.minecrpg.navigation.demo.NavigationSelfTest` 覆盖：
几何快照 → 体素化 → 高度场过滤 → 紧凑高度场 → 区域划分 → 轮廓 → 凸多边形 → Detail Mesh →
最近多边形 / 高度 / 最近点 / 射线 → 多边形 A* → Portal + Funnel → 特殊通行段拆分 →
行动点评估 → 移动执行器 → 动态障碍校验 → 二进制持久化往返 → 异步构建调度 → Section 几何采集与失效 →
**分块构建与边界裁剪 → 跨 Tile 邻接 → 跨边界寻路 → 多 Tile 持久化 → Tile 原子替换与旧引用失效 → Section→Tile 依赖索引** → API 门面。

## 目录结构（对应迁移文档 2.1）

```text
src/main/java/com/mantodea/minecrpg/navigation/
├── geometry/    GeometrySnapshot / GeometryMesh / GeometryTriangle / GeometryBounds / GeometrySnapshotBuilder / NavigationBounds
├── world/       WorldGeometryProvider / MinecraftGeometryProvider / MinecraftGeometryBridge / ChunkGeometryCache / GeometryInvalidationHandler
├── build/       NavigationBuildPipeline / Voxelizer / Heightfield / Span / HeightfieldFilter /
│                CompactHeightfield / RegionPartitioner / ContourBuilder / PolygonMeshBuilder / DetailMeshBuilder / NavigationBuildConfig
├── mesh/        NavigationMesh / NavigationTile / NavigationPolygon / NavigationPolygonDetail / NavigationLink / NavigationPortal(在 query) /
│                NavigationMeshRegistry / NavigationPolygonRef / NavigationVertex
├── query/       NavigationQuery / NavigationQueryFilter / NavigationSearchNode / NavigationSearchPool / NavigationSearchQueue /
│                NavigationSpatialQuery / NavigationPath / NavigationPathSegment / FunnelPathBuilder / NavigationPortal / NavigationPoint
├── traversal/   TraversalLink / TraversalDefinition / TraversalProvider / TraversalRegistry / TraversalCondition / TraversalTrajectory
├── obstacle/    DynamicObstacle / DynamicObstacleRegistry / ObstacleQuery / MovementCollisionValidator
├── runtime/     NavigationAgent / NavigationAgentProfile / NavigationTaskScheduler / NavigationController / NavigationMovementExecutor /
│                NavigationPathEvaluator / NavigationMovementMode / NavigationBuildRequest / NavigationQueryRequest
├── storage/     NavigationMeshStorage / NavigationMeshSerializer / NavigationCacheManager / NavigationStorageKey / SectionTileIndex
├── debug/       NavigationDebugRenderer / NavigationDebugData
├── api/         NavigationAPI
└── demo/        NavigationSelfTest
```

## 迁移范围与文档对应

| 文档章节 | 内容 | 状态 |
| --- | --- | --- |
| 三 3.1 | 三角形几何输入、体素化、多层 Span | 已迁移（`Voxelizer` / `Heightfield` / `Span`） |
| 三 3.2 | Heightfield 过滤、紧凑高度场、半径侵蚀、距离场 | 已迁移（`HeightfieldFilter` / `CompactHeightfieldBuilder`） |
| 三 3.3 | Watershed / Monotone 区域划分、距离场、小区域合并 | 已迁移（`RegionPartitioner`）；Layer 划分按文档暂缓 |
| 三 3.4 | 轮廓提取、顶点、交界识别、简化、孔洞、误差与最大边长 | 已迁移（`ContourBuilder` / `Contour` / `ContourVertex`） |
| 三 3.5 | 三角化、凸多边形、邻接、Detail Mesh | 已迁移（`PolygonMeshBuilder` / `PolygonTriangulator` / `DetailMeshBuilder`） |
| 四 4.1 | Tile / 多边形 / 邻接 / Portal / 引用与 Salt | 已迁移（`mesh/*`，含跨 Tile 邻接与 Tile 替换） |
| 四 4.2 | 最近多边形、最近点、高度、邻域、射线、空间索引 | 已迁移（`NavigationQuery` / `NavigationSpatialQuery`） |
| 四 4.3 | 多边形 A*、节点池、优先队列、过滤器、部分路径 | 已迁移（`NavigationQuery` / `NavigationSearchPool` / `NavigationSearchQueue`） |
| 四 4.4 | Portal / Funnel / 拐点 / 特殊通行段拆分 | 已迁移（`FunnelPathBuilder` + `NavigationQuery`） |
| 五 | Tile Cache / Dynamic / Crowd / Extras / Demo | 按文档不迁移或暂缓 |
| 六 6.1 | 网格注册与区域管理 | 已实现（`NavigationMeshRegistry`，独立实现） |
| 六 6.2 | 异步构建与寻路、主线程发布、版本校验、取消 | 已实现（`NavigationTaskScheduler`，独立实现） |
| 六 6.3 | 二进制持久化与格式版本 | 已实现（`NavigationMeshSerializer`，独立实现） |
| 六 6.4 | API 门面 | 已实现（`NavigationAPI`） |
| 六 6.5 | 路径表现与调试数据 | 已实现数据层（`NavigationDebugRenderer`），渲染仍在客户端 |
| 七 | PolyNav 节点图 / 节点 A* / MoveControl / 门扫描 | 未迁移（符合文档） |
| 八 | Geometry Snapshot / Agent Profile / Traversal / 动态障碍 / 移动执行 | 已实现 |
| 九 | 统一路径结构、路径评估、行动点与距离解耦 | 已实现（`NavigationPath` / `NavigationPathEvaluator`） |
| 十 | 命名映射、ArrayList 约定、Minecraft 类型隔离 | 已执行 |
| 十二 | 许可证与来源记录 | `LICENSE-Recast4j.txt`、`THIRD_PARTY_NOTICES.md` |

## 接入 MineCrpg 的边界

1. **世界几何**：实现 `MinecraftGeometryBridge`
   - `sectionSize()` 返回 16；
   - `collectSectionBoxes(SectionCoordinate)` 读取 `Level` 的 `BlockState` / `VoxelShape`，转换成 `GeometryBox`；
   - 方块变化时调用 `GeometryInvalidationHandler.markDirty(...)`。
2. **构建**：主线程 `provider.capture(bounds)` 得到不可变 `GeometrySnapshot`，交给 `NavigationTaskScheduler.submitBuild(...)`。
3. **网格注册**：构建结果通过 `NavigationMeshRegistry.register(dimensionId, profileId, mesh)` 发布。
4. **寻路**：`NavigationAPI.findPath(...)` 或 `NavigationController`；RPG 角色状态保存在 `NavigationAgent`，不与 `MobEntity` 绑定。
5. **表现**：`NavigationDebugRenderer` 输出的线段 / 点交给现有 `PathPreviewRenderer`，不引入新的渲染框架。
6. **特殊通行**：门、梯子、跳跃点实现 `TraversalProvider` / `TraversalDefinition` 并注册到 `TraversalRegistry`，不做方块类型扫描。

## 当前局限

- 跨 Tile 邻接按公共切面上的“一维区间重叠”配对，一条很长的边界边只与重叠最多的相邻边建立一条链接；需要更细的接缝时，应在构建时控制 `maxEdgeLength`。
- Tile 级重建已提供原子替换与 Salt 失效，但依赖图与重建优先级仍未实现（`SectionTileIndex` 只做定位）。
- Layer 区域划分、Detour Tile Cache、Crowd 按文档暂缓。
- 持久化格式版本为 1，字段变更时需递增版本并保留旧版读取分支；跨 Tile 链接不写入磁盘，加载后按几何重建。
