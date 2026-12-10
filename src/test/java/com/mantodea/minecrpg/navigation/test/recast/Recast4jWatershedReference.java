package com.mantodea.minecrpg.navigation.test.recast;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.distance.DistanceField;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;

final class Recast4jWatershedReference {
    private static final int LEVEL_STEP = 2;

    private static final int STACK_COUNT = 8;

    private static final int EXPAND_ITERATIONS = 8;

    private static final int UNASSIGNED = 0;

    private static final int MAX_DISTANCE = 0xffff;

    private static final CompactDirection[] DIRECTIONS = {
        CompactDirection.WEST,
        CompactDirection.SOUTH,
        CompactDirection.EAST,
        CompactDirection.NORTH
    };

    private Recast4jWatershedReference() {}

    static int[] build(CompactHeightfield heightfield, DistanceField distanceField) {
        var spanCount = heightfield.getSpanCount();

        var regionIds = new int[spanCount];

        var regionDistances = new int[spanCount];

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

            if (stackIndex == 0)
                sortCellsByLevel(level, heightfield, distanceField, regionIds, levelStacks);
            else
                appendStacks(levelStacks.get(stackIndex - 1), levelStacks.get(stackIndex), regionIds);

            expandRegions(
                EXPAND_ITERATIONS,
                level,
                heightfield,
                distanceField,
                regionIds,
                regionDistances,
                levelStacks.get(stackIndex),
                false
            );

            var currentStack = levelStacks.get(stackIndex);

            for (var i = 0; i < currentStack.size(); i += 3) {
                var x = currentStack.get(i);
                var z = currentStack.get(i + 1);
                var spanIndex = currentStack.get(i + 2);

                if (spanIndex >= 0 && regionIds[spanIndex] == UNASSIGNED) {
                    if (floodRegion(
                        x,
                        z,
                        spanIndex,
                        level,
                        nextRegionId,
                        heightfield,
                        distanceField,
                        regionIds,
                        regionDistances,
                        stack
                    ))
                        nextRegionId++;
                }
            }
        }

        expandRegions(
            EXPAND_ITERATIONS * 8,
            0,
            heightfield,
            distanceField,
            regionIds,
            regionDistances,
            stack,
            true
        );

