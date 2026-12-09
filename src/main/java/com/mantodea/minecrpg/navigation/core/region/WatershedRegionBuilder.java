package com.mantodea.minecrpg.navigation.core.region;

import java.util.ArrayList;
import java.util.Arrays;

import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.distance.DistanceField;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;

public final class WatershedRegionBuilder {
    private static final int LEVEL_STEP = 2;

    private static final int EXPAND_ITERATIONS = 8;

    private static final int UNASSIGNED = 0;

    private WatershedRegionBuilder() {}

    public static RegionSet build(CompactHeightfield heightfield, DistanceField distanceField) {
        if (heightfield == null)
            throw new IllegalArgumentException("CompactHeightfield cannot be null");

        if (distanceField == null)
            throw new IllegalArgumentException("DistanceField cannot be null");

        if (heightfield.getSpanCount() != distanceField.getSpanCount())
            throw new IllegalArgumentException("Span count does not match");
    
        var spanCount = heightfield.getSpanCount();

        var regionIds = new int[spanCount];

        var regionDistances = new int[spanCount];

        if (spanCount == 0)
            return new RegionSet(regionIds, new ArrayList<>());

        var buckets = createLevelBuckets(distanceField);

        var pending = new ArrayList<Integer>();

        var nextRegionId = 1;

        for (var bucketIndex = buckets.size() - 1; bucketIndex >= 0; bucketIndex--) {
            var currentLevel = bucketIndex * LEVEL_STEP;

            var currentBucket = buckets.get(bucketIndex);

            for (var spanIndex : currentBucket) {
                if (regionIds[spanIndex] != UNASSIGNED)
                    continue;
                
                pending.add(spanIndex);
            }

            expandRegions(heightfield, regionIds, regionDistances, pending, EXPAND_ITERATIONS);
        
            var floodThreshold = Math.max(0, currentLevel - LEVEL_STEP);

            for (var spanIndex : currentBucket) {
                if (regionIds[spanIndex] != UNASSIGNED)
                    continue;

                if (floodRegion(heightfield, distanceField, regionIds, regionDistances, spanIndex, nextRegionId, floodThreshold))
                    nextRegionId++;
            }

            removeAssignedSpans(pending, regionIds);
        }

        expandRegions(heightfield, regionIds, regionDistances, pending, EXPAND_ITERATIONS * 8);

        return createRegionSet(heightfield, regionIds, nextRegionId - 1);
    }

    private static ArrayList<ArrayList<Integer>> createLevelBuckets(DistanceField distanceField) {
        var maxBucket = distanceField.getMaxDistance() / LEVEL_STEP;

        var buckets = new ArrayList<ArrayList<Integer>>();

        for (var i = 0; i <= maxBucket; i++)
            buckets.add(new ArrayList<>());

        for (var spanIndex = 0; spanIndex < distanceField.getSpanCount(); spanIndex++) {
            var distance = distanceField.getDistance(spanIndex);

            var bucketIndex = Math.min(distance / LEVEL_STEP, maxBucket);

            buckets.get(bucketIndex).add(spanIndex);
        }

        return buckets;
    }

    private static void expandRegions(CompactHeightfield heightfield, int[] regionIds, int[] regionDistances, ArrayList<Integer> pending, int maxIterations) {
        var spanCount = regionIds.length;

        var nextRegionIds = new int[spanCount];

        var nextDistances = new int[spanCount];

        for (var iteration = 0; iteration < maxIterations; iteration++) {
            Arrays.fill(nextRegionIds, UNASSIGNED);
            
            var changed = false;

            for (var spanIndex : pending) {
                if (regionIds[spanIndex] != UNASSIGNED)
                    continue;

                var span = heightfield.getSpan(spanIndex);

                var bestRegionId = UNASSIGNED;

                var bestDistance = Integer.MAX_VALUE;

                for (var dir : CompactDirection.values()) {
                    var neighborIndex = span.getConnection(dir);

                    if (neighborIndex < 0)
                        continue;

                    var neighbor = heightfield.getSpan(neighborIndex);

                    if (span.getArea() != neighbor.getArea())
                        continue;

                    var neighborRegionId = regionIds[neighborIndex];

                    if (neighborRegionId == UNASSIGNED)
                        continue;

                    var candidateDistance = regionDistances[neighborIndex] + LEVEL_STEP;
                
                    if (candidateDistance < bestDistance) {
                        bestDistance = candidateDistance;
                        
                        bestRegionId = neighborRegionId;
                    }
                }

                if (bestRegionId == UNASSIGNED)
                    continue;
                
                nextRegionIds[spanIndex] = bestRegionId;

                nextDistances[spanIndex] = bestDistance;

                changed = true;
            }

            if (!changed)
                break;

            for (var spanIndex : pending) {
                if (nextRegionIds[spanIndex] == UNASSIGNED)
                    continue;

                regionIds[spanIndex] = nextRegionIds[spanIndex];

                regionDistances[spanIndex] = nextDistances[spanIndex];
            }
        }
    }

