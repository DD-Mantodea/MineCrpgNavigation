package com.mantodea.minecrpg.navigation.test;

import com.mantodea.minecrpg.navigation.core.compact.CompactCell;
import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.core.compact.CompactSpan;
import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CompactHeightfieldBuilderTest {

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

    @Test
    void shouldGenerateFreeSpaceAboveSolidSpans() {
        Heightfield field = createField(1, 1);

        field.addSpan(0, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        field.addSpan(0, 0, 1.5, 1.75, NavigationAreas.GROUND.get());

        CompactHeightfield compact =
                CompactHeightfieldBuilder.build(field, 4, 2);

        assertEquals(2, compact.getSpanCount());

        CompactSpan first = compact.getSpans(0, 0).get(0);
        CompactSpan second = compact.getSpans(0, 0).get(1);

        assertEquals(1, first.getY());
        assertEquals(5, first.getHeight());

        assertEquals(7, second.getY());
        assertEquals((1 << 20) - 1 - 7, second.getHeight());
    }

    @Test
    void shouldNotGenerateUnsupportedSpaceBelowFirstSolidSpan() {
        Heightfield field = createField(1, 1);

        field.addSpan(0, 0, 1.0, 1.25, NavigationAreas.GROUND.get());

        CompactHeightfield compact =
                CompactHeightfieldBuilder.build(field, 4, 2);

        assertEquals(1, compact.getSpanCount());

        CompactSpan span = compact.getSpans(0, 0).get(0);

        assertEquals(5, span.getY());
    }

    @Test
    void shouldNotGenerateSpanWithoutSupportingGeometry() {
        Heightfield field = createField(1, 1);

        CompactHeightfield compact =
                CompactHeightfieldBuilder.build(field, 4, 2);

        assertEquals(0, compact.getSpanCount());
    }

    @Test
    void shouldRejectFreeSpaceBelowMinimumHeight() {
        Heightfield field = createField(1, 1);

        field.addSpan(0, 0, 0.0, 0.25);
        field.addSpan(0, 0, 1.0, 4.0);

        CompactHeightfield compact =
                CompactHeightfieldBuilder.build(field, 4, 2);

        assertEquals(0, compact.getSpanCount());
    }

    @Test
    void shouldConnectAdjacentSpans() {
        Heightfield field = createField(2, 1);

        field.addSpan(0, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        field.addSpan(1, 0, 0.25, 0.5, NavigationAreas.GROUND.get());

        CompactHeightfield compact =
                CompactHeightfieldBuilder.build(field, 4, 1);

        assertEquals(2, compact.getSpanCount());

        CompactCell cellA = compact.getCell(0, 0);
        CompactCell cellB = compact.getCell(1, 0);

        int indexA = cellA.getIndex();
        int indexB = cellB.getIndex();

        CompactSpan spanA = compact.getSpan(indexA);
        CompactSpan spanB = compact.getSpan(indexB);

        assertEquals(indexB, spanA.getConnection(CompactDirection.EAST));
        assertEquals(indexA, spanB.getConnection(CompactDirection.WEST));
    }

    @Test
    void shouldNotConnectWhenClimbLimitIsExceeded() {
        Heightfield field = createField(2, 1);

        field.addSpan(0, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        field.addSpan(1, 0, 0.5, 0.75, NavigationAreas.GROUND.get());

        CompactHeightfield compact =
                CompactHeightfieldBuilder.build(field, 4, 1);

        CompactSpan spanA = compact.getSpans(0, 0).get(0);
        CompactSpan spanB = compact.getSpans(1, 0).get(0);

        assertFalse(spanA.hasConnection(CompactDirection.EAST));
        assertFalse(spanB.hasConnection(CompactDirection.WEST));
    }

    @Test
    void shouldNotConnectWhenVerticalOverlapIsTooSmall() {
        Heightfield field = createField(2, 1);

        // Cell A：自由空间 [1, 8)
        field.addSpan(0, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        field.addSpan(0, 0, 2.0, 2.25);

        // Cell B：自由空间 [5, 11)
        field.addSpan(1, 0, 1.0, 1.25, NavigationAreas.GROUND.get());
        field.addSpan(1, 0, 2.75, 3.0);

        CompactHeightfield compact =
                CompactHeightfieldBuilder.build(field, 4, 4);

        CompactSpan spanA = compact.getSpans(0, 0).get(0);
        CompactSpan spanB = compact.getSpans(1, 0).get(0);

        assertFalse(spanA.hasConnection(CompactDirection.EAST));
        assertFalse(spanB.hasConnection(CompactDirection.WEST));
    }

    @Test
    void shouldTreatSpaceAboveLastSolidSpanAsOpen() {
        Heightfield field = new Heightfield(
            0, 0,
            1, 1,
            0, 1,
            1, 0.25
        );

        field.addSpan(0, 0, 0, 0.25, NavigationAreas.GROUND.get());

        CompactHeightfield compact =
            CompactHeightfieldBuilder.build(field, 8, 2);

        assertEquals(1, compact.getSpanCount());

        CompactSpan span = compact.getSpan(0);

        assertEquals(1, span.getY());
        assertEquals((1 << 20) - 2, span.getHeight());
    }

    @Test
    void shouldPreserveWalkableParameters() {
        Heightfield field = createField(1, 1);

        CompactHeightfield compact =
            CompactHeightfieldBuilder.build(field, 8, 3);

        assertEquals(8, compact.getWalkableHeight());
        assertEquals(3, compact.getWalkableClimb());
    }
}