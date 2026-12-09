package com.mantodea.minecrpg.navigation.core.region;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.region.Region;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;

public final class RegionFilter {
    private static final int UNASSIGNED = 0;

    private static final int[] DIRECTIONS = {
        CompactDirection.WEST.ordinal(),
        CompactDirection.SOUTH.ordinal(),
        CompactDirection.EAST.ordinal(),
        CompactDirection.NORTH.ordinal()
    };
    
    private RegionFilter() {}
    
    public static RegionSet filter(CompactHeightfield heightfield, RegionSet regionSet, int minRegionSize, int mergeRegionSize) {
        if (heightfield == null)
            throw new IllegalArgumentException("CompactHeightfield must be non-null");

        if (regionSet == null)
            throw new IllegalArgumentException("RegionSet must be non-null");

        if (heightfield.getSpanCount() != regionSet.getSpanCount())
            throw new IllegalArgumentException("Span count does not match");

        if (minRegionSize < 0 || mergeRegionSize < 0)
            throw new IllegalArgumentException("Region sizes must be non-negative");

        var regionIds = regionSet.getSpanRegionIds();

        var regionCount = regionSet.getRegionCount();

        if (regionCount == 0)
            return regionSet;

        var areas = new ArrayList<NavigationArea>();

        for (var regionId = 1; regionId <= regionCount; regionId++) 
            areas.add(regionSet.getRegion(regionId).getArea());

        var regions = buildRegions(heightfield, regionIds, regionCount);

        removeSmallRegions(regions, minRegionSize);

        mergeRegions(regions, mergeRegionSize);

        remapRegionIds(regionIds, regions);

        return createRegionSet(heightfield, regionIds, getAreas(regions));
    }