    private static boolean floodRegion(CompactHeightfield heightfield, DistanceField distanceField, int[] regionIds, int[] regionDistances, int seedIndex, int regionId, int floodThreshold) {
        var stack = new ArrayList<Integer>();

        var area = heightfield.getSpan(seedIndex).getArea();

        regionIds[seedIndex] = regionId;

        regionDistances[seedIndex] = 0;

        stack.add(seedIndex);

        var spanCount = 0;

        while (!stack.isEmpty()) {
            var lastIndex = stack.size() - 1;

            var spanIndex = stack.remove(lastIndex);

            var span = heightfield.getSpan(spanIndex);

            if (hasRegionConflict(heightfield, regionIds, spanIndex, regionId, area)) {
                regionIds[spanIndex] = UNASSIGNED;

                regionDistances[spanIndex] = Integer.MAX_VALUE;

                continue;
            }

            spanCount++;

            for (var dir : CompactDirection.values()) {
                var neighborIndex = span.getConnection(dir);

                if (neighborIndex < 0)
                    continue;

                if (regionIds[neighborIndex] != UNASSIGNED)
                    continue;

                var neighbor = heightfield.getSpan(neighborIndex);

                if (neighbor.getArea() != area)
                    continue;

                if (distanceField.getDistance(neighborIndex) < floodThreshold)
                    continue;

                regionIds[neighborIndex] = regionId;

                regionDistances[neighborIndex] = 0;

                stack.add(neighborIndex);
            }
        }

        return spanCount > 0;
    }

    private static boolean hasRegionConflict(CompactHeightfield heightfield, int[] regionIds, int spanIndex, int regionId, NavigationArea area) {
        var span = heightfield.getSpan(spanIndex);

        for (var dir : CompactDirection.values()) {
            var neighborIndex = span.getConnection(dir);

            if (neighborIndex < 0)
                continue;

            var neighbor = heightfield.getSpan(neighborIndex);

            if (neighbor.getArea() != area)
                continue;

            var neighborRegionId = regionIds[neighborIndex];

            if (neighborRegionId != UNASSIGNED && neighborRegionId != regionId)
                return true;

            var diagonalDirection = CompactDirection.values()[
                (dir.ordinal() + 1) % CompactDirection.values().length
            ];

            var diagonalIndex = neighbor.getConnection(diagonalDirection);

            if (diagonalIndex < 0)
                continue;
            
            var diagonal = heightfield.getSpan(diagonalIndex);

            if (diagonal.getArea() != area)
                continue;

            var diagonalRegionId = regionIds[diagonalIndex];

            if (diagonalRegionId != UNASSIGNED && diagonalRegionId != regionId)
                return true;
        }

        return false;
    }

    private static void removeAssignedSpans(ArrayList<Integer> pending, int[] regionIds) {
        pending.removeIf(spanIndex -> regionIds[spanIndex] != UNASSIGNED);
    }

    private static RegionSet createRegionSet(CompactHeightfield heightfield, int[] regionIds, int maxRegionId) {
        var spanCounts = new int[maxRegionId + 1];

        var areas = new ArrayList<NavigationArea>();

        var neighbors = new ArrayList<ArrayList<Integer>>();

        for (var i = 0; i <= maxRegionId; i++) {
            areas.add(null);

            neighbors.add(new ArrayList<>());
        }

        for (var spanIndex = 0; spanIndex < regionIds.length; spanIndex++) {
            var regionId = regionIds[spanIndex];

            if (regionId == UNASSIGNED)
                continue;

            spanCounts[regionId]++;

            if (areas.get(regionId) == null)
                areas.set(regionId, heightfield.getSpan(spanIndex).getArea());

            var span = heightfield.getSpan(spanIndex);

            for (var dir : CompactDirection.values()) {
                var neighborIndex = span.getConnection(dir);

                if (neighborIndex < 0)
                    continue;

                var neighborRegionId = regionIds[neighborIndex];

                if (neighborRegionId == UNASSIGNED || neighborRegionId == regionId)
                    continue;

                addUnique(neighbors.get(regionId), neighborRegionId);

                addUnique(neighbors.get(neighborRegionId), regionId);
            }
        }

        var regions = new ArrayList<Region>();

        for (var regionId = 1; regionId <= maxRegionId; regionId++) {
            if (spanCounts[regionId] == 0)
                continue;

            regions.add(
                new Region(
                    regionId, 
                    areas.get(regionId), 
                    spanCounts[regionId], 
                    neighbors.get(regionId)
                )
            );
        }

        return new RegionSet(regionIds, regions);
    }

    private static void addUnique(ArrayList<Integer> list, int value) {
        if (!list.contains(value))
            list.add(value);
    }
}
