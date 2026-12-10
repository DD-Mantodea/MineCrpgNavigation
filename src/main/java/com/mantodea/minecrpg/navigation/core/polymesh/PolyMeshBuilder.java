package com.mantodea.minecrpg.navigation.core.polymesh;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.contour.ContourSet;
import com.mantodea.minecrpg.navigation.core.contour.ContourVertex;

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
            if (contour.getVertexCount() < 3)
                continue;

            var contourVertices = contour.getVertices();

            var vertexIndices = new ArrayList<Integer>(contourVertices.size());

            for (var vertex : contourVertices) 
                vertexIndices.add(;
        }
    }

    private static int addVertex(ArrayList<PolyMeshVertex> vertices, ContourVertex vertex) {
        for (var i = 0; i < vertices.size(); i++) {
            var existing = vertices.get(i);

            if (existing.x() == vertex.x() && existing.z() == vertex.z() && Math.abs(existing.y() - vertex.y()) <= 2)
                return i;
        }

        vertices.add(new PolyMeshVertex(vertex.x(), vertex.y(), vertex.z()));

        return vertices.size() - 1;
    }

    private static ArrayList<Triangle> triangulate(ArrayList<ContourVertex> vertices) {
        var result = new ArrayList<Triangle>();

        var indices = new ArrayList<Integer>(vertices.size());

        for (var i = 0; i < vertices.size(); i++)
            indices.add(i);

        var orientation = 
    }

    private static boolean diagonalIsValid(ArrayList<ContourVertex> vertices, ArrayList<Integer> indices, int start, int end) {
        for (var i = 0; i < indices.size(); i++) {
            var aIndex = indices.get(i);

            var bIndex = indices.get((i + 1) % indices.size());

            if (aIndex == start || aIndex == end || bIndex == start || bIndex == end)
                continue;

            
        }
    }

    private static boolean pointInTriangle(ContourVertex point, ContourVertex a, ContourVertex b, ContourVertex c, int orientation) {
        var ab = 
    }

    private static boolean between(ContourVertex a, ContourVertex b, ContourVertex point) {
        return point.x() >= Math.min(a.x(), b.x()) && point.x() <= Math.max(a.x(), b.x()) && point.z() >= Math.min(a.z(), b.z()) && point.z() <= Math.max(a.z(), b.z());
    }

    private static long cross(ContourVertex a, ContourVertex b, ContourVertex c) {
        return (long) (b.x() - a.x()) * (c.z() - a.z()) - (long) (c.x() - a.x()) * (b.z() - a.z());
    }

    private static long signedArea(ArrayList<ContourVertex> vertices) {
        var area = 0L;

        for (var i = 0; i < vertices.size(); i++) {
            var current = vertices.get(i);

            var next = vertices.get((i + 1) % vertices.size());

            area += (long) (current.x() * next.z() - (long) next.x() * current.z());
        }

        return area;
    }
    
    private record Triangle(int a, int b, int c) {}

    private record EdgeReference(int polygonIndex, int edgeIndex, int start, int end) {}
}
