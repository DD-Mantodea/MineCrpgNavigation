package com.mantodea.minecrpg.navigation.core.polymesh;

import java.util.ArrayList;

public final class PolyMesh {
    private final ArrayList<PolyMeshVertex> vertices;

    private final ArrayList<PolyMeshPolygon> polygons;

    private final double originX;

    private final double originZ;

    private final double minY;

    private final double maxY;

    private final int width;

    private final int depth;

    private final double cellSize;

    private final double cellHeight;

    private final double maxEdgeError;

    private final int maxVerticesPerPolygon;

    public PolyMesh(ArrayList<PolyMeshVertex> vertices, ArrayList<PolyMeshPolygon> polygons, double originX, double originZ, double minY, double maxY, int width, int depth, double cellSize, double cellHeight, double maxEdgeError, int maxVerticesPerPolygon) {
        if (vertices == null || polygons == null)
            throw new IllegalArgumentException("Vertices and polygons must be non-null");

        if (width <= 0 || depth <= 0)
            throw new IllegalArgumentException("Mesh dimensions must be positive");

        if (!Double.isFinite(cellSize) || cellSize <= 0)
            throw new IllegalArgumentException("Cell size must be positive and finite");

        if (!Double.isFinite(cellHeight) || cellHeight <= 0)
            throw new IllegalArgumentException("Cell height must be positive and finite");

        if (!Double.isFinite(maxEdgeError) || maxEdgeError < 0)
            throw new IllegalArgumentException("Max edge error must be non-negative and finite");
        
        if (maxVerticesPerPolygon < 3)
            throw new IllegalArgumentException("Max vertices per polygon must be at least three");
        
        this.vertices = new ArrayList<>(vertices);
        this.polygons = new ArrayList<>(polygons);
        this.originX = originX;
        this.originZ = originZ;
        this.minY = minY;
        this.maxY = maxY;
        this.width = width;
        this.depth = depth;
        this.cellSize = cellSize;
        this.cellHeight = cellHeight;
        this.maxEdgeError = maxEdgeError;
        this.maxVerticesPerPolygon = maxVerticesPerPolygon;

        for (var vertex : this.vertices)
            if (vertex == null)
                throw new IllegalArgumentException("Vertex must be non-null");

        for (var polygon : this.polygons) {
            if (polygon == null)
                throw new IllegalArgumentException("Polygon must be non-null");
            
            if (polygon.getVertexCount() > maxVerticesPerPolygon)
                throw new IllegalArgumentException("Polygon exceeds maximum vertex count");
        
            for (var index : polygon.getVertexIndices())
                if (index >= this.vertices.size())
                    throw new IllegalArgumentException("Polygon references an invalid vertex");
        }
    }

    public ArrayList<PolyMeshVertex> getVertices() {
        return new ArrayList<>(this.vertices);
    }

    public ArrayList<PolyMeshPolygon> getPolygons() {
        return new ArrayList<>(this.polygons);
    }

    public PolyMeshVertex getVertex(int index) {
        return vertices.get(index);
    }

    public PolyMeshPolygon getPolygon(int index) {
        return polygons.get(index);
    }

    public int getVertexCount() {
        return vertices.size();
    }

    public int getPolygonCount() {
        return polygons.size();
    }

    public double getOriginX() {
        return originX;
    }

    public double getOriginZ() {
        return originZ;
    }

    public double getMinY() {
        return minY;
    }

    public double getMaxY() {
        return maxY;
    }

    public double getWidth() {
        return width;
    }

    public double getDepth() {
        return depth;
    }

    public double getCellSize() {
        return cellSize;
    }

    public double getCellHeight() {
        return cellHeight;
    }

    public double getMaxEdgeError() {
        return maxEdgeError;
    }

    public int getMaxVerticesPerPolygon() {
        return maxVerticesPerPolygon;
    }
}
