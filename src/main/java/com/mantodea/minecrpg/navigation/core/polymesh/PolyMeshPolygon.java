package com.mantodea.minecrpg.navigation.core.polymesh;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;

public final class PolyMeshPolygon {
    private final int regionId;

    private final NavigationArea area;

    private final ArrayList<Integer> vertexIndices;

    private final ArrayList<Integer> neighborIndices;

    public PolyMeshPolygon(int regionId, NavigationArea area, ArrayList<Integer> vertexIndices) {
        if (regionId <= 0)
            throw new IllegalArgumentException("Region ID must be positive");

        if (area == null)
            throw new IllegalArgumentException("Area must be non-null");

        if (vertexIndices == null || vertexIndices.size() < 3)
            throw new IllegalArgumentException("Polygon must contain at least three vertices");

        this.regionId = regionId;
        this.area = area;
        this.vertexIndices = new ArrayList<>(vertexIndices);
        this.neighborIndices = new ArrayList<>();

        for (var index : this.vertexIndices) {
            if (index == null || index < 0)
                throw new IllegalArgumentException("Vertex index must be non-null and non-negative");
        }

        for (var i = 0; i < vertexIndices.size(); i++)
            neighborIndices.add(-1);
    }

    public int getRegionId() {
        return regionId;
    }

    public NavigationArea getArea() {
        return area;
    }

    public ArrayList<Integer> getVertexIndices() {
        return new ArrayList<>(vertexIndices);
    }

    public ArrayList<Integer> getNeighborIndices() {
        return new ArrayList<>(neighborIndices);
    }

    public int getVertexCount() {
        return vertexIndices.size();
    }

    public int getNeighborIndex(int edgeIndex) {
        return neighborIndices.get(edgeIndex);
    }

    void setNeighborIndex(int edgeIndex, int polygonIndex) {
        neighborIndices.set(edgeIndex, polygonIndex);
    }
}
