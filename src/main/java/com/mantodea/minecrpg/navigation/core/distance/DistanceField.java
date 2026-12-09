package com.mantodea.minecrpg.navigation.core.distance;

public final class DistanceField {
    private final int[] distances;

    private final int maxDistance;

    DistanceField(int[] distances, int maxDistance) {
        if (distances == null)
            throw new IllegalArgumentException("Distances cannot be null");

        if (maxDistance < 0)
            throw new IllegalArgumentException("Max distance must be non-negative");

        this.distances = distances.clone();
        this.maxDistance = maxDistance;
    }

    public int[] getDistances() {
        return distances.clone();
    }

    public int getMaxDistance() {
        return maxDistance;
    }

    public int getDistance(int spanIndex) {
        if (spanIndex < 0 || spanIndex >= distances.length)
            throw new IndexOutOfBoundsException("Span index out of bounds");

        return distances[spanIndex];
    }

    public int getSpanCount() {
        return distances.length;
    }
}
