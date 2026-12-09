package com.mantodea.minecrpg.navigation.core.contour;

public record ContourVertex(int x, int height, int z) {
    public ContourVertex {
        if (x < 0 || height < 0 || z < 0) {
            throw new IllegalArgumentException("Contour vertex coordinates must be non-negative");
        }
    }
}
