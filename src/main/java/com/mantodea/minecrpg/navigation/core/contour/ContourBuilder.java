package com.mantodea.minecrpg.navigation.core.contour;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;
import com.mantodea.minecrpg.navigation.core.region.RegionSet;

public final class ContourBuilder {
    private ContourBuilder() {}

    public static ContourSet build(CompactHeightfield heightfield, RegionSet regionSet, double maxError, int maxEdgeLength, int buildFlags) {
        if (heightfield == null)
            throw new IllegalArgumentException("CompactHeightfield must be non-null");

        if (regionSet == null)
            throw new IllegalArgumentException("RegionSet must be non-null");

        if (regionSet.getSpanCount() != heightfield.getSpanCount())
            throw new IllegalArgumentException("Span count does not match");

        if (!Double.isFinite(maxError) || maxError < 0)
            throw new IllegalArgumentException("Max error must be non-negative and finite");

        var flags = BoundaryMarker.mark(heightfield, regionSet);

        var contours = new ArrayList<Contour>();

        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var cell = heightfield.getCell(x, z);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;

                    var regionId = regionSet.getRegionId(spanIndex);

                    if (regionId == 0)
                        continue;

                    var flag = flags[spanIndex];

                    if (flag == 0 || flag == 0xF) {
                        flags[spanIndex] = 0;

                        continue;
                    }

                    var rawVertices = ContourWalker.walk(x, z, spanIndex, heightfield, regionSet, flags);

                    var simplifiedVertices = ContourSimplifier.simplify(rawVertices, maxError, maxEdgeLength, buildFlags);

                    if (simplifiedVertices.size() < 3)
                        continue;

                    contours.add(new Contour(regionId, heightfield.getSpan(spanIndex).getArea(), simplifiedVertices, rawVertices));
                }
            }
        }

        ContourHoleMerger.merge(contours);

        return new ContourSet(contours, heightfield, maxError);
    }
}
