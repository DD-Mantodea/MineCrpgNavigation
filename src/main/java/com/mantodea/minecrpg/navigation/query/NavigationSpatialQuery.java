package com.mantodea.minecrpg.navigation.query;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.PriorityQueue;

import com.mantodea.minecrpg.navigation.mesh.NavigationPolygon;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygonRef;
import com.mantodea.minecrpg.navigation.mesh.NavigationTile;

/**
 * 多边形空间索引（BVH）。
 *
 * 迁移文档 4.1 / 4.2：Tile 内空间索引与最近多边形查询，替代 Detour 的 BVNode。
 */
public final class NavigationSpatialQuery {
    private static final int LEAF_SIZE = 8;

    private final int tileIndex;
    private final NavigationTile tile;
    private final float[] minX;
    private final float[] minY;
    private final float[] minZ;
    private final float[] maxX;
    private final float[] maxY;
    private final float[] maxZ;
    private final Node root;

    public NavigationSpatialQuery(int tileIndex, NavigationTile tile) {
        if (tile == null)
            throw new IllegalArgumentException("Navigation tile cannot be null");

        this.tileIndex = tileIndex;
        this.tile = tile;

        var count = tile.polygonCount();

        minX = new float[count];
        minY = new float[count];
        minZ = new float[count];
        maxX = new float[count];
        maxY = new float[count];
        maxZ = new float[count];

        var indices = new ArrayList<Integer>(count);

        for (var polygonIndex = 0; polygonIndex < count; polygonIndex++) {
            var polygon = tile.polygons().get(polygonIndex);

            var lowX = Float.POSITIVE_INFINITY;
            var lowY = Float.POSITIVE_INFINITY;
            var lowZ = Float.POSITIVE_INFINITY;
            var highX = Float.NEGATIVE_INFINITY;
            var highY = Float.NEGATIVE_INFINITY;
            var highZ = Float.NEGATIVE_INFINITY;

            for (var vertexIndex = 0; vertexIndex < polygon.vertexCount(); vertexIndex++) {
                var vertex = tile.vertices().get(polygon.vertex(vertexIndex));

                lowX = Math.min(lowX, vertex.x());
                lowY = Math.min(lowY, vertex.y());
                lowZ = Math.min(lowZ, vertex.z());
                highX = Math.max(highX, vertex.x());
                highY = Math.max(highY, vertex.y());
                highZ = Math.max(highZ, vertex.z());
            }

            minX[polygonIndex] = lowX;
            minY[polygonIndex] = lowY;
            minZ[polygonIndex] = lowZ;
            maxX[polygonIndex] = highX;
            maxY[polygonIndex] = highY;
            maxZ[polygonIndex] = highZ;

            indices.add(polygonIndex);
        }

        root = build(indices);
    }

    public int tileIndex() {
        return tileIndex;
    }

    public NavigationTile tile() {
        return tile;
    }

    /**
     * 最近多边形查询结果。
     */
    public static final class Hit {
        private final long polygonRef;
        private final float distanceSquared;

        private Hit(long polygonRef, float distanceSquared) {
            this.polygonRef = polygonRef;
            this.distanceSquared = distanceSquared;
        }

        public long polygonRef() {
            return polygonRef;
        }

        public float distanceSquared() {
            return distanceSquared;
        }

        public boolean hit() {
            return polygonRef != 0L;
        }
    }

    /**
     * 迁移文档 4.2：最近多边形查询。
     */
    public Hit findNearest(float[] position, float[] extents, NavigationQueryFilter filter) {
        if (position == null || extents == null)
            throw new IllegalArgumentException("Spatial query input cannot be null");

        if (root == null)
            return new Hit(0L, Float.POSITIVE_INFINITY);

        var bestDistance = Float.POSITIVE_INFINITY;
        var bestRef = 0L;

        var queue = new PriorityQueue<Visit>(Comparator.comparingDouble(visit -> visit.distance));

        queue.add(new Visit(root, distanceSquaredToNode(root, position)));

        while (!queue.isEmpty()) {
            var visit = queue.poll();

            if (visit.distance >= bestDistance)
                break;

            var node = visit.node;

            if (node.polygons != null) {
                for (var polygonIndex : node.polygons) {
                    if (position[1] < minY[polygonIndex] - extents[1]
                        || position[1] > maxY[polygonIndex] + extents[1]
                    )
                        continue;

                    var polygon = tile.polygons().get(polygonIndex);

                    if (filter != null && !filter.canTraverse(polygon))
                        continue;

                    var distance = NavigationPolygonGeometry.distanceSquared2D(
                        tile,
                        polygon,
                        position[0],
                        position[2]
                    );

                    if (distance < bestDistance) {
                        bestDistance = distance;
                        bestRef = NavigationPolygonRef.pack(tileIndex, polygonIndex, tile.salt());
                    }
                }

                continue;
            }

            if (node.left != null) {
                var distance = distanceSquaredToNode(node.left, position);

                if (distance < bestDistance)
                    queue.add(new Visit(node.left, distance));
            }

            if (node.right != null) {
                var distance = distanceSquaredToNode(node.right, position);

                if (distance < bestDistance)
                    queue.add(new Visit(node.right, distance));
            }
        }

        return new Hit(bestRef, bestDistance);
    }

