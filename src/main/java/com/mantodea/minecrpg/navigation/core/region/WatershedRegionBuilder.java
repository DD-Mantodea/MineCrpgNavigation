package com.mantodea.minecrpg.navigation.core.region;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.distance.DistanceField;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;

public final class WatershedRegionBuilder {
    private static final int LEVEL_STEP = 2;

    private static final int EXPAND_ITERATIONS = 8;

    private static final int UNASSIGNED = 0;

    private static final int STACK_COUNT = 8;

    private static final CompactDirection[] DIRECTIONS = {
        CompactDirection.WEST,
        CompactDirection.SOUTH,
        CompactDirection.EAST,
        CompactDirection.NORTH
    };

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

        var levelStacks = new ArrayList<ArrayList<Integer>>();

        for (var i = 0; i < STACK_COUNT; i++)
            levelStacks.add(new ArrayList<>());

        var stack = new ArrayList<Integer>();

        var nextRegionId = 1;

        var level = (distanceField.getMaxDistance() + 1) & ~1;

        var stackIndex = -1;

        while (level > 0) {
            level = level >= LEVEL_STEP ? level - LEVEL_STEP : 0;

            stackIndex = (stackIndex + 1) & (STACK_COUNT - 1);

            var currentStack = levelStacks.get(stackIndex);

            if (stackIndex == 0)
                sortCellsByLevel(level, heightfield, distanceField, regionIds, levelStacks);
            else
                appendStacks(levelStacks.get(stackIndex - 1), stack, regionIds);

            expandRegions(EXPAND_ITERATIONS, level, heightfield, distanceField, regionIds, regionDistances, currentStack, false);
            
            for (var spanIndex : currentStack) {
                if (spanIndex < 0 || regionIds[spanIndex] != UNASSIGNED)
                    continue;

                if (floodRegion(heightfield, distanceField, regionIds, regionDistances, spanIndex, nextRegionId, level, stack))
                    nextRegionId++;
            }
        }

        for (var spanIndex = 0; spanIndex < spanCount; spanIndex++) {
            if (regionIds[spanIndex] != UNASSIGNED)
                continue;

            if (heightfield.getSpan(spanIndex).getArea() == NavigationArea.NULL)
                continue;

            if (floodRegion(heightfield, distanceField, regionIds, regionDistances, spanIndex, nextRegionId, 0, stack))
                nextRegionId++;
        }

        expandRegions(EXPAND_ITERATIONS * 8, 0, heightfield, distanceField, regionIds, regionDistances, stack, true);
    
