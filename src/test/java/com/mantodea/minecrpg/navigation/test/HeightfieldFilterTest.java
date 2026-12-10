
package com.mantodea.minecrpg.navigation.test;

import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.HeightfieldFilter;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;
import com.mantodea.minecrpg.navigation.core.heightfield.Span;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HeightfieldFilterTest {

    private Heightfield createField(int width, int depth) {
        return new Heightfield(
                0.0, 0.0,
                width, depth,
                0.0, 16.0,
                1.0, 0.25
        );
    }

    private Span getSpan(Heightfield field, int x, int z, int index) {
        return field.getCell(x, z).getSpans().get(index);
    }

    @Test
    void shouldInheritAreaFromPreviousWalkableSpan() {
        var field = createField(1, 1);

        field.addSpan(0, 0, 0.0, 1.0, NavigationAreas.GROUND.get());
        field.addSpan(0, 0, 1.25, 2, NavigationAreas.NULL.get());

        HeightfieldFilter.filterLowHangingWalkableObstacles(field, 4);

        assertEquals(
                NavigationAreas.GROUND.get(),
                getSpan(field, 0, 0, 1).getArea()
        );
    }

    @Test
    void shouldNotInheritAreaWhenObstacleIsTooHigh() {
        var field = createField(1, 1);

        field.addSpan(0, 0, 0.0, 1.0, NavigationAreas.GROUND.get());
        field.addSpan(0, 0, 2.0, 3.0, NavigationAreas.NULL.get());

        HeightfieldFilter.filterLowHangingWalkableObstacles(field, 2);

        assertEquals(
                NavigationAreas.NULL.get(),
                getSpan(field, 0, 0, 1).getArea()
        );
    }

    @Test
    void shouldNotPropagateInheritedAreaThroughMultipleObstacles() {
        var field = createField(1, 1);

        field.addSpan(0, 0, 0.0, 1.0, NavigationAreas.GROUND.get());
        field.addSpan(0, 0, 1.25, 2.0, NavigationAreas.NULL.get());
        field.addSpan(0, 0, 2.25, 3.0, NavigationAreas.NULL.get());

        HeightfieldFilter.filterLowHangingWalkableObstacles(field, 4);

        assertEquals(
                NavigationAreas.GROUND.get(),
                getSpan(field, 0, 0, 1).getArea()
        );

        assertEquals(
                NavigationAreas.NULL.get(),
                getSpan(field, 0, 0, 2).getArea()
        );
    }

    @Test
    void shouldKeepSpanWhenAllFourNeighborsAreAccessible() {
        var field = createField(3, 3);

        for (int z = 0; z < 3; z++) {
            for (int x = 0; x < 3; x++) {
                field.addSpan(
                        x, z,
                        0.0, 1.0,
                        NavigationAreas.GROUND.get()
                );
            }
        }

        HeightfieldFilter.filterLedgeSpans(field, 3, 2);

        assertEquals(
                NavigationAreas.GROUND.get(),
                getSpan(field, 1, 1, 0).getArea()
        );
    }

    @Test
    void shouldRejectSpanNextToMissingGround() {
        var field = createField(3, 3);

        for (int z = 0; z < 3; z++) {
            for (int x = 0; x < 3; x++) {
                if (x == 2)
                    continue;

                field.addSpan(
                        x, z,
                        0.0, 1.0,
                        NavigationAreas.GROUND.get()
                );
            }
        }

        HeightfieldFilter.filterLedgeSpans(field, 3, 2);

        assertEquals(
                NavigationAreas.NULL.get(),
                getSpan(field, 1, 1, 0).getArea()
        );
    }

    @Test
    void shouldRejectSpanWithInsufficientClearance() {
        var field = createField(1, 1);

        field.addSpan(0, 0, 0.0, 1.0, NavigationAreas.GROUND.get());
        field.addSpan(0, 0, 1.5, 2.0, NavigationAreas.NULL.get());

        HeightfieldFilter.filterWalkableLowHeightSpans(field, 3);

        assertEquals(
                NavigationAreas.NULL.get(),
                getSpan(field, 0, 0, 0).getArea()
        );
    }

    @Test
    void shouldKeepSpanWithEnoughClearance() {
        var field = createField(1, 1);

        field.addSpan(0, 0, 0.0, 1.0, NavigationAreas.GROUND.get());

        HeightfieldFilter.filterWalkableLowHeightSpans(field, 3);

        assertEquals(
                NavigationAreas.GROUND.get(),
                getSpan(field, 0, 0, 0).getArea()
        );
    }

    @Test
    void shouldNotDeleteGeometryWhenFiltering() {
        var field = createField(1, 1);

        field.addSpan(0, 0, 0.0, 1.0, NavigationAreas.GROUND.get());
        field.addSpan(0, 0, 1.5, 2.0, NavigationAreas.NULL.get());

        int originalSpanCount = field.getCell(0, 0).getSpans().size();

        HeightfieldFilter.filter(field, 4, 2);

        assertEquals(
                originalSpanCount,
                field.getCell(0, 0).getSpans().size()
        );
    }

    @Test
    void shouldKeepSpanAtHeightfieldTopBoundary() {
        var field = createField(1, 1);

        field.addSpan(0, 0, 15.0, 16.0, NavigationAreas.GROUND.get());

        HeightfieldFilter.filterWalkableLowHeightSpans(field, 3);

        assertEquals(
                NavigationAreas.GROUND.get(),
                getSpan(field, 0, 0, 0).getArea()
        );
    }

    @Test
    void shouldKeepTopBoundarySpansWhenAllNeighborsAreAccessible() {
        var field = createField(3, 3);

        for (int z = 0; z < 3; z++) {
            for (int x = 0; x < 3; x++) {
                field.addSpan(
                        x, z,
                        15.0, 16.0,
                        NavigationAreas.GROUND.get()
                );
            }
        }

        HeightfieldFilter.filterLedgeSpans(field, 3, 2);

        assertEquals(
                NavigationAreas.GROUND.get(),
                getSpan(field, 1, 1, 0).getArea()
        );
    }

    @Test
    void shouldFindAccessibleNeighborAmongMultipleSpans() {
        var field = createField(3, 3);

        for (int z = 0; z < 3; z++) {
            for (int x = 0; x < 3; x++) {
                if (x == 2 && z == 1)
                    continue;

                field.addSpan(
                        x, z,
                        5.0, 6.0,
                        NavigationAreas.GROUND.get()
                );
            }
        }

        field.addSpan(2, 1, 0.0, 1.0, NavigationAreas.NULL.get());
        field.addSpan(2, 1, 6.0, 7.0, NavigationAreas.NULL.get());

        HeightfieldFilter.filterLedgeSpans(field, 3, 4);

        assertEquals(
                NavigationAreas.GROUND.get(),
                getSpan(field, 1, 1, 0).getArea()
        );
    }

    @Test
    void shouldRejectSpanNextToDropBeyondWalkableClimb() {
        var field = createField(3, 3);

        for (int z = 0; z < 3; z++) {
            for (int x = 0; x < 3; x++) {
                if (x == 2 && z == 1)
                    continue;

                field.addSpan(
                        x, z,
                        6.0, 7.0,
                        NavigationAreas.GROUND.get()
                );
            }
        }

        field.addSpan(2, 1, 4.0, 5.0, NavigationAreas.GROUND.get());

        HeightfieldFilter.filterLedgeSpans(field, 3, 2);

        assertEquals(
                NavigationAreas.NULL.get(),
                getSpan(field, 1, 1, 0).getArea()
        );
    }

    @Test
    void shouldRejectSpanAtHeightfieldBoundary() {
        var field = createField(1, 1);

        field.addSpan(0, 0, 0.0, 1.0, NavigationAreas.GROUND.get());

        HeightfieldFilter.filterLedgeSpans(field, 3, 2);

        assertEquals(
                NavigationAreas.NULL.get(),
                getSpan(field, 0, 0, 0).getArea()
        );
    }
}
