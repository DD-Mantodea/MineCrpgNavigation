package com.mantodea.minecrpg.navigation.test;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.Test;

import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.HeightfieldRasterizer;
import com.mantodea.minecrpg.navigation.core.heightfield.Span;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class HeightfieldRasterizerTest {

    @Test
    void shouldRasterizeSingleCell() {
        Heightfield field = createField();

        HeightfieldRasterizer.rasterize(
            new AABB(0, 0, 0, 1, 1, 1),
            field
        );

        assertEquals(1, spanCount(field, 0, 0));
        assertEquals(0, spanCount(field, 1, 0));
    }

    @Test
    void shouldNotRasterizeAdjacentCellAtExactBoundary() {
        Heightfield field = createField();

        HeightfieldRasterizer.rasterize(
            new AABB(0, 0, 0, 1, 1, 1),
            field
        );

        assertEquals(1, spanCount(field, 0, 0));
        assertEquals(0, spanCount(field, 1, 0));
    }

    @Test
    void shouldRasterizeAllOverlappingCells() {
        Heightfield field = createField();

        HeightfieldRasterizer.rasterize(
            new AABB(0.5, 0, 0.5, 1.5, 1, 1.5),
            field
        );

        assertEquals(1, spanCount(field, 0, 0));
        assertEquals(1, spanCount(field, 1, 0));
        assertEquals(1, spanCount(field, 0, 1));
        assertEquals(1, spanCount(field, 1, 1));

        assertEquals(0, spanCount(field, 2, 2));
    }

    @Test
    void shouldClipGeometryAtFieldBoundary() {
        Heightfield field = createField();

        HeightfieldRasterizer.rasterize(
            new AABB(-1, 0, -1, 0.5, 1, 0.5),
            field
        );

        assertEquals(1, spanCount(field, 0, 0));
        assertEquals(0, spanCount(field, 1, 0));

        HeightfieldRasterizer.rasterize(
            new AABB(5, 0, 5, 6, 1, 6),
            field
        );

        assertEquals(0, spanCount(field, 2, 2));
    }

    @Test
    void shouldPreserveSeparatedVoxelShapeGeometry() {
        Heightfield field = createField();

        var shape = Shapes.or(
            Shapes.box(0, 0, 0, 1, 1, 1),
            Shapes.box(0, 2, 0, 1, 3, 1)
        );

        HeightfieldRasterizer.rasterize(shape, field);

        ArrayList<Span> spans = field.getCell(0, 0).getSpans();

        assertEquals(2, spans.size());

        assertEquals(0, spans.get(0).getSMin());
        assertEquals(4, spans.get(0).getSMax());

        assertEquals(8, spans.get(1).getSMin());
        assertEquals(12, spans.get(1).getSMax());
    }

    @Test
    void shouldIgnoreZeroWidthAabb() {
        Heightfield field = createField();

        HeightfieldRasterizer.rasterize(
            new AABB(0.5, 0, 0, 0.5, 1, 1),
            field
        );

        assertEquals(0, spanCount(field, 0, 0));
    }

    @Test
    void shouldIgnoreZeroHeightAabb() {
        Heightfield field = createField();

        HeightfieldRasterizer.rasterize(
            new AABB(0, 1, 0, 1, 1, 1),
            field
        );

        assertEquals(0, spanCount(field, 0, 0));
    }

    @Test
    void shouldIgnoreZeroDepthAabb() {
        Heightfield field = createField();

        HeightfieldRasterizer.rasterize(
            new AABB(0, 0, 0.5, 1, 1, 0.5),
            field
        );

        assertEquals(0, spanCount(field, 0, 0));
    }

    private static int spanCount(Heightfield field, int x, int z) {
        return field.getCell(x, z).getSpans().size();
    }

    private static Heightfield createField() {
        return new Heightfield(
            0, 0,
            3, 3,
            0, 4,
            1, 0.25
        );
    }
}
