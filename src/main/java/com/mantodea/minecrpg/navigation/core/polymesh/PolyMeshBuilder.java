
package com.mantodea.minecrpg.navigation.core.polymesh;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.contour.ContourSet;
import com.mantodea.minecrpg.navigation.core.contour.ContourVertex;
import com.mantodea.minecrpg.navigation.core.math.Geometry;
import com.mantodea.minecrpg.navigation.core.math.Vector2i;

public final class PolyMeshBuilder {
    private PolyMeshBuilder() {}

    public static PolyMesh build(ContourSet contourSet, int maxVerticesPerPolygon) {
        if (contourSet == null)
            throw new IllegalArgumentException("Contour set must be non-null");

        if (maxVerticesPerPolygon < 3)
            throw new IllegalArgumentException("Max vertices per polygon must be at least three");

        var vertices = new ArrayList<PolyMeshVertex>();
        var polygons = new ArrayList<PolyMeshPolygon>();

        for (var contour : contourSet.getContours()) {
            var contourVertices = contour.getVertices();

            if (contourVertices.size() < 3)
                continue;

            var vertexIndices = new ArrayList<Integer>(contourVertices.size());

            for (var vertex : contourVertices)
                vertexIndices.add(addVertex(vertices, vertex));

            var triangles = triangulate(contourVertices);
            var contourPolygons = new ArrayList<ArrayList<Integer>>();

            for (var triangle : triangles) {
                if (triangle.a == triangle.b
                    || triangle.a == triangle.c
                    || triangle.b == triangle.c)
                    continue;

                var polygon = new ArrayList<Integer>(3);
                polygon.add(vertexIndices.get(triangle.a));
                polygon.add(vertexIndices.get(triangle.b));
                polygon.add(vertexIndices.get(triangle.c));

                if (polygon.get(0).equals(polygon.get(1))
                    || polygon.get(1).equals(polygon.get(2))
                    || polygon.get(2).equals(polygon.get(0)))
                    continue;

                contourPolygons.add(polygon);
            }

            mergePolygons(
                contourPolygons,
                vertices,
                maxVerticesPerPolygon
            );

            for (var polygonVertices : contourPolygons)
                polygons.add(new PolyMeshPolygon(
                    contour.getRegionId(),
                    contour.getArea(),
                    polygonVertices
                ));
        }

        buildAdjacency(polygons);

        return new PolyMesh(
            vertices,
            polygons,
            contourSet.getOriginX(),
            contourSet.getOriginZ(),
            contourSet.getMinY(),
            contourSet.getMaxY(),
            contourSet.getWidth(),
            contourSet.getDepth(),
            contourSet.getCellSize(),
            contourSet.getCellHeight(),
            contourSet.getMaxError(),
            maxVerticesPerPolygon
        );
    }

    private static int addVertex(ArrayList<PolyMeshVertex> vertices, ContourVertex vertex) {
        for (var i = vertices.size() - 1; i >= 0; i--) {
            var existing = vertices.get(i);

            if (existing.x() == vertex.x()
                && existing.z() == vertex.z()
                && Math.abs((long) existing.y() - vertex.y()) <= 2)
                return i;
        }

        vertices.add(new PolyMeshVertex(
            vertex.x(),
            vertex.y(),
            vertex.z()
        ));

        return vertices.size() - 1;
    }

