package com.mantodea.minecrpg.navigation.core.polymesh;

public record PolyMeshVertex(int x, int y, int z) {
    public PolyMeshVertex {
        if (x < 0 || y < 0 || z < 0)
            throw new IllegalArgumentException("Coordinates must be non-negative");
    }
}
