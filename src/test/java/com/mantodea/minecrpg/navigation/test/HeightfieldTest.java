package com.mantodea.minecrpg.navigation.test;

import org.junit.jupiter.api.Test;

import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;
import com.mantodea.minecrpg.navigation.core.heightfield.Span;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class HeightfieldTest {

    @Test
    void shouldIndexCellsCorrectly() {
        Heightfield field = createField();

        assertEquals(0, field.getCell(0, 0).getX());
        assertEquals(0, field.getCell(0, 0).getZ());
        assertEquals(2, field.getCell(2, 1).getX());

        assertSame(field.getCell(0, 0), field.getCellAt(10.5, 20.5));
        assertNull(field.getCellAt(13.0, 20.5));
    }

    @Test
    void shouldPreserveSeparatedSpans() {
        Heightfield field = createField();

        field.addSpan(0, 0, 0.0, 1.0);
        field.addSpan(0, 0, 3.0, 4.0);

        ArrayList<Span> spans = field.getCell(0, 0).getSpans();

        assertEquals(2, spans.size());

        assertEquals(0, spans.get(0).getSMin());
        assertEquals(4, spans.get(0).getSMax());

        assertEquals(12, spans.get(1).getSMin());
        assertEquals(16, spans.get(1).getSMax());
    }

    @Test
    void shouldMergeOverlappingAndAdjacentSpans() {
        Heightfield field = createField();

        field.addSpan(0, 0, 0.0, 1.0);
        field.addSpan(0, 0, 0.5, 2.0);
        field.addSpan(0, 0, 2.0, 3.0);

        ArrayList<Span> spans = field.getCell(0, 0).getSpans();

        assertEquals(1, spans.size());
        assertEquals(0, spans.get(0).getSMin());
        assertEquals(12, spans.get(0).getSMax());
    }

    @Test
    void shouldClipSpansToVerticalBounds() {
        Heightfield field = createField();

        field.addSpan(0, 0, -10.0, 1.0);
        field.addSpan(0, 0, 15.0, 30.0);

        ArrayList<Span> spans = field.getCell(0, 0).getSpans();

        assertEquals(2, spans.size());

        assertEquals(0, spans.get(0).getSMin());
        assertEquals(4, spans.get(0).getSMax());

        assertEquals(60, spans.get(1).getSMin());
        assertEquals(64, spans.get(1).getSMax());
    }

    @Test
    void shouldConvertHeightIndexToWorldY() {
        Heightfield field = createField();

        assertEquals(1.0, field.getWorldY(4), 1.0E-9);
        assertEquals(4.0, field.getWorldY(16), 1.0E-9);
    }

    @Test
    void shouldMergeAreaFlagsWhenTopDifferenceIsWithinThreshold() {
        Heightfield field = createField();

        field.addSpan(0, 0, 0.0, 1.0, NavigationAreas.NULL.get(), 0);
        field.addSpan(0, 0, 0.5, 1.5, NavigationAreas.GROUND.get(), 2);

        ArrayList<Span> spans = field.getCell(0, 0).getSpans();

        assertEquals(1, spans.size());
        assertEquals(0, spans.get(0).getSMin());
        assertEquals(6, spans.get(0).getSMax());
        assertEquals(NavigationAreas.GROUND.get(), spans.get(0).getArea());
    }

    @Test
    void shouldNotMergeAreaFlagsWhenTopDifferenceExceedsThreshold() {
        Heightfield field = createField();

        field.addSpan(0, 0, 0.0, 1.0, NavigationAreas.GROUND.get(), 0);
        field.addSpan(0, 0, 0.5, 2.0, NavigationAreas.NULL.get(), 2);

        ArrayList<Span> spans = field.getCell(0, 0).getSpans();

        assertEquals(1, spans.size());
        assertEquals(0, spans.get(0).getSMin());
        assertEquals(8, spans.get(0).getSMax());
        assertEquals(NavigationAreas.NULL.get(), spans.get(0).getArea());
    }

    private static Heightfield createField() {
        return new Heightfield(
            10.0, 20.0,
            3, 2,
            0.0, 16.0,
            1.0, 0.25
        );
    }
}
