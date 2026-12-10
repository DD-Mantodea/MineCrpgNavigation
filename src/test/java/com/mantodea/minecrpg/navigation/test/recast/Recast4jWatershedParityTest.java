
package com.mantodea.minecrpg.navigation.test.recast;

import java.util.HashMap;
import java.util.Random;

import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfieldBuilder;
import com.mantodea.minecrpg.navigation.core.distance.DistanceFieldBuilder;
import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;
import com.mantodea.minecrpg.navigation.core.region.RegionSet;
import com.mantodea.minecrpg.navigation.core.region.WatershedRegionBuilder;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Recast4jWatershedParityTest {
    private Heightfield createField(int width, int depth) {
        return new Heightfield(
            0.0,
            0.0,
            width,
            depth,
            0.0,
            12.0,
            1.0,
            0.25
        );
    }

    private CompactHeightfield createFlatField(int size) {
        var heightfield = createField(size, size);

        for (var z = 0; z < size; z++) {
            for (var x = 0; x < size; x++)
                heightfield.addSpan(
                    x,
                    z,
                    0.0,
                    0.25,
                    NavigationAreas.GROUND.get()
                );
        }

        return CompactHeightfieldBuilder.build(heightfield, 4, 0);
    }

    private void assertWatershedParity(CompactHeightfield heightfield) {
        var distanceField = DistanceFieldBuilder.build(heightfield);

        var actual = WatershedRegionBuilder.build(heightfield, distanceField);

        var expected = Recast4jWatershedReference.build(heightfield, distanceField);

        assertEquals(expected.length, actual.getSpanCount());

        assertEquivalentPartitions(expected, actual);
    }

    private void assertEquivalentPartitions(int[] expected, RegionSet actual) {
        var expectedToActual = new HashMap<Integer, Integer>();

        var actualToExpected = new HashMap<Integer, Integer>();

        for (var i = 0; i < expected.length; i++) {
            var expectedId = expected[i];
            var actualId = actual.getRegionId(i);

            assertEquals(
                expectedId == 0,
                actualId == 0,
                "Unassigned state differs at Span " + i
            );

            if (expectedId == 0)
                continue;

            var mappedActual = expectedToActual.get(expectedId);

            if (mappedActual == null)
                expectedToActual.put(expectedId, actualId);
            else
                assertEquals(
                    mappedActual,
                    actualId,
                    "One Reference Region was split at Span " + i
                );

            var mappedExpected = actualToExpected.get(actualId);

            if (mappedExpected == null)
                actualToExpected.put(actualId, expectedId);
            else
                assertEquals(
                    mappedExpected,
                    expectedId,
                    "Multiple Reference Regions were merged at Span " + i
                );
        }

        assertEquals(
            expectedToActual.size(),
            actualToExpected.size(),
            "Region count differs"
        );
    }

    @Test
    void shouldMatchOnConnectedFlatSurface() {
        assertWatershedParity(createFlatField(7));
    }

    @Test
    void shouldMatchWhenMaximumDistanceIsZero() {
        var heightfield = createField(5, 1);

        heightfield.addSpan(0, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        heightfield.addSpan(1, 0, 0.0, 0.25, NavigationAreas.GROUND.get());

        heightfield.addSpan(3, 0, 0.0, 0.25, NavigationAreas.GROUND.get());
        heightfield.addSpan(4, 0, 0.0, 0.25, NavigationAreas.GROUND.get());

        var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);

        var distanceField = DistanceFieldBuilder.build(compact);

        assertEquals(0, distanceField.getMaxDistance());

        assertWatershedParity(compact);
    }

    @Test
    void shouldMatchForTwoBasinsConnectedByNarrowCorridor() {
        var heightfield = createField(17, 9);

        for (var z = 0; z < 9; z++) {
            for (var x = 0; x < 17; x++) {
                if (x <= 6 || x >= 10 || z == 4)
                    heightfield.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
            }
        }

        assertWatershedParity(
            CompactHeightfieldBuilder.build(heightfield, 4, 0)
        );
    }

    @Test
    void shouldMatchForThreeBasinsConnectedByCorridors() {
        var heightfield = createField(31, 9);

        for (var z = 0; z < 9; z++) {
            for (var x = 0; x < 31; x++) {
                if (x <= 6 || x >= 24 || (x >= 12 && x <= 18) || z == 4)
                    heightfield.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
            }
        }

        assertWatershedParity(
            CompactHeightfieldBuilder.build(heightfield, 4, 0)
        );
    }

    @Test
    void shouldMatchAcrossNullAreaBarrier() {
        var heightfield = createField(17, 9);

        for (var z = 0; z < 9; z++) {
            for (var x = 0; x < 17; x++) {
                if (x != 8)
                    heightfield.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
            }
        }

        assertWatershedParity(
            CompactHeightfieldBuilder.build(heightfield, 4, 0)
        );
    }

    @Test
    void shouldMatchForOverlappingWalkableLayers() {
        var heightfield = createField(9, 9);

        for (var z = 0; z < 9; z++) {
            for (var x = 0; x < 9; x++) {
                heightfield.addSpan(x, z, 0.0, 0.25, NavigationAreas.GROUND.get());
                heightfield.addSpan(x, z, 6.0, 6.25, NavigationAreas.GROUND.get());
            }
        }

        assertWatershedParity(
            CompactHeightfieldBuilder.build(heightfield, 4, 0)
        );
    }

    @Test
    void shouldMatchForDeterministicRandomFields() {
        for (var seed = 0; seed < 32; seed++) {
            var random = new Random(seed);

            var heightfield = createField(13, 11);

            for (var z = 0; z < 11; z++) {
                for (var x = 0; x < 13; x++) {
                    if (random.nextDouble() >= 0.25)
                        heightfield.addSpan(
                            x,
                            z,
                            0.0,
                            0.25,
                            NavigationAreas.GROUND.get()
                        );
                }
            }

            var compact = CompactHeightfieldBuilder.build(heightfield, 4, 0);

            try {
                assertWatershedParity(compact);
            }
            catch (AssertionError error) {
                throw new AssertionError(
                    "Watershed parity failed with random seed " + seed,
                    error
                );
            }
        }
    }

    @Test
    void shouldMatchForDeterministicRandomLayeredFields() {
        for (var seed = 0; seed < 64; seed++) {
            var random = new Random(seed);
            var heightfield = createField(13, 11);

            for (var z = 0; z < 11; z++) {
                for (var x = 0; x < 13; x++) {
                    if (random.nextDouble() < 0.8) {
                        var floor = random.nextInt(3) * 0.25;

                        heightfield.addSpan(
                            x,
                            z,
                            floor,
                            floor + 0.25,
                            NavigationAreas.GROUND.get()
                        );
                    }

                    if (random.nextDouble() < 0.7) {
                        var floor = 6.0 + random.nextInt(3) * 0.25;

                        heightfield.addSpan(
                            x,
                            z,
                            floor,
                            floor + 0.25,
                            NavigationAreas.GROUND.get()
                        );
                    }
                }
            }

            var compact = CompactHeightfieldBuilder.build(heightfield, 4, 2);

            try {
                assertWatershedParity(compact);
            }
            catch (AssertionError error) {
                throw new AssertionError(
                    "Layered Watershed parity failed with random seed " + seed,
                    error
                );
            }
        }
    }
}
