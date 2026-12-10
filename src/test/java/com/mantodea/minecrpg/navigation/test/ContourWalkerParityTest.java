
package com.mantodea.minecrpg.navigation.test;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;

import org.junit.jupiter.api.Test;

import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.core.contour.ContourBuilder;
import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;
import com.mantodea.minecrpg.navigation.core.region.Region;
import com.mantodea.minecrpg.navigation.core.region.RegionSet;

class ContourWalkerParityTest {
    private static final double CELL_HEIGHT = 0.25;

    private Heightfield createField(int width, int depth) {
        return new Heightfield(
            0.0,
            0.0,
            width,
            depth,
            0.0,
            16.0,
            1.0,
            CELL_HEIGHT
        );
    }

    private void addFloor(
        Heightfield field,
        int x,
        int z,
        double floorHeight
    ) {
        field.addSpan(
            x,
            z,
            0.0,
            floorHeight,
            NavigationAreas.GROUND.get()
        );
    }

    private RegionSet createRegionSet(CompactHeightfield heightfield) {
        var spanRegionIds = new int[heightfield.getSpanCount()];

        var spanCount = 0;

        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var cell = heightfield.getCell(x, z);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;

                    spanRegionIds[spanIndex] = 1;
                    spanCount++;
                }
            }
        }

        var regions = new ArrayList<Region>();

        regions.add(
            new Region(
                1,
                NavigationAreas.GROUND.get(),
                spanCount,
                new ArrayList<>()
            )
        );

        return new RegionSet(spanRegionIds, regions);
    }

    private org.recast4j.recast.CompactHeightfield createReference(
        CompactHeightfield source,
        RegionSet regionSet
    ) {
        var reference = new org.recast4j.recast.CompactHeightfield();

        reference.width = source.getWidth();
        reference.height = source.getDepth();
        reference.spanCount = source.getSpanCount();
        reference.walkableHeight = source.getWalkableHeight();
        reference.walkableClimb = source.getWalkableClimb();
        reference.borderSize = 0;
        reference.maxRegions = regionSet.getRegionCount();

        reference.cs = (float) source.getCellSize();
        reference.ch = (float) source.getCellHeight();

        reference.bmin[0] = (float) source.getOriginX();
        reference.bmin[1] = (float) source.getMinY();
        reference.bmin[2] = (float) source.getOriginZ();

        reference.bmax[0] = (float) (
            source.getOriginX() + source.getWidth() * source.getCellSize()
        );
        reference.bmax[1] = (float) source.getMaxY();
        reference.bmax[2] = (float) (
            source.getOriginZ() + source.getDepth() * source.getCellSize()
        );

        reference.cells =
            new org.recast4j.recast.CompactCell[
                reference.width * reference.height
            ];

        reference.spans =
            new org.recast4j.recast.CompactSpan[reference.spanCount];

        reference.areas = new int[reference.spanCount];

        for (var z = 0; z < reference.height; z++) {
            for (var x = 0; x < reference.width; x++) {
                var sourceCell = source.getCell(x, z);
                var cell = new org.recast4j.recast.CompactCell();

                cell.index = sourceCell.getIndex();
                cell.count = sourceCell.getCount();

                reference.cells[x + z * reference.width] = cell;
            }
        }

        for (var i = 0; i < reference.spanCount; i++) {
            var sourceSpan = source.getSpan(i);
            var span = new org.recast4j.recast.CompactSpan();

            span.y = sourceSpan.getY();
            span.h = sourceSpan.getHeight();
            span.reg = regionSet.getRegionId(i);

            // Recast uses 0x3f to represent an unconnected direction.
            span.con = 0x00ffffff;

            reference.spans[i] = span;
            reference.areas[i] = sourceSpan.getArea().getMergePriority();
        }

        var directions = new CompactDirection[] {
            CompactDirection.WEST,
            CompactDirection.SOUTH,
            CompactDirection.EAST,
            CompactDirection.NORTH
        };

        for (var z = 0; z < reference.height; z++) {
            for (var x = 0; x < reference.width; x++) {
                var cell = source.getCell(x, z);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;
                    var sourceSpan = source.getSpan(spanIndex);
                    var targetSpan = reference.spans[spanIndex];

                    for (var dir = 0; dir < 4; dir++) {
                        var direction = directions[dir];
                        var neighborIndex =
                            sourceSpan.getConnection(direction);

                        if (neighborIndex < 0)
                            continue;

                        var neighborX = x + direction.getOffsetX();
                        var neighborZ = z + direction.getOffsetZ();

                        var neighborCell = source.getCell(
                            neighborX,
                            neighborZ
                        );

                        var neighborLayer =
                            neighborIndex - neighborCell.getIndex();

                        var shift = dir * 6;

                        targetSpan.con =
                            (targetSpan.con & ~(0x3f << shift))
                            | (neighborLayer << shift);
                    }
                }
            }
        }

        return reference;
    }

    private void assertContourParity(Heightfield field) {
        var actual = CompactHeightfieldBuilder.build(
            field,
            4,
            2
        );

        var regionSet = createRegionSet(actual);

        var reference = createReference(actual, regionSet);

        var expected = org.recast4j.recast.RecastContour.buildContours(
            new org.recast4j.recast.Telemetry(),
            reference,
            1.3f,
            0,
            0
        );

        var actualContours = ContourBuilder.build(
            actual,
            regionSet,
            1.3,
            0,
            0
        );

        assertEquals(
            expected.conts.size(),
            actualContours.getContourCount(),
            "Contour count differs"
        );

        for (var i = 0; i < expected.conts.size(); i++) {
            var expectedContour = expected.conts.get(i);
            var actualContour = actualContours.getContour(i);

            assertEquals(
                expectedContour.nrverts,
                actualContour.getRawVertexCount(),
                "Raw vertex count differs at contour " + i
            );

            var raw = actualContour.getRawVertices();

            for (var j = 0; j < expectedContour.nrverts; j++) {
                var offset = j * 4;
                var vertex = raw.get(j);

                assertEquals(expectedContour.rverts[offset], vertex.x(),
                    "Raw X differs at contour " + i + ", vertex " + j);
                assertEquals(expectedContour.rverts[offset + 1], vertex.y(),
                    "Raw Y differs at contour " + i + ", vertex " + j);
                assertEquals(expectedContour.rverts[offset + 2], vertex.z(),
                    "Raw Z differs at contour " + i + ", vertex " + j);
                assertEquals(
                    expectedContour.rverts[offset + 3] & ~0x10000,
                    vertex.flags(),
                    "Raw flags differ at contour " + i + ", vertex " + j
                );
            }

            assertEquals(
                expectedContour.nverts,
                actualContour.getVertexCount(),
                "Simplified vertex count differs at contour " + i
            );

            var simplified = actualContour.getVertices();

            for (var j = 0; j < expectedContour.nverts; j++) {
                var offset = j * 4;
                var vertex = simplified.get(j);

                assertEquals(expectedContour.verts[offset], vertex.x());
                assertEquals(expectedContour.verts[offset + 1], vertex.y());
                assertEquals(expectedContour.verts[offset + 2], vertex.z());
                assertEquals(expectedContour.verts[offset + 3], vertex.flags());
            }

            for (var j = 0; j < expectedContour.nrverts; j++) {
                var offset = j * 4;
                var vertex = raw.get(j);

                assertEquals(expectedContour.rverts[offset], vertex.x());
                assertEquals(expectedContour.rverts[offset + 1], vertex.y());
                assertEquals(expectedContour.rverts[offset + 2], vertex.z());

                // MineCrpg does not implement Recast BORDER_VERTEX.
                assertEquals(
                    expectedContour.rverts[offset + 3] & ~0x10000,
                    vertex.flags()
                );
            }
        }
    }

    @Test
    void shouldMatchRecastForRectangularRegion() {
        var field = createField(7, 5);

        for (var z = 0; z < 5; z++)
            for (var x = 0; x < 7; x++)
                addFloor(field, x, z, 0.25);

        assertContourParity(field);
    }

    @Test
    void shouldMatchRecastForRegionWithHole() {
        var field = createField(7, 7);

        for (var z = 0; z < 7; z++) {
            for (var x = 0; x < 7; x++) {
                if (x == 3 && z == 3)
                    continue;

                addFloor(field, x, z, 0.25);
            }
        }

        assertContourParity(field);
    }

    @Test
    void shouldMatchRecastForSteppedSurface() {
        var field = createField(7, 7);

        for (var z = 0; z < 7; z++) {
            for (var x = 0; x < 7; x++) {
                var floorHeight = x >= 3 ? 0.5 : 0.25;
                addFloor(field, x, z, floorHeight);
            }
        }

        assertContourParity(field);
    }

    @Test
    void shouldMatchRecastForIrregularRegion() {
        var field = createField(9, 9);

        for (var z = 0; z < 9; z++) {
            for (var x = 0; x < 9; x++) {
                if ((x == 2 && z >= 2 && z <= 6)
                    || (z == 6 && x >= 2 && x <= 5)
                    || (x == 6 && z >= 4 && z <= 6))
                    continue;

                addFloor(field, x, z, 0.25);
            }
        }

        assertContourParity(field);
    }
}
