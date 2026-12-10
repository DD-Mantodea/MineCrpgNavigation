package com.mantodea.minecrpg.navigation.core.contour;

import java.util.ArrayList;
import java.util.Objects;

import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;


public final class Contour {
    private final int regionId;

    private final NavigationArea area;

    private final ArrayList<ContourVertex> rawVertices;

    private ArrayList<ContourVertex> vertices;

    public Contour(int regionId, NavigationArea area, ArrayList<ContourVertex> vertices, ArrayList<ContourVertex> rawVertices) {
        if (regionId <= 0)
            throw new IllegalArgumentException("Region ID must be positive");

        if (area == null || !area.isWalkable())
            throw new IllegalArgumentException("Contour area must be walkable");

        if (vertices == null || vertices.size() < 3)
            throw new IllegalArgumentException("Contour must contain at least three vertices");
        
        if (rawVertices == null || rawVertices.size() < 3)
            throw new IllegalArgumentException("Raw contour must contain at least three vertices");

        this.regionId = regionId;
        this.area = area;
        this.vertices = copyAndValidate(vertices, true);
        this.rawVertices = copyAndValidate(rawVertices, false);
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

    void replaceVertices(ArrayList<ContourVertex> vertices) {
        if (vertices == null)
            throw new IllegalArgumentException("Vertices must be non-null");
        
        var copy = new ArrayList<ContourVertex>(vertices.size());

        for (var vertex : vertices)
            copy.add(Objects.requireNonNull(vertex, "Vertex must be non-null"));

        this.vertices = copy;
    }
    
    public ArrayList<ContourVertex> getRawVertices() {
        return new ArrayList<>(rawVertices);
    }

    public int getRawVertexCount() {
        return rawVertices.size();
    }
    
    private static ArrayList<ContourVertex> copyAndValidate(ArrayList<ContourVertex> source, boolean validateAdjacentDuplicates) {
        if (source == null || source.size() < 3)
            throw new IllegalArgumentException("Source must contain at least three vertices");

        var copy = new ArrayList<ContourVertex>(source.size());

        for (var vertex : source) 
            copy.add(Objects.requireNonNull(vertex, "Vertex must be non-null"));

        if (validateAdjacentDuplicates)
            validateNoAdjacentDuplicates(copy);

        return copy;
    }

    private static void validateNoAdjacentDuplicates(ArrayList<ContourVertex> vertices) {
        for (var i = 0; i < vertices.size(); i++) {
            var current = vertices.get(i);

            var next = vertices.get((i + 1) % vertices.size());

            if (current.x() == next.x() && current.z() == next.z())
                throw new IllegalArgumentException("Adjacent vertices cannot be duplicates");
        }
    }
}
