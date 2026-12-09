package com.mantodea.minecrpg.navigation.test;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;

import org.junit.jupiter.api.Test;

import com.mantodea.minecrpg.navigation.core.contour.Contour;
import com.mantodea.minecrpg.navigation.core.contour.ContourSet;
import com.mantodea.minecrpg.navigation.core.contour.ContourVertex;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;

class ContourTest {

    @Test
    void shouldCreateContourWithValidVertices() {
        var vertices = new ArrayList<ContourVertex>();

        vertices.add(new ContourVertex(0, 0, 0));
        vertices.add(new ContourVertex(1, 0, 0));
        vertices.add(new ContourVertex(1, 0, 1));
        vertices.add(new ContourVertex(0, 0, 1));

        var contour = new Contour(1, NavigationArea.WALKABLE, vertices);

        assertEquals(1, contour.getRegionId());
        assertEquals(NavigationArea.WALKABLE, contour.getArea());
        assertEquals(4, contour.getVertexCount());
    }

    @Test
    void shouldPreserveVertexOrder() {
        var vertices = new ArrayList<ContourVertex>();

        vertices.add(new ContourVertex(0, 0, 0));
        vertices.add(new ContourVertex(2, 1, 0));
        vertices.add(new ContourVertex(2, 1, 2));
        vertices.add(new ContourVertex(0, 0, 2));

        var contour = new Contour(1, NavigationArea.WALKABLE, vertices);

        assertEquals(vertices, contour.getVertices());
    }

    @Test
    void shouldRejectContourWithLessThanThreeVertices() {
        var vertices = new ArrayList<ContourVertex>();

        vertices.add(new ContourVertex(0, 0, 0));
        vertices.add(new ContourVertex(1, 0, 0));

        assertThrows(
            IllegalArgumentException.class,
            () -> new Contour(1, NavigationArea.WALKABLE, vertices)
        );
    }

    @Test
    void shouldRejectConsecutiveDuplicateVertices() {
        var vertices = new ArrayList<ContourVertex>();

        vertices.add(new ContourVertex(0, 0, 0));
        vertices.add(new ContourVertex(1, 0, 0));
        vertices.add(new ContourVertex(1, 0, 0));
        vertices.add(new ContourVertex(0, 0, 1));

        assertThrows(
            IllegalArgumentException.class,
            () -> new Contour(1, NavigationArea.WALKABLE, vertices)
        );
    }

    @Test
    void shouldRejectInvalidRegionId() {
        var vertices = createSquare();

        assertThrows(
            IllegalArgumentException.class,
            () -> new Contour(0, NavigationArea.WALKABLE, vertices)
        );
    }

    @Test
    void shouldRejectNullArea() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new Contour(1, null, createSquare())
        );
    }

    @Test
    void shouldRejectNullVertex() {
        var vertices = createSquare();
        vertices.set(1, null);

        assertThrows(
            IllegalArgumentException.class,
            () -> new Contour(1, NavigationArea.WALKABLE, vertices)
        );
    }

    @Test
    void shouldReturnDefensiveVertexCopy() {
        var vertices = createSquare();

        var contour = new Contour(1, NavigationArea.WALKABLE, vertices);

        var returned = contour.getVertices();
        returned.clear();

        assertEquals(4, contour.getVertexCount());
    }

    @Test
    void shouldCreateEmptyContourSet() {
        var contourSet = new ContourSet(new ArrayList<>());

        assertTrue(contourSet.isEmpty());
        assertEquals(0, contourSet.getContourCount());
    }

    @Test
    void shouldPreserveMultipleContoursFromSameRegion() {
        var contours = new ArrayList<Contour>();

        contours.add(new Contour(1, NavigationArea.WALKABLE, createSquare()));
        contours.add(new Contour(1, NavigationArea.WALKABLE, createAnotherSquare()));

        var contourSet = new ContourSet(contours);

        assertEquals(2, contourSet.getContourCount());
        assertEquals(1, contourSet.getContour(0).getRegionId());
        assertEquals(1, contourSet.getContour(1).getRegionId());
    }

    @Test
    void shouldReturnDefensiveContourCopy() {
        var contours = new ArrayList<Contour>();
        contours.add(new Contour(1, NavigationArea.WALKABLE, createSquare()));

        var contourSet = new ContourSet(contours);

        var returned = contourSet.getContours();
        returned.clear();

        assertEquals(1, contourSet.getContourCount());
    }

    private static ArrayList<ContourVertex> createSquare() {
        var vertices = new ArrayList<ContourVertex>();

        vertices.add(new ContourVertex(0, 0, 0));
        vertices.add(new ContourVertex(1, 0, 0));
        vertices.add(new ContourVertex(1, 0, 1));
        vertices.add(new ContourVertex(0, 0, 1));

        return vertices;
    }

    private static ArrayList<ContourVertex> createAnotherSquare() {
        var vertices = new ArrayList<ContourVertex>();

        vertices.add(new ContourVertex(2, 0, 2));
        vertices.add(new ContourVertex(3, 0, 2));
        vertices.add(new ContourVertex(3, 0, 3));
        vertices.add(new ContourVertex(2, 0, 3));

        return vertices;
    }
}