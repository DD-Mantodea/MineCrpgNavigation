package com.mantodea.minecrpg.navigation.core.contour;

import com.mantodea.minecrpg.navigation.core.math.Vector2i;
import com.mantodea.minecrpg.navigation.core.math.Vector3i;

public record ContourVertex(Vector3i position, int flags) {
    public static final int REGION_MASK = 0xFFFF;

    public static final int AREA_BORDER = 0x20000;

    public ContourVertex {
        if (position == null)
            throw new IllegalArgumentException("Contour vertex position must be non-null");

        if (position.x() < 0 || position.y() < 0 || position.z() < 0)
            throw new IllegalArgumentException("Contour vertex coordinates must be non-negative");

        if ((flags & ~(REGION_MASK | AREA_BORDER)) != 0)
            throw new IllegalArgumentException("Invalid contour vertex flags");
    }

    public ContourVertex(int x, int y, int z, int flags) {
        this(new Vector3i(x, y, z), flags);
    }

    public int getNeighborRegionId() {
        return flags & REGION_MASK;
    }

    public boolean isAreaBorder() {
        return (flags & AREA_BORDER) != 0;
    }

    public int x() {
        return position.x();
    }

    public int y() {
        return position.y();
    }

    public int z() {
        return position.z();
    }

    public Vector2i positionXZ() {
        return position.xz();
    }

    public boolean same(ContourVertex other) {
        return positionXZ().same(other.positionXZ());
    }
}