        return createRegionSet(heightfield, regionIds, nextRegionId - 1);
    }

    private static void sortCellsByLevel(int startLevel, CompactHeightfield heightfield, DistanceField distanceField, int[] regionIds, ArrayList<ArrayList<Integer>> stacks) {
        startLevel >>= 1;

        for (var stack : stacks)
            stack.clear();

        for (var spanIndex = 0; spanIndex < heightfield.getSpanCount(); spanIndex++) {
            if (heightfield.getSpan(spanIndex).getArea() == NavigationArea.NULL || regionIds[spanIndex] != UNASSIGNED)
            continue;

            var level = distanceField.getDistance(spanIndex) >> 1;

            var stackIndex = startLevel - level;

            if (stackIndex >= STACK_COUNT)
                continue;

            if (stackIndex < 0)
                stackIndex = 0;

            stacks.get(stackIndex).add(spanIndex);
        }
    }

    private static void appendStacks(ArrayList<Integer> source, ArrayList<Integer> destination, int[] regionIds) {
        for (var spanIndex : source) {
            if (spanIndex < 0 || regionIds[spanIndex] != UNASSIGNED)
                continue;

            destination.add(spanIndex);
        }
    }

    private static void expandRegions(int maxIterations, int level, CompactHeightfield heightfield, DistanceField distanceField, int[] regionIds, int[] regionDistances, ArrayList<Integer> stack, boolean fillStack) {
        if (fillStack) {
            stack.clear();

            for (var spanIndex = 0; spanIndex < heightfield.getSpanCount(); spanIndex++) {
                if (distanceField.getDistance(spanIndex) < level || regionIds[spanIndex] != UNASSIGNED)
                    continue;

                if (heightfield.getSpan(spanIndex).getArea() == NavigationArea.NULL)
                    continue;

                stack.add(spanIndex);
            }
        }
        else {
            for (var i = 0; i < stack.size(); i++) {
                var spanIndex = stack.get(i);

                if (regionIds[spanIndex] != UNASSIGNED)
                    stack.set(i, -1);
            }
        }

        var dirtyEntries = new ArrayList<Integer>();

        var iteration = 0;

        while (!stack.isEmpty()) {
            var failed = 0;

            dirtyEntries.clear();

            for (var i = 0; i < stack.size(); i++) {
                var spanIndex = stack.get(i);

                if (spanIndex < 0) {
                    failed++;

                    continue;
                }

                var span = heightfield.getSpan(spanIndex);

                var bestRegionId = UNASSIGNED;

                var bestDistance = 0xffff;

                var area = span.getArea();

                for (var direction : DIRECTIONS) {
                    var neighborIndex = span.getConnection(direction);

                    if (neighborIndex < 0)
                        continue;

                    var neighbor = heightfield.getSpan(neighborIndex);

                    if (neighbor.getArea() != area)
                        continue;

                    var neighborRegionId = regionIds[neighborIndex];

                    if (neighborRegionId > UNASSIGNED) {
                        var candidateDistance = regionDistances[neighborIndex] + LEVEL_STEP;

                        if (candidateDistance < bestDistance) {
                            bestRegionId = neighborRegionId;

                            bestDistance = candidateDistance;
                        }
                    }
                }

                if (bestRegionId == UNASSIGNED) {
                    failed++;
                    continue;
                }

                stack.set(i, -1);

                dirtyEntries.add(spanIndex);
                dirtyEntries.add(bestRegionId);
                dirtyEntries.add(bestDistance);
            }

            for (var i = 0; i < dirtyEntries.size(); i += 3) {
                var spanIndex = dirtyEntries.get(i);

                regionIds[spanIndex] = dirtyEntries.get(i + 1);

                regionDistances[spanIndex] = dirtyEntries.get(i + 2);
            }

            if (failed == stack.size())
                break;

            if (level > 0) {
                iteration++;

                if (iteration >= maxIterations)
                    break;
            }
        }
    }

    private static boolean floodRegion(CompactHeightfield heightfield, DistanceField distanceField, int[] regionIds, int[] regionDistances, int seedIndex, int regionId, int level, ArrayList<Integer> stack) {
        var area = heightfield.getSpan(seedIndex).getArea();

        var levelThreshold = level >= LEVEL_STEP ? level - LEVEL_STEP : 0;

        stack.clear();

        stack.add(seedIndex);

        regionIds[seedIndex] = regionId;

        regionDistances[seedIndex] = 0;

        var spanCount = 0;

        while (!stack.isEmpty()) {
            var lastIndex = stack.size() - 1;

            var spanIndex = stack.remove(lastIndex);

            var span = heightfield.getSpan(spanIndex);

            var hasConflict = false;

            for (var i = 0; i < DIRECTIONS.length; i++) {
                var neighborIndex = span.getConnection(DIRECTIONS[i]);

                if (neighborIndex < 0)
                    continue;

                var neighbor = heightfield.getSpan(neighborIndex);

                if (neighbor.getArea() != area)
                    continue;

                var neighborRegionId = regionIds[neighborIndex];

                if (neighborRegionId != UNASSIGNED && neighborRegionId != regionId) {
                    hasConflict = true;
                    break;
                }

                var diagonalDirection = DIRECTIONS[(i + 1) & 3];

                var diagonalIndex = neighbor.getConnection(diagonalDirection);

                if (diagonalIndex < 0)
                    continue;

                var diagonal = heightfield.getSpan(diagonalIndex);

                if (diagonal.getArea() != area)
                    continue;

                var diagonalRegionId = regionIds[diagonalIndex];

                if (diagonalRegionId != UNASSIGNED && diagonalRegionId != regionId) {
                    hasConflict = true;
                    break;
                }
            }

            if (hasConflict) {
                regionIds[spanIndex] = UNASSIGNED;
                continue;
            }

            spanCount++;

            for (var direction : DIRECTIONS) {
                var neighborIndex = span.getConnection(direction);

                if (neighborIndex < 0 || regionIds[neighborIndex] != UNASSIGNED)
                    continue;

                var neighbor = heightfield.getSpan(neighborIndex);

                if (neighbor.getArea() != area)
                    continue;

                if (distanceField.getDistance(neighborIndex) < levelThreshold)
                    continue;

                regionIds[neighborIndex] = regionId;

                regionDistances[neighborIndex] = 0;

                stack.add(neighborIndex);
            }
        }

        return spanCount > 0;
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
