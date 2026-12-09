package com.mantodea.minecrpg.navigation.core.contour;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;

public final class Contour {
    private final int regionId;

    private final NavigationArea area;

    private final ArrayList<ContourVertex> vertices;

    public Contour(int regionId, NavigationArea area, ArrayList<ContourVertex> vertices) {
        if (regionId <= 0)
            throw new IllegalArgumentException("Region ID must be positive");

        if (area == null || !area.isWalkable())
            throw new IllegalArgumentException("Contour area must be walkable");

        if (vertices == null || vertices.size() < 3)
            throw new IllegalArgumentException("Contour must contain at least three vertices");
        
        var vertexCopy = new ArrayList<ContourVertex>(vertices);

        for (var i = 0; i < vertexCopy.size(); i++) {
            var vertex = vertexCopy.get(i);

            if (vertex == null)
                throw new IllegalArgumentException("Contour vertex cannot be null");

            var next = vertexCopy.get((i + 1) % vertexCopy.size());

            if (vertex.equals(next))
                throw new IllegalArgumentException("Contour cannot contain consecutive duplicate vertices");
        }

        this.regionId = regionId;
        this.area = area;
        this.vertices = vertices;
    }

    public int getRegionId() {
        return regionId;
    }

    public NavigationArea getArea() {
        return area;
    }

    public ArrayList<ContourVertex> getVertices() {
        return new ArrayList<>(vertices);
    }

    public int getVertexCount() {
        return vertices.size();
    }
}
