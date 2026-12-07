package com.mantodea.minecrpg.navigation.query;

import java.util.ArrayList;
import java.util.HashMap;

import com.mantodea.minecrpg.navigation.mesh.NavigationLink;
import com.mantodea.minecrpg.navigation.mesh.NavigationMesh;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygon;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygonRef;
import com.mantodea.minecrpg.navigation.mesh.NavigationTile;
import com.mantodea.minecrpg.navigation.traversal.TraversalLink;
import com.mantodea.minecrpg.navigation.traversal.TraversalRegistry;
import com.mantodea.minecrpg.navigation.traversal.TraversalTrajectory;

/**
 * 导航查询。
 *
 * 迁移自 Recast4j Detour 的 NavMeshQuery（最近多边形、最近点、高度、射线、多边形 A*、Portal、Funnel）。
 *
 * Based on Recast4j. Original copyright and license notices are preserved (see THIRD_PARTY_NOTICES).
 *
 * Modified for MineCrpg:
 * - 空间查询使用项目自己的 NavigationSpatialQuery / NavigationTile。
 * - 路径拆分为普通地面段与特殊通行段（迁移文档 4.4）。
 * - 查询只读取已发布的网格数据，不访问 Minecraft 世界。
 */
public final class NavigationQuery {
    private static final float EPSILON = 1.0E-4f;

    /** 射线离开多边形的最小参数，用于排除起点所在边。 */
    private static final float EDGE_EXIT_EPSILON = 2.0E-4f;

    private static final float PORTAL_MATCH_TOLERANCE = 0.9f;

    private static final int MAX_RAYCAST_STEPS = 64;

    private static final int MAX_SEARCH_STEPS = 8192;

    private final NavigationMesh mesh;

    private final TraversalRegistry traversalRegistry;

    private final FunnelPathBuilder funnelBuilder = new FunnelPathBuilder();

    private final HashMap<Integer, NavigationSpatialQuery> spatialQueries = new HashMap<>();

    public NavigationQuery(NavigationMesh mesh) {
        this(mesh, null);
    }

    /**
     * 使用已发布快照构造查询（整改 N-05：查询线程持有单一稳定版本）。
     */
    public NavigationQuery(com.mantodea.minecrpg.navigation.mesh.NavigationMeshSnapshot snapshot) {
        this(snapshot == null ? null : snapshot.mesh(), null);
    }

    public NavigationQuery(NavigationMesh mesh, TraversalRegistry traversalRegistry) {
        if (mesh == null)
            throw new IllegalArgumentException("Navigation mesh cannot be null");

        this.mesh = mesh;
        this.traversalRegistry = traversalRegistry;
    }

    public NavigationMesh mesh() {
        return mesh;
    }

    /**
     * 迁移文档 4.2：最近多边形查询。
     */
    public long findNearestPolygon(
        NavigationMesh mesh,
        float[] position,
        float[] extents,
        NavigationQueryFilter filter
    ) {
        if (position == null || extents == null)
            throw new IllegalArgumentException("Nearest polygon query input cannot be null");

        var target = mesh == null ? this.mesh : mesh;
        var bestRef = 0L;
        var bestDistance = Float.POSITIVE_INFINITY;

        for (var index = 0; index < target.tileCount(); index++) {
            var spatial = spatialQuery(target, index);
            var hit = spatial.findNearest(position, extents, filter);

            if (hit.hit() && hit.distanceSquared() < bestDistance) {
                bestDistance = hit.distanceSquared();
                bestRef = hit.polygonRef();
            }
        }

        return bestRef;
    }

    /**
     * 迁移文档 4.2：点到多边形最近点。
     */
    public NavigationPoint closestPointOnPolygon(long polygonRef, float[] position) {
        if (position == null)
            throw new IllegalArgumentException("Closest point query input cannot be null");

        var tile = mesh.tileByRef(polygonRef);
        var polygon = mesh.polygon(polygonRef);

        if (tile == null || polygon == null)
            return null;

        var closest = NavigationPolygonGeometry.closestPoint2D(tile, polygon, position[0], position[2]);
        var height = getPolygonHeight(polygonRef, position);

        if (Float.isNaN(height))
            height = position[1];

        return new NavigationPoint(closest[0], height, closest[1]);
    }

