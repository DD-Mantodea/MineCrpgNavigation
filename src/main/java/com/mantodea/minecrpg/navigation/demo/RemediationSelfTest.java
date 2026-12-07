package com.mantodea.minecrpg.navigation.demo;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.build.CompactHeightfield;
import com.mantodea.minecrpg.navigation.build.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.build.Heightfield;
import com.mantodea.minecrpg.navigation.build.HeightfieldFilter;
import com.mantodea.minecrpg.navigation.build.NavigationBuildConfig;
import com.mantodea.minecrpg.navigation.build.NavigationBuildPipeline;
import com.mantodea.minecrpg.navigation.geometry.GeometrySnapshot;
import com.mantodea.minecrpg.navigation.geometry.GeometrySnapshotBuilder;
import com.mantodea.minecrpg.navigation.geometry.NavigationBounds;
import com.mantodea.minecrpg.navigation.mesh.NavigationLink;
import com.mantodea.minecrpg.navigation.mesh.NavigationMesh;
import com.mantodea.minecrpg.navigation.mesh.NavigationMeshPublisher;
import com.mantodea.minecrpg.navigation.mesh.NavigationMeshSnapshot;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygon;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygonRef;
import com.mantodea.minecrpg.navigation.mesh.NavigationTile;
import com.mantodea.minecrpg.navigation.query.DefaultNavigationQueryFilter;
import com.mantodea.minecrpg.navigation.query.FunnelPathBuilder;
import com.mantodea.minecrpg.navigation.query.NavigationPath;
import com.mantodea.minecrpg.navigation.query.NavigationPathSegment;
import com.mantodea.minecrpg.navigation.query.NavigationPoint;
import com.mantodea.minecrpg.navigation.query.NavigationPortal;
import com.mantodea.minecrpg.navigation.query.NavigationQuery;
import com.mantodea.minecrpg.navigation.query.NavigationQueryStatus;
import com.mantodea.minecrpg.navigation.runtime.NavigationAgentProfile;
import com.mantodea.minecrpg.navigation.runtime.NavigationBuildRequest;
import com.mantodea.minecrpg.navigation.runtime.NavigationTaskScheduler;

/**
 * 审查整改回归测试（对应《实现审查与整改文档》阶段 A / E）。
 *
 * 覆盖：
 * - N-01 Funnel 终点退化 Portal（含通道包含性校验）；
 * - N-02 Tile 重排、替换、删除后的内部 / 跨 Tile 引用一致性；
 * - N-03 CompactHeightfield 连接的双向一致性、合法性与确定性。
 *
 * 与 NavigationSelfTest 分开运行，便于按测试分层定位问题。
 */
