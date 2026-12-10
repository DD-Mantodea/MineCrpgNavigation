
package com.mantodea.minecrpg.navigation.test;

import java.util.Random;

import org.junit.jupiter.api.Test;

import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.core.compact.ErosionBuilder;
import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ErosionBuilderParityTest {

    private static final int WALKABLE_HEIGHT = 2;
    private static final int WALKABLE_CLIMB = 1;

    private Heightfield createField(int width, int depth) {
        return new Heightfield(
            0.0,
            0.0,
            width,
            depth,
            0.0,
            32.0,
            1.0,
            1.0
        );
    }

    private org.recast4j.recast.Heightfield createReferenceHeightfield(Heightfield field) {
        var reference = new org.recast4j.recast.Heightfield(
            field.getWidth(),
            field.getDepth(),
            new float[] {
                (float) field.getOriginX(),
                (float) field.getMinY(),
                (float) field.getOriginZ()
            },
            new float[] {
                (float) (field.getOriginX() + field.getWidth() * field.getCellSize()),
                (float) field.getMaxY(),
                (float) (field.getOriginZ() + field.getDepth() * field.getCellSize())
            },
            (float) field.getCellSize(),
            (float) field.getCellHeight(),
            0
        );

        for (var z = 0; z < field.getDepth(); z++) {
            for (var x = 0; x < field.getWidth(); x++) {
                var sourceSpans = field.getCell(x, z).getSpans();

                org.recast4j.recast.Span first = null;
                org.recast4j.recast.Span previous = null;

                for (var source : sourceSpans) {
                    var span = new org.recast4j.recast.Span();
                    span.smin = source.getSMin();
                    span.smax = source.getSMax();
                    span.area = source.getArea().getMergePriority();

                    if (first == null)
                        first = span;

                    if (previous != null)
                        previous.next = span;

                    previous = span;
                }

                reference.spans[z * field.getWidth() + x] = first;
            }
        }

        return reference;
    }

    private void assertErosionParity(Heightfield field, int radius, String scenario) {
        var mine = CompactHeightfieldBuilder.build(
            field,
            WALKABLE_HEIGHT,
            WALKABLE_CLIMB
        );

        var reference = org.recast4j.recast.RecastCompact.buildCompactHeightfield(
            new org.recast4j.recast.Telemetry(),
            WALKABLE_HEIGHT,
            WALKABLE_CLIMB,
            createReferenceHeightfield(field)
        );

        assertEquals(
            mine.getSpanCount(),
            reference.spanCount,
            scenario + ": span count differs before erosion"
        );

        for (var i = 0; i < mine.getSpanCount(); i++) {
            assertEquals(
                mine.getSpan(i).getY(),
                reference.spans[i].y,
                scenario + ": span Y differs at index " + i
            );

            assertEquals(
                mine.getSpan(i).getHeight(),
                reference.spans[i].h,
                scenario + ": span height differs at index " + i
            );

            assertEquals(
                mine.getSpan(i).getArea().getMergePriority(),
                reference.areas[i],
                scenario + ": span area differs before erosion at index " + i
            );
        }

        ErosionBuilder.erode(mine, radius);

        org.recast4j.recast.RecastArea.erodeWalkableArea(
            new org.recast4j.recast.Telemetry(),
            radius,
            reference
        );

        for (var i = 0; i < mine.getSpanCount(); i++) {
            assertEquals(
                reference.areas[i],
                mine.getSpan(i).getArea().getMergePriority(),
                scenario + ": erosion area differs at span " + i
            );
        }
    }

    private Heightfield createFlatField(int width, int depth) {
        var field = createField(width, depth);

        for (var z = 0; z < depth; z++)
            for (var x = 0; x < width; x++)
                field.addSpan(x, z, 0.0, 1.0, NavigationAreas.GROUND.get());

        return field;
    }

    @Test
    void shouldMatchForDifferentRadii() {
        for (var radius = 0; radius <= 4; radius++)
            assertErosionParity(
                createFlatField(13, 13),
                radius,
                "flat radius " + radius
            );
    }

    @Test
    void shouldMatchAroundMissingCells() {
        var field = createField(11, 11);

        for (var z = 0; z < 11; z++) {
            for (var x = 0; x < 11; x++) {
                if (x >= 3 && x <= 7 && z >= 3 && z <= 7)
                    continue;

                field.addSpan(x, z, 0.0, 1.0, NavigationAreas.GROUND.get());
            }
        }

        assertErosionParity(field, 1, "missing cells radius 1");
        assertErosionParity(field, 2, "missing cells radius 2");
    }

    @Test
    void shouldMatchForMultipleVerticalLayers() {
        var field = createField(9, 9);

        for (var z = 0; z < 9; z++) {
            for (var x = 0; x < 9; x++) {
                field.addSpan(x, z, 0.0, 1.0, NavigationAreas.GROUND.get());
                field.addSpan(x, z, 5.0, 6.0, NavigationAreas.GROUND.get());
            }
        }

        assertErosionParity(field, 1, "two vertical layers radius 1");
        assertErosionParity(field, 2, "two vertical layers radius 2");
    }

    @Test
    void shouldMatchForNullAreaObstacles() {
        var field = createField(11, 11);

        for (var z = 0; z < 11; z++) {
            for (var x = 0; x < 11; x++) {
                var area = x >= 4 && x <= 6 && z >= 4 && z <= 6
                    ? NavigationAreas.NULL.get()
                    : NavigationAreas.GROUND.get();

                field.addSpan(x, z, 0.0, 1.0, area);
            }
        }

        assertErosionParity(field, 1, "null area obstacle radius 1");
        assertErosionParity(field, 2, "null area obstacle radius 2");
    }

    @Test
    void shouldMatchForDeterministicRandomFields() {
        for (var seed = 0; seed < 64; seed++) {
            var random = new Random(seed);
            var field = createField(12, 12);

            for (var z = 0; z < 12; z++) {
                for (var x = 0; x < 12; x++) {
                    if (random.nextInt(7) == 0)
                        continue;

                    var firstHeight = random.nextInt(3);
                    var firstArea = random.nextInt(6) == 0
                        ? NavigationAreas.NULL.get()
                        : NavigationAreas.GROUND.get();

                    field.addSpan(
                        x, z,
                        firstHeight,
                        firstHeight + 1,
                        firstArea
                    );

                    if (random.nextBoolean()) {
                        var secondHeight = 5 + random.nextInt(3);
                        var secondArea = random.nextInt(6) == 0
                            ? NavigationAreas.NULL.get()
                            : NavigationAreas.GROUND.get();

                        field.addSpan(
                            x, z,
                            secondHeight,
                            secondHeight + 1,
                            secondArea
                        );
                    }
                }
            }

            assertErosionParity(field, 1, "random seed " + seed + " radius 1");
            assertErosionParity(field, 2, "random seed " + seed + " radius 2");
            assertErosionParity(field, 3, "random seed " + seed + " radius 3");
        }
    }
}
