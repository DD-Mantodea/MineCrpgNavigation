
package com.mantodea.minecrpg.navigation.test;

import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.core.distance.DistanceFieldBuilder;
import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;
import com.mantodea.minecrpg.navigation.core.region.RegionSet;
import com.mantodea.minecrpg.navigation.core.region.WatershedRegionBuilder;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WatershedRegionBuilderTest {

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

    private CompactHeightfield createFlatField(int size) {
        var heightfield = createField(size, size);

        for (var z = 0; z < size; z++) {
            for (var x = 0; x < size; x++) {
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

    private RegionSet build(CompactHeightfield heightfield) {
        var distanceField = DistanceFieldBuilder.build(heightfield);

        return WatershedRegionBuilder.build(heightfield, distanceField);
    }

    @Test
    void shouldCreateOneRegionForConnectedFlatSurface() {
        var compact = createFlatField(7);
        var regions = build(compact);

        assertEquals(1, regions.getRegionCount());
        assertEquals(compact.getSpanCount(), regions.getRegion(1).getSpanCount());

        for (var spanIndex = 0; spanIndex < compact.getSpanCount(); spanIndex++)
            assertEquals(1, regions.getRegionId(spanIndex));
    }

    @Test
    void shouldLeaveSurfacesUnassignedWhenMaximumDistanceIsZero() {
        var heightfield = createField(5, 1);

        heightfield.addSpan(0, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        heightfield.addSpan(1, 0, 0.0, 0.25, NavigationAreas.GROUND.get());

        heightfield.addSpan(3, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        heightfield.addSpan(4, 0, 0.0, 0.25, NavigationAreas.GROUND.get());

        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);
        var distanceField = DistanceFieldBuilder.build(compact);
        var regions = WatershedRegionBuilder.build(compact, distanceField);

        assertEquals(0, distanceField.getMaxDistance());
        assertEquals(0, regions.getRegionCount());

        for (var spanIndex = 0; spanIndex < compact.getSpanCount(); spanIndex++)
            assertEquals(0, regions.getRegionId(spanIndex));
    }

    @Test
    void shouldHandleEmptyCompactHeightfield() {
        var heightfield = createField(3, 3);
        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);

        var regions = build(compact);

        assertEquals(0, regions.getSpanCount());
        assertEquals(0, regions.getRegionCount());
    }

    @Test
    void shouldRejectNullCompactHeightfield() {
        assertThrows(
            IllegalArgumentException.class,
            () -> WatershedRegionBuilder.build(null, null)
        );
    }

    @Test
    void shouldRejectNullDistanceField() {
        var compact = createFlatField(3);

        assertThrows(
            IllegalArgumentException.class,
            () -> WatershedRegionBuilder.build(compact, null)
        );
    }

    @Test
    void shouldCreateSymmetricRegionAdjacency() {
        var heightfield = createField(3, 1);

        heightfield.addSpan(0, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        heightfield.addSpan(1, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        heightfield.addSpan(2, 0, 0.0, 0.25, NavigationAreas.GROUND.get());

        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);
        var regions = build(compact);

        for (var region : regions.getRegions()) {
            for (var neighborId : region.getNeighborRegionIds()) {
                assertTrue(
                    regions.getRegion(neighborId).isAdjacentTo(region.getId())
                );
            }
        }
    }

    @Test
    void shouldCreateSingleRegionForLargeFlatSurface() {
        var heightfield = createFlatField(41);
        var regionSet = build(heightfield);

        assertEquals(heightfield.getSpanCount(), regionSet.getSpanCount());
        assertEquals(1, regionSet.getRegionCount());

        for (var i = 0; i < heightfield.getSpanCount(); i++)
            assertTrue(regionSet.getRegionId(i) > 0);
    }
    
    @Test
    void shouldCreateSeparateRegionsForTwoBasinsConnectedByNarrowCorridor() {
        var heightfield = new Heightfield(0.0, 0.0, 17, 9, 0.0, 8.0, 1.0, 0.25);

        for (var z = 0; z < 9; z++) {
            for (var x = 0; x < 17; x++) {
                if (x <= 6 || x >= 10 || z == 4)
                    heightfield.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
            }
        }

        var compactHeightfield = CompactHeightfieldBuilder.build(heightfield, 4, 0);
        var regionSet = build(compactHeightfield);

        assertEquals(2, regionSet.getRegionCount());
        assertEquals(compactHeightfield.getSpanCount(), regionSet.getSpanCount());

        for (var i = 0; i < compactHeightfield.getSpanCount(); i++)
            assertTrue(regionSet.getRegionId(i) > 0);
    }

    @Test
    void shouldNotMergeRegionsAcrossNullAreaBarrier() {
        var heightfield = new Heightfield(0.0, 0.0, 17, 9, 0.0, 8.0, 1.0, 0.25);

        for (var z = 0; z < 9; z++) {
            for (var x = 0; x < 17; x++) {
                if (x != 8)
                    heightfield.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
            }
        }

        var compactHeightfield = CompactHeightfieldBuilder.build(heightfield, 4, 0);
        var regionSet = build(compactHeightfield);

        assertEquals(2, regionSet.getRegionCount());

        for (var i = 0; i < compactHeightfield.getSpanCount(); i++)
            assertTrue(regionSet.getRegionId(i) > 0);
    }

    @Test
    void shouldKeepRegionAdjacencySymmetricAfterWatershed() {
        var heightfield = new Heightfield(0.0, 0.0, 17, 9, 0.0, 8.0, 1.0, 0.25);

        for (var z = 0; z < 9; z++) {
            for (var x = 0; x < 17; x++) {
                if (x <= 6 || x >= 10 || z == 4)
                    heightfield.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
            }
        }

        var regionSet = build(CompactHeightfieldBuilder.build(heightfield, 4, 0));

        assertEquals(2, regionSet.getRegionCount());

        for (var region : regionSet.getRegions()) {
            for (var neighborId : region.getNeighborRegionIds()) {
                assertTrue(regionSet.getRegion(neighborId).isAdjacentTo(region.getId()));
            }
        }
    }

    @Test
    void shouldCreateSeparateRegionsForOverlappingWalkableLayers() {
        var heightfield = new Heightfield(0.0, 0.0, 9, 9, 0.0, 12.0, 1.0, 0.25);

        for (var z = 0; z < 9; z++) {
            for (var x = 0; x < 9; x++) {
                heightfield.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
                heightfield.addSpan(x, z, 6.0, 6.25, NavigationAreas.GROUND.get());
            }
        }

        var compactHeightfield = CompactHeightfieldBuilder.build(heightfield, 4, 0);
        var regionSet = build(compactHeightfield);

        assertEquals(162, compactHeightfield.getSpanCount());
        assertEquals(162, regionSet.getSpanCount());
        assertEquals(2, regionSet.getRegionCount());

        for (var region : regionSet.getRegions())
            assertEquals(81, region.getSpanCount());
    }

    @Test
    void shouldCreateSeparateRegionsForThreeBasinsConnectedByCorridors() {
        var heightfield = new Heightfield(0.0, 0.0, 31, 9, 0.0, 8.0, 1.0, 0.25);

        for (var z = 0; z < 9; z++) {
            for (var x = 0; x < 31; x++) {
                if (x <= 6 || x >= 24 || (x >= 12 && x <= 18) || z == 4)
                    heightfield.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
            }
        }

        var compactHeightfield = CompactHeightfieldBuilder.build(heightfield, 4, 0);
        var regionSet = build(compactHeightfield);

        assertEquals(compactHeightfield.getSpanCount(), regionSet.getSpanCount());
        assertEquals(3, regionSet.getRegionCount());

        for (var i = 0; i < compactHeightfield.getSpanCount(); i++)
            assertTrue(regionSet.getRegionId(i) > 0);
    }

    @Test
    void shouldCreateSeparateRegionsForThreeBasinsConnectedByMultipleCorridors() {
        var heightfield = createField(31, 17);

        for (var z = 0; z < 17; z++) {
            for (var x = 0; x < 31; x++) {
                var inFirstBasin = x <= 6;
                var inSecondBasin = x >= 12 && x <= 18;
                var inThirdBasin = x >= 24;

                var inFirstCorridor = z == 4 && x >= 7 && x <= 11;
                var inSecondCorridor = z == 12 && x >= 19 && x <= 23;

                if (inFirstBasin || inSecondBasin || inThirdBasin
                        || inFirstCorridor || inSecondCorridor)
                    heightfield.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
            }
        }

        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);
        var regions = build(compact);

        assertEquals(compact.getSpanCount(), regions.getSpanCount());
        assertEquals(3, regions.getRegionCount());

        for (var i = 0; i < compact.getSpanCount(); i++)
            assertTrue(regions.getRegionId(i) > 0);
    }

    @Test
    void shouldProduceStableRegionPartitionForRepeatedBuilds() {
        var heightfield = createField(31, 17);

        for (var z = 0; z < 17; z++) {
            for (var x = 0; x < 31; x++) {
                var inFirstBasin = x <= 6;
                var inSecondBasin = x >= 12 && x <= 18;
                var inThirdBasin = x >= 24;
                var inCorridor = z == 4 || z == 12;

                if (inFirstBasin || inSecondBasin || inThirdBasin || inCorridor)
                    heightfield.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
            }
        }

        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);

        var first = build(compact);
        var second = build(compact);

        assertArrayEquals(
            first.getSpanRegionIds(),
            second.getSpanRegionIds()
        );

        assertEquals(first.getRegionCount(), second.getRegionCount());

        for (var regionId = 1; regionId <= first.getRegionCount(); regionId++) {
            assertEquals(
                first.getRegion(regionId).getSpanCount(),
                second.getRegion(regionId).getSpanCount()
            );

            assertEquals(
                first.getRegion(regionId).getNeighborRegionIds(),
                second.getRegion(regionId).getNeighborRegionIds()
            );
        }
    }

    @Test
    void shouldKeepOverlappingLayersSeparatedWithNullAreaBarrier() {
        var heightfield = createField(17, 17);

        for (var z = 0; z < 17; z++) {
            for (var x = 0; x < 17; x++) {
                if (x == 8)
                    continue;

                heightfield.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
                heightfield.addSpan(x, z, 6.0, 6.25, NavigationAreas.GROUND.get());
            }
        }

        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);
        var regions = build(compact);

        assertEquals(compact.getSpanCount(), regions.getSpanCount());
        assertEquals(4, regions.getRegionCount());

        for (var region : regions.getRegions())
            assertEquals(8 * 17, region.getSpanCount());
    }
}
