
package com.mantodea.minecrpg.navigation.test;

import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.core.compact.ErosionBuilder;
import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ErosionBuilderTest {

    private Heightfield createField(int width, int depth) {
        return new Heightfield(
            0.0,
            0.0,
            width,
            depth,
            0.0,
            4.0,
            1.0,
            0.25
        );
    }

    private CompactHeightfield createFlatField(int width, int depth) {
        var field = createField(width, depth);

        for (var z = 0; z < depth; z++) {
            for (var x = 0; x < width; x++) {
                field.addSpan(
                    x, z,
                    0.0, 0.25,
                    NavigationAreas.GROUND.get()
                );
            }
        }

        return CompactHeightfieldBuilder.build(field, 1, 0);
    }

    @Test
    void shouldNotErodeWhenRadiusIsZero() {
        var compact = createFlatField(5, 5);

        ErosionBuilder.erode(compact, 0);

        for (var i = 0; i < compact.getSpanCount(); i++) {
            assertEquals(
                NavigationAreas.GROUND.get(),
                compact.getSpan(i).getArea()
            );
        }
    }

    @Test
    void shouldRemoveOnlyOuterBoundaryWhenRadiusIsOne() {
        var compact = createFlatField(5, 5);

        ErosionBuilder.erode(compact, 1);

        for (var z = 0; z < 5; z++) {
            for (var x = 0; x < 5; x++) {
                var expected =
                    x == 0 || x == 4 || z == 0 || z == 4
                        ? NavigationAreas.NULL.get()
                        : NavigationAreas.GROUND.get();

                assertEquals(
                    expected,
                    compact.getSpans(x, z).get(0).getArea(),
                    "Unexpected area at (" + x + ", " + z + ")"
                );
            }
        }
    }

    @Test
    void shouldErodeAccordingToTwoCellRadius() {
        var compact = createFlatField(5, 5);

        ErosionBuilder.erode(compact, 2);

        for (var z = 0; z < 5; z++) {
            for (var x = 0; x < 5; x++) {
                var expected =
                    x == 2 && z == 2
                        ? NavigationAreas.GROUND.get()
                        : NavigationAreas.NULL.get();

                assertEquals(
                    expected,
                    compact.getSpans(x, z).get(0).getArea(),
                    "Unexpected area at (" + x + ", " + z + ")"
                );
            }
        }
    }

    @Test
    void shouldTreatMissingCellAsAnErosionBoundary() {
        var field = createField(5, 5);

        for (var z = 0; z < 5; z++) {
            for (var x = 0; x < 5; x++) {
                if (x == 2 && z == 2)
                    continue;

                field.addSpan(
                    x, z,
                    0.0, 0.25,
                    NavigationAreas.GROUND.get()
                );
            }
        }

        var compact = CompactHeightfieldBuilder.build(field, 1, 0);

        ErosionBuilder.erode(compact, 1);

        assertEquals(
            NavigationAreas.NULL.get(),
            compact.getSpans(2, 1).get(0).getArea()
        );

        assertEquals(
            NavigationAreas.NULL.get(),
            compact.getSpans(1, 2).get(0).getArea()
        );
    }

    @Test
    void shouldErodeEachVerticalLayerIndependently() {
        var field = createField(5, 5);

        for (var z = 0; z < 5; z++) {
            for (var x = 0; x < 5; x++) {
                field.addSpan(
                    x, z,
                    0.0, 0.25,
                    NavigationAreas.GROUND.get()
                );

                field.addSpan(
                    x, z,
                    2.0, 2.25,
                    NavigationAreas.GROUND.get()
                );
            }
        }

        var compact = CompactHeightfieldBuilder.build(field, 1, 0);

        assertEquals(50, compact.getSpanCount());

        ErosionBuilder.erode(compact, 2);

        var centerSpans = compact.getSpans(2, 2);

        assertEquals(2, centerSpans.size());

        for (var span : centerSpans) {
            assertEquals(NavigationAreas.GROUND.get(), span.getArea());
        }

        var boundarySpans = compact.getSpans(0, 2);

        assertEquals(2, boundarySpans.size());

        for (var span : boundarySpans) {
            assertEquals(NavigationAreas.NULL.get(), span.getArea());
        }
    }

    @Test
    void shouldRejectNegativeRadius() {
        var compact = createFlatField(3, 3);

        assertThrows(
            IllegalArgumentException.class,
            () -> ErosionBuilder.erode(compact, -1)
        );
    }
}
