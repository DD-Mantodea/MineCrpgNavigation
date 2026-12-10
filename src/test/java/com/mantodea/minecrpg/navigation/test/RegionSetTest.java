
package com.mantodea.minecrpg.navigation.test;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;
import com.mantodea.minecrpg.navigation.core.region.Region;
import com.mantodea.minecrpg.navigation.core.region.RegionSet;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegionSetTest {

    private RegionSet createRegionSet() {
        var neighborsA = new ArrayList<Integer>();
        neighborsA.add(2);

        var neighborsB = new ArrayList<Integer>();
        neighborsB.add(1);

        var regions = new ArrayList<Region>();
        regions.add(new Region(1, NavigationAreas.GROUND.get(), 2, neighborsA));
        regions.add(new Region(2, NavigationAreas.GROUND.get(), 1, neighborsB));

        return new RegionSet(new int[] {1, 1, 2, 0}, regions);
    }

    @Test
    void shouldMapSpansToRegions() {
        var regionSet = createRegionSet();

        assertEquals(1, regionSet.getRegionId(0));
        assertEquals(1, regionSet.getRegionId(1));
        assertEquals(2, regionSet.getRegionId(2));
        assertEquals(0, regionSet.getRegionId(3));

        assertEquals(2, regionSet.getRegionCount());
        assertEquals(4, regionSet.getSpanCount());
    }

    @Test
    void shouldReturnRegionMetadata() {
        var regionSet = createRegionSet();

        var region = regionSet.getRegion(1);

        assertEquals(1, region.getId());
        assertEquals(NavigationAreas.GROUND.get(), region.getArea());
        assertEquals(2, region.getSpanCount());
        assertTrue(region.isAdjacentTo(2));
    }

    @Test
    void shouldReturnDefensiveCopies() {
        var regionSet = createRegionSet();

        var spanRegionIds = regionSet.getSpanRegionIds();
        spanRegionIds[0] = 999;

        assertEquals(1, regionSet.getRegionId(0));

        var regions = regionSet.getRegions();
        regions.clear();

        assertEquals(2, regionSet.getRegionCount());

        var neighborIds = regionSet.getRegion(1).getNeighborRegionIds();
        neighborIds.clear();

        assertTrue(regionSet.getRegion(1).isAdjacentTo(2));
    }

    @Test
    void shouldAllowEmptyRegionSet() {
        var regionSet = new RegionSet(new int[0], new ArrayList<>());

        assertEquals(0, regionSet.getSpanCount());
        assertEquals(0, regionSet.getRegionCount());
    }

    @Test
    void shouldRejectInvalidRegionIdInSpanMapping() {
        var regions = new ArrayList<Region>();

        assertThrows(
            IllegalArgumentException.class,
            () -> new RegionSet(new int[] {1}, regions)
        );
    }

    @Test
    void shouldRejectIncorrectSpanCount() {
        var regions = new ArrayList<Region>();
        regions.add(new Region(1, NavigationAreas.GROUND.get(), 2, new ArrayList<>()));

        assertThrows(
            IllegalArgumentException.class,
            () -> new RegionSet(new int[] {1}, regions)
        );
    }

    @Test
    void shouldRejectAsymmetricAdjacency() {
        var neighborsA = new ArrayList<Integer>();
        neighborsA.add(2);

        var regions = new ArrayList<Region>();
        regions.add(new Region(1, NavigationAreas.GROUND.get(), 1, neighborsA));
        regions.add(new Region(2, NavigationAreas.GROUND.get(), 1, new ArrayList<>()));

        assertThrows(
            IllegalArgumentException.class,
            () -> new RegionSet(new int[] {1, 2}, regions)
        );
    }

    @Test
    void shouldRejectInvalidSpanIndex() {
        var regionSet = createRegionSet();

        assertThrows(
            IndexOutOfBoundsException.class,
            () -> regionSet.getRegionId(-1)
        );

        assertThrows(
            IndexOutOfBoundsException.class,
            () -> regionSet.getRegionId(4)
        );
    }

    @Test
    void shouldRejectInvalidRegionId() {
        var regionSet = createRegionSet();

        assertThrows(
            IndexOutOfBoundsException.class,
            () -> regionSet.getRegion(0)
        );

        assertThrows(
            IndexOutOfBoundsException.class,
            () -> regionSet.getRegion(3)
        );
    }
}