    /**
     * 收集包围盒与查询范围重叠的多边形，用于邻域查询。
     */
    public ArrayList<Long> findWithin(
        float[] position,
        float[] extents,
        NavigationQueryFilter filter,
        int maxResults
    ) {
        if (position == null || extents == null)
            throw new IllegalArgumentException("Spatial query input cannot be null");

        var results = new ArrayList<Long>();

        if (root == null || maxResults <= 0)
            return results;

        var stack = new ArrayList<Node>();

        stack.add(root);

        var lowX = position[0] - extents[0];
        var highX = position[0] + extents[0];
        var lowY = position[1] - extents[1];
        var highY = position[1] + extents[1];
        var lowZ = position[2] - extents[2];
        var highZ = position[2] + extents[2];

        while (!stack.isEmpty() && results.size() < maxResults) {
            var node = stack.remove(stack.size() - 1);

            if (node.maxX < lowX || node.minX > highX || node.maxY < lowY || node.minY > highY || node.maxZ < lowZ || node.minZ > highZ)
                continue;

            if (node.polygons != null) {
                for (var polygonIndex : node.polygons) {
                    if (results.size() >= maxResults)
                        break;

                    if (maxX[polygonIndex] < lowX || minX[polygonIndex] > highX)
                        continue;

                    if (maxZ[polygonIndex] < lowZ || minZ[polygonIndex] > highZ)
                        continue;

                    var polygon = tile.polygons().get(polygonIndex);

                    if (filter != null && !filter.canTraverse(polygon))
                        continue;

                    results.add(NavigationPolygonRef.pack(tileIndex, polygonIndex, tile.salt()));
                }

                continue;
            }

            if (node.left != null)
                stack.add(node.left);

            if (node.right != null)
                stack.add(node.right);
        }

        return results;
    }

    private Node build(ArrayList<Integer> indices) {
        if (indices.isEmpty())
            return null;

        var node = new Node();

        node.minX = Float.POSITIVE_INFINITY;
        node.minY = Float.POSITIVE_INFINITY;
        node.minZ = Float.POSITIVE_INFINITY;
        node.maxX = Float.NEGATIVE_INFINITY;
        node.maxY = Float.NEGATIVE_INFINITY;
        node.maxZ = Float.NEGATIVE_INFINITY;

        for (var polygonIndex : indices) {
            node.minX = Math.min(node.minX, minX[polygonIndex]);
            node.minY = Math.min(node.minY, minY[polygonIndex]);
            node.minZ = Math.min(node.minZ, minZ[polygonIndex]);
            node.maxX = Math.max(node.maxX, maxX[polygonIndex]);
            node.maxY = Math.max(node.maxY, maxY[polygonIndex]);
            node.maxZ = Math.max(node.maxZ, maxZ[polygonIndex]);
        }

        if (indices.size() <= LEAF_SIZE) {
            node.polygons = new int[indices.size()];

            for (var index = 0; index < indices.size(); index++)
                node.polygons[index] = indices.get(index);

            return node;
        }

        var extentX = node.maxX - node.minX;
        var extentY = node.maxY - node.minY;
        var extentZ = node.maxZ - node.minZ;

        final var axis = extentX >= extentY && extentX >= extentZ ? 0 : (extentY >= extentZ ? 1 : 2);

        indices.sort((left, right) -> Float.compare(center(left, axis), center(right, axis)));

        var middle = indices.size() / 2;

        node.left = build(new ArrayList<>(indices.subList(0, middle)));
        node.right = build(new ArrayList<>(indices.subList(middle, indices.size())));

        return node;
    }

    private float center(int polygonIndex, int axis) {
        return switch (axis) {
            case 0 -> (minX[polygonIndex] + maxX[polygonIndex]) * 0.5f;
            case 1 -> (minY[polygonIndex] + maxY[polygonIndex]) * 0.5f;
            default -> (minZ[polygonIndex] + maxZ[polygonIndex]) * 0.5f;
        };
    }

    private float distanceSquaredToNode(Node node, float[] position) {
        var dx = position[0] < node.minX ? node.minX - position[0] : (position[0] > node.maxX ? position[0] - node.maxX : 0.0f);
        var dy = position[1] < node.minY ? node.minY - position[1] : (position[1] > node.maxY ? position[1] - node.maxY : 0.0f);
        var dz = position[2] < node.minZ ? node.minZ - position[2] : (position[2] > node.maxZ ? position[2] - node.maxZ : 0.0f);

        return dx * dx + dy * dy + dz * dz;
    }

    private static final class Node {
        private float minX;
        private float minY;
        private float minZ;
        private float maxX;
        private float maxY;
        private float maxZ;
        private int[] polygons;
        private Node left;
        private Node right;
    }

    private static final class Visit {
        private final Node node;
        private final float distance;

        private Visit(Node node, float distance) {
            this.node = node;
            this.distance = distance;
        }
    }
}
