
package com.mantodea.minecrpg.navigation.test;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.core.contour.Contour;
import com.mantodea.minecrpg.navigation.core.contour.ContourBuilder;
import com.mantodea.minecrpg.navigation.core.contour.ContourSet;
import com.mantodea.minecrpg.navigation.core.distance.DistanceFieldBuilder;
import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;
import com.mantodea.minecrpg.navigation.core.region.RegionSet;
import com.mantodea.minecrpg.navigation.core.region.WatershedRegionBuilder;

class ContourBuilderTest {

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

    private void addFlatSpan(Heightfield heightfield, int x, int z) {
        heightfield.addSpan(
            x,
            z,
            0.0,
            0.25,
            NavigationArea.WALKABLE
        );
    }

    private CompactHeightfield buildCompact(Heightfield heightfield) {
        return CompactHeightfieldBuilder.build(heightfield, 4, 0);
    }

    private RegionSet buildRegions(CompactHeightfield compact) {
        var distanceField = DistanceFieldBuilder.build(compact);
        return WatershedRegionBuilder.build(compact, distanceField);
    }

    private ContourSet buildContours(Heightfield heightfield) {
        var compact = buildCompact(heightfield);
        var regions = buildRegions(compact);

        return ContourBuilder.build(compact, regions);
    }

    @Test
    void shouldCreateOneContourForFlatRectangle() {
        var heightfield = createField(4, 4);

        for (var z = 0; z < 3; z++) {
            for (var x = 0; x < 2; x++) {
                addFlatSpan(heightfield, x, z);
            }
        }

        var compact = buildCompact(heightfield);
        var regions = buildRegions(compact);
        var contours = ContourBuilder.build(compact, regions);

        assertEquals(1, regions.getRegionCount());
        assertEquals(1, contours.getContourCount());

        var contour = contours.getContour(0);

        assertEquals(1, contour.getRegionId());
        assertEquals(4, contour.getVertexCount());

        assertRectangleBounds(contour, 0, 0, 2, 3);
    }

    @Test
    void shouldCreateTwoContoursForDisconnectedRegions() {
        var heightfield = createField(5, 2);

        addFlatSpan(heightfield, 0, 0);
        addFlatSpan(heightfield, 1, 0);
        addFlatSpan(heightfield, 0, 1);
        addFlatSpan(heightfield, 1, 1);

        addFlatSpan(heightfield, 3, 0);
        addFlatSpan(heightfield, 4, 0);
        addFlatSpan(heightfield, 3, 1);
        addFlatSpan(heightfield, 4, 1);

        var compact = buildCompact(heightfield);
        var regions = buildRegions(compact);
        var contours = ContourBuilder.build(compact, regions);

        assertEquals(2, regions.getRegionCount());
        assertEquals(2, contours.getContourCount());

        for (var contour : contours.getContours())
            assertEquals(4, contour.getVertexCount());
    }

    @Test
    void shouldCreateInnerContourForHole() {
        var heightfield = createField(3, 3);

        for (var z = 0; z < 3; z++) {
            for (var x = 0; x < 3; x++) {
                if (x == 1 && z == 1)
                    continue;

                addFlatSpan(heightfield, x, z);
            }
        }

        var compact = buildCompact(heightfield);
        var regions = buildRegions(compact);
        var contours = ContourBuilder.build(compact, regions);

        assertEquals(1, regions.getRegionCount());
        assertEquals(2, contours.getContourCount());

        var outerFound = false;
        var innerFound = false;

        for (var contour : contours.getContours()) {
            var bounds = getBounds(contour);

            if (bounds[0] == 0 && bounds[1] == 0 &&
                bounds[2] == 3 && bounds[3] == 3) {
                outerFound = true;
            }

            if (bounds[0] == 1 && bounds[1] == 1 &&
                bounds[2] == 2 && bounds[3] == 2) {
                innerFound = true;
            }
        }

        assertTrue(outerFound);
        assertTrue(innerFound);
    }

    @Test
    void shouldSimplifyCollinearBoundaryVertices() {
        var heightfield = createField(6, 3);

        for (var z = 0; z < 3; z++) {
            for (var x = 0; x < 5; x++) {
                addFlatSpan(heightfield, x, z);
            }
        }

        var contours = buildContours(heightfield);

        assertEquals(1, contours.getContourCount());
        assertEquals(4, contours.getContour(0).getVertexCount());
    }

    @Test
    void shouldPreserveHeightChangesInContourVertices() {
        var heightfield = createField(3, 2);

        addFlatSpan(heightfield, 0, 0);
        addFlatSpan(heightfield, 1, 0);
        addFlatSpan(heightfield, 2, 0);

        heightfield.addSpan(
            0, 1,
            0.25,
            0.5,
            NavigationArea.WALKABLE
        );

        heightfield.addSpan(
            1, 1,
            0.25,
            0.5,
            NavigationArea.WALKABLE
        );

        heightfield.addSpan(
            2, 1,
            0.25,
            0.5,
            NavigationArea.WALKABLE
        );

        var contours = buildContours(heightfield);

        assertEquals(1, contours.getContourCount());

        var contour = contours.getContour(0);

        assertTrue(
            contour.getVertices().stream()
                .anyMatch(vertex -> vertex.height() > 1)
        );
    }

    @Test
    void shouldReturnEmptyContourSetForEmptyHeightfield() {
        var heightfield = createField(3, 3);
        var compact = buildCompact(heightfield);
        var regions = buildRegions(compact);

        var contours = ContourBuilder.build(compact, regions);

        assertTrue(contours.isEmpty());
        assertEquals(0, contours.getContourCount());
    }

    @Test
    void shouldRejectNullHeightfield() {
        var heightfield = createField(2, 2);
        var compact = buildCompact(heightfield);
        var regions = buildRegions(compact);

        assertThrows(
            IllegalArgumentException.class,
            () -> ContourBuilder.build(null, regions)
        );
    }

    @Test
    void shouldRejectNullRegionSet() {
        var heightfield = createField(2, 2);
        var compact = buildCompact(heightfield);

        assertThrows(
            IllegalArgumentException.class,
            () -> ContourBuilder.build(compact, null)
        );
    }

    @Test
    void shouldRejectMismatchedSpanCount() {
        var heightfield = createField(2, 2);

        addFlatSpan(heightfield, 0, 0);

        var compact = buildCompact(heightfield);

        var emptyRegions = new RegionSet(
            new int[0],
            new java.util.ArrayList<>()
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> ContourBuilder.build(compact, emptyRegions)
        );
    }

    private void assertRectangleBounds(
        Contour contour,
        int minX,
        int minZ,
        int maxX,
        int maxZ
    ) {
        var bounds = getBounds(contour);

        assertArrayEquals(
            new int[]{minX, minZ, maxX, maxZ},
            bounds
        );
    }

    private int[] getBounds(Contour contour) {
        var minX = Integer.MAX_VALUE;
        var minZ = Integer.MAX_VALUE;
        var maxX = Integer.MIN_VALUE;
        var maxZ = Integer.MIN_VALUE;

        for (var vertex : contour.getVertices()) {
            minX = Math.min(minX, vertex.x());
            minZ = Math.min(minZ, vertex.z());
            maxX = Math.max(maxX, vertex.x());
            maxZ = Math.max(maxZ, vertex.z());
        }

        return new int[]{minX, minZ, maxX, maxZ};
    }
}