    /**
     * 迁移文档 4.2：多边形高度查询。优先使用 Detail Mesh，保证楼梯与半砖的落脚高度。
     */
    public float getPolygonHeight(long polygonRef, float[] position) {
        if (position == null)
            throw new IllegalArgumentException("Polygon height query input cannot be null");

        var tile = mesh.tileByRef(polygonRef);
        var polygon = mesh.polygon(polygonRef);

        if (tile == null || polygon == null)
            return Float.NaN;

        var detail = tile.detail(polygon.id());

        if (detail != null) {
            var height = detail.sampleHeight(position[0], position[2]);

            if (!Float.isNaN(height))
                return height;
        }

        var plane = NavigationPolygonGeometry.planeHeight(tile, polygon, position[0], position[2]);

        if (!Float.isNaN(plane))
            return plane;

        var center = NavigationPolygonGeometry.center(tile, polygon);

        return center[1];
    }

    /**
     * 迁移文档 4.2：NavMesh 射线查询。与 Minecraft 鼠标射线是两套系统。
     */
    public NavigationRaycastHit raycast(
        long startRef,
        float[] start,
        float[] end,
        NavigationQueryFilter filter
    ) {
        if (start == null || end == null)
            throw new IllegalArgumentException("Raycast input cannot be null");

        if (!NavigationPolygonRef.isValid(startRef))
            return NavigationRaycastHit.miss();

        var totalDistance = distance(start, end);
        var currentRef = startRef;
        var current = new float[] {start[0], start[1], start[2]};

        // 射线恰好沿多边形边线行进时所有交点都会退化为平行，横向偏移极小幅度的探测射线规避该退化。
        var rayX = end[0] - start[0];
        var rayZ = end[2] - start[2];
        var rayLength = (float) Math.sqrt(rayX * rayX + rayZ * rayZ);
        var probeX = rayLength <= 1.0E-6f ? 0.0f : -rayZ / rayLength * 1.0E-3f;
        var probeZ = rayLength <= 1.0E-6f ? 0.0f : rayX / rayLength * 1.0E-3f;

        for (var step = 0; step < MAX_RAYCAST_STEPS; step++) {
            var tile = mesh.tileByRef(currentRef);
            var polygon = mesh.polygon(currentRef);

            if (tile == null || polygon == null)
                return NavigationRaycastHit.miss();

            if (NavigationPolygonGeometry.contains2D(tile, polygon, end[0], end[2]))
                return new NavigationRaycastHit(currentRef, new NavigationPoint(end[0], end[1], end[2]), totalDistance, false);

            var bestT = Float.POSITIVE_INFINITY;
            var bestEdge = -1;

            for (var edgeIndex = 0; edgeIndex < polygon.edgeCount(); edgeIndex++) {
                var first = NavigationPolygonGeometry.vertex(tile, polygon, edgeIndex);
                var second = NavigationPolygonGeometry.vertex(tile, polygon, (edgeIndex + 1) % polygon.edgeCount());

                var t = segmentIntersection(
                    current[0] + probeX, current[2] + probeZ, end[0] + probeX, end[2] + probeZ,
                    first[0], first[2], second[0], second[2]
                );

                // 起点恰好落在多边形边上时，入口边也会以极小 t 命中；必须排除，否则会沿入口边折返。
                if (!Float.isNaN(t) && t > EDGE_EXIT_EPSILON && t < bestT) {
                    bestT = t;
                    bestEdge = edgeIndex;
                }
            }

            if (bestEdge < 0)
                return NavigationRaycastHit.miss();

            var clamped = Math.max(0.0f, Math.min(1.0f, bestT));
            var hitPoint = new NavigationPoint(
                current[0] + (end[0] - current[0]) * clamped,
                current[1] + (end[1] - current[1]) * clamped,
                current[2] + (end[2] - current[2]) * clamped
            );

            if (clamped >= 1.0f - EPSILON)
                return new NavigationRaycastHit(currentRef, hitPoint, totalDistance, false);

            var link = selectLink(polygon, bestEdge, hitPoint.y());

            if (link == null)
                return new NavigationRaycastHit(currentRef, hitPoint, distance(start, hitPoint.toArray()), true);

            var nextPolygon = mesh.polygon(link.targetPolygonRef());

            if (nextPolygon == null || (filter != null && !filter.canTraverse(nextPolygon)))
                return new NavigationRaycastHit(currentRef, hitPoint, distance(start, hitPoint.toArray()), true);

            currentRef = link.targetPolygonRef();
            current = hitPoint.toArray();
        }

        return NavigationRaycastHit.miss();
    }

