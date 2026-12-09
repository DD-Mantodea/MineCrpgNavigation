package com.mantodea.minecrpg.navigation.core.region;

import java.util.ArrayList;

public final class RegionSet {
    private final int[] spanRegionIds;

    private final ArrayList<Region> regions;

    public RegionSet(int[] spanRegionIds, ArrayList<Region> regions) {
        if (spanRegionIds == null)
            throw new IllegalArgumentException("Span region IDs cannot be null");

        if (regions == null)
            throw new IllegalArgumentException("Regions cannot be null");

        var regionCopy = new ArrayList<Region>(regions);

        for (var i = 0; i < regionCopy.size(); i++) {
            var region = regionCopy.get(i);

            if (region == null)
                throw new IllegalArgumentException("Region cannot be null");

            if (region.getId() != i + 1)
                throw new IllegalArgumentException("Region ID must be continuous and ordered");
        }

        var spanCounts = new int[regionCopy.size() + 1];

        for (var regionId : spanRegionIds) {
            if (regionId < 0 || regionId > regionCopy.size())
                throw new IllegalArgumentException("Span references an invalid region ID");

            if (regionId > 0)
                spanCounts[regionId]++;
        }

        for (var region : regionCopy) {
            if (spanCounts[region.getId()] != region.getSpanCount())
                throw new IllegalArgumentException("Region span count does not match span mapping");
            
            for (var neighborId : region.getNeighborRegionIds()) {
                if (neighborId > regionCopy.size())
                    throw new IllegalArgumentException("Region references an invalid neighbor ID");

                if (!regionCopy.get(neighborId - 1).isAdjacentTo(region.getId()))
                    throw new IllegalArgumentException("Region adjacency must be symmetric");
            }
        }

        this.spanRegionIds = spanRegionIds.clone();
        this.regions = regionCopy;
    }

    public int getRegionId(int spanIndex) {
        if (spanIndex < 0 || spanIndex >= spanRegionIds.length)
            throw new IndexOutOfBoundsException("Span index out of bounds");

        return spanRegionIds[spanIndex];
    }

    public Region getRegion(int regionId) {
        if (regionId <= 0 || regionId > regions.size())
            throw new IndexOutOfBoundsException("Region ID out of bounds");

        return regions.get(regionId - 1);
    }

    public int[] getSpanRegionIds() {
        return spanRegionIds.clone();
    }

    public ArrayList<Region> getRegions() {
        return new ArrayList<>(regions);
    }

    public int getSpanCount() {
        return spanRegionIds.length;
    }

    public int getRegionCount() {
        return regions.size();
    }
}
