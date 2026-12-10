package com.mantodea.minecrpg.navigation.core.contour;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.region.RegionSet;

public final class ContourWalker {
    private static final int MAX_ITERATIONS = 40000;

    private ContourWalker() {}

    public static ArrayList<ContourVertex> walk(int x, int z, int spanIndex, CompactHeightfield heightfield, RegionSet regionSet, int[] flags) {
        if (heightfield == null)
            throw new IllegalArgumentException("CompactHeightfield must be non-null");

        if (regionSet == null)
            throw new IllegalArgumentException("RegionSet must be non-null");

        if (flags == null)
            throw new IllegalArgumentException("Flags must be non-null");

        if (x < 0 || x >= heightfield.getWidth() || z < 0 || z >= heightfield.getDepth())
            throw new IllegalArgumentException("Coordinates out of bounds");

        if (spanIndex < 0 || spanIndex >= heightfield.getSpanCount())
            throw new IllegalArgumentException("Span index out of bounds");

        if (flags.length != heightfield.getSpanCount() || regionSet.getSpanCount() != heightfield.getSpanCount())
            throw new IllegalArgumentException("Span count does not match");

        var startFlags = flags[spanIndex] & 0xF;

        if (startFlags == 0 || startFlags == 0xF)
            throw new IllegalArgumentException("Span has no traceable contour boundary");

        var direction = 0;

        while ((startFlags & (1 << direction)) == 0)
            direction++;

        var startDirection = direction;
        
        var startSpanIndex = spanIndex;

        var currentRegionId = regionSet.getRegionId(spanIndex);

        if (currentRegionId == 0)
            throw new IllegalArgumentException("Cannot trace an unassigned span");

        var contourArea = heightfield.getSpan(spanIndex).getArea();

        var vertices = new ArrayList<ContourVertex>();

        for (var iteration = 0; iteration < MAX_ITERATIONS; iteration++) {
            if ((flags[spanIndex] & (1 << direction)) != 0) {
                var span = heightfield.getSpan(spanIndex);

                var cornerY = getCornerHeight(spanIndex, direction, heightfield);

                var vertexX = x;

                var vertexZ = z;

                switch (direction) {
                    case 0 -> vertexZ++;
                    case 1 -> {
                        vertexX++;

                        vertexZ++;
                    }
                    case 2 -> vertexX++;
                    case 3 -> {}
                    default -> throw new IllegalArgumentException("Invalid direction");
                }

                var neighborIndex = span.getConnection(toMineDirection(direction));

                var neighborRegionId = 0;

                var vertexFlags = 0;

                if (neighborIndex >= 0) {
                    neighborRegionId = regionSet.getRegionId(neighborIndex);

                    if (heightfield.getSpan(neighborIndex).getArea() != contourArea)
                        vertexFlags |= ContourVertex.AREA_BORDER;
                }

                vertexFlags |= neighborRegionId & ContourVertex.REGION_MASK;

                vertices.add(
                    new ContourVertex(vertexX, cornerY, vertexZ, vertexFlags)
                );

                flags[spanIndex] &= ~(1 << direction);

                direction = (direction + 1) & 3;
            }
            else {
                var span = heightfield.getSpan(spanIndex);

                var mineDirection = toMineDirection(direction);

                var neighborIndex = span.getConnection(mineDirection);

                if (neighborIndex >= 0)
                    throw new IllegalStateException("Contour boundary is not connected at span " + spanIndex + ", direction " + direction);

                x += mineDirection.getOffsetX();

                z += mineDirection.getOffsetZ();

                spanIndex = neighborIndex;

                direction = (direction + 3) & 0x3;
            }

            if (spanIndex == startSpanIndex && direction == startDirection)
                return vertices;
        }

        throw new IllegalStateException("Contour tracing exceeded maximum iterations");
    }

    private static int getCornerHeight(int spanIndex, int direction, CompactHeightfield heightfield) {
        var height = heightfield.getSpan(spanIndex).getY();

        var nextDirection = (direction + 1) % 4;

        var span = heightfield.getSpan(spanIndex);

        var neighborIndex = span.getConnection(toMineDirection(direction));

        if (neighborIndex >= 0) {
            var neighbor = heightfield.getSpan(neighborIndex);

            height = Math.max(height, neighbor.getY());

            var diagonalIndex = neighbor.getConnection(toMineDirection(nextDirection));

            if (diagonalIndex >= 0)
                height = Math.max(height, heightfield.getSpan(diagonalIndex).getY());
        }

        neighborIndex = span.getConnection(toMineDirection(nextDirection));

        if (neighborIndex >= 0) {
            var neighbor = heightfield.getSpan(neighborIndex);

            height = Math.max(height, neighbor.getY());

            var diagonalIndex = neighbor.getConnection(toMineDirection(direction));

            if (diagonalIndex >= 0)
                height = Math.max(height, heightfield.getSpan(diagonalIndex).getY());
        }

        return height;
    }

    private static CompactDirection toMineDirection(int recastDirection) {
        return switch (recastDirection) {
            case 0 -> CompactDirection.WEST;
            case 1 -> CompactDirection.SOUTH;
            case 2 -> CompactDirection.EAST;
            case 3 -> CompactDirection.NORTH;
            default -> throw new IllegalArgumentException("Invalid direction");
        };
    }
}
