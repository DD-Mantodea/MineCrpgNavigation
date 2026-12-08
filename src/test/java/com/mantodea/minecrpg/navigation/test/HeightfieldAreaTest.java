package com.mantodea.minecrpg.navigation.test;

import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HeightfieldAreaTest {

    private Heightfield createField() {
        return new Heightfield(
                0.0, 0.0,
                1, 1,
                0.0, 8.0,
                1.0, 0.25
        );
    }

    @Test
    void shouldPreserveAreaWhenAddingSpan() {
        var field = createField();

        field.addSpan(
                0, 0,
                0.0, 1.0,
                NavigationArea.WALKABLE
        );

        var span = field.getCell(0, 0).getSpans().get(0);

        assertEquals(NavigationArea.WALKABLE, span.getArea());
    }

    @Test
    void shouldUseNullAreaForDefaultSpan() {
        var field = createField();

        field.addSpan(0, 0, 0.0, 1.0);

        var span = field.getCell(0, 0).getSpans().get(0);

        assertEquals(NavigationArea.NULL, span.getArea());
    }

    @Test
    void shouldUseAreaOfHigherTopSpanWhenMerging() {
        var field = createField();

        field.addSpan(0, 0, 0.0, 1.0, NavigationArea.WALKABLE);
        field.addSpan(0, 0, 0.75, 1.5, NavigationArea.NULL);

        var spans = field.getCell(0, 0).getSpans();

        assertEquals(1, spans.size());
        assertEquals(6, spans.get(0).getSMax());
        assertEquals(NavigationArea.NULL, spans.get(0).getArea());
    }

    @Test
    void shouldPreferNullAreaWhenTopHeightsAreEqual() {
        var field = createField();

        field.addSpan(0, 0, 0.0, 1.0, NavigationArea.WALKABLE);
        field.addSpan(0, 0, 0.5, 1.0, NavigationArea.NULL);

        var span = field.getCell(0, 0).getSpans().get(0);

        assertEquals(NavigationArea.NULL, span.getArea());
    }

    @Test
    void shouldPreserveWalkableAreaWhenHigherSpanIsWalkable() {
        var field = createField();

        field.addSpan(0, 0, 0.0, 1.0, NavigationArea.NULL);
        field.addSpan(0, 0, 0.75, 1.5, NavigationArea.WALKABLE);

        var span = field.getCell(0, 0).getSpans().get(0);

        assertEquals(NavigationArea.WALKABLE, span.getArea());
    }
}