    public NavigationPath findPath(
        float[] start,
        float[] end,
        float[] extents,
        NavigationQueryFilter filter
    ) {
        return findPath(start, end, extents, filter, null);
    }

    /**
     * 迁移文档 4.3 / 4.4：多边形 A* + Portal + Funnel。
     */
    public NavigationPath findPath(
        float[] start,
        float[] end,
        float[] extents,
        NavigationQueryFilter filter,
        com.mantodea.minecrpg.navigation.runtime.NavigationAgent agent
    ) {
        if (start == null || end == null || extents == null)
            throw new IllegalArgumentException("Path query input cannot be null");

        var startRef = findNearestPolygon(mesh, start, extents, filter);
        var endRef = findNearestPolygon(mesh, end, extents, filter);

        if (!NavigationPolygonRef.isValid(startRef) || !NavigationPolygonRef.isValid(endRef))
            return NavigationPath.failure(0L);

        return findPath(startRef, endRef, start, end, filter, agent);
    }

    public NavigationPath findPath(
        long startRef,
        long endRef,
        float[] start,
        float[] end,
        NavigationQueryFilter filter,
        com.mantodea.minecrpg.navigation.runtime.NavigationAgent agent
    ) {
        var startPoint = closestPointOnPolygon(startRef, start);
        var endPoint = closestPointOnPolygon(endRef, end);

        if (startPoint == null || endPoint == null)
            return NavigationPath.failure(0L);

        if (startRef == endRef) {
            var segment = NavigationPathSegment.ground(points(startPoint, endPoint));

            return new NavigationPath(segments(segment), NavigationQueryStatus.SUCCESS, 0L);
        }

        var result = search(startRef, endRef, filter);

        if (result.corridor.isEmpty())
            return NavigationPath.failure(0L);

        var segments = buildSegments(result.corridor, startPoint, endPoint, agent);
        var status = result.reached ? NavigationQueryStatus.SUCCESS : NavigationQueryStatus.PARTIAL;

        return new NavigationPath(segments, Math.max(result.cost, 0.0f), status, 0L);
    }

    /**
     * 迁移文档 九：返回起点到终点的多边形通道，用于调试、路径预览与路径评估。
     */
    public ArrayList<Long> findCorridor(long startRef, long endRef, NavigationQueryFilter filter) {
        return search(startRef, endRef, filter).corridor;
    }

    private SearchResult search(long startRef, long endRef, NavigationQueryFilter filter) {
        var pool = new NavigationSearchPool();
        var queue = new NavigationSearchQueue();
        var endCenter = center(endRef);

        var startNode = pool.node(startRef);
        startNode.setCost(0.0f);
        startNode.setState(NavigationSearchNode.STATE_OPEN);

        var startHeuristic = heuristic(startRef, endCenter);

        startNode.setHeuristic(startHeuristic);
        queue.push(startRef, startHeuristic, startHeuristic);

        var bestRef = startRef;
        var bestHeuristic = startHeuristic;
        var reached = false;
        var steps = 0;

        while (!queue.isEmpty() && steps < MAX_SEARCH_STEPS) {
            var currentRef = queue.poll();
            var node = pool.find(currentRef);

            if (node == null || node.state() == NavigationSearchNode.STATE_CLOSED)
                continue;

            node.setState(NavigationSearchNode.STATE_CLOSED);

            steps++;

            var currentHeuristic = heuristic(currentRef, endCenter);

            if (currentHeuristic < bestHeuristic) {
                bestHeuristic = currentHeuristic;
                bestRef = currentRef;
            }

            if (currentRef == endRef) {
                reached = true;

                break;
            }

            var tile = mesh.tileByRef(currentRef);
            var polygon = mesh.polygon(currentRef);

            if (tile == null || polygon == null)
                continue;

            var currentCenter = center(currentRef);

            for (var link : polygon.links()) {
                var targetRef = link.targetPolygonRef();
                var targetPolygon = mesh.polygon(targetRef);

                if (targetPolygon == null)
                    continue;

                if (filter != null && !filter.canTraverse(targetPolygon))
                    continue;

                var targetNode = pool.node(targetRef);

                if (targetNode.state() == NavigationSearchNode.STATE_CLOSED)
                    continue;

                var targetCenter = center(targetRef);
                var edgeCost = filter == null
                    ? distance(currentCenter, targetCenter)
                    : filter.getTraversalCost(polygon, targetPolygon, null, currentCenter, targetCenter, endCenter);

                if (!Float.isFinite(edgeCost) || edgeCost <= 0.0f)
                    edgeCost = Math.max(0.01f, distance(currentCenter, targetCenter));

                var tentative = node.cost() + edgeCost;

                if (tentative + EPSILON >= targetNode.cost())
                    continue;

                var heuristic = heuristic(targetRef, endCenter);

                targetNode.setCost(tentative);
                targetNode.setParent(currentRef);
                targetNode.setHeuristic(heuristic);
                targetNode.setState(NavigationSearchNode.STATE_OPEN);

                queue.push(targetRef, tentative + heuristic, heuristic);
            }
        }

        var reference = reached ? endRef : bestRef;
        var corridor = corridor(pool, reference);
        var cost = corridor.isEmpty() ? 0.0f : pool.find(corridor.get(corridor.size() - 1)).cost();

        return new SearchResult(corridor, reached, cost);
    }

