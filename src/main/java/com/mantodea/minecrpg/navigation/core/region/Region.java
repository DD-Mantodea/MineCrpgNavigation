package com.mantodea.minecrpg.navigation.core.region;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;

public final class Region {
    private final int id;

    private final NavigationArea area;

    private final int spanCount;
    
    private final ArrayList<Integer> neighborRegionIds;

    public Region(int id, NavigationArea area, int spanCount, ArrayList<Integer> neighborRegionIds) {
        if (id <= 0)
            throw new IllegalArgumentException("Region ID must be positive");

        if (area == null || !area.isWalkable())
            throw new IllegalArgumentException("Region area must be walkable");

        if (spanCount <= 0)
            throw new IllegalArgumentException("Region span count must be positive");

        if (neighborRegionIds == null)
            throw new IllegalArgumentException("Neighbor region IDs cannot be null");

        var neighbors = new ArrayList<Integer>();

        for (var neighborId : neighborRegionIds) {
            if (neighborId == null || neighborId <= 0 || neighborId == id)
                throw new IllegalArgumentException("Invalid neighbor region ID");

            if (neighbors.contains(neighborId))
                throw new IllegalArgumentException("Duplicate neighbor region ID");

            neighbors.add(neighborId);
        }
        
        this.id = id;
        this.area = area;
        this.spanCount = spanCount;
        this.neighborRegionIds = neighbors;
    }

    public int getId() {
        return id;
    }

    public NavigationArea getArea() {
        return area;
    }

    public int getSpanCount() {
        return spanCount;
    }

    public ArrayList<Integer> getNeighborRegionIds() {
        return new ArrayList<>(neighborRegionIds);
    }

    public boolean isAdjacentTo(int regionId) {
        return neighborRegionIds.contains(regionId);
    }
}
