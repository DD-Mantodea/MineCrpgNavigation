package com.mantodea.minecrpg.navigation.core.distance;

import java.util.Arrays;

import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;

public final class DistanceFieldBuilder {
    private static final int UNREACHABLE = Integer.MAX_VALUE / 4;

    private static final int CARDINAL_COST = 2;
    
    private static final int DIAGONAL_COST = 3;

    private static final int BLUR_THRESHOLD = 2;

    private DistanceFieldBuilder() {}

    public static DistanceField build(CompactHeightfield heightfield) {
        if (heightfield == null)
            throw new IllegalArgumentException("CompactHeightfield cannot be null");

        var distances = new int[heightfield.getSpanCount()];

        Arrays.fill(distances, UNREACHABLE);

        markBoundaries(heightfield, distances);

        calculateDistanceField(heightfield, distances);

        var maxDistance = calculateMaxDistance(distances);

        var blurredDistances = blur(heightfield, distances);

        return new DistanceField(blurredDistances, maxDistance);
    }

    private static void markBoundaries(CompactHeightfield heightfield, int[] distances) {
        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var cell = heightfield.getCell(x, z);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;

                    var span = heightfield.getSpan(spanIndex);

                    if (!span.getArea().isWalkable()) {
                        distances[spanIndex] = 0;

                        continue;
                    }

                    var connectedCount = 0;

                    for (var dir : CompactDirection.values()) {
                        var neighborIndex = span.getConnection(dir);

                        if (neighborIndex < 0)
                            continue;

                        var neighbor = heightfield.getSpan(neighborIndex);

                        if (neighbor.getArea() == span.getArea())
                            connectedCount++;
                    }

                    if (connectedCount != 4)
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

                    if (!heightfield.getSpan(spanIndex).getArea().isWalkable())
                        continue;

                    relax(heightfield, distances, spanIndex, CompactDirection.WEST, CARDINAL_COST);

                    relax(heightfield, distances, spanIndex, CompactDirection.NORTH, CARDINAL_COST);
                
                    relaxDiagonal(heightfield, distances, spanIndex, CompactDirection.WEST, CompactDirection.NORTH, DIAGONAL_COST);

                    relaxDiagonal(heightfield, distances, spanIndex, CompactDirection.NORTH, CompactDirection.EAST, DIAGONAL_COST);
                }
            }
        }

        for (var z = heightfield.getDepth() - 1; z >= 0; z--) {
            for (var x = heightfield.getWidth() - 1; x >= 0; x--) {
                var cell = heightfield.getCell(x, z);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;

                    if (!heightfield.getSpan(spanIndex).getArea().isWalkable())
                        continue;

                    relax(heightfield, distances, spanIndex, CompactDirection.EAST, CARDINAL_COST);

                    relax(heightfield, distances, spanIndex, CompactDirection.SOUTH, CARDINAL_COST);

                    relaxDiagonal(heightfield, distances, spanIndex, CompactDirection.EAST, CompactDirection.SOUTH, DIAGONAL_COST);

                    relaxDiagonal(heightfield, distances, spanIndex, CompactDirection.SOUTH, CompactDirection.WEST, DIAGONAL_COST);
                }
            }
        }
    }

    private static void relax(CompactHeightfield heightfield, int[] distances, int spanIndex, CompactDirection direction, int cost) {
        var neighborIndex = heightfield.getSpan(spanIndex).getConnection(direction);

        if (neighborIndex < 0)
            return;

        updateDistance(distances, spanIndex, neighborIndex, cost);
    }

    private static void relaxDiagonal(CompactHeightfield heightfield, int[] distances, int spanIndex, CompactDirection firstDirection, CompactDirection secondDirection, int cost) {
        var firstIndex = heightfield.getSpan(spanIndex).getConnection(firstDirection);

        if (firstIndex < 0)
            return;

        var diagonalIndex = heightfield.getSpan(firstIndex).getConnection(secondDirection);

        if (diagonalIndex < 0)
            return;

        updateDistance(distances, spanIndex, diagonalIndex, cost);
    }
    
    private static void updateDistance(int[] distances, int spanIndex, int neighborIndex, int cost) {
        var candidate = distances[neighborIndex] + cost;

        if (candidate < distances[spanIndex])
            distances[spanIndex] = candidate;
    }

    private static int calculateMaxDistance(int[] distances) {
        var maxDistance = 0;

        for (var distance : distances) 
            maxDistance = Math.max(maxDistance, distance);

        return maxDistance;
    }

    private static int[] blur(CompactHeightfield heightfield, int[] source) {
        var result = new int[source.length];

        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var cell = heightfield.getCell(x, z);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;
                    
                    var span = heightfield.getSpan(spanIndex);

                    var centerDistance = source[spanIndex];

                    if (!span.getArea().isWalkable() || centerDistance <= BLUR_THRESHOLD) {
                        result[spanIndex] = centerDistance;

                        continue;
                    }

                    var sum = centerDistance;

                    for (var dir : CompactDirection.values()) {
                        var neighborIndex = span.getConnection(dir);

                        if (neighborIndex < 0) {
                            sum += centerDistance * 2;

                            continue;
                        }

                        sum += source[neighborIndex];

                        var nextDirection = CompactDirection.values()[(dir.ordinal() + 1) % CompactDirection.values().length];

                        var diagonalIndex = heightfield.getSpan(neighborIndex).getConnection(nextDirection);

                        if (diagonalIndex >= 0)
                            sum += source[diagonalIndex];
                        else
                            sum += centerDistance;
                    }

                    result[spanIndex] = (sum + 5) / 9;
                }
            }
        }

        return result;
    }
}
