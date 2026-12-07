package com.mantodea.minecrpg.navigation.demo;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import com.mantodea.minecrpg.navigation.api.NavigationAPI;
import com.mantodea.minecrpg.navigation.build.NavigationBuildConfig;
import com.mantodea.minecrpg.navigation.build.NavigationBuildPipeline;
import com.mantodea.minecrpg.navigation.debug.NavigationDebugRenderer;
import com.mantodea.minecrpg.navigation.geometry.GeometryBounds;
import com.mantodea.minecrpg.navigation.geometry.GeometrySnapshot;
import com.mantodea.minecrpg.navigation.geometry.GeometrySnapshotBuilder;
import com.mantodea.minecrpg.navigation.geometry.NavigationBounds;
import com.mantodea.minecrpg.navigation.mesh.NavigationLink;
import com.mantodea.minecrpg.navigation.mesh.NavigationMesh;
import com.mantodea.minecrpg.navigation.mesh.NavigationMeshRegistry;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygon;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygonRef;
import com.mantodea.minecrpg.navigation.mesh.NavigationTile;
import com.mantodea.minecrpg.navigation.mesh.NavigationVertex;
import com.mantodea.minecrpg.navigation.obstacle.DynamicObstacle;
import com.mantodea.minecrpg.navigation.obstacle.DynamicObstacleRegistry;
import com.mantodea.minecrpg.navigation.obstacle.MovementCollisionValidator;
import com.mantodea.minecrpg.navigation.query.DefaultNavigationQueryFilter;
import com.mantodea.minecrpg.navigation.query.NavigationPath;
import com.mantodea.minecrpg.navigation.query.NavigationPoint;
import com.mantodea.minecrpg.navigation.query.NavigationQuery;
import com.mantodea.minecrpg.navigation.query.NavigationQueryStatus;
import com.mantodea.minecrpg.navigation.query.NavigationSegmentType;
import com.mantodea.minecrpg.navigation.runtime.NavigationAgent;
import com.mantodea.minecrpg.navigation.runtime.NavigationAgentProfile;
import com.mantodea.minecrpg.navigation.runtime.NavigationBuildRequest;
import com.mantodea.minecrpg.navigation.runtime.NavigationMovementExecutor;
import com.mantodea.minecrpg.navigation.runtime.NavigationPathEvaluator;
import com.mantodea.minecrpg.navigation.runtime.NavigationTaskScheduler;
import com.mantodea.minecrpg.navigation.storage.NavigationMeshSerializer;
import com.mantodea.minecrpg.navigation.storage.NavigationMeshStorage;
import com.mantodea.minecrpg.navigation.storage.NavigationStorageKey;
import com.mantodea.minecrpg.navigation.storage.SectionTileIndex;
import com.mantodea.minecrpg.navigation.traversal.JumpTraversalDefinition;
import com.mantodea.minecrpg.navigation.traversal.LadderTraversalDefinition;
import com.mantodea.minecrpg.navigation.traversal.TraversalLink;
import com.mantodea.minecrpg.navigation.traversal.TraversalRegistry;
import com.mantodea.minecrpg.navigation.world.ChunkGeometryCache;
import com.mantodea.minecrpg.navigation.world.GeometryBox;
import com.mantodea.minecrpg.navigation.world.GeometryInvalidationHandler;
import com.mantodea.minecrpg.navigation.world.MinecraftGeometryBridge;
import com.mantodea.minecrpg.navigation.world.MinecraftGeometryProvider;
import com.mantodea.minecrpg.navigation.world.SectionCoordinate;

/**
 * 导航库端到端自检。
 *
 * 按迁移文档的阶段顺序验证：几何 -> 体素化 -> 高度场 -> 区域 -> 轮廓 -> 多边形 -> Detail Mesh
 * -> 查询 -> 特殊通行 -> 动态障碍 -> 调度 -> 存储 -> 调试数据。
 */
