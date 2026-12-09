package com.mantodea.minecrpg.navigation.core.region;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;

public final class RegionFilter {
    private static final int UNASSIGNED = 0;
    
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

        while (true) {
            var spanCounts = countSpans(regionIds, regionCount);
            
            var neighbors = buildNeighbors(heightfield, regionIds, regionCount);

            var candidateId = UNASSIGNED;

            var candidateSize = Integer.MAX_VALUE;

            for (var regionId = 1; regionId <= regionCount; regionId++) {
                var size = spanCounts[regionId];

                if (size == 0)
                    continue;

                if (mergeRegionSize > 0 && size < mergeRegionSize) {
                    if (size < candidateSize) {
                        candidateId = regionId;

                        candidateSize = size;
                    }
                }
                else if (minRegionSize > 0 && size < minRegionSize) {
                    if (size < candidateSize) {
                        candidateId = regionId;

                        candidateSize = size;
                    }
                }
            }

            if (candidateId == UNASSIGNED)
                break;

            var targetId = UNASSIGNED;

            var targetSize = -1;

            if (mergeRegionSize > 0 && candidateSize < mergeRegionSize) {
                for (var neighborId : neighbors.get(candidateId)) {
                    if (areas.get(neighborId - 1) != areas.get(candidateId - 1))
                        continue;

                    var neighborSize = spanCounts[neighborId];

                    if (neighborSize > targetSize) {
                        targetId = neighborId;

                        targetSize = neighborSize;
                    }
                    else if (neighborSize == targetSize && neighborId < targetId)
                        targetId = neighborId;
                }
            }

            if (targetId != UNASSIGNED) {
                replaceRegion(regionIds, candidateId, targetId);

                continue;
            }

            if (minRegionSize > 0 && candidateSize < minRegionSize) {
                replaceRegion(regionIds, candidateId, UNASSIGNED);

                continue;
            }

            break;
        }

        return createRegionSet(heightfield, regionIds, areas);
    }

    private static int[] countSpans(int[] regionIds, int regionCount) {
        var counts = new int[regionCount + 1];

        for (var regionId : regionIds)
            if (regionId != UNASSIGNED)
                counts[regionId]++;

        return counts;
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

        return neighbors;
    }

    private static void replaceRegion(int[] regionIds, int sourceId, int targetId) {
        for (var i = 0; i < regionIds.length; i++)
            if (regionIds[i] == sourceId)
                regionIds[i] = targetId;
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

    private static void addUnique(ArrayList<Integer> list, int value) {
        if (!list.contains(value))
            list.add(value);
    }
}
