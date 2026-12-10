
package com.mantodea.minecrpg.navigation.test;

import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;
import com.mantodea.minecrpg.navigation.core.region.Region;
import com.mantodea.minecrpg.navigation.core.region.RegionFilter;
import com.mantodea.minecrpg.navigation.core.region.RegionSet;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class RegionFilterTest {

    private Heightfield createField(int width, int depth) {
        return new Heightfield(
            0.0,
            0.0,
            width,
            depth,
            0.0,
            8.0,
            1.0,
            0.25
        );
    }

    private CompactHeightfield createFlatField(int width, int depth) {
        var heightfield = createField(width, depth);

        for (var z = 0; z < depth; z++) {
            for (var x = 0; x < width; x++) {
                heightfield.addSpan(
                    x,
                    z,
                    0.0,
                    0.25,
                    NavigationAreas.GROUND.get()
                );
            }
        }

        return CompactHeightfieldBuilder.build(heightfield, 4, 0);
    }

    private RegionSet createRegionSet(
        CompactHeightfield heightfield,
        int[] regionIds
    ) {
        var maxRegionId = 0;

        for (var regionId : regionIds)
            maxRegionId = Math.max(maxRegionId, regionId);

        var counts = new int[maxRegionId + 1];
        var areas = new NavigationArea[maxRegionId + 1];

        for (var i = 0; i < regionIds.length; i++) {
            var regionId = regionIds[i];

            if (regionId == 0)
                continue;

            counts[regionId]++;
            areas[regionId] = heightfield.getSpan(i).getArea();
        }

        var neighbors = new ArrayList<ArrayList<Integer>>();

        for (var i = 0; i <= maxRegionId; i++)
            neighbors.add(new ArrayList<>());

        for (var i = 0; i < regionIds.length; i++) {
            var regionId = regionIds[i];

            if (regionId == 0)
                continue;

            var span = heightfield.getSpan(i);

            for (var direction : com.mantodea.minecrpg.navigation.core.compact.CompactDirection.values()) {
                var neighborIndex = span.getConnection(direction);

                if (neighborIndex < 0)
                    continue;

                var neighborId = regionIds[neighborIndex];

                if (neighborId == 0 || neighborId == regionId)
                    continue;

                if (!neighbors.get(regionId).contains(neighborId))
                    neighbors.get(regionId).add(neighborId);

                if (!neighbors.get(neighborId).contains(regionId))
                    neighbors.get(neighborId).add(regionId);
            }
        }

        var regions = new ArrayList<Region>();

        for (var regionId = 1; regionId <= maxRegionId; regionId++) {
            regions.add(
                new Region(
                    regionId,
                    areas[regionId],
                    counts[regionId],
                    neighbors.get(regionId)
                )
            );
        }

        return new RegionSet(regionIds, regions);
    }

    @Test
    void shouldReturnEmptyRegionSetForEmptyInput() {
        var heightfield = createField(3, 3);
        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);
        var regions = new RegionSet(new int[0], new ArrayList<>());

        var result = RegionFilter.filter(compact, regions, 3, 2);

        assertEquals(0, result.getRegionCount());
        assertEquals(0, result.getSpanCount());
    }

    @Test
    void shouldPreserveRegionsWhenFilteringIsDisabled() {
        var compact = createFlatField(3, 1);
        var regions = createRegionSet(compact, new int[]{1, 1, 1});

        var result = RegionFilter.filter(compact, regions, 0, 0);

        assertEquals(1, result.getRegionCount());
        assertEquals(3, result.getRegion(1).getSpanCount());

        for (var i = 0; i < 3; i++)
            assertEquals(1, result.getRegionId(i));
    }

    @Test
    void shouldMergeSmallRegionIntoFirstSmallestAdjacentRegion() {
        var compact = createFlatField(7, 1);

        var regions = createRegionSet(
            compact,
            new int[]{1, 1, 1, 1, 2, 3, 3}
        );

        var result = RegionFilter.filter(compact, regions, 0, 2);

        assertEquals(1, result.getRegionId(0));
        assertEquals(1, result.getRegionId(1));
        assertEquals(1, result.getRegionId(2));
        assertEquals(1, result.getRegionId(3));

        assertEquals(2, result.getRegionId(4));
        assertEquals(2, result.getRegionId(5));
        assertEquals(2, result.getRegionId(6));

        assertEquals(4, result.getRegion(1).getSpanCount());
        assertEquals(3, result.getRegion(2).getSpanCount());
    }

    @Test
    void shouldNotMergeDisconnectedRegions() {
        var heightfield = createField(3, 1);

        heightfield.addSpan(0, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        heightfield.addSpan(2, 0, 0.0, 0.25, NavigationAreas.GROUND.get());

        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);

        var regions = createRegionSet(
            compact,
            new int[]{1, 2}
        );

        var result = RegionFilter.filter(compact, regions, 0, 2);

        assertEquals(2, result.getRegionCount());

        assertEquals(1, result.getRegionId(0));
        assertEquals(2, result.getRegionId(1));

        assertEquals(1, result.getRegion(1).getSpanCount());
        assertEquals(1, result.getRegion(2).getSpanCount());

        assertFalse(result.getRegion(1).isAdjacentTo(2));
        assertFalse(result.getRegion(2).isAdjacentTo(1));
    }

    @Test
    void shouldRemoveIsolatedRegionSmallerThanMinimumSize() {
        var heightfield = createField(3, 1);

        heightfield.addSpan(0, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        heightfield.addSpan(2, 0, 0.0, 0.25, NavigationAreas.GROUND.get());

        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);

        var regions = createRegionSet(
            compact,
            new int[]{1, 2}
        );

        var result = RegionFilter.filter(compact, regions, 2, 0);

        assertEquals(0, result.getRegionCount());
        assertEquals(0, result.getRegionId(0));
        assertEquals(0, result.getRegionId(1));
    }

    @Test
    void shouldKeepIsolatedRegionWhenItMeetsMinimumSize() {
        var heightfield = createField(2, 1);

        heightfield.addSpan(0, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        heightfield.addSpan(1, 0, 0.0, 0.25, NavigationAreas.GROUND.get());

        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);

        var regions = createRegionSet(
            compact,
            new int[]{1, 1}
        );

        var result = RegionFilter.filter(compact, regions, 2, 0);

        assertEquals(1, result.getRegionCount());
        assertEquals(2, result.getRegion(1).getSpanCount());
    }

    @Test
    void shouldRenumberRegionIdsContinuouslyAfterRemoval() {
        var heightfield = createField(5, 1);

        heightfield.addSpan(0, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        heightfield.addSpan(1, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        heightfield.addSpan(3, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        heightfield.addSpan(4, 0, 0.0, 0.25, NavigationAreas.GROUND.get());

        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);

        var regions = createRegionSet(
            compact,
            new int[]{1, 1, 2, 2}
        );

        var result = RegionFilter.filter(compact, regions, 3, 0);

        assertEquals(0, result.getRegionCount());

        for (var i = 0; i < result.getSpanCount(); i++)
            assertEquals(0, result.getRegionId(i));
    }

    @Test
    void shouldKeepAdjacencySymmetricAfterMerge() {
        var compact = createFlatField(5, 1);

        var regions = createRegionSet(
            compact,
            new int[]{1, 1, 2, 3, 3}
        );

        var result = RegionFilter.filter(compact, regions, 0, 2);

        for (var region : result.getRegions()) {
            for (var neighborId : region.getNeighborRegionIds()) {
                assertTrue(
                    result.getRegion(neighborId).isAdjacentTo(region.getId())
                );
            }
        }
    }

    @Test
    void shouldRejectNullHeightfield() {
        var regions = new RegionSet(new int[0], new ArrayList<>());

        assertThrows(
            IllegalArgumentException.class,
            () -> RegionFilter.filter(null, regions, 0, 0)
        );
    }

    @Test
    void shouldRejectNullRegionSet() {
        var compact = createFlatField(2, 1);

        assertThrows(
            IllegalArgumentException.class,
            () -> RegionFilter.filter(compact, null, 0, 0)
        );
    }

    @Test
    void shouldRejectMismatchedSpanCount() {
        var compact = createFlatField(2, 1);
        var regions = new RegionSet(new int[1], new ArrayList<>());

        assertThrows(
            IllegalArgumentException.class,
            () -> RegionFilter.filter(compact, regions, 0, 0)
        );
    }

    @Test
    void shouldRejectNegativeThresholds() {
        var compact = createFlatField(2, 1);
        var regions = createRegionSet(compact, new int[]{1, 1});

        assertThrows(
            IllegalArgumentException.class,
            () -> RegionFilter.filter(compact, regions, -1, 0)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> RegionFilter.filter(compact, regions, 0, -1)
        );
    }

    @Test
    void shouldMergeSmallRegionIntoSmallestAdjacentRegion() {
        var compact = createFlatField(7, 1);

        var regions = createRegionSet(
            compact,
            new int[]{1, 1, 1, 1, 2, 3, 3}
        );

        var result = RegionFilter.filter(compact, regions, 0, 2);

        assertEquals(2, result.getRegionCount());

        for (var i = 0; i < 4; i++)
            assertEquals(1, result.getRegionId(i));

        for (var i = 4; i < 7; i++)
            assertEquals(2, result.getRegionId(i));

        assertEquals(4, result.getRegion(1).getSpanCount());
        assertEquals(3, result.getRegion(2).getSpanCount());
    }

    @Test
    void shouldRemoveConnectedComponentSmallerThanMinimumSize() {
        var compact = createFlatField(2, 1);

        var regions = createRegionSet(
            compact,
            new int[]{1, 2}
        );

        var result = RegionFilter.filter(compact, regions, 3, 0);

        assertEquals(0, result.getRegionCount());

        assertEquals(0, result.getRegionId(0));
        assertEquals(0, result.getRegionId(1));
    }

    @Test
    void shouldRenumberRegionAfterMergingIntoHigherId() {
        var compact = createFlatField(3, 1);

        var regions = createRegionSet(
            compact,
            new int[]{1, 2, 2}
        );

        var result = RegionFilter.filter(compact, regions, 0, 1);

        assertEquals(1, result.getRegionCount());

        for (var i = 0; i < 3; i++)
            assertEquals(1, result.getRegionId(i));

        assertEquals(3, result.getRegion(1).getSpanCount());
        assertEquals(NavigationAreas.GROUND.get(), result.getRegion(1).getArea());
    }
}
