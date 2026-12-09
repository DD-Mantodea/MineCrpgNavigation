
package com.mantodea.minecrpg.navigation.test;

import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.core.distance.DistanceFieldBuilder;
import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;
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
                    NavigationArea.WALKABLE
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
    void shouldKeepDisconnectedSurfacesInSeparateRegions() {
        var heightfield = createField(5, 1);

        heightfield.addSpan(0, 0, 0.0, 0.25, NavigationArea.WALKABLE);
        heightfield.addSpan(1, 0, 0.0, 0.25, NavigationArea.WALKABLE);

        heightfield.addSpan(3, 0, 0.0, 0.25, NavigationArea.WALKABLE);
        heightfield.addSpan(4, 0, 0.0, 0.25, NavigationArea.WALKABLE);

        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);
        var regions = build(compact);

        assertEquals(2, regions.getRegionCount());

        var firstRegion = regions.getRegionId(
            compact.getCell(0, 0).getIndex()
        );

        var secondRegion = regions.getRegionId(
            compact.getCell(3, 0).getIndex()
        );

        assertNotEquals(firstRegion, secondRegion);
        assertEquals(2, regions.getRegion(firstRegion).getSpanCount());
        assertEquals(2, regions.getRegion(secondRegion).getSpanCount());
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

        heightfield.addSpan(0, 0, 0.0, 0.25, NavigationArea.WALKABLE);
        heightfield.addSpan(1, 0, 0.0, 0.25, NavigationArea.WALKABLE);
        heightfield.addSpan(2, 0, 0.0, 0.25, NavigationArea.WALKABLE);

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
}
