
package com.mantodea.minecrpg.navigation.test;

import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.core.distance.DistanceField;
import com.mantodea.minecrpg.navigation.core.distance.DistanceFieldBuilder;
import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationArea;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DistanceFieldBuilderTest {

    private CompactHeightfield createFlatField(int size) {
        var heightfield = new Heightfield(
            0.0,
            0.0,
            size,
            size,
            0.0,
            8.0,
            1.0,
            0.25
        );

        for (var z = 0; z < size; z++) {
            for (var x = 0; x < size; x++) {
                heightfield.addSpan(
                    x,
                    z,
                    0.0,
                    0.25,
                    NavigationArea.WALKABLE
                );
            }
        }

        return CompactHeightfieldBuilder.build(heightfield, 4, 0);
    }

    @Test
    void shouldMarkBoundarySpansWithZeroDistance() {
        var compact = createFlatField(7);
        var distanceField = DistanceFieldBuilder.build(compact);

        assertEquals(0, distanceField.getDistance(
            compact.getCell(0, 0).getIndex()
        ));

        assertEquals(0, distanceField.getDistance(
            compact.getCell(3, 0).getIndex()
        ));

        assertEquals(0, distanceField.getDistance(
            compact.getCell(6, 6).getIndex()
        ));
    }

    @Test
    void shouldIncreaseDistanceTowardTheCenter() {
        var compact = createFlatField(7);
        var distanceField = DistanceFieldBuilder.build(compact);

        var nearBoundary = compact.getCell(1, 3).getIndex();
        var center = compact.getCell(3, 3).getIndex();

        assertEquals(2, distanceField.getDistance(nearBoundary));
        assertEquals(4, distanceField.getDistance(center));

        assertEquals(6, distanceField.getMaxDistance());
    }

    @Test
    void shouldReturnZeroForAnIsolatedSpan() {
        var compact = createFlatField(1);
        var distanceField = DistanceFieldBuilder.build(compact);

        assertEquals(1, distanceField.getSpanCount());
        assertEquals(0, distanceField.getDistance(0));
        assertEquals(0, distanceField.getMaxDistance());
    }

    @Test
    void shouldHandleEmptyCompactHeightfield() {
        var heightfield = new Heightfield(
            0.0,
            0.0,
            3,
            3,
            0.0,
            8.0,
            1.0,
            0.25
        );

        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);
        var distanceField = DistanceFieldBuilder.build(compact);

        assertEquals(0, distanceField.getSpanCount());
        assertEquals(0, distanceField.getMaxDistance());
        assertEquals(0, distanceField.getDistances().length);
    }

    @Test
    void shouldReturnDefensiveCopyOfDistances() {
        var compact = createFlatField(3);
        var distanceField = DistanceFieldBuilder.build(compact);

        var distances = distanceField.getDistances();
        distances[0] = 999;

        assertNotEquals(999, distanceField.getDistance(0));
    }

    @Test
    void shouldRejectNullCompactHeightfield() {
        assertThrows(
            IllegalArgumentException.class,
            () -> DistanceFieldBuilder.build(null)
        );
    }

    @Test
    void shouldRejectInvalidSpanIndex() {
        var compact = createFlatField(1);
        var distanceField = DistanceFieldBuilder.build(compact);

        assertThrows(
            IndexOutOfBoundsException.class,
            () -> distanceField.getDistance(-1)
        );

        assertThrows(
            IndexOutOfBoundsException.class,
            () -> distanceField.getDistance(1)
        );
    }
}