    private static RegionData[] buildRegions(CompactHeightfield heightfield, int[] regionIds, int regionCount) {
        var regions = new RegionData[regionCount + 1];

        for (var i = 0; i <= regionCount; i++)
            regions[i] = new RegionData(i);

        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var cell = heightfield.getCell(x, z);

                for (var i = cell.getIndex(); i < cell.getIndex() + cell.getCount(); i++) {
                    var regionId = regionIds[i];

                    if (regionId == UNASSIGNED)
                        continue;

                    var region = regions[regionId];

                    region.spanCount++;

                    if (region.area == null)
                        region.area = heightfield.getSpan(i).getArea();

                    for (var j = cell.getIndex(); j < cell.getIndex() + cell.getCount(); j++) {
                        if (i == j)
                            continue;

                        var floorId = regionIds[j];

                        if (floorId == UNASSIGNED || floorId >= regions.length)
                            continue;

                        if (floorId == regionId)
                            region.overlap = true;

                        addUnique(region.floors, floorId);
                    }

                    if (!region.connections.isEmpty())
                        continue;

                    var direction = -1;

                    for (var dir = 0; dir < 4; dir++) {
                        if (isSolidEdge(heightfield, regionIds, i, dir)) {
                            direction = dir;
                            break;
                        }
                    }

                    if (direction != -1)
                        walkContour(heightfield, regionIds, x, z, i, direction, region.connections);
                }
            }
        }

        return regions;
    }

    private static boolean isSolidEdge(CompactHeightfield heightfield, int[] regionIds, int spanIndex, int direction) {
        var span = heightfield.getSpan(spanIndex);

        var neighborIndex = span.getConnection(getDirection(direction));

        var neighborRegionId = neighborIndex < 0
            ? UNASSIGNED
            : regionIds[neighborIndex];

        return neighborRegionId != regionIds[spanIndex];
    }

    private static void walkContour(CompactHeightfield heightfield, int[] regionIds, int x, int z, int spanIndex, int direction, ArrayList<Integer> connections) {
        var startDirection = direction;

        var startSpanIndex = spanIndex;

        var span = heightfield.getSpan(spanIndex);

        var neighborIndex = span.getConnection(getDirection(direction));

        var currentRegionId = neighborIndex < 0
            ? UNASSIGNED
            : regionIds[neighborIndex];

        connections.add(currentRegionId);

        var iteration = 0;

        while (++iteration < 40000) {
            span = heightfield.getSpan(spanIndex);

            if (isSolidEdge(heightfield, regionIds, spanIndex, direction)) {
                neighborIndex = span.getConnection(getDirection(direction));

                var neighborRegionId = neighborIndex < 0
                    ? UNASSIGNED
                    : regionIds[neighborIndex];

                if (neighborRegionId != currentRegionId) {
                    currentRegionId = neighborRegionId;

                    connections.add(currentRegionId);
                }

                direction = (direction + 1) & 3;
            }
            else {
                var nextDirection = getDirection(direction);

                neighborIndex = span.getConnection(nextDirection);

                if (neighborIndex < 0)
                    return;

                x += nextDirection.getOffsetX();

                z += nextDirection.getOffsetZ();

                spanIndex = neighborIndex;

                direction = (direction + 3) & 3;
            }

            if (startSpanIndex == spanIndex && startDirection == direction)
                break;
        }

        removeAdjacentNeighbors(connections);
    }

    private static CompactDirection getDirection(int direction) {
        return switch (direction) {
            case 0 -> CompactDirection.WEST;
            case 1 -> CompactDirection.SOUTH;
            case 2 -> CompactDirection.EAST;
            case 3 -> CompactDirection.NORTH;
            default -> throw new IllegalArgumentException("Invalid direction");
        };
    }

    private static void removeAdjacentNeighbors(ArrayList<Integer> connections) {
        for (var i = 0; i < connections.size() && connections.size() > 1;) {
            var next = (i + 1) % connections.size();

            if (connections.get(i).equals(connections.get(next)))
                connections.remove(i);
            else i++;
        }
    }

    private static void removeSmallRegions(RegionData[] regions, int minRegionSize) {
        if (minRegionSize <= 0)
            return;

        var stack = new ArrayList<Integer>();

        var trace = new ArrayList<Integer>();

        for (var i = 1; i < regions.length; i++) {
            var region = regions[i];

            if (region.id == UNASSIGNED || region.spanCount == 0 || region.visited)
                continue;

            var spanCount = 0;

            stack.clear();

            trace.clear();

            region.visited = true;

            stack.add(i);

            while (!stack.isEmpty()) {
                var regionIndex = stack.remove(stack.size() - 1);

                var current = regions[regionIndex];

                spanCount += current.spanCount;

                trace.add(regionIndex);

                for (var neighborId : current.connections) {
                    if (neighborId == UNASSIGNED || neighborId >= regions.length)
                        continue;

                    var neighbor = regions[neighborId];

                    if (neighbor.visited || neighbor.id == UNASSIGNED || neighbor.spanCount == 0)
                        continue;

                    neighbor.visited = true;

                    stack.add(neighborId);
                }
            }

            if (spanCount >= minRegionSize)
                continue;

            for (var regionIndex : trace) {
                regions[regionIndex].id = UNASSIGNED;

                regions[regionIndex].spanCount = 0;

                regions[regionIndex].connections.clear();
            }
        }
    }

    private static void mergeRegions(RegionData[] regions, int mergeRegionSize) {
        var mergeCount = 0;

        do {
            mergeCount = 0;

            for (var i = 1; i < regions.length; i++) {
                var region = regions[i];

                if (region.id == UNASSIGNED || region.spanCount == 0 || region.overlap)
                    continue;

                if (region.spanCount > mergeRegionSize && region.connections.contains(UNASSIGNED))
                    continue;

                var smallest = Integer.MAX_VALUE;
                var mergeId = region.id;

                for (var neighborId : region.connections) {
                    if (neighborId == UNASSIGNED || neighborId >= regions.length)
                        continue;

                    var neighbor = regions[neighborId];

                    if (neighbor.id == UNASSIGNED || neighbor.spanCount == 0 || neighbor.overlap)
                        continue;

                    if (neighbor.spanCount >= smallest)
                        continue;

                    if (!canMergeWithRegion(region, neighbor) || !canMergeWithRegion(neighbor, region))
                        continue;

                    smallest = neighbor.spanCount;
                    mergeId = neighbor.id;
                }

                if (mergeId == region.id)
                    continue;

                var target = regions[mergeId];

                if (!mergeRegionData(target, region))
                    continue;

                var oldId = region.id;

                for (var j = 1; j < regions.length; j++) {
                    var current = regions[j];

                    if (current.id == UNASSIGNED)
                        continue;

                    if (current.id == oldId)
                        current.id = mergeId;

                    replaceNeighbor(current, oldId, mergeId);
                }

                mergeCount++;
            }
        }
        while (mergeCount > 0);
    }

    private static boolean canMergeWithRegion(RegionData source, RegionData target) {
        if (source.area != target.area)
            return false;

        var connectionCount = 0;

        for (var neighborId : source.connections)
            if (neighborId == target.id)
                connectionCount++;

        if (connectionCount > 1)
            return false;

        return !source.floors.contains(target.id);
    }

    private static boolean mergeRegionData(RegionData target, RegionData source) {
        var targetConnections = new ArrayList<Integer>(target.connections);
        var sourceConnections = source.connections;

        var targetInsertion = targetConnections.indexOf(source.id);
        var sourceInsertion = sourceConnections.indexOf(target.id);

        if (targetInsertion < 0 || sourceInsertion < 0)
            return false;

        target.connections.clear();

        for (var i = 0; i < targetConnections.size() - 1; i++)
            target.connections.add(
                targetConnections.get((targetInsertion + 1 + i) % targetConnections.size())
            );

        for (var i = 0; i < sourceConnections.size() - 1; i++)
            target.connections.add(
                sourceConnections.get((sourceInsertion + 1 + i) % sourceConnections.size())
            );

        removeAdjacentNeighbors(target.connections);

        for (var floorId : source.floors)
            addUnique(target.floors, floorId);

        target.spanCount += source.spanCount;

        source.spanCount = 0;
        source.connections.clear();

        return true;
    }

    private static void replaceNeighbor(RegionData region, int oldId, int newId) {
        for (var i = 0; i < region.connections.size(); i++)
            if (region.connections.get(i) == oldId)
                region.connections.set(i, newId);

        for (var i = 0; i < region.floors.size(); i++)
            if (region.floors.get(i) == oldId)
                region.floors.set(i, newId);

        removeAdjacentNeighbors(region.connections);
    }

    private static void remapRegionIds(int[] regionIds, RegionData[] regions) {
        var remapping = new int[regions.length];
        var nextId = 1;

        for (var i = 1; i < regions.length; i++) {
            var rootId = regions[i].id;

            if (rootId == UNASSIGNED || remapping[rootId] != 0)
                continue;

            remapping[rootId] = nextId++;
        }

        for (var i = 0; i < regionIds.length; i++) {
            var regionId = regionIds[i];

            if (regionId == UNASSIGNED)
                continue;

            regionIds[i] = remapping[regions[regionId].id];
        }
    }

    private static ArrayList<NavigationArea> getAreas(RegionData[] regions) {
        var areas = new ArrayList<NavigationArea>();

        for (var i = 1; i < regions.length; i++)
            areas.add(regions[i].area);

        return areas;
    }

    private static RegionSet createRegionSet(CompactHeightfield heightfield, int[] regionIds, ArrayList<NavigationArea> sourceAreas) {
        var maxRegionId = sourceAreas.size();

        var remapping = new int[maxRegionId + 1];

        var spanCounts = new int[maxRegionId + 1];

        var areas = new ArrayList<NavigationArea>();

        for (var i = 0; i <= maxRegionId; i++)
            areas.add(null);

        var nextRegionId = 1;

        for (var oldRegionId = 1; oldRegionId <= maxRegionId; oldRegionId++) {
            var count = 0;

            for (var regionId : regionIds)
                if (regionId == oldRegionId)
                    count++;

            if (count == 0)
                continue;

            remapping[oldRegionId] = nextRegionId;

            spanCounts[nextRegionId] = count;

            areas.set(nextRegionId, sourceAreas.get(oldRegionId - 1));

            nextRegionId++;
        }

        for (var i = 0; i < regionIds.length; i++) 
            if (regionIds[i] != UNASSIGNED)
                regionIds[i] = remapping[regionIds[i]];

        var neighbors = buildNeighbors(heightfield, regionIds, nextRegionId - 1);

        var regions = new ArrayList<Region>();

        for (var regionId = 1; regionId < nextRegionId; regionId++)
            regions.add(
                new Region(regionId, areas.get(regionId), spanCounts[regionId], neighbors.get(regionId))
            );

        return new RegionSet(regionIds, regions);
    }

    private static ArrayList<ArrayList<Integer>> buildNeighbors(CompactHeightfield heightfield, int[] regionIds, int regionCount) {
        var neighbors = new ArrayList<ArrayList<Integer>>();

        for (var i = 0; i <= regionCount; i++)
            neighbors.add(new ArrayList<>());

        for (var spanIndex = 0; spanIndex < regionIds.length; spanIndex++) {
            var regionId = regionIds[spanIndex];

            if (regionId == UNASSIGNED)
                continue;

            var span = heightfield.getSpan(spanIndex);

            for (var direction : CompactDirection.values()) {
                var neighborIndex = span.getConnection(direction);

                if (neighborIndex < 0)
                    continue;

                var neighborRegionId = regionIds[neighborIndex];

                if (neighborRegionId == UNASSIGNED || neighborRegionId == regionId)
                    continue;

                addUnique(neighbors.get(regionId), neighborRegionId);
                addUnique(neighbors.get(neighborRegionId), regionId);
            }
        }

        return neighbors;
    }

    private static void addUnique(ArrayList<Integer> list, int value) {
        if (!list.contains(value))
            list.add(value);
    }

    private static final class RegionData {
        private int id;

        private int spanCount;

        private NavigationArea area;

        private final ArrayList<Integer> connections = new ArrayList<>();

        private final ArrayList<Integer> floors = new ArrayList<>();

        private boolean overlap;

        private boolean visited;

        private RegionData(int id) {
            this.id = id;
        }
    }
}