public final class NavigationSelfTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        var profile = NavigationAgentProfile.humanoid("humanoid");
        var config = profile.buildConfig();

        var snapshot = buildScene();
        var bounds = new NavigationBounds(0.0f, 0.0f, 0.0f, 32.0f, 6.0f, 32.0f);

        var tile = new NavigationBuildPipeline().build(snapshot, bounds, config, profile.id(), 0, 0, 4);

        check("流水线生成多边形", tile.polygonCount() > 0, "polygons=" + tile.polygonCount());
        check("流水线生成 Detail Mesh", tile.details().size() > 0, "details=" + tile.details().size());
        check("多边形邻接已建立", countLinks(tile) > 0, "links=" + countLinks(tile));

        var mesh = new NavigationMesh();

        mesh.addTile(tile);

        var filter = new DefaultNavigationQueryFilter();
        var query = new NavigationQuery(mesh);

        var extents = new float[] {2.0f, 4.0f, 2.0f};
        var start = new float[] {2.0f, 1.0f, 2.0f};
        var goal = new float[] {23.0f, 2.0f, 23.0f};

        var startRef = query.findNearestPolygon(mesh, start, extents, filter);
        var goalRef = query.findNearestPolygon(mesh, goal, extents, filter);

        check("最近多边形查询", NavigationPolygonRef.isValid(startRef) && NavigationPolygonRef.isValid(goalRef),
            "start=" + startRef + " goal=" + goalRef);

        var height = query.getPolygonHeight(startRef, start);

        check("地面高度查询", Math.abs(height - 1.0f) <= 0.05f, "height=" + height);

        var closest = query.closestPointOnPolygon(startRef, new float[] {2.2f, 6.0f, 2.2f});

        check("最近点查询", closest != null && Math.abs(closest.y() - 1.0f) <= 0.05f, "closest=" + closest);

        var hit = query.raycast(startRef, start, new float[] {13.0f, 1.0f, 2.0f}, filter);

        check("NavMesh 射线命中墙体", hit.hit() && hit.hitWall(), "hit=" + hit.point());

        var path = query.findPath(start, goal, extents, filter);

        check("跨墙到达高台", path.status() == NavigationQueryStatus.SUCCESS, "status=" + path.status());
        check("路径终点落在高台高度", path.end() != null && Math.abs(path.end().y() - 2.0f) <= 0.1f,
            "end=" + path.end());
        check("路径绕过墙体", crossesWallAtGap(path), "points=" + path.points().size());

        var corridor = query.findCorridor(startRef, goalRef, filter);

        check("多边形通道查询", corridor.size() >= 2, "corridor=" + corridor.size());

        var evaluation = new NavigationPathEvaluator().evaluate(
            path,
            newAgent(profile, start, 5.0f),
            com.mantodea.minecrpg.navigation.runtime.NavigationMovementMode.TURN_BASED
        );

        check("行动点评估限制可达点", evaluation.reachablePointIndex() < path.points().size() - 1,
            "reachable=" + evaluation.reachablePointIndex() + " points=" + path.points().size());

        var exploration = new NavigationPathEvaluator().evaluate(
            path,
            newAgent(profile, start, 5.0f),
            com.mantodea.minecrpg.navigation.runtime.NavigationMovementMode.EXPLORATION
        );

        check("探索模式忽略行动点", exploration.reachablePointIndex() == path.points().size() - 1,
            "reachable=" + exploration.reachablePointIndex());

        var executor = new NavigationMovementExecutor();
        var agent = newAgent(profile, start, 100.0f);

        executor.start(agent, path);

        for (var step = 0; step < 2000 && !executor.finished(); step++)
            executor.tick(4.0f, 0.05f);

        check("移动执行器完成路径", executor.finished() && !executor.stuck(),
            "position=" + agent.position() + " stuck=" + executor.stuck());

        check("调试渲染数据", new NavigationDebugRenderer().renderMesh(mesh, 0.05f).lineCount() > 0
            && new NavigationDebugRenderer().renderPath(path, 0.05f).pointCount() > 0, "");

        verifyTraversal(profile);
        verifyObstacles(path);
        verifySerialization(mesh, config, path);
        verifyScheduler(snapshot, bounds, config, profile, query);
        verifyWorldProvider();
        verifyTiledBuild(snapshot, config, profile);
        verifySectionIndex();

        System.out.println();
        System.out.println("ALL CHECKS PASSED (" + checks + ")");
    }

    private static GeometrySnapshot buildScene() {
        var builder = new GeometrySnapshotBuilder();

        // 32x32 地板，表面高度 1
        builder.addBox(0.0f, 0.0f, 0.0f, 32.0f, 1.0f, 32.0f);

        // 半堵墙：z 0..16 被挡住，z 16..32 留出通道
        builder.addBox(10.0f, 1.0f, 0.0f, 11.0f, 3.0f, 16.0f);

        // 一格高台（可直接爬升，不触发特殊通行）
        builder.addBox(20.0f, 1.0f, 20.0f, 26.0f, 2.0f, 26.0f);

        return builder.build(9L);
    }

    private static int countLinks(NavigationTile tile) {
        var total = 0;

        for (var polygon : tile.polygons())
            total += polygon.links().size();

        return total;
    }

    private static NavigationAgent newAgent(NavigationAgentProfile profile, float[] position, float budget) {
        var agent = new NavigationAgent(1L, profile, new NavigationPoint(position[0], position[1], position[2]));

        agent.setMovementBudget(budget);

        return agent;
    }

    /**
     * 校验路径没有从 z < 16 的位置穿过墙体（墙面位于 x = 10..11）。
     */
    private static boolean crossesWallAtGap(NavigationPath path) {
        var points = path.points();

        for (var index = 1; index < points.size(); index++) {
            var previous = points.get(index - 1);
            var current = points.get(index);

            if ((previous.x() < 10.5f) == (current.x() < 10.5f))
                continue;

            var t = (10.5f - previous.x()) / (current.x() - previous.x());
            var crossingZ = previous.z() + (current.z() - previous.z()) * t;

            if (crossingZ < 16.0f)
                return false;
        }

        return true;
    }

    /**
     * 迁移文档 4.4 / 8.3：特殊通行段必须与普通地面段分离。
     */
    private static void verifyTraversal(NavigationAgentProfile profile) {
        var tile = new NavigationTile(
            0,
            0,
            1,
            new GeometryBounds(0.0f, 0.0f, 0.0f, 4.0f, 3.0f, 2.0f),
            profile.id(),
            1L
        );

        tile.addVertex(new NavigationVertex(0.0f, 1.0f, 0.0f));
        tile.addVertex(new NavigationVertex(2.0f, 1.0f, 0.0f));
        tile.addVertex(new NavigationVertex(2.0f, 1.0f, 2.0f));
        tile.addVertex(new NavigationVertex(0.0f, 1.0f, 2.0f));
        tile.addVertex(new NavigationVertex(4.0f, 1.0f, 0.0f));
        tile.addVertex(new NavigationVertex(4.0f, 1.0f, 2.0f));

        var left = new NavigationPolygon(0, new int[] {0, 1, 2, 3}, NavigationBuildConfig.GROUND_AREA, 0, 1);
        var right = new NavigationPolygon(1, new int[] {1, 4, 5, 2}, NavigationBuildConfig.GROUND_AREA, 0, 1);

        left.addLink(new NavigationLink(NavigationPolygonRef.pack(0, 1, 1), 1));
        right.addLink(new NavigationLink(NavigationPolygonRef.pack(0, 0, 1), 3));

        tile.addPolygon(left);
        tile.addPolygon(right);

        var mesh = new NavigationMesh();

        mesh.addTile(tile);

        var registry = new TraversalRegistry();

        registry.registerDefinition(new LadderTraversalDefinition());
        registry.registerDefinition(new JumpTraversalDefinition());
        registry.addLink(new TraversalLink(
            7L,
            new NavigationPoint(2.0f, 1.0f, 0.0f),
            new NavigationPoint(2.0f, 1.0f, 2.0f),
            LadderTraversalDefinition.ID
        ));

        var query = new NavigationQuery(mesh, registry);
        var path = query.findPath(
            NavigationPolygonRef.pack(0, 0, 1),
            NavigationPolygonRef.pack(0, 1, 1),
            new float[] {0.5f, 1.0f, 0.5f},
            new float[] {3.5f, 1.0f, 0.5f},
            new DefaultNavigationQueryFilter(),
            null
        );

        var traversalSegments = 0;

        for (var segment : path.segments())
            if (segment.type() == NavigationSegmentType.TRAVERSAL)
                traversalSegments++;

        check("特殊通行段与地面段分离", traversalSegments == 1 && path.segments().size() >= 2,
            "segments=" + path.segments().size() + " traversal=" + traversalSegments);
    }

    /**
     * 迁移文档 8.4：动态障碍不进入静态网格，只在移动校验阶段参与。
     */
    private static void verifyObstacles(NavigationPath path) {
        var registry = new DynamicObstacleRegistry();
        var validator = new MovementCollisionValidator(registry);
        var segment = new float[][] {{0.0f, 1.0f, 0.0f}, {4.0f, 1.0f, 0.0f}};

        check("无障碍时移动通过", validator.isSegmentClear(segment[0], segment[1], 0.3f), "");

        var obstacle = new DynamicObstacle(
            1,
            new GeometryBounds(1.0f, 0.0f, -1.0f, 2.0f, 2.0f, 1.0f),
            DynamicObstacle.Shape.CUBOID,
            "actor",
            true,
            true
        );

        registry.add(obstacle);

        check("动态障碍阻断移动", !validator.isSegmentClear(segment[0], segment[1], 0.3f), "");

        registry.remove(1);

        check("移除障碍后恢复通行", validator.isSegmentClear(segment[0], segment[1], 0.3f)
            && validator.isPathClear(path, 0.3f), "");
    }

    private static void verifySerialization(
        NavigationMesh mesh,
        NavigationBuildConfig config,
        NavigationPath path
    ) throws IOException {
        var directory = Files.createTempDirectory("minecrpg-navigation-test");
        var storage = new NavigationMeshStorage(directory);
        var key = new NavigationStorageKey("minecraft:overworld", 0, 0, "humanoid");

        storage.save(mesh, key, config);

        check("网格已写入磁盘", storage.exists(key), storage.pathFor(key).toString());

        var loaded = storage.load(key);

        check("反序列化恢复多边形", loaded.totalPolygonCount() == mesh.totalPolygonCount(),
            "loaded=" + loaded.totalPolygonCount());

        var serializer = new NavigationMeshSerializer();
        var bytes = serializer.serialize(mesh, config);
        var roundtrip = serializer.deserialize(bytes);

        check("二进制往返保持顶点数", roundtrip.tile(0).vertexCount() == mesh.tile(0).vertexCount(),
            "bytes=" + bytes.length);

        var query = new NavigationQuery(loaded);
        var reloadedPath = query.findPath(
            new float[] {2.0f, 1.0f, 2.0f},
            new float[] {23.0f, 2.0f, 23.0f},
            new float[] {2.0f, 4.0f, 2.0f},
            new DefaultNavigationQueryFilter()
        );

        check("反序列化网格可寻路", reloadedPath.status() == NavigationQueryStatus.SUCCESS,
            "status=" + reloadedPath.status() + " distance=" + reloadedPath.totalDistance());

        check("原始路径非空", !path.isEmpty(), "");
    }

    /**
     * 迁移文档 6.2：异步构建 + 主线程发布 + 版本校验。
     */
    private static void verifyScheduler(
        GeometrySnapshot snapshot,
        NavigationBounds bounds,
        NavigationBuildConfig config,
        NavigationAgentProfile profile,
        NavigationQuery query
    ) throws InterruptedException {
        var latch = new CountDownLatch(1);
        var polygons = new int[1];

        try (var scheduler = new NavigationTaskScheduler(2, Runnable::run, () -> snapshot.geometryVersion())) {
            var request = new NavigationBuildRequest(
                snapshot,
                bounds,
                config,
                profile.id(),
                0,
                0,
                5,
                snapshot.geometryVersion()
            );

            scheduler.submitBuild(request, result -> {
                polygons[0] = result.tile().polygonCount();

                latch.countDown();
            }, error -> latch.countDown());

            var completed = latch.await(10, TimeUnit.SECONDS);

            check("异步构建任务完成", completed, completed ? "callback=ok" : "timeout");
        }

        check("异步构建产出网格", polygons[0] > 0, "polygons=" + polygons[0]);
        check("已发布网格可查询", query.mesh().totalPolygonCount() > 0, "");
    }

    /**
     * 迁移文档 3.1 / 8.1：Minecraft 适配层只通过桥接接口提供方块碰撞箱。
     */
    private static void verifyWorldProvider() {
        var bridge = new MinecraftGeometryBridge() {
            @Override
            public int sectionSize() {
                return 16;
            }

            @Override
            public ArrayList<GeometryBox> collectSectionBoxes(SectionCoordinate section) {
                var boxes = new ArrayList<GeometryBox>();

                if (section.y() != 0)
                    return boxes;

                var originX = section.x() * 16.0f;

                boxes.add(new GeometryBox(originX, 0.0f, 0.0f, originX + 16.0f, 1.0f, 16.0f));

                return boxes;
            }
        };

        var invalidation = new GeometryInvalidationHandler();
        var cache = new ChunkGeometryCache(8);
        var provider = new MinecraftGeometryProvider(bridge, cache, invalidation);
        var snapshot = provider.capture(new NavigationBounds(0.0f, 0.0f, 0.0f, 32.0f, 4.0f, 16.0f));

        check("Section 几何采集", !snapshot.isEmpty() && snapshot.totalTriangles() > 0,
            "triangles=" + snapshot.totalTriangles());
        check("Section 缓存命中", cache.size() == 2, "cache=" + cache.size());

        var version = invalidation.version();

        invalidation.markDirty(new SectionCoordinate(0, 0, 0));

        var refreshed = provider.capture(new NavigationBounds(0.0f, 0.0f, 0.0f, 32.0f, 4.0f, 16.0f));

        check("几何失效刷新版本", invalidation.version() == version + 1 && refreshed.geometryVersion() == version + 1,
            "version=" + refreshed.geometryVersion());

        var registry = new NavigationMeshRegistry();

        registry.register("minecraft:overworld", "humanoid", new NavigationMesh());

        var api = new NavigationAPI(registry);

        check("API 门面注册表", api.getMeshAt("minecraft:overworld", NavigationAgentProfile.humanoid("humanoid")) != null, "");
    }

    /**
     * 迁移文档 3.1 / 4.1 / 6.2：分块构建、跨 Tile 邻接、Tile 替换与旧引用失效。
     */
    private static void verifyTiledBuild(
        GeometrySnapshot snapshot,
        NavigationBuildConfig config,
        NavigationAgentProfile profile
    ) throws IOException {
        var pipeline = new NavigationBuildPipeline();
        var leftBounds = new NavigationBounds(0.0f, 0.0f, 0.0f, 16.0f, 6.0f, 32.0f);
        var rightBounds = new NavigationBounds(16.0f, 0.0f, 0.0f, 32.0f, 6.0f, 32.0f);

        var left = pipeline.build(snapshot, leftBounds, config, profile.id(), 0, 0, 1);
        var right = pipeline.build(snapshot, rightBounds, config, profile.id(), 1, 0, 1);

        check("分块边界裁剪", left.bounds().maxX() == 16.0f && right.bounds().minX() == 16.0f,
            left.bounds() + " / " + right.bounds());

        var mesh = new NavigationMesh();

        mesh.addTile(left);
        mesh.addTile(right);
        mesh.rebuildCrossTileLinks();

        var crossLinks = countCrossTileLinks(mesh);

        check("跨 Tile 邻接建立", crossLinks > 0, "crossLinks=" + crossLinks);

        var filter = new DefaultNavigationQueryFilter();
        var query = new NavigationQuery(mesh);
        var extents = new float[] {2.0f, 4.0f, 2.0f};
        var start = new float[] {2.0f, 1.0f, 8.0f};
        var end = new float[] {28.0f, 1.0f, 8.0f};
        var path = query.findPath(start, end, extents, filter);

        check("跨 Tile 寻路", path.status() == NavigationQueryStatus.SUCCESS
            && path.end() != null && path.end().x() > 16.0f,
            "status=" + path.status() + " end=" + path.end());

        verifyMultiTileSerialization(mesh, config, filter);

        // 局部重建：新 Tile 的 Salt 变化必须让旧引用失效（迁移文档 4.1）。
        var oldRef = mesh.polygonRef(0, 0);
        var replacement = pipeline.build(snapshot, leftBounds, config, profile.id(), 0, 0, 2);

        check("Tile 原子替换", mesh.replaceTile(replacement), "tile=" + replacement.tileX() + "," + replacement.tileZ());
        check("旧引用经 Salt 失效", mesh.tileByRef(oldRef) == null, "oldRef=" + oldRef);

        var replacedPath = query.findPath(start, end, extents, filter);

        check("替换后仍可跨 Tile 寻路", replacedPath.status() == NavigationQueryStatus.SUCCESS,
            "status=" + replacedPath.status());

        var removed = mesh.removeTile(1, 0);

        check("移除 Tile 后重排索引", removed != null && mesh.tileCount() == 1
            && mesh.polygonRef(0, 0) != 0L, "tiles=" + mesh.tileCount());
    }

    private static int countCrossTileLinks(NavigationMesh mesh) {
        var total = 0;

        for (var tileIndex = 0; tileIndex < mesh.tileCount(); tileIndex++) {
            var tile = mesh.tile(tileIndex);

            for (var polygon : tile.polygons())
                for (var link : polygon.links())
                    if (NavigationPolygonRef.tileIndex(link.targetPolygonRef()) != tileIndex)
                        total++;
        }

        return total;
    }

    private static void verifyMultiTileSerialization(
        NavigationMesh mesh,
        NavigationBuildConfig config,
        DefaultNavigationQueryFilter filter
    ) throws IOException {
        var serializer = new NavigationMeshSerializer();
        var bytes = serializer.serialize(mesh, config);
        var loaded = serializer.deserialize(bytes);
        var crossLinks = countCrossTileLinks(loaded);

        check("多 Tile 二进制往返", loaded.tileCount() == mesh.tileCount() && crossLinks > 0,
            "tiles=" + loaded.tileCount() + " crossLinks=" + crossLinks);

        var query = new NavigationQuery(loaded);
        var path = query.findPath(
            new float[] {2.0f, 1.0f, 8.0f},
            new float[] {28.0f, 1.0f, 8.0f},
            new float[] {2.0f, 4.0f, 2.0f},
            filter
        );

        check("反序列化多 Tile 可跨边界寻路", path.status() == NavigationQueryStatus.SUCCESS
            && path.end() != null && path.end().x() > 16.0f, "end=" + path.end());
    }

    /**
     * 迁移文档 6.1 / 6.2：Section 变更需要能定位到受影响的 Tile。
     */
    private static void verifySectionIndex() {
        var index = new SectionTileIndex();
        var key = new NavigationStorageKey("minecraft:overworld", 0, 0, "humanoid");

        index.bind(new NavigationBounds(0.0f, 0.0f, 0.0f, 16.0f, 4.0f, 32.0f), 16, key);

        var first = index.tilesFor(new SectionCoordinate(0, 0, 0));
        var second = index.tilesFor(new SectionCoordinate(0, 0, 1));
        var untouched = index.tilesFor(new SectionCoordinate(1, 0, 0));

        check("Section → Tile 依赖索引", first.size() == 1 && second.size() == 1 && untouched.isEmpty(),
            "sections=" + index.sectionCount() + " tiles=" + index.boundTileCount());

        index.unbind(key);

        check("解除 Section 绑定", index.boundTileCount() == 0 && index.tilesFor(new SectionCoordinate(0, 0, 0)).isEmpty(),
            "sections=" + index.sectionCount());
    }

    private static void check(String name, boolean condition, String detail) {
        checks++;

        if (!condition)
            throw new IllegalStateException("CHECK FAILED: " + name + (detail.isEmpty() ? "" : " (" + detail + ")"));

        System.out.println("PASS  " + name + (detail.isEmpty() ? "" : "  [" + detail + "]"));
    }
}
