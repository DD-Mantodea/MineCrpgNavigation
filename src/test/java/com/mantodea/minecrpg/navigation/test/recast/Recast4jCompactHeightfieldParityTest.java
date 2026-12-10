
package com.mantodea.minecrpg.navigation.test.recast;

import java.util.Random;

import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;

import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Recast4jCompactHeightfieldParityTest {
    private static final double CELL_HEIGHT = 0.25;

    private Heightfield createField(int width, int depth) {
        return new Heightfield(
            0.0,
            0.0,
            width,
            depth,
            0.0,
            64.0,
            1.0,
            CELL_HEIGHT
        );
    }

    private org.recast4j.recast.Heightfield createReferenceHeightfield(Heightfield source) {
        var width = source.getWidth();
        var depth = source.getDepth();

        var reference = new org.recast4j.recast.Heightfield(
            width,
            depth,
            new float[] {
                (float) source.getOriginX(),
                (float) source.getMinY(),
                (float) source.getOriginZ()
            },
            new float[] {
                (float) (source.getOriginX() + width * source.getCellSize()),
                (float) source.getMaxY(),
                (float) (source.getOriginZ() + depth * source.getCellSize())
            },
            (float) source.getCellSize(),
            (float) source.getCellHeight(),
            0
        );

        for (var z = 0; z < depth; z++) {
            for (var x = 0; x < width; x++) {
                var cell = source.getCell(x, z);
                var spans = cell.getSpans();

                org.recast4j.recast.Span previous = null;

                for (var span : spans) {
                    var current = new org.recast4j.recast.Span();

                    current.smin = span.getSMin();
                    current.smax = span.getSMax();
                    current.area = span.getArea().getMergePriority();

                    if (previous == null)
                        reference.spans[x + z * width] = current;
                    else
                        previous.next = current;

                    previous = current;
                }
            }
        }

        return reference;
    }

    private void assertCompactHeightfieldParity(
        Heightfield source,
        int walkableHeight,
        int walkableClimb
    ) {
        var actual = CompactHeightfieldBuilder.build(
            source,
            walkableHeight,
            walkableClimb
        );

        var expected = org.recast4j.recast.RecastCompact.buildCompactHeightfield(
            new org.recast4j.recast.Telemetry(),
            walkableHeight,
            walkableClimb,
            createReferenceHeightfield(source)
        );

        assertEquals(expected.spanCount, actual.getSpanCount(), "Span count differs");
        assertEquals(expected.width, actual.getWidth());
        assertEquals(expected.height, actual.getDepth());

        for (var z = 0; z < source.getDepth(); z++) {
            for (var x = 0; x < source.getWidth(); x++) {
                var actualCell = actual.getCell(x, z);
                var expectedCell = expected.cells[x + z * expected.width];

                assertEquals(
                    expectedCell.count,
                    actualCell.getCount(),
                    "Cell span count differs at (" + x + ", " + z + ")"
                );

                if (expectedCell.count > 0) {
                    assertEquals(
                        expectedCell.index,
                        actualCell.getIndex(),
                        "Cell span index differs at (" + x + ", " + z + ")"
                    );
                }

                for (var i = 0; i < actualCell.getCount(); i++) {
                    var spanIndex = actualCell.getIndex() + i;
                    var actualSpan = actual.getSpan(spanIndex);
                    var expectedSpan = expected.spans[spanIndex];

                    assertEquals(
                        expectedSpan.y,
                        actualSpan.getY(),
                        "Span Y differs at index " + spanIndex
                    );

                    assertEquals(
                        expectedSpan.h,
                        actualSpan.getHeight(),
                        "Span height differs at index " + spanIndex
                    );

                    assertEquals(
                        expected.areas[spanIndex],
                        actualSpan.getArea().getMergePriority(),
                        "Span area differs at index " + spanIndex
                    );

                    assertConnections(
                        actual,
                        expected,
                        x,
                        z,
                        spanIndex
                    );
                }
            }
        }
    }

    private void assertConnections(
        CompactHeightfield actual,
        org.recast4j.recast.CompactHeightfield expected,
        int x,
        int z,
        int spanIndex
    ) {
        var actualSpan = actual.getSpan(spanIndex);
        var expectedSpan = expected.spans[spanIndex];

        var directions = new CompactDirection[] {
            CompactDirection.NORTH,
            CompactDirection.EAST,
            CompactDirection.SOUTH,
            CompactDirection.WEST
        };

        var offsetsX = new int[] { 0, 1, 0, -1 };
        var offsetsZ = new int[] { -1, 0, 1, 0 };

        // Recast direction order: WEST, SOUTH, EAST, NORTH.
        var recastDirections = new int[] { 3, 2, 1, 0 };

        for (var i = 0; i < directions.length; i++) {
            var direction = directions[i];
            var actualConnection = actualSpan.getConnection(direction);

            var neighborX = x + offsetsX[i];
            var neighborZ = z + offsetsZ[i];

            if (neighborX < 0 || neighborX >= actual.getWidth()
                || neighborZ < 0 || neighborZ >= actual.getDepth()) {
                assertEquals(
                    -1,
                    actualConnection,
                    "Out-of-bounds connection at span " + spanIndex
                );

                continue;
            }

            var expectedConnection = (
                expectedSpan.con >>> (recastDirections[i] * 6)
            ) & 0x3f;

            if (expectedConnection == 0x3f) {
                assertEquals(
                    -1,
                    actualConnection,
                    "Unexpected connection at span " + spanIndex
                        + " direction " + direction
                );

                continue;
            }

            assertTrue(
                actualConnection >= 0,
                "Missing connection at span " + spanIndex
                    + " direction " + direction
            );

            var neighborCell = actual.getCell(neighborX, neighborZ);

            var actualLayer = actualConnection - neighborCell.getIndex();

            assertEquals(
                expectedConnection,
                actualLayer,
                "Neighbor layer differs at span " + spanIndex
                    + " direction " + direction
            );
        }
    }

    @Test
    void shouldMatchForMultipleWalkableLayers() {
        var field = createField(7, 7);

        for (var z = 0; z < 7; z++) {
            for (var x = 0; x < 7; x++) {
                field.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
                field.addSpan(x, z, 2.0, 2.25, NavigationAreas.GROUND.get());
                field.addSpan(x, z, 4.0, 4.25, NavigationAreas.GROUND.get());
            }
        }

        assertCompactHeightfieldParity(field, 4, 2);
    }

    @Test
    void shouldMatchForDifferentNeighborLayerCandidates() {
        var field = createField(3, 1);

        // 左侧存在一个较低的 Span。
        field.addSpan(0, 0, 0.0, 0.25, NavigationAreas.GROUND.get());

        // 中间存在两个可通行高度层。
        field.addSpan(1, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        field.addSpan(1, 0, 2.0, 2.25, NavigationAreas.GROUND.get());

        // 右侧只与上层匹配。
        field.addSpan(2, 0, 2.0, 2.25, NavigationAreas.GROUND.get());

        assertCompactHeightfieldParity(field, 4, 8);
    }

    @Test
    void shouldMatchAcrossNullAreaSpans() {
        var field = createField(5, 3);

        for (var z = 0; z < 3; z++) {
            for (var x = 0; x < 5; x++) {
                field.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
                field.addSpan(x, z, 2.0, 2.25, NavigationAreas.NULL.get());
                field.addSpan(x, z, 4.0, 4.25, NavigationAreas.GROUND.get());
            }
        }

        assertCompactHeightfieldParity(field, 4, 2);
    }

    @Test
    void shouldMatchForDeterministicRandomMultiLayerFields() {
        for (var seed = 0; seed < 64; seed++) {
            var random = new Random(seed);
            var field = createField(11, 9);

            for (var z = 0; z < 9; z++) {
                for (var x = 0; x < 11; x++) {
                    var layerCount = random.nextInt(4);

                    for (var layer = 0; layer < layerCount; layer++) {
                        var base = 4 + layer * 12 + random.nextInt(4);
                        var area = random.nextInt(5) == 0
                            ? NavigationAreas.NULL.get()
                            : NavigationAreas.GROUND.get();

                        field.addSpan(
                            x,
                            z,
                            base * CELL_HEIGHT,
                            (base + 2) * CELL_HEIGHT,
                            area
                        );
                    }
                }
            }

            try {
                assertCompactHeightfieldParity(field, 4, 3);
            }
            catch (AssertionError error) {
                throw new AssertionError(
                    "CompactHeightfield parity failed with random seed " + seed,
                    error
                );
            }
        }
    }
}