    private static ArrayList<Triangle> triangulate(ArrayList<ContourVertex> vertices) {
        var result = new ArrayList<Triangle>();
        var indices = new ArrayList<Integer>(vertices.size());
        var diagonalFlags = new boolean[vertices.size()];

        for (var i = 0; i < vertices.size(); i++)
            indices.add(i);

        var size = indices.size();

        for (var i = 0; i < size; i++) {
            var next = next(i, size);
            var nextNext = next(next, size);

            diagonalFlags[next] = diagonal(i, nextNext, indices, vertices);
        }

        while (size > 3) {
            var bestIndex = -1;
            var bestLength = Long.MAX_VALUE;

            for (var i = 0; i < size; i++) {
                if (!diagonalFlags[i])
                    continue;

                var previous = prev(i, size);
                var following = next(i, size);

                var start = vertices.get(indices.get(previous)).positionXZ();
                var end = vertices.get(indices.get(following)).positionXZ();
                var length = start.distanceSquared(end);

                if (length < bestLength) {
                    bestLength = length;
                    bestIndex = i;
                }
            }

            if (bestIndex < 0) {
                for (var i = 0; i < size; i++) {
                    var following = next(i, size);
                    var followingNext = next(following, size);

                    if (!diagonalLoose(i, followingNext, indices, vertices))
                        continue;

                    var start = vertices.get(indices.get(i)).positionXZ();
                    var end = vertices.get(indices.get(followingNext)).positionXZ();
                    var length = start.distanceSquared(end);

                    if (length < bestLength) {
                        bestLength = length;
                        bestIndex = following;
                    }
                }
            }

            if (bestIndex < 0)
                return result.isEmpty()
                    ? new ArrayList<>()
                    : result;

            var previous = prev(bestIndex, size);
            var following = next(bestIndex, size);

            result.add(new Triangle(
                indices.get(previous),
                indices.get(bestIndex),
                indices.get(following)
            ));

            indices.remove(bestIndex);
            size--;

            diagonalFlags = removeFlag(diagonalFlags, bestIndex);

            var i = prev(bestIndex, size);
            var previousPrevious = prev(i, size);
            var followingFollowing = next(bestIndex, size);

            diagonalFlags[i] = diagonal(
                previousPrevious,
                next(i, size),
                indices,
                vertices
            );

            diagonalFlags[bestIndex] = diagonal(
                i,
                followingFollowing,
                indices,
                vertices
            );
        }

        result.add(new Triangle(
            indices.get(0),
            indices.get(1),
            indices.get(2)
        ));

        return result;
    }

    private static boolean[] removeFlag(boolean[] flags, int index) {
        var result = new boolean[flags.length];

        System.arraycopy(flags, 0, result, 0, index);
        System.arraycopy(flags, index + 1, result, index, flags.length - index - 1);

        return result;
    }

    private static int prev(int index, int size) {
        return index > 0 ? index - 1 : size - 1;
    }

    private static int next(int index, int size) {
        return index + 1 < size ? index + 1 : 0;
    }

    private static boolean diagonal(int i, int j, ArrayList<Integer> indices, ArrayList<ContourVertex> vertices) {
        return inCone(i, j, indices, vertices)
            && diagonalie(i, j, indices, vertices);
    }

    private static boolean diagonalie(int i, int j, ArrayList<Integer> indices, ArrayList<ContourVertex> vertices) {
        var size = indices.size();

        var d0 = vertices.get(indices.get(i)).positionXZ();
        var d1 = vertices.get(indices.get(j)).positionXZ();

        for (var k = 0; k < size; k++) {
            var k1 = next(k, size);

            if (k == i || k1 == i || k == j || k1 == j)
                continue;

            var p0 = vertices.get(indices.get(k)).positionXZ();
            var p1 = vertices.get(indices.get(k1)).positionXZ();

            if (d0.same(p0) || d1.same(p0)
                || d0.same(p1) || d1.same(p1))
                continue;

            if (Geometry.intersects(d0, d1, p0, p1))
                return false;
        }

        return true;
    }

    private static boolean inCone(int i, int j, ArrayList<Integer> indices, ArrayList<ContourVertex> vertices) {
        var size = indices.size();

        var current = vertices.get(indices.get(i)).positionXZ();
        var target = vertices.get(indices.get(j)).positionXZ();
        var next = vertices.get(indices.get(next(i, size))).positionXZ();
        var previous = vertices.get(indices.get(prev(i, size))).positionXZ();

        return Geometry.inCone(previous, current, next, target);
    }

    private static boolean diagonalLoose(int i, int j, ArrayList<Integer> indices, ArrayList<ContourVertex> vertices) {
        return inConeLoose(i, j, indices, vertices)
            && diagonalieLoose(i, j, indices, vertices);
    }

    private static boolean diagonalieLoose(int i, int j, ArrayList<Integer> indices, ArrayList<ContourVertex> vertices) {
        var size = indices.size();

        var d0 = vertices.get(indices.get(i)).positionXZ();
        var d1 = vertices.get(indices.get(j)).positionXZ();

        for (var k = 0; k < size; k++) {
            var k1 = next(k, size);

            if (k == i || k1 == i || k == j || k1 == j)
                continue;

            var p0 = vertices.get(indices.get(k)).positionXZ();
            var p1 = vertices.get(indices.get(k1)).positionXZ();

            if (d0.same(p0) || d1.same(p0) || d0.same(p1) || d1.same(p1))
                continue;

            if (Geometry.intersectsProper(d0, d1, p0, p1))
                return false;
        }

        return true;
    }