    private static final class SearchResult {
        private final ArrayList<Long> corridor;
        private final boolean reached;
        private final float cost;

        private SearchResult(ArrayList<Long> corridor, boolean reached, float cost) {
            this.corridor = corridor;
            this.reached = reached;
            this.cost = cost;
        }
    }

    private ArrayList<Long> corridor(NavigationSearchPool pool, long target) {
        var refs = new ArrayList<Long>();
        var current = target;
        var guard = 0;

        while (NavigationPolygonRef.isValid(current) && guard++ < MAX_SEARCH_STEPS) {
            refs.add(0, current);

            var node = pool.find(current);

            if (node == null || node.parent() == NavigationSearchPool.NO_PARENT)
                break;

            current = node.parent();
        }

        return refs;
    }

    private ArrayList<NavigationPathSegment> buildSegments(
        ArrayList<Long> corridor,
        NavigationPoint startPoint,
        NavigationPoint endPoint,
        com.mantodea.minecrpg.navigation.runtime.NavigationAgent agent
    ) {
        var segments = new ArrayList<NavigationPathSegment>();
        var portals = new ArrayList<NavigationPortal>();
        var segmentStart = startPoint;

        for (var index = 0; index < corridor.size() - 1; index++) {
            var portal = portal(corridor.get(index), corridor.get(index + 1));

            if (portal == null)
                continue;

            var traversal = findTraversal(portal);

            if (traversal == null) {
                portals.add(portal);

                continue;
            }

            var groundEnd = traversal.start();
            var groundPortals = new ArrayList<>(portals);

            groundPortals.add(new NavigationPortal(groundEnd, groundEnd));

            if (groundEnd.distance(segmentStart) > EPSILON)
                segments.add(funnelBuilder.build(segmentStart, groundEnd, groundPortals));

            segments.add(traversalSegment(traversal, agent));

            segmentStart = traversal.end();
            portals.clear();
        }

        var tailPortals = new ArrayList<>(portals);

        tailPortals.add(new NavigationPortal(endPoint, endPoint));

        if (endPoint.distance(segmentStart) > EPSILON)
            segments.add(funnelBuilder.build(segmentStart, endPoint, tailPortals));

        if (segments.isEmpty())
            segments.add(NavigationPathSegment.ground(points(startPoint, endPoint)));

        return segments;
    }

    private TraversalLink findTraversal(NavigationPortal portal) {
        if (traversalRegistry == null)
            return null;

        var link = traversalRegistry.findMatching(portal.left(), portal.right(), PORTAL_MATCH_TOLERANCE);

        if (link == null)
            link = traversalRegistry.findMatching(portal.right(), portal.left(), PORTAL_MATCH_TOLERANCE);

        return link;
    }

    private NavigationPathSegment traversalSegment(
        TraversalLink link,
        com.mantodea.minecrpg.navigation.runtime.NavigationAgent agent
    ) {
        TraversalTrajectory trajectory = traversalRegistry == null ? null : traversalRegistry.trajectory(agent, link);
        var points = trajectory == null ? points(link.start(), link.end()) : trajectory.points();
        var cost = traversalRegistry == null ? link.length() : traversalRegistry.cost(agent, link);

        if (!Float.isFinite(cost) || cost <= 0.0f)
            cost = link.length();

        return new NavigationPathSegment(points, NavigationSegmentType.TRAVERSAL, link.id(), cost);
    }

