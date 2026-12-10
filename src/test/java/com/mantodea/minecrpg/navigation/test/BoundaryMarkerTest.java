
package com.mantodea.minecrpg.navigation.test;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.core.contour.BoundaryMarker;
import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;
import com.mantodea.minecrpg.navigation.core.region.Region;
import com.mantodea.minecrpg.navigation.core.region.RegionSet;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BoundaryMarkerTest {
    private Heightfield createField(int width, int depth) {
        return new Heightfield(
            0.0,
            0.0,
            width,
            depth,
            0.0,
            16.0,
            1.0,
            0.25
        );
    }

    private CompactHeightfield createFlatField(int width, int depth) {
        var field = createField(width, depth);

        for (var z = 0; z < depth; z++) {
            for (var x = 0; x < width; x++)
                field.addSpan(
                    x,
                    z,
                    0.0,
                    0.25,
                    NavigationAreas.GROUND.get()
                );
        }

        return CompactHeightfieldBuilder.build(field, 4, 0);
    }

    private RegionSet createRegionSet(int[] spanRegionIds) {
        var counts = new int[spanRegionIds.length + 1];

        for (var regionId : spanRegionIds)
            if (regionId > 0)
                counts[regionId]++;

        var regions = new ArrayList<Region>();

        for (var regionId = 1; regionId < counts.length; regionId++)
            if (counts[regionId] > 0)
                regions.add(
                    new Region(
                        regionId,
                        NavigationAreas.GROUND.get(),
                        counts[regionId],
                        new ArrayList<>()
                    )
                );

        return new RegionSet(spanRegionIds, regions);
    }

    @Test
    void shouldMarkAllFourDirectionsUsingRecastDirectionOrder() {
        var heightfield = createFlatField(2, 2);

        var regionSet = createRegionSet(new int[] {
            1, 1,
            1, 1
        });

        var flags = BoundaryMarker.mark(heightfield, regionSet);

        assertArrayEquals(
            new int[] {
                0x9, 0xC,
                0x3, 0x6
            },
            flags
        );
    }

    @Test
    void shouldMarkRegionTransitionsAsBoundaries() {
        var heightfield = createFlatField(2, 1);

        var regionSet = createRegionSet(new int[] {
            1, 2
        });

        var flags = BoundaryMarker.mark(heightfield, regionSet);

        assertArrayEquals(
            new int[] {0xF, 0xF},
            flags
        );
    }

    @Test
    void shouldIgnoreUnassignedRegions() {
        var heightfield = createFlatField(2, 1);

        var regionSet = createRegionSet(new int[] {
            1, 0
        });

        var flags = BoundaryMarker.mark(heightfield, regionSet);

        assertArrayEquals(
            new int[] {0xF, 0},
            flags
        );
    }

    @Test
    void shouldMarkAnIsolatedSpanOnAllFourSides() {
        var heightfield = createFlatField(1, 1);

        var regionSet = createRegionSet(new int[] {
            1
        });

        var flags = BoundaryMarker.mark(heightfield, regionSet);

        assertArrayEquals(
            new int[] {0xF},
            flags
        );
    }

    @Test
    void shouldRejectMismatchedSpanCounts() {
        var heightfield = createFlatField(2, 1);

        var regionSet = createRegionSet(new int[] {
            1
        });

        assertThrows(
            IllegalArgumentException.class,
            () -> BoundaryMarker.mark(heightfield, regionSet)
        );
    }
}
