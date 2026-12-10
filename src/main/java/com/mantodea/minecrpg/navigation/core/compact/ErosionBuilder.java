package com.mantodea.minecrpg.navigation.core.compact;

import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;

public final class ErosionBuilder {
    private static final int MAX_DISTANCE = 255;

    private static final int CARDINAL_COST = 2;

    private static final int DIAGONAL_COST = 3;

    private ErosionBuilder() {}

    public static void erode(CompactHeightfield heightfield, int radius) {
        if (heightfield == null)
            throw new IllegalArgumentException("CompactHeightfield must be non-null");

        if (radius < 0)
            throw new IllegalArgumentException("Radius must be non-negative");

        var spanCount = heightfield.getSpanCount();
        var distances = new int[spanCount];

        for (var i = 0; i < spanCount; i++)
            distances[i] = MAX_DISTANCE;

        markBoundaries(heightfield, distances);

        calculateDistanceField(heightfield, distances);

        applyErosion(heightfield, distances, (long) radius * 2L);
    }

    private static void markBoundaries(CompactHeightfield heightfield, int[] distances) {
        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var cell = heightfield.getCell(x, z);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;

                    var span = heightfield.getSpan(spanIndex);

                    if (span.getArea() == NavigationAreas.NULL.get()) {
                        distances[spanIndex] = 0;

                        continue;
                    }

                    var walkableNeighborCount = 0;

                    for (var dir : CompactDirection.values()) {
                        var neighborIndex = span.getConnection(dir);

                        if (neighborIndex < 0)
                            continue;

                        if (heightfield.getSpan(neighborIndex).getArea() != NavigationAreas.NULL.get())
                            walkableNeighborCount++;
                    }

                    if (walkableNeighborCount != 4)
                        distances[spanIndex] = 0;
                }
            }
        }
    }

    private static void calculateDistanceField(CompactHeightfield heightfield, int[] distances) {
        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var cell = heightfield.getCell(x, z);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;

                    var span = heightfield.getSpan(spanIndex);

                    relaxCardinal(distances, spanIndex, span, CompactDirection.WEST);

                    relaxDiagonal(heightfield, distances, spanIndex, span, CompactDirection.WEST, CompactDirection.NORTH);

                    relaxCardinal(distances, spanIndex, span, CompactDirection.NORTH);

                    relaxDiagonal(heightfield, distances, spanIndex, span, CompactDirection.NORTH, CompactDirection.EAST);
                }
            }
        }

        for (var z = heightfield.getDepth() - 1; z >= 0; z--) {
            for (var x = heightfield.getWidth() - 1; x >= 0; x--) {
                var cell = heightfield.getCell(x, z);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;

                    var span = heightfield.getSpan(spanIndex);

                    relaxCardinal(distances, spanIndex, span, CompactDirection.EAST);

                    relaxDiagonal(heightfield, distances, spanIndex, span, CompactDirection.EAST, CompactDirection.SOUTH);

                    relaxCardinal(distances, spanIndex, span, CompactDirection.SOUTH);

                    relaxDiagonal(heightfield, distances, spanIndex, span, CompactDirection.SOUTH, CompactDirection.WEST);
                }
            }
        }
    }

    private static void relaxCardinal(int[] distances, int spanIndex, CompactSpan span, CompactDirection direction) {
        var neighborIndex = span.getConnection(direction);

        if (neighborIndex < 0)
            return;

        var candidate = Math.min(distances[neighborIndex] + CARDINAL_COST, MAX_DISTANCE);

        if (candidate < distances[spanIndex])
            distances[spanIndex] = candidate;
    }

    private static void relaxDiagonal(CompactHeightfield heightfield, int[] distances, int spanIndex, CompactSpan span, CompactDirection firstDirection, CompactDirection secondDirection) {
        var firstNeighborIndex = span.getConnection(firstDirection);

        if (firstNeighborIndex < 0)
            return;

        var firstNeighbor = heightfield.getSpan(firstNeighborIndex);

        var diagonalNeighborIndex = firstNeighbor.getConnection(secondDirection);

        if (diagonalNeighborIndex < 0)
            return;

        var candidate = Math.min(distances[diagonalNeighborIndex] + DIAGONAL_COST, MAX_DISTANCE);

        if (candidate < distances[spanIndex])
            distances[spanIndex] = candidate;
    }

    private static void applyErosion(CompactHeightfield heightfield, int[] distances, long threshold) {
        for (var i = 0; i < distances.length; i++)
            if (distances[i] < threshold)
                heightfield.getSpan(i).setArea(NavigationAreas.NULL.get());
    }
}