    private NavigationPortal portal(long fromRef, long toRef) {
        var tile = mesh.tileByRef(fromRef);
        var polygon = mesh.polygon(fromRef);

        if (tile == null || polygon == null)
            return null;

        NavigationLink shared = null;

        for (var link : polygon.links())
            if (link.targetPolygonRef() == toRef) {
                shared = link;

                break;
            }

        if (shared == null)
            return null;

        var edge = polygon.edge(shared.edgeIndex());

        if (edge[0] == edge[1])
            return null;

        var first = NavigationPolygonGeometry.vertex(tile, polygon, shared.edgeIndex());
        var second = NavigationPolygonGeometry.vertex(tile, polygon, (shared.edgeIndex() + 1) % polygon.edgeCount());

        // 端口顺序约定：共享边起点作为左界、终点作为右界。
        // 该顺序与多边形的逆时针绕序一致，Funnel 直接按此顺序收紧即可，无需再做方向判定。
        var edgeStart = new NavigationPoint(first[0], first[1], first[2]);
        var edgeEnd = new NavigationPoint(second[0], second[1], second[2]);

        return new NavigationPortal(edgeStart, edgeEnd);
    }

    /**
     * 在一条边的多个候选链接中挑选高度最接近的一个（整改 N-07：接缝允许一对多）。
     */
    private NavigationLink selectLink(NavigationPolygon polygon, int edgeIndex, float height) {
        NavigationLink best = null;
        var bestDistance = Float.POSITIVE_INFINITY;

        for (var candidate : polygon.links()) {
            if (candidate.edgeIndex() != edgeIndex)
                continue;

            var tile = mesh.tileByRef(candidate.targetPolygonRef());
            var target = mesh.polygon(candidate.targetPolygonRef());

            if (tile == null || target == null)
                continue;

            var center = NavigationPolygonGeometry.center(tile, target);
            var distance = Math.abs(center[1] - height);

            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }

        return best;
    }

    private NavigationSpatialQuery spatialQuery(NavigationMesh mesh, int tileIndex) {
        var cached = spatialQueries.get(tileIndex);
        var tile = mesh.tile(tileIndex);

        // Tile 被替换后旧的空间索引必须失效，否则最近多边形查询会命中已经下线的多边形。
        if (cached != null && cached.tile() == tile)
            return cached;

        var spatial = new NavigationSpatialQuery(tileIndex, tile);

        spatialQueries.put(tileIndex, spatial);

        return spatial;
    }

    private float[] center(long polygonRef) {
        var tile = mesh.tileByRef(polygonRef);
        var polygon = mesh.polygon(polygonRef);

        if (tile == null || polygon == null)
            return new float[] {0.0f, 0.0f, 0.0f};

        return NavigationPolygonGeometry.center(tile, polygon);
    }

    private float heuristic(long polygonRef, float[] target) {
        var center = center(polygonRef);
        var dx = center[0] - target[0];
        var dy = center[1] - target[1];
        var dz = center[2] - target[2];

        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private float distance(float[] left, float[] right) {
        var dx = left[0] - right[0];
        var dy = left[1] - right[1];
        var dz = left[2] - right[2];

        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private float segmentIntersection(
        float startX,
        float startZ,
        float endX,
        float endZ,
        float edgeStartX,
        float edgeStartZ,
        float edgeEndX,
        float edgeEndZ
    ) {
        var directionX = endX - startX;
        var directionZ = endZ - startZ;
        var edgeX = edgeEndX - edgeStartX;
        var edgeZ = edgeEndZ - edgeStartZ;
        var denominator = directionX * edgeZ - directionZ * edgeX;

        if (Math.abs(denominator) <= 1.0E-8f)
            return Float.NaN;

        var offsetX = edgeStartX - startX;
        var offsetZ = edgeStartZ - startZ;
        var t = (offsetX * edgeZ - offsetZ * edgeX) / denominator;
        var u = (offsetX * directionZ - offsetZ * directionX) / denominator;

        if (t < 0.0f || t > 1.0f || u < -EPSILON || u > 1.0f + EPSILON)
            return Float.NaN;

        return t;
    }

    private ArrayList<NavigationPoint> points(NavigationPoint start, NavigationPoint end) {
        var points = new ArrayList<NavigationPoint>(2);

        points.add(start);
        points.add(end);

        return points;
    }

    private ArrayList<NavigationPathSegment> segments(NavigationPathSegment segment) {
        var segments = new ArrayList<NavigationPathSegment>(1);

        segments.add(segment);

        return segments;
    }
}