    private static boolean inConeLoose(int i, int j, ArrayList<Integer> indices, ArrayList<ContourVertex> vertices) {
        var size = indices.size();

        var current = vertices.get(indices.get(i)).positionXZ();
        var target = vertices.get(indices.get(j)).positionXZ();
        var next = vertices.get(indices.get(next(i, size))).positionXZ();
        var previous = vertices.get(indices.get(prev(i, size))).positionXZ();

        if (Geometry.leftOn(previous, current, next))
            return Geometry.leftOn(current, target, previous)
                && Geometry.leftOn(target, current, next);

        return !(Geometry.leftOn(current, target, next)
            && Geometry.leftOn(target, current, previous));
    }
    
    private static void mergePolygons(ArrayList<ArrayList<Integer>> polygons, ArrayList<PolyMeshVertex> vertices, int maxVerticesPerPolygon) {
        while (true) {
            var bestScore = 0L;
            var bestA = -1;
            var bestB = -1;
            ArrayList<Integer> bestMerged = null;

            for (var a = 0; a < polygons.size() - 1; a++) {
                var polygonA = polygons.get(a);

                for (var b = a + 1; b < polygons.size(); b++) {
                    var polygonB = polygons.get(b);

                    if (polygonA.size() + polygonB.size() - 2
                        > maxVerticesPerPolygon)
                        continue;

                    var shared = findSharedEdge(polygonA, polygonB);

                    if (shared == null)
                        continue;

                    var merged = mergeAlongSharedEdge(
                        polygonA,
                        polygonB,
                        shared.edgeA,
                        shared.edgeB
                    );

                    if (!isValidMerge(polygonA, polygonB, shared.edgeA, shared.edgeB, vertices))
                        continue;

                    var start = vertices.get(shared.start);
                    var end = vertices.get(shared.end);

                    var score = new Vector2i(start.x(), start.z())
                        .distanceSquared(new Vector2i(end.x(), end.z()));

                    if (score > bestScore) {
                        bestScore = score;
                        bestA = a;
                        bestB = b;
                        bestMerged = merged;
                    }
                }
            }

            if (bestMerged == null)
                break;

            polygons.set(bestA, bestMerged);

            var last = polygons.size() - 1;

            if (bestB != last)
                polygons.set(bestB, polygons.get(last));

            polygons.remove(last);
        }
    }

    private static SharedEdge findSharedEdge(ArrayList<Integer> polygonA, ArrayList<Integer> polygonB) {
        for (var i = 0; i < polygonA.size(); i++) {
            var a = polygonA.get(i);
            var b = polygonA.get((i + 1) % polygonA.size());

            var minA = Math.min(a, b);
            var maxA = Math.max(a, b);

            for (var j = 0; j < polygonB.size(); j++) {
                var c = polygonB.get(j);
                var d = polygonB.get((j + 1) % polygonB.size());

                var minB = Math.min(c, d);
                var maxB = Math.max(c, d);

                if (minA == minB && maxA == maxB)
                    return new SharedEdge(i, j, a, b);
            }
        }

        return null;
    }

    private static ArrayList<Integer> mergeAlongSharedEdge(ArrayList<Integer> polygonA, ArrayList<Integer> polygonB, int edgeA, int edgeB) {
        var merged = new ArrayList<Integer>(
            polygonA.size() + polygonB.size() - 2
        );

        for (var i = 0; i < polygonA.size() - 1; i++)
            merged.add(polygonA.get(
                (edgeA + 1 + i) % polygonA.size()
            ));

        for (var i = 0; i < polygonB.size() - 1; i++)
            merged.add(polygonB.get(
                (edgeB + 1 + i) % polygonB.size()
            ));

        return merged;
    }

