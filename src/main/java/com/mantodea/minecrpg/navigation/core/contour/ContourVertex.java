package com.mantodea.minecrpg.navigation.core.contour;

public record ContourVertex(int x, int y, int z, int flags) {
    public static final int REGION_MASK = 0xFFFF;

    public static final int AREA_BORDER = 0x20000;

    public ContourVertex {
        if (x < 0 || y < 0 || z < 0)
            throw new IllegalArgumentException("Contour vertex coordinates must be non-negative");

        if ((flags & ~(REGION_MASK | AREA_BORDER)) != 0)
            throw new IllegalArgumentException("Invalid contour vertex flags");
    }

    public int getNeighborRegionId() {
        return flags & REGION_MASK;
    }

    public boolean isAreaBorder() {
        return (flags & AREA_BORDER) != 0;
    }
}
