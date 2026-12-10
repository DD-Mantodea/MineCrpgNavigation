package com.mantodea.minecrpg.navigation.core.contour;

import com.mantodea.minecrpg.navigation.core.compact.CompactDirection;
import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.region.RegionSet;

public final class BoundaryMarker {
    private static final int DIRECTION_MASK = 0xF;

    private BoundaryMarker() {}

    public static int[] mark(CompactHeightfield heightfield, RegionSet regionSet) {
        if (heightfield == null)
            throw new IllegalArgumentException("CompactHeightfield must be non-null");

        if (regionSet == null)
            throw new IllegalArgumentException("RegionSet must be non-null");

        if (heightfield.getSpanCount() != regionSet.getSpanCount())
            throw new IllegalArgumentException("Span count does not match");

        var flags = new int[heightfield.getSpanCount()];

        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var cell = heightfield.getCell(x, z);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;

                    var regionId = regionSet.getRegionId(spanIndex);

                    if (regionId == 0)
                        continue;

                    var span = heightfield.getSpan(spanIndex);

                    var connected = 0;

                    for (var dir : CompactDirection.values()) {
                        var neighborIndex = span.getConnection(dir);

                        if (neighborIndex < 0)
                            continue;

                        if (regionSet.getRegionId(neighborIndex) == regionId)
                            connected |= 1 << toRecastDirection(dir);
                    }

                    flags[spanIndex] = connected ^ DIRECTION_MASK;
                }
            }
        }

        return flags;
    }

    private static int toRecastDirection(CompactDirection direction) {
        return switch (direction) {
            case WEST -> 0;
            case SOUTH -> 1;
            case EAST -> 2;
            case NORTH -> 3;
        };
    }
}