    private static boolean isValidMerge(ArrayList<Integer> polygonA, ArrayList<Integer> polygonB, int edgeA, int edgeB, ArrayList<PolyMeshVertex> vertices) {
        var aSize = polygonA.size();
        var bSize = polygonB.size();

        var aPrevious = vertices.get(
            polygonA.get((edgeA + aSize - 1) % aSize)
        );

        var aCurrent = vertices.get(
            polygonA.get(edgeA)
        );

        var bNext = vertices.get(
            polygonB.get((edgeB + 2) % bSize)
        );

        if (!Geometry.left(
            new Vector2i(aPrevious.x(), aPrevious.z()),
            new Vector2i(aCurrent.x(), aCurrent.z()),
            new Vector2i(bNext.x(), bNext.z())
        ))
            return false;

        var bPrevious = vertices.get(
            polygonB.get((edgeB + bSize - 1) % bSize)
        );

        var bCurrent = vertices.get(
            polygonB.get(edgeB)
        );

        var aNext = vertices.get(
            polygonA.get((edgeA + 2) % aSize)
        );

        return Geometry.left(
            new Vector2i(bPrevious.x(), bPrevious.z()),
            new Vector2i(bCurrent.x(), bCurrent.z()),
            new Vector2i(aNext.x(), aNext.z())
        );
    }
    
    private static void buildAdjacency(ArrayList<PolyMeshPolygon> polygons) {
        var vertexCount = 0;

        for (var polygon : polygons)
            for (var vertexIndex : polygon.getVertexIndices())
                vertexCount = Math.max(vertexCount, vertexIndex + 1);

        var edgesByStart = new ArrayList<ArrayList<EdgeReference>>(vertexCount);

        for (var i = 0; i < vertexCount; i++)
            edgesByStart.add(new ArrayList<>());

        var edges = new ArrayList<EdgeReference>();

        for (var polygonIndex = 0; polygonIndex < polygons.size(); polygonIndex++) {
            var vertexIndices = polygons.get(polygonIndex).getVertexIndices();

            for (var edgeIndex = 0; edgeIndex < vertexIndices.size(); edgeIndex++) {
                var start = vertexIndices.get(edgeIndex);
                var end = vertexIndices.get((edgeIndex + 1) % vertexIndices.size());

                if (start >= end)
                    continue;

                var edge = new EdgeReference(
                    start,
                    end,
                    polygonIndex,
                    edgeIndex
                );

                edgesByStart.get(start).add(0, edge);
                edges.add(edge);
            }
        }

        for (var polygonIndex = 0; polygonIndex < polygons.size(); polygonIndex++) {
            var vertexIndices = polygons.get(polygonIndex).getVertexIndices();

            for (var edgeIndex = 0; edgeIndex < vertexIndices.size(); edgeIndex++) {
                var start = vertexIndices.get(edgeIndex);
                var end = vertexIndices.get((edgeIndex + 1) % vertexIndices.size());

                if (start <= end)
                    continue;

                var candidates = edgesByStart.get(end);

                for (var candidate : candidates) {
                    if (candidate.end != start || !candidate.isUnpaired())
                        continue;

                    candidate.neighborPolygonIndex = polygonIndex;
                    candidate.neighborEdgeIndex = edgeIndex;
                    break;
                }
            }
        }

        for (var edge : edges) {
            if (edge.isUnpaired())
                continue;

            polygons.get(edge.polygonIndex).setNeighborIndex(
                edge.edgeIndex,
                edge.neighborPolygonIndex
            );

            polygons.get(edge.neighborPolygonIndex).setNeighborIndex(
                edge.neighborEdgeIndex,
                edge.polygonIndex
            );
        }
    }
    
    private record Triangle(int a, int b, int c) {}

    private record SharedEdge(int edgeA, int edgeB, int start, int end) {}

    private static final class EdgeReference {
        private final int start;
        private final int end;
        private final int polygonIndex;
        private final int edgeIndex;

        private int neighborPolygonIndex;
        private int neighborEdgeIndex;

        private EdgeReference(int start, int end, int polygonIndex, int edgeIndex) {
            this.start = start;
            this.end = end;
            this.polygonIndex = polygonIndex;
            this.edgeIndex = edgeIndex;
            this.neighborPolygonIndex = polygonIndex;
            this.neighborEdgeIndex = 0;
        }

        private boolean isUnpaired() {
            return polygonIndex == neighborPolygonIndex;
        }
    }
}
