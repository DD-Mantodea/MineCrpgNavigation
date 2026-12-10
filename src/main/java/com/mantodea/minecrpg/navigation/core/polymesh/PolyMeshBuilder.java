
package com.mantodea.minecrpg.navigation.core.polymesh;

import java.util.ArrayList;
import java.util.HashMap;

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
                maxVerticesPerPolygon,
                contourVertices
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
        for (var i = 0; i < vertices.size(); i++) {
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

        for (var i = 0; i < vertices.size(); i++)
            indices.add(i);

        while (indices.size() > 3) {
            var size = indices.size();

            var bestIndex = -1;

            var bestLength = Long.MAX_VALUE;

            for (var i = 0; i < size; i++) {
                var next = next(i, size);
                var nextNext = next(next, size);

                if (!diagonal(i, nextNext, indices, vertices))
                    continue;

                var start = vertices.get(indices.get(i)).positionXZ();
                var end = vertices.get(indices.get(nextNext)).positionXZ();
                var length = start.distanceSquared(end);

                if (length < bestLength) {
                    bestLength = length;
                    bestIndex = i;
                }
            }

            if (bestIndex < 0) {
                for (var i = 0; i < size; i++) {
                    var next = next(i, size);
                    var nextNext = next(next, size);

                    if (!diagonalLoose(i, nextNext, indices, vertices))
                        continue;

                    var start = vertices.get(indices.get(i)).positionXZ();
                    var end = vertices.get(indices.get(nextNext)).positionXZ();
                    var length = start.distanceSquared(end);

                    if (length < bestLength) {
                        bestLength = length;
                        bestIndex = i;
                    }
                }
            }

            if (bestIndex < 0)
                throw new IllegalStateException(
                    "Failed to triangulate contour: no valid diagonal found"
                );

            var middleIndex = next(bestIndex, size);
            var endIndex = next(middleIndex, size);

            result.add(new Triangle(
                indices.get(bestIndex),
                indices.get(middleIndex),
                indices.get(endIndex)
            ));

            indices.remove(middleIndex);
        }

        result.add(new Triangle(
            indices.get(0),
            indices.get(1),
            indices.get(2)
        ));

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
    
    private static int getOrientation(ArrayList<ContourVertex> vertices) {
        var positions = new ArrayList<Vector2i>(vertices.size());

        for (var vertex : vertices)
            positions.add(vertex.positionXZ());

        var area = Geometry.signedArea(positions);

        if (area == 0)
            return 0;

        return area > 0 ? -1 : 1;
    }

    private static void mergePolygons(ArrayList<ArrayList<Integer>> polygons, ArrayList<PolyMeshVertex> vertices, int maxVerticesPerPolygon, ArrayList<ContourVertex> contourVertices) {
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

                    if (!isValidMerge(merged, vertices, polygonA.size() - 1))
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
            polygons.remove(bestB);
        }
    }

    private static SharedEdge findSharedEdge(ArrayList<Integer> polygonA, ArrayList<Integer> polygonB) {
        for (var i = 0; i < polygonA.size(); i++) {
            var a = polygonA.get(i);
            var b = polygonA.get((i + 1) % polygonA.size());

            for (var j = 0; j < polygonB.size(); j++) {
                var c = polygonB.get(j);
                var d = polygonB.get((j + 1) % polygonB.size());

                if (a.equals(d) && b.equals(c))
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

    private static boolean isValidMerge(ArrayList<Integer> merged, ArrayList<PolyMeshVertex> vertices, int secondCornerIndex) {
        var firstPrevious = vertices.get(
            merged.get(merged.size() - 1)
        );

        var firstCurrent = vertices.get(merged.get(0));

        var firstNext = vertices.get(merged.get(1));

        if (!Geometry.left(
            new Vector2i(firstPrevious.x(), firstPrevious.z()),
            new Vector2i(firstCurrent.x(), firstCurrent.z()),
            new Vector2i(firstNext.x(), firstNext.z())
        ))
            return false;

        var secondPrevious = vertices.get(
            merged.get(secondCornerIndex - 1)
        );

        var secondCurrent = vertices.get(
            merged.get(secondCornerIndex)
        );

        var secondNext = vertices.get(
            merged.get(secondCornerIndex + 1)
        );

        return Geometry.left(
            new Vector2i(secondPrevious.x(), secondPrevious.z()),
            new Vector2i(secondCurrent.x(), secondCurrent.z()),
            new Vector2i(secondNext.x(), secondNext.z())
        );
    }

    private static void buildAdjacency(ArrayList<PolyMeshPolygon> polygons) {
        var edges = new HashMap<EdgeKey, EdgeReference>();

        for (var polygonIndex = 0; polygonIndex < polygons.size(); polygonIndex++) {
            var polygon = polygons.get(polygonIndex);
            var vertexIndices = polygon.getVertexIndices();

            for (var edgeIndex = 0; edgeIndex < vertexIndices.size(); edgeIndex++) {
                var start = vertexIndices.get(edgeIndex);
                var end = vertexIndices.get(
                    (edgeIndex + 1) % vertexIndices.size()
                );

                var key = new EdgeKey(
                    Math.min(start, end),
                    Math.max(start, end)
                );

                var previous = edges.get(key);

                if (previous == null) {
                    edges.put(key, new EdgeReference(
                        polygonIndex,
                        edgeIndex,
                        start,
                        end
                    ));

                    continue;
                }

                if (previous.start != end || previous.end != start)
                    continue;

                polygons.get(previous.polygonIndex).setNeighborIndex(
                    previous.edgeIndex,
                    polygonIndex
                );

                polygon.setNeighborIndex(
                    edgeIndex,
                    previous.polygonIndex
                );

                edges.remove(key);
            }
        }
    }

    private record Triangle(int a, int b, int c) {}

    private record SharedEdge(int edgeA, int edgeB, int start, int end) {}

    private record EdgeKey(int min, int max) {}

    private record EdgeReference(int polygonIndex, int edgeIndex, int start, int end) {}
}