        return regionIds;
    }

    private static void sortCellsByLevel(
        int startLevel,
        CompactHeightfield heightfield,
        DistanceField distanceField,
        int[] regionIds,
        ArrayList<ArrayList<Integer>> stacks
    ) {
        startLevel >>= 1;

        for (var stack : stacks)
            stack.clear();

        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var cell = heightfield.getCell(x, z);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;

                    if (heightfield.getSpan(spanIndex).getArea() == NavigationAreas.NULL.get()
                        || regionIds[spanIndex] != UNASSIGNED)
                        continue;

                    var level = distanceField.getDistance(spanIndex) >> 1;

                    var stackIndex = startLevel - level;

                    if (stackIndex >= STACK_COUNT)
                        continue;

                    if (stackIndex < 0)
                        stackIndex = 0;

                    var stack = stacks.get(stackIndex);

                    stack.add(x);
                    stack.add(z);
                    stack.add(spanIndex);
                }
            }
        }
    }

    private static void appendStacks(
        ArrayList<Integer> source,
        ArrayList<Integer> destination,
        int[] regionIds
    ) {
        for (var i = 0; i < source.size(); i += 3) {
            var spanIndex = source.get(i + 2);

            if (spanIndex < 0 || regionIds[spanIndex] != UNASSIGNED)
                continue;

            destination.add(source.get(i));
            destination.add(source.get(i + 1));
            destination.add(spanIndex);
        }
    }

    private static void expandRegions(
        int maxIterations,
        int level,
        CompactHeightfield heightfield,
        DistanceField distanceField,
        int[] regionIds,
        int[] regionDistances,
        ArrayList<Integer> stack,
        boolean fillStack
    ) {
        if (fillStack) {
            stack.clear();

            for (var z = 0; z < heightfield.getDepth(); z++) {
                for (var x = 0; x < heightfield.getWidth(); x++) {
                    var cell = heightfield.getCell(x, z);

                    for (var i = 0; i < cell.getCount(); i++) {
                        var spanIndex = cell.getIndex() + i;

                        if (distanceField.getDistance(spanIndex) < level
                            || regionIds[spanIndex] != UNASSIGNED)
                            continue;

                        if (heightfield.getSpan(spanIndex).getArea() == NavigationAreas.NULL.get())
                            continue;

                        stack.add(x);
                        stack.add(z);
                        stack.add(spanIndex);
                    }
                }
            }
        }
        else {
            for (var i = 0; i < stack.size(); i += 3) {
                var spanIndex = stack.get(i + 2);

                if (regionIds[spanIndex] != UNASSIGNED)
                    stack.set(i + 2, -1);
            }
        }

        var dirtyEntries = new ArrayList<Integer>();

        var iteration = 0;

        while (!stack.isEmpty()) {
            var failed = 0;

            dirtyEntries.clear();

            for (var i = 0; i < stack.size(); i += 3) {
                var spanIndex = stack.get(i + 2);

                if (spanIndex < 0) {
                    failed++;
                    continue;
                }

                var span = heightfield.getSpan(spanIndex);

                var bestRegionId = regionIds[spanIndex];

                var bestDistance = MAX_DISTANCE;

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

                if (bestRegionId != UNASSIGNED) {
                    stack.set(i + 2, -1);

                    dirtyEntries.add(spanIndex);
                    dirtyEntries.add(bestRegionId);
                    dirtyEntries.add(bestDistance);
                }
                else
                    failed++;
            }

            for (var i = 0; i < dirtyEntries.size(); i += 3) {
                var spanIndex = dirtyEntries.get(i);

                regionIds[spanIndex] = dirtyEntries.get(i + 1);

                regionDistances[spanIndex] = dirtyEntries.get(i + 2);
            }

            if (failed * 3 == stack.size())
                break;

            if (level > 0) {
                iteration++;

                if (iteration >= maxIterations)
                    break;
            }
        }
    }

    private static boolean floodRegion(
        int x,
        int z,
        int seedIndex,
        int level,
        int regionId,
        CompactHeightfield heightfield,
        DistanceField distanceField,
        int[] regionIds,
        int[] regionDistances,
        ArrayList<Integer> stack
    ) {
        var area = heightfield.getSpan(seedIndex).getArea();

        var levelThreshold = level >= LEVEL_STEP ? level - LEVEL_STEP : 0;

        stack.clear();

        stack.add(x);
        stack.add(z);
        stack.add(seedIndex);

        regionIds[seedIndex] = regionId;
        regionDistances[seedIndex] = 0;

        var spanCount = 0;

        while (!stack.isEmpty()) {
            var spanIndex = stack.remove(stack.size() - 1);
            var currentZ = stack.remove(stack.size() - 1);
            var currentX = stack.remove(stack.size() - 1);

            var span = heightfield.getSpan(spanIndex);

            var conflict = false;

            for (var i = 0; i < DIRECTIONS.length; i++) {
                var neighborIndex = span.getConnection(DIRECTIONS[i]);

                if (neighborIndex < 0)
                    continue;

                var neighbor = heightfield.getSpan(neighborIndex);

                if (neighbor.getArea() != area)
                    continue;

                var neighborRegionId = regionIds[neighborIndex];

                if (neighborRegionId != UNASSIGNED && neighborRegionId != regionId) {
                    conflict = true;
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
                    conflict = true;
                    break;
                }
            }

            if (conflict) {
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

                stack.add(currentX + direction.getOffsetX());
                stack.add(currentZ + direction.getOffsetZ());
                stack.add(neighborIndex);
            }
        }

        return spanCount > 0;
    }
}