public final class RemediationSelfTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        funnelSuite();
        tileReindexSuite();
        compactConnectionSuite();
        ledgeSuite();
        erosionSuite();
        regionSuite();
        detailSuite();
        immutabilitySuite();
        schedulerSuite();
        seamSuite();
        concurrencySuite();

        System.out.println();
        System.out.println("ALL REMEDIATION CHECKS PASSED (" + checks + ")");
    }

    // ------------------------------------------------------------------
    // N-01 Funnel
    // ------------------------------------------------------------------

    private static void funnelSuite() {
        var builder = new FunnelPathBuilder();

        // 1. 完全直线的通道
        var straight = new ArrayList<NavigationPortal>();

        straight.add(portal(1.0f, 0.0f, 2.0f));
        straight.add(portal(2.0f, 0.0f, 2.0f));
        straight.add(portal(3.0f, 0.0f, 2.0f));

        var straightSegment = builder.build(point(0.0f, 1.0f), point(4.0f, 1.0f), straight);

        check("N-01 直线通道不产生多余拐点", straightSegment.points().size() == 2,
            "points=" + straightSegment.points().size());
        check("N-01 直线通道包含性", insideCorridor(straightSegment.points(), straight, 1.0E-3f), "");

        // 2. 终点位于漏斗左边界之外（通道向 -z 折，直线必然出界）
        var leftBend = new ArrayList<NavigationPortal>();

        leftBend.add(portal(1.0f, 0.0f, 2.0f));
        leftBend.add(portal(2.0f, -2.0f, -1.0f));

        var leftSegment = builder.build(point(0.0f, 1.0f), point(3.0f, -1.5f), leftBend);

        check("N-01 左边界外终点产生拐点", leftSegment.points().size() >= 3,
            "points=" + leftSegment.points().size());
        check("N-01 左边界外终点包含性", insideCorridor(leftSegment.points(), leftBend, 1.0E-3f), "");

        // 3. 终点位于漏斗右边界之外（镜像）
        var rightBend = new ArrayList<NavigationPortal>();

        rightBend.add(portal(1.0f, 0.0f, 2.0f));
        rightBend.add(portal(2.0f, 3.0f, 4.0f));

        var rightSegment = builder.build(point(0.0f, 1.0f), point(3.0f, 3.5f), rightBend);

        check("N-01 右边界外终点产生拐点", rightSegment.points().size() >= 3,
            "points=" + rightSegment.points().size());
        check("N-01 右边界外终点包含性", insideCorridor(rightSegment.points(), rightBend, 1.0E-3f), "");

        // 4. 通道连续收紧
        var tightening = new ArrayList<NavigationPortal>();

        tightening.add(portal(1.0f, -3.0f, 3.0f));
        tightening.add(portal(2.0f, -2.0f, 2.0f));
        tightening.add(portal(3.0f, -1.0f, 1.0f));

        var tighteningSegment = builder.build(point(0.0f, 0.0f), point(4.0f, 0.0f), tightening);

        check("N-01 连续收紧通道", insideCorridor(tighteningSegment.points(), tightening, 1.0E-3f),
            "points=" + tighteningSegment.points().size());

        // 5. 多个连续拐点
        var zigzag = new ArrayList<NavigationPortal>();

        zigzag.add(portal(1.0f, -1.0f, 1.0f));
        zigzag.add(portal(2.0f, 2.0f, 4.0f));
        zigzag.add(portal(3.0f, -4.0f, -2.0f));
        zigzag.add(portal(4.0f, 1.0f, 3.0f));

        var zigzagSegment = builder.build(point(0.0f, 0.0f), point(5.0f, 2.0f), zigzag);

        check("N-01 多拐点通道", zigzagSegment.points().size() >= 4
            && insideCorridor(zigzagSegment.points(), zigzag, 1.0E-3f),
            "points=" + zigzagSegment.points().size());

        // 6. 零长度 Portal
        var degenerate = new ArrayList<NavigationPortal>();

        degenerate.add(new NavigationPortal(point(1.0f, 1.0f), point(1.0f, 1.0f)));

        var degenerateSegment = builder.build(point(0.0f, 1.0f), point(2.0f, 1.0f), degenerate);

        check("N-01 零长度 Portal", degenerateSegment.points().size() == 2
            && near(degenerateSegment.points().get(1), point(2.0f, 1.0f)),
            "points=" + degenerateSegment.points().size());

        // 7. 起点与终点相同
        var samePoint = builder.build(point(1.0f, 1.0f), point(1.0f, 1.0f), new ArrayList<>());

        check("N-01 起终点重合", samePoint.points().size() == 1, "points=" + samePoint.points().size());

        // 8. 多个近似共线 Portal
        var collinear = new ArrayList<NavigationPortal>();

        collinear.add(portal(1.0f, 0.0f, 2.0f));
        collinear.add(portal(2.0f, 0.0001f, 2.0001f));
        collinear.add(portal(3.0f, -0.0001f, 1.9999f));

        var collinearSegment = builder.build(point(0.0f, 1.0f), point(4.0f, 1.0f), collinear);

        check("N-01 近似共线 Portal 不抖动", collinearSegment.points().size() <= 3
            && insideCorridor(collinearSegment.points(), collinear, 2.0E-3f),
            "points=" + collinearSegment.points().size());

        // 重复构建结果稳定
        var repeat = builder.build(point(0.0f, 1.0f), point(4.0f, 1.0f), collinear);

        check("N-01 相同输入输出稳定", samePoints(collinearSegment.points(), repeat.points()), "");
    }

    private static NavigationPortal portal(float x, float minZ, float maxZ) {
        return new NavigationPortal(point(x, minZ), point(x, maxZ));
    }

    private static NavigationPoint point(float x, float z) {
        return new NavigationPoint(x, 0.0f, z);
    }

    private static boolean near(NavigationPoint left, NavigationPoint right) {
        return left.distance(right) <= 1.0E-3f;
    }

    private static boolean samePoints(ArrayList<NavigationPoint> left, ArrayList<NavigationPoint> right) {
        if (left.size() != right.size())
            return false;

        for (var index = 0; index < left.size(); index++)
            if (!near(left.get(index), right.get(index)))
                return false;

        return true;
    }

    /**
     * 通道包含性校验：把路径按 x 采样，与相邻 Portal 的 z 区间做线性插值比较。
     */
    private static boolean insideCorridor(
        ArrayList<NavigationPoint> points,
        ArrayList<NavigationPortal> portals,
        float tolerance
    ) {
        if (portals.isEmpty())
            return true;

        for (var index = 1; index < points.size(); index++) {
            var start = points.get(index - 1);
            var end = points.get(index);

            for (var sample = 0; sample <= 20; sample++) {
                var t = sample / 20.0f;
                var x = start.x() + (end.x() - start.x()) * t;
                var z = start.z() + (end.z() - start.z()) * t;
                var allowed = intervalAt(portals, x);

                if (z < allowed[0] - tolerance || z > allowed[1] + tolerance)
                    return false;
            }
        }

        return true;
    }

    private static float[] intervalAt(ArrayList<NavigationPortal> portals, float x) {
        var first = portals.get(0);
        var last = portals.get(portals.size() - 1);

        if (x <= first.left().x())
            return new float[] {minimum(first), maximum(first)};

        if (x >= last.left().x())
            return new float[] {minimum(last), maximum(last)};

        for (var index = 0; index < portals.size() - 1; index++) {
            var left = portals.get(index);
            var right = portals.get(index + 1);

            if (x < left.left().x() || x > right.left().x())
                continue;

            var span = right.left().x() - left.left().x();
            var t = span <= 1.0E-6f ? 0.0f : (x - left.left().x()) / span;

            return new float[] {
                minimum(left) + (minimum(right) - minimum(left)) * t,
                maximum(left) + (maximum(right) - maximum(left)) * t
            };
        }

        return new float[] {minimum(last), maximum(last)};
    }

    private static float minimum(NavigationPortal portal) {
        return Math.min(portal.left().z(), portal.right().z());
    }

    private static float maximum(NavigationPortal portal) {
        return Math.max(portal.left().z(), portal.right().z());
    }

    // ------------------------------------------------------------------
    // N-02 Tile 重排
    // ------------------------------------------------------------------

    private static void tileReindexSuite() {
        var profile = NavigationAgentProfile.humanoid("humanoid");
        var config = profile.buildConfig();
        var snapshot = threeTileFloor();
        var pipeline = new NavigationBuildPipeline();
        var bounds = new ArrayList<NavigationBounds>();

        for (var index = 0; index < 3; index++)
            bounds.add(new NavigationBounds(index * 16.0f, 0.0f, 0.0f, (index + 1) * 16.0f, 4.0f, 16.0f));

        var mesh = new NavigationMesh();
        var tiles = new ArrayList<NavigationTile>();

        for (var index = 0; index < 3; index++) {
            var tile = pipeline.build(snapshot, bounds.get(index), config, profile.id(), index, 0, 1);

            tiles.add(tile);
            mesh.addTile(tile);
        }

        mesh.rebuildCrossTileLinks();

        check("N-02 三 Tile 跨边界邻接", countCrossTileLinks(mesh) >= 4, "cross=" + countCrossTileLinks(mesh));

        var filter = new DefaultNavigationQueryFilter();
        var query = new NavigationQuery(mesh);
        var extents = new float[] {2.0f, 4.0f, 2.0f};
        var start = new float[] {2.0f, 1.0f, 8.0f};
        var end = new float[] {46.0f, 1.0f, 8.0f};

        check("N-02 三 Tile 寻路", query.findPath(start, end, extents, filter).status() == NavigationQueryStatus.SUCCESS,
            "");

        var aRef = mesh.polygonRef(0, 0);
        var bRef = mesh.polygonRef(1, 0);
        var cRef = mesh.polygonRef(2, 0);

        // 替换中间 Tile：Salt 必须变化，旧引用失效。
        var replacement = pipeline.build(snapshot, bounds.get(1), config, profile.id(), 1, 0, 99);

        check("N-02 替换中间 Tile", mesh.replaceTile(replacement), "");
        check("N-02 替换后旧引用失效", mesh.tileByRef(bRef) == null, "");
        check("N-02 替换后邻接无悬挂", countDanglingLinks(mesh) == 0, "dangling=" + countDanglingLinks(mesh));
        check("N-02 替换后仍可寻路",
            query.findPath(start, end, extents, filter).status() == NavigationQueryStatus.SUCCESS, "");

        // 删除中间 Tile：C 前移并换 Salt，旧引用必须全部失效，邻接重建且无悬挂。
        var removed = mesh.removeTile(1, 0);

        check("N-02 删除中间 Tile", removed != null && mesh.tileCount() == 2, "tiles=" + mesh.tileCount());
        check("N-02 位移 Tile 旧引用失效", mesh.tileByRef(cRef) == null, "");
        check("N-02 未位移 Tile 引用有效", mesh.tileByRef(aRef) != null, "");
        check("N-02 删除后无悬挂链接", countDanglingLinks(mesh) == 0, "dangling=" + countDanglingLinks(mesh));
        check("N-02 删除后内部邻接保持有效", internalLinksValid(mesh) == 0, "");
        check("N-02 删除后不连通", query.findPath(start, end, extents, filter).status() != NavigationQueryStatus.SUCCESS, "");

        // 删除首部 Tile
        var first = mesh.removeTile(0, 0);

        check("N-02 删除首部 Tile", first != null && mesh.tileCount() == 1, "tiles=" + mesh.tileCount());
        check("N-02 首部删除后无悬挂", countDanglingLinks(mesh) == 0, "");

        // 删除末尾（此时仅剩最后一块）
        var lastTile = mesh.tiles().isEmpty() ? null : mesh.tiles().get(0);

        if (lastTile != null)
            mesh.removeTile(lastTile.tileX(), lastTile.tileZ());

        check("N-02 删除末尾 Tile", mesh.tileCount() == 0, "tiles=" + mesh.tileCount());

        // 连续增删与重复重建
        for (var round = 0; round < 3; round++) {
            var loopMesh = new NavigationMesh();

            for (var index = 0; index < 3; index++)
                loopMesh.addTile(pipeline.build(snapshot, bounds.get(index), config, profile.id(), index, 0, 1));

            loopMesh.rebuildCrossTileLinks();
            loopMesh.removeTile(2, 0);
            loopMesh.removeTile(0, 0);
            loopMesh.rebuildCrossTileLinks();

            check("N-02 连续增删无悬挂 (round " + round + ")", countDanglingLinks(loopMesh) == 0,
                "tiles=" + loopMesh.tileCount());
        }
    }

    private static GeometrySnapshot threeTileFloor() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 48.0f, 1.0f, 16.0f);

        return builder.build(21L);
    }

    private static int countCrossTileLinks(NavigationMesh mesh) {
        var total = 0;

        for (var tileIndex = 0; tileIndex < mesh.tileCount(); tileIndex++) {
            var tile = mesh.tile(tileIndex);

            for (var polygon : tile.polygons())
                for (var link : polygon.links())
                    if (link.external())
                        total++;
        }

        return total;
    }

    /**
     * 悬挂链接：目标无法解析，或内部/跨 Tile 链接指向了错误的 Tile。
     */
    private static int countDanglingLinks(NavigationMesh mesh) {
        var invalid = 0;

        for (var tileIndex = 0; tileIndex < mesh.tileCount(); tileIndex++) {
            var tile = mesh.tile(tileIndex);

            for (var polygon : tile.polygons())
                for (var link : polygon.links()) {
                    if (mesh.polygon(link.targetPolygonRef()) == null) {
                        invalid++;

                        continue;
                    }

                    var targetTile = NavigationPolygonRef.tileIndex(link.targetPolygonRef());

                    if (!link.external() && targetTile != tileIndex)
                        invalid++;

                    if (link.external() && targetTile == tileIndex)
                        invalid++;
                }
        }

        return invalid;
    }

    private static int internalLinksValid(NavigationMesh mesh) {
        var invalid = 0;

        for (var tileIndex = 0; tileIndex < mesh.tileCount(); tileIndex++) {
            var tile = mesh.tile(tileIndex);

            for (var polygon : tile.polygons())
                for (var link : polygon.links())
                    if (!link.external()) {
                        var targetTile = NavigationPolygonRef.tileIndex(link.targetPolygonRef());
                        var targetPolygon = mesh.polygon(link.targetPolygonRef());

                        if (targetTile != tileIndex || targetPolygon == null)
                            invalid++;
                    }
        }

        return invalid;
    }

    // ------------------------------------------------------------------
    // N-03 CompactHeightfield 连接一致性
    // ------------------------------------------------------------------

    private static void compactConnectionSuite() {
        var profile = NavigationAgentProfile.humanoid("humanoid");
        var config = profile.buildConfig();

        verifyConnections("平地", flatScene(), config);
        verifyConnections("一格台阶", stepScene(), config);
        verifyConnections("多级平台", multiLevelScene(), config);
        verifyConnections("狭窄通道", corridorScene(), config);
        verifyConnections("悬空平台", floatingScene(), config);
    }

    private static void verifyConnections(String name, GeometrySnapshot snapshot, NavigationBuildConfig config) {
        var first = new CompactResult(snapshot, config);
        var invalid = first.builder.countAsymmetricConnections(first.compact);

        check("N-03 连接双向一致（" + name + "）", invalid == 0, "invalid=" + invalid);

        var signature = connectivitySignature(first.compact);
        var rebuilt = new CompactResult(snapshot, config);
        var rebuiltSignature = connectivitySignature(rebuilt.compact);

        check("N-03 连接与遍历顺序无关（" + name + "）", signature.equals(rebuiltSignature), "");
    }

    private static String connectivitySignature(CompactHeightfield compact) {
        var builder = new StringBuilder();

        for (var index = 0; index < compact.spanCount(); index++) {
            var span = compact.span(index);

            builder.append(span.y()).append('/').append(span.height());

            for (var direction = 0; direction < 4; direction++)
                builder.append(',').append(span.connection(direction));

            builder.append(';');
        }

        return builder.toString();
    }

    private static GeometrySnapshot flatScene() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 16.0f, 1.0f, 16.0f);

        return builder.build(31L);
    }

    private static GeometrySnapshot stepScene() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 16.0f, 1.0f, 16.0f);
        builder.addBox(4.0f, 1.0f, 4.0f, 12.0f, 2.0f, 12.0f);

        return builder.build(32L);
    }

    private static GeometrySnapshot multiLevelScene() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 16.0f, 1.0f, 16.0f);
        builder.addBox(2.0f, 1.0f, 2.0f, 7.0f, 2.0f, 7.0f);
        builder.addBox(9.0f, 1.0f, 9.0f, 14.0f, 3.0f, 14.0f);

        return builder.build(33L);
    }

    private static GeometrySnapshot corridorScene() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 16.0f, 1.0f, 16.0f);
        builder.addBox(0.0f, 1.0f, 0.0f, 16.0f, 3.0f, 6.0f);
        builder.addBox(0.0f, 1.0f, 10.0f, 16.0f, 3.0f, 16.0f);

        return builder.build(34L);
    }

    private static GeometrySnapshot floatingScene() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 16.0f, 1.0f, 16.0f);
        builder.addBox(4.0f, 4.0f, 4.0f, 12.0f, 5.0f, 12.0f);

        return builder.build(35L);
    }

    // ------------------------------------------------------------------
    // N-04 Ledge 过滤：上升与下降分离
    // ------------------------------------------------------------------

    private static void ledgeSuite() {
        var config = NavigationAgentProfile.humanoid("humanoid").buildConfig();

        // 一格台阶：上升在爬升能力内，地板边缘应保持可行走
        var stepUp = buildHeightfield(stepUpScene(), config);

        check("N-04 一格台阶边缘可行走", walkableAt(stepUp, 31, 32), "");

        // 三格墙：邻居面远高于爬升能力，属于墙体而不是悬崖
        var wall = buildHeightfield(wallScene(), config);

        check("N-04 高墙旁地面不被误删", walkableAt(wall, 31, 32), "");

        // 一格下降：在下降能力内
        var dropOne = buildHeightfield(dropScene(1.0f), config);

        check("N-04 一格下降边缘可行走", walkableAt(dropOne, 31, 32), "");

        // 五格下降：超过下降能力，边缘应判为悬崖
        var dropFive = buildHeightfield(dropScene(5.0f), config);

        check("N-04 五格悬崖边缘不可行走", !walkableAt(dropFive, 31, 32), "");
    }

    private static GeometrySnapshot stepUpScene() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 16.0f, 1.0f, 16.0f);
        builder.addBox(8.0f, 1.0f, 0.0f, 16.0f, 2.0f, 16.0f);

        return builder.build(41L);
    }

    private static GeometrySnapshot wallScene() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 16.0f, 1.0f, 16.0f);
        builder.addBox(8.0f, 1.0f, 0.0f, 16.0f, 4.0f, 16.0f);

        return builder.build(42L);
    }

    private static GeometrySnapshot dropScene(float dropHeight) {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 8.0f, 1.0f, 16.0f);

        var lowerTop = 1.0f - dropHeight;

        builder.addBox(8.0f, lowerTop - 1.0f, 0.0f, 16.0f, lowerTop, 16.0f);

        return builder.build(43L);
    }

    private static com.mantodea.minecrpg.navigation.build.Heightfield buildHeightfield(
        GeometrySnapshot snapshot,
        NavigationBuildConfig config
    ) {
        var voxelizer = new com.mantodea.minecrpg.navigation.build.Voxelizer();
        var field = voxelizer.build(snapshot, config);
        var filter = new HeightfieldFilter();

        filter.filterLowHangingObstacles(field, config);
        filter.filterLedges(field, config);

        return field;
    }

    private static boolean walkableAt(
        com.mantodea.minecrpg.navigation.build.Heightfield field,
        int cellX,
        int cellZ
    ) {
        var cell = field.cell(cellX, cellZ);

        for (var index = 0; index < cell.spanCount(); index++)
            if (cell.span(index).walkable())
                return true;

        return false;
    }

    // ------------------------------------------------------------------
    // N-08 Erosion：对角距离代价
    // ------------------------------------------------------------------

    private static void erosionSuite() {
        var config = NavigationAgentProfile.humanoid("humanoid").buildConfig();
        var builder = new GeometrySnapshotBuilder();

        // 16x16 地板 + 三格高柱（高于爬升能力，形成真实障碍）
        builder.addBox(0.0f, 0.0f, 0.0f, 16.0f, 1.0f, 16.0f);
        builder.addBox(8.0f, 1.0f, 8.0f, 9.0f, 4.0f, 9.0f);

        var snapshot = builder.build(45L);
        var voxelizer = new com.mantodea.minecrpg.navigation.build.Voxelizer();
        var field = voxelizer.build(snapshot, config);
        var filter = new HeightfieldFilter();

        filter.filterLowHangingObstacles(field, config);
        filter.filterLedges(field, config);
        filter.filterLowClearance(field, config);

        var compactBuilder = new CompactHeightfieldBuilder();
        var compact = compactBuilder.build(field, config);

        // 柱子在 cell 32..35，边界源是柱子四周的正交邻居（如 (31,32)）。
        // cell (30,31) 到 (31,32) 的对角距离约 1.41 < walkableRadius(2)，应被侵蚀；
        // 而 (29,31) 的对角距离约 2.24、(29,32) 的正交距离为 2，都应保留。
        check("N-08 对角距离被计入侵蚀", !walkableAt(compact, 30, 31), "");
        check("N-08 正交边界格不可行走", !walkableAt(compact, 30, 32), "");
        check("N-08 距离足够处保留", walkableAt(compact, 29, 31) && walkableAt(compact, 29, 32), "");
        check("N-08 柱子本身不可行走", !walkableAt(compact, 33, 33), "");
    }

    private static boolean walkableAt(CompactHeightfield compact, int cellX, int cellZ) {
        var count = compact.columnCount(cellX, cellZ);

        for (var index = 0; index < count; index++)
            if (compact.span(compact.spanIndex(cellX, cellZ, index)).walkable())
                return true;

        return false;
    }

    // ------------------------------------------------------------------
    // N-09 Region Partitioning：连通性与可重复性
    // ------------------------------------------------------------------

    private static void regionSuite() {
        var baseConfig = NavigationAgentProfile.humanoid("humanoid").buildConfig();
        var scenes = new ArrayList<Object[]>();

        scenes.add(new Object[] {"平地", flatScene()});
        scenes.add(new Object[] {"多级平台", multiLevelScene()});
        scenes.add(new Object[] {"狭窄通道", corridorScene()});
        scenes.add(new Object[] {"凹形区域", concaveScene()});
        scenes.add(new Object[] {"环形区域", ringScene()});
        scenes.add(new Object[] {"孤立平台", isolatedScene()});

        for (var scene : scenes) {
            var name = (String) scene[0];
            var snapshot = (GeometrySnapshot) scene[1];

            for (var type : com.mantodea.minecrpg.navigation.build.RegionPartitionType.values()) {
                var config = baseConfig.withPartitionType(type);
                var first = partitionOf(snapshot, config);
                var label = name + "/" + type;

                check("N-09 可行走 Span 全部分区（" + label + "）",
                    first.partitioner.countUnassignedWalkable(first.compact) == 0,
                    "unassigned=" + first.partitioner.countUnassignedWalkable(first.compact));

                check("N-09 区域内部连通（" + label + "）",
                    first.partitioner.countDisconnectedRegions(first.compact) == 0,
                    "disconnected=" + first.partitioner.countDisconnectedRegions(first.compact));

                check("N-09 区域数量有效（" + label + "）",
                    first.partitioner.countRegions(first.compact) >= 1,
                    "regions=" + first.partitioner.countRegions(first.compact));

                var second = partitionOf(snapshot, config);

                check("N-09 区域编号可重复（" + label + "）",
                    first.partitioner.regionSignature(first.compact)
                        .equals(second.partitioner.regionSignature(second.compact)),
                    "");
            }
        }
    }

    private static GeometrySnapshot concaveScene() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 16.0f, 1.0f, 8.0f);
        builder.addBox(0.0f, 0.0f, 8.0f, 8.0f, 1.0f, 16.0f);

        return builder.build(51L);
    }

    private static GeometrySnapshot ringScene() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 16.0f, 1.0f, 16.0f);
        builder.addBox(5.0f, 1.0f, 5.0f, 11.0f, 5.0f, 11.0f);

        return builder.build(52L);
    }

    private static GeometrySnapshot isolatedScene() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 5.0f, 1.0f, 5.0f);
        builder.addBox(11.0f, 0.0f, 11.0f, 16.0f, 1.0f, 16.0f);

        return builder.build(53L);
    }

    private static RegionResult partitionOf(GeometrySnapshot snapshot, NavigationBuildConfig config) {
        var result = new RegionResult(new CompactResult(snapshot, config));

        result.partitioner.buildDistanceField(result.compact);
        result.partitioner.partition(result.compact, config);

        return result;
    }

    private static final class RegionResult {
        private final CompactHeightfield compact;
        private final com.mantodea.minecrpg.navigation.build.RegionPartitioner partitioner =
            new com.mantodea.minecrpg.navigation.build.RegionPartitioner();

        private RegionResult(CompactResult result) {
            compact = result.compact;
        }
    }

    // ------------------------------------------------------------------
    // N-10 Detail Mesh 精度
    // ------------------------------------------------------------------

    private static void detailSuite() {
        var profile = NavigationAgentProfile.humanoid("humanoid");
        var config = profile.buildConfig();
        var filter = new DefaultNavigationQueryFilter();

        // 平地：高度应等于地板表面
        var flat = buildTile(flatScene(), config, profile);
        check("N-10 平地高度", Math.abs(sampleHeight(flat, filter, 8.0f, 8.0f, 1.0f) - 1.0f) <= 0.25f,
            "height=" + sampleHeight(flat, filter, 8.0f, 8.0f, 1.0f));

        // 一格台阶：高台与地面的高度都要正确
        var step = buildTile(stepScene(), config, profile);
        check("N-10 台阶下层高度", Math.abs(sampleHeight(step, filter, 2.0f, 2.0f, 1.0f) - 1.0f) <= 0.25f,
            "height=" + sampleHeight(step, filter, 2.0f, 2.0f, 1.0f));
        check("N-10 台阶上层高度", Math.abs(sampleHeight(step, filter, 8.0f, 8.0f, 2.0f) - 2.0f) <= 0.25f,
            "height=" + sampleHeight(step, filter, 8.0f, 8.0f, 2.0f));

        // 斜坡：线性高度
        var ramp = buildTile(rampScene(), config, profile);
        check("N-10 斜坡低端高度", Math.abs(sampleHeight(ramp, filter, 8.0f, 4.5f, 1.05f) - 1.05f) <= 0.25f,
            "height=" + sampleHeight(ramp, filter, 8.0f, 4.5f, 1.05f));
        check("N-10 斜坡中段高度", Math.abs(sampleHeight(ramp, filter, 8.0f, 8.0f, 1.5f) - 1.5f) <= 0.3f,
            "height=" + sampleHeight(ramp, filter, 8.0f, 8.0f, 1.5f));
        check("N-10 斜坡高端高度", Math.abs(sampleHeight(ramp, filter, 8.0f, 11.5f, 1.95f) - 1.95f) <= 0.25f,
            "height=" + sampleHeight(ramp, filter, 8.0f, 11.5f, 1.95f));

        // 半砖：0.5 格台阶
        var slab = buildTile(slabScene(), config, profile);
        check("N-10 半砖高度", Math.abs(sampleHeight(slab, filter, 8.0f, 8.0f, 1.5f) - 1.5f) <= 0.25f,
            "height=" + sampleHeight(slab, filter, 8.0f, 8.0f, 1.5f));

        // 多层：高台与下方地面各自采样正确
        var multi = buildTile(multiLevelScene(), config, profile);
        check("N-10 多层地面高度", Math.abs(sampleHeight(multi, filter, 1.0f, 1.0f, 1.0f) - 1.0f) <= 0.25f,
            "height=" + sampleHeight(multi, filter, 1.0f, 1.0f, 1.0f));
        check("N-10 多层高台高度", Math.abs(sampleHeight(multi, filter, 4.5f, 4.5f, 2.0f) - 2.0f) <= 0.25f,
            "height=" + sampleHeight(multi, filter, 4.5f, 4.5f, 2.0f));
    }

    private static GeometrySnapshot rampScene() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 16.0f, 1.0f, 16.0f);

        var a = new float[] {4.0f, 1.0f, 4.0f};
        var b = new float[] {12.0f, 1.0f, 4.0f};
        var c = new float[] {12.0f, 2.0f, 12.0f};
        var d = new float[] {4.0f, 2.0f, 12.0f};

        builder.addQuad(a, d, c, b);

        return builder.build(54L);
    }

    private static GeometrySnapshot slabScene() {
        var builder = new GeometrySnapshotBuilder();

        builder.addBox(0.0f, 0.0f, 0.0f, 16.0f, 1.0f, 16.0f);
        builder.addBox(4.0f, 1.0f, 4.0f, 12.0f, 1.5f, 12.0f);

        return builder.build(55L);
    }

    private static NavigationTile buildTile(
        GeometrySnapshot snapshot,
        NavigationBuildConfig config,
        NavigationAgentProfile profile
    ) {
        var bounds = new NavigationBounds(0.0f, 0.0f, 0.0f, 16.0f, 6.0f, 16.0f);

        return new NavigationBuildPipeline().build(snapshot, bounds, config, profile.id(), 0, 0, 1);
    }

    private static float sampleHeight(
        NavigationTile tile,
        DefaultNavigationQueryFilter filter,
        float x,
        float z,
        float referenceY
    ) {
        var mesh = new NavigationMesh();

        mesh.addTile(tile);

        var query = new NavigationQuery(mesh);
        var ref = query.findNearestPolygon(mesh, new float[] {x, referenceY, z}, new float[] {3.0f, 4.0f, 3.0f}, filter);

        if (ref == 0L)
            return Float.NaN;

        return query.getPolygonHeight(ref, new float[] {x, referenceY, z});
    }


    /**
     * 测试用的小工具：把几何 -> 过滤 -> 紧凑高度场串起来，避免各场景重复代码。
     */
    private static final class CompactResult {
        private final CompactHeightfieldBuilder builder = new CompactHeightfieldBuilder();
        private final CompactHeightfield compact;

        private CompactResult(GeometrySnapshot snapshot, NavigationBuildConfig config) {
            var voxelizer = new com.mantodea.minecrpg.navigation.build.Voxelizer();
            var field = voxelizer.build(snapshot, config);
            var filter = new HeightfieldFilter();

            filter.filterLowHangingObstacles(field, config);
            filter.filterLedges(field, config);
            filter.filterLowClearance(field, config);

            compact = builder.build(field, config);
        }
    }

    private static void check(String name, boolean condition, String detail) {
        checks++;

        if (!condition)
            throw new IllegalStateException("CHECK FAILED: " + name + (detail.isEmpty() ? "" : " (" + detail + ")"));

        System.out.println("PASS  " + name + (detail.isEmpty() ? "" : "  [" + detail + "]"));
    }

    // ------------------------------------------------------------------
    // N-05 并发查询与发布交换
    // ------------------------------------------------------------------

    private static void concurrencySuite() throws InterruptedException {
        var profile = NavigationAgentProfile.humanoid("humanoid");
        var config = profile.buildConfig();
        var baseMesh = new NavigationMesh();

        baseMesh.addTile(buildTile(flatScene(), config, profile));

        var publisher = new NavigationMeshPublisher();

        publisher.publish(baseMesh);

        var failures = new java.util.concurrent.atomic.AtomicInteger();
        var queries = new java.util.concurrent.atomic.AtomicInteger();
        var threads = new ArrayList<Thread>();

        for (var index = 0; index < 4; index++) {
            var thread = new Thread(() -> {
                for (var iteration = 0; iteration < 40; iteration++) {
                    var snapshot = publisher.snapshot();

                    if (snapshot == null)
                        continue;

                    var query = new NavigationQuery(snapshot);
                    var path = query.findPath(
                        new float[] {2.0f, 1.0f, 2.0f},
                        new float[] {12.0f, 1.0f, 12.0f},
                        new float[] {2.0f, 4.0f, 2.0f},
                        new DefaultNavigationQueryFilter()
                    );

                    queries.incrementAndGet();

                    if (path.status() != NavigationQueryStatus.SUCCESS)
                        failures.incrementAndGet();
                }
            });

            thread.setDaemon(true);
            threads.add(thread);
            thread.start();
        }

        for (var swap = 0; swap < 20; swap++) {
            var mesh = new NavigationMesh();

            mesh.addTile(buildTile(flatScene(), config, profile));

            publisher.publish(mesh);

            Thread.sleep(1);
        }

        for (var thread : threads)
            thread.join(10_000);

        check("N-05 并发查询读取稳定快照", failures.get() == 0,
            "queries=" + queries.get() + " failures=" + failures.get());
        check("N-05 并发查询均有结果", queries.get() >= 4, "queries=" + queries.get());
    }

    private static boolean throwsExpected(Class<? extends Throwable> expected, Runnable action) {
        try {
            action.run();

            return false;
        } catch (Throwable error) {
            return expected.isInstance(error);
        }
    }

    // ------------------------------------------------------------------
    // N-05 发布态不可变
    // ------------------------------------------------------------------

    private static void immutabilitySuite() {
        var profile = NavigationAgentProfile.humanoid("humanoid");
        var config = profile.buildConfig();
        var mesh = new NavigationMesh();

        mesh.addTile(buildTile(flatScene(), config, profile));

        var snapshot = new NavigationMeshSnapshot(mesh, 1L);
        var frozenMesh = snapshot.mesh();

        check("N-05 发布快照已冻结", frozenMesh.frozen() && frozenMesh.tile(0).frozen(), "");

        var polygon = frozenMesh.tile(0).polygons().get(0);
        var polygonCount = frozenMesh.tile(0).polygonCount();
        var linkCount = polygon.links().size();

        check("N-05 禁止向发布网格添加 Tile", throwsExpected(IllegalStateException.class,
            () -> frozenMesh.addTile(frozenMesh.tile(0))), "");
        check("N-05 禁止替换发布网格 Tile", throwsExpected(IllegalStateException.class,
            () -> frozenMesh.replaceTile(frozenMesh.tile(0))), "");
        check("N-05 禁止重建发布网格邻接", throwsExpected(IllegalStateException.class,
            () -> frozenMesh.rebuildCrossTileLinks()), "");
        check("N-05 禁止向冻结 Tile 添加多边形", throwsExpected(IllegalStateException.class,
            () -> frozenMesh.tile(0).addPolygon(polygon)), "");
        check("N-05 禁止向冻结多边形添加链接", throwsExpected(IllegalStateException.class,
            () -> polygon.addLink(new com.mantodea.minecrpg.navigation.mesh.NavigationLink(1L, 0))), "");

        // 集合访问返回独立副本：外部清空/追加不影响发布数据。
        frozenMesh.tiles().clear();
        frozenMesh.tile(0).polygons().clear();
        polygon.links().clear();

        check("N-05 Tile 集合副本隔离", frozenMesh.tileCount() == 1, "tiles=" + frozenMesh.tileCount());
        check("N-05 多边形集合副本隔离", frozenMesh.tile(0).polygonCount() == polygonCount,
            "polygons=" + frozenMesh.tile(0).polygonCount());
        check("N-05 链接集合副本隔离", frozenMesh.tile(0).polygons().get(0).links().size() == linkCount, "");

        // 源网格继续修改不得影响已发布快照。
        var sourcePolygons = mesh.tile(0).polygonCount();

        mesh.tile(0).addPolygon(mesh.tile(0).polygons().get(0));

        check("N-05 发布后源网格可继续构建", mesh.tile(0).polygonCount() == sourcePolygons + 1, "");
        check("N-05 快照与源网格隔离", snapshot.mesh().tile(0).polygonCount() == polygonCount,
            "snapshot=" + snapshot.mesh().tile(0).polygonCount());

        // 发布器原子替换：旧快照保持旧版本。
        var publisher = new NavigationMeshPublisher();
        var first = publisher.publish(mesh);
        var firstVersion = first.version();
        var firstPolygons = first.totalPolygonCount();

        mesh.addTile(buildTile(flatScene(), config, profile));

        var second = publisher.publish(mesh);

        check("N-05 发布器版本递增", second.version() > firstVersion && second.totalPolygonCount() > firstPolygons, "");
        check("N-05 旧快照不受新发布影响", publisher.snapshot() == second
            && first.totalPolygonCount() == firstPolygons, "");

        // 快照可正常查询。
        var filter = new DefaultNavigationQueryFilter();
        var query = new NavigationQuery(second);
        var path = query.findPath(
            new float[] {2.0f, 1.0f, 2.0f},
            new float[] {8.0f, 1.0f, 8.0f},
            new float[] {2.0f, 4.0f, 2.0f},
            filter
        );

        check("N-05 快照可寻路", path.status() == NavigationQueryStatus.SUCCESS, "status=" + path.status());
    }

    // ------------------------------------------------------------------
    // N-06 过期 / 取消任务
    // ------------------------------------------------------------------

    private static void schedulerSuite() throws InterruptedException {
        var profile = NavigationAgentProfile.humanoid("humanoid");
        var config = profile.buildConfig();
        var snapshot = flatScene();
        var bounds = new NavigationBounds(0.0f, 0.0f, 0.0f, 16.0f, 6.0f, 16.0f);
        var dispatcher = new QueueDispatcher();
        var geometryVersion = new java.util.concurrent.atomic.AtomicLong(snapshot.geometryVersion());
        var success = new java.util.concurrent.atomic.AtomicInteger();
        var discarded = new java.util.concurrent.atomic.AtomicInteger();
        var failures = new java.util.concurrent.atomic.AtomicInteger();

        try (var scheduler = new NavigationTaskScheduler(2, dispatcher, geometryVersion::get)) {
            var firstRequest = new NavigationBuildRequest(snapshot, bounds, config, profile.id(), 0, 0, 1, 1L);

            scheduler.submitBuild(
                firstRequest,
                result -> success.incrementAndGet(),
                result -> discarded.incrementAndGet(),
                error -> failures.incrementAndGet()
            );

            check("N-06 旧任务完成并排队", awaitQueue(dispatcher, 1), "queued=" + dispatcher.size());

            var secondRequest = new NavigationBuildRequest(snapshot, bounds, config, profile.id(), 0, 0, 2, 2L);

            scheduler.submitBuild(
                secondRequest,
                result -> success.incrementAndGet(),
                result -> discarded.incrementAndGet(),
                error -> failures.incrementAndGet()
            );

            check("N-06 新任务完成并排队", awaitQueue(dispatcher, 2), "queued=" + dispatcher.size());

            dispatcher.drain();

            check("N-06 旧结果不覆盖新结果", success.get() == 1 && discarded.get() == 1,
                "success=" + success.get() + " discarded=" + discarded.get());

            // 几何版本变化 → 新结果必须被丢弃
            geometryVersion.set(999);

            var thirdRequest = new NavigationBuildRequest(snapshot, bounds, config, profile.id(), 0, 0, 3, 3L);

            scheduler.submitBuild(
                thirdRequest,
                result -> success.incrementAndGet(),
                result -> discarded.incrementAndGet(),
                error -> failures.incrementAndGet()
            );

            awaitQueue(dispatcher, 1);
            dispatcher.drain();

            check("N-06 几何版本变化丢弃结果", discarded.get() == 2 && success.get() == 1,
                "success=" + success.get() + " discarded=" + discarded.get());

            // 取消任务 → 不发布结果
            geometryVersion.set(snapshot.geometryVersion());

            var fourthRequest = new NavigationBuildRequest(snapshot, bounds, config, profile.id(), 0, 0, 4, 4L);
            var handle = scheduler.submitBuild(
                fourthRequest,
                result -> success.incrementAndGet(),
                result -> discarded.incrementAndGet(),
                error -> failures.incrementAndGet()
            );

            handle.cancel();

            awaitQueue(dispatcher, 1);
            dispatcher.drain();

            check("N-06 取消任务不发布", success.get() == 1, "success=" + success.get());

            check("N-06 无异常回调", failures.get() == 0, "failures=" + failures.get());
        }
    }

    private static boolean awaitQueue(QueueDispatcher dispatcher, int expected) throws InterruptedException {
        var deadline = System.currentTimeMillis() + 5000;

        while (System.currentTimeMillis() < deadline) {
            if (dispatcher.size() >= expected)
                return true;

            Thread.sleep(5);
        }

        return dispatcher.size() >= expected;
    }

    private static final class QueueDispatcher implements com.mantodea.minecrpg.navigation.runtime.NavigationMainThreadDispatcher {
        private final java.util.concurrent.ConcurrentLinkedQueue<Runnable> queue =
            new java.util.concurrent.ConcurrentLinkedQueue<>();

        @Override
        public void execute(Runnable task) {
            queue.add(task);
        }

        public int size() {
            return queue.size();
        }

        public int drain() {
            var drained = 0;
            Runnable task;

            while ((task = queue.poll()) != null) {
                task.run();
                drained++;
            }

            return drained;
        }
    }

    // ------------------------------------------------------------------
    // N-07 接缝一对多匹配
    // ------------------------------------------------------------------

    private static void seamSuite() {
        var profile = NavigationAgentProfile.humanoid("humanoid");
        var left = new NavigationTile(
            0,
            0,
            1,
            new com.mantodea.minecrpg.navigation.geometry.GeometryBounds(0.0f, 0.0f, 0.0f, 4.0f, 3.0f, 8.0f),
            profile.id(),
            1L
        );

        var right = new NavigationTile(
            1,
            0,
            1,
            new com.mantodea.minecrpg.navigation.geometry.GeometryBounds(4.0f, 0.0f, 0.0f, 8.0f, 3.0f, 8.0f),
            profile.id(),
            1L
        );

        left.addVertex(new com.mantodea.minecrpg.navigation.mesh.NavigationVertex(0.0f, 1.0f, 0.0f));
        left.addVertex(new com.mantodea.minecrpg.navigation.mesh.NavigationVertex(4.0f, 1.0f, 0.0f));
        left.addVertex(new com.mantodea.minecrpg.navigation.mesh.NavigationVertex(4.0f, 1.0f, 8.0f));
        left.addVertex(new com.mantodea.minecrpg.navigation.mesh.NavigationVertex(0.0f, 1.0f, 8.0f));

        left.addPolygon(new NavigationPolygon(
            0,
            new int[] {0, 1, 2, 3},
            NavigationBuildConfig.GROUND_AREA,
            0,
            1
        ));

        // 右侧被拆成两块，各自与左侧同一条长边相邻。
        right.addVertex(new com.mantodea.minecrpg.navigation.mesh.NavigationVertex(4.0f, 1.0f, 0.0f));
        right.addVertex(new com.mantodea.minecrpg.navigation.mesh.NavigationVertex(8.0f, 1.0f, 0.0f));
        right.addVertex(new com.mantodea.minecrpg.navigation.mesh.NavigationVertex(8.0f, 1.0f, 4.0f));
        right.addVertex(new com.mantodea.minecrpg.navigation.mesh.NavigationVertex(4.0f, 1.0f, 4.0f));
        right.addVertex(new com.mantodea.minecrpg.navigation.mesh.NavigationVertex(4.0f, 1.0f, 8.0f));
        right.addVertex(new com.mantodea.minecrpg.navigation.mesh.NavigationVertex(8.0f, 1.0f, 8.0f));

        right.addPolygon(new NavigationPolygon(
            0,
            new int[] {0, 1, 2, 3},
            NavigationBuildConfig.GROUND_AREA,
            0,
            1
        ));
        right.addPolygon(new NavigationPolygon(
            1,
            new int[] {3, 2, 5, 4},
            NavigationBuildConfig.GROUND_AREA,
            0,
            1
        ));

        var mesh = new NavigationMesh();

        mesh.addTile(left);
        mesh.addTile(right);
        mesh.rebuildCrossTileLinks();

        var leftPolygon = left.polygons().get(0);
        var seamLinks = leftPolygon.linksForEdge(1);

        check("N-07 一条边界边连接多个相邻多边形", seamLinks.size() == 2, "links=" + seamLinks.size());
        check("N-07 一对多链接双向", right.polygons().get(0).links().size() == 1
            && right.polygons().get(1).links().size() == 1, "");

        var targetsValid = true;

        for (var link : seamLinks)
            targetsValid &= mesh.polygon(link.targetPolygonRef()) != null;

        check("N-07 一对多目标全部有效", targetsValid, "");

        var beforeRebuild = seamLinks.size();

        mesh.rebuildCrossTileLinks();

        check("N-07 重复重建不产生重复链接",
            left.polygons().get(0).linksForEdge(1).size() == beforeRebuild, "");

        var query = new NavigationQuery(mesh);
        var path = query.findPath(
            new float[] {1.0f, 1.0f, 2.0f},
            new float[] {7.0f, 1.0f, 6.0f},
            new float[] {2.0f, 4.0f, 2.0f},
            new DefaultNavigationQueryFilter()
        );

        check("N-07 一对多接缝可寻路", path.status() == NavigationQueryStatus.SUCCESS,
            "status=" + path.status() + " end=" + path.end());
    }
}
