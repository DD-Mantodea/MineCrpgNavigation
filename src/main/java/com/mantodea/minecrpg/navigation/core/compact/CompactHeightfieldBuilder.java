package com.mantodea.minecrpg.navigation.core.compact;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;
import com.mantodea.minecrpg.navigation.core.heightfield.NavigationAreas;

public final class CompactHeightfieldBuilder {
    private static final int SPAN_MAX_HEIGHT = (1 << 20) - 1;

    private CompactHeightfieldBuilder() {}

    public static CompactHeightfield build(Heightfield heightfield, int walkableHeight, int walkableClimb) {
        if (heightfield == null)
            throw new IllegalArgumentException("Heightfield cannot be null");
        
        if (walkableHeight <= 0)
            throw new IllegalArgumentException("Walkable height must be positive");

        if (walkableClimb < 0)
            throw new IllegalArgumentException("Walkable climb must be non-negative");

        var cells = new ArrayList<CompactCell>();

        var spans = new ArrayList<CompactSpan>();

        buildFreeSpaces(heightfield, walkableHeight, cells, spans);

        buildConnections(heightfield.getWidth(), heightfield.getDepth(), walkableHeight, walkableClimb, cells, spans);

        return new CompactHeightfield(
            heightfield.getOriginX(), 
            heightfield.getOriginZ(), 
            heightfield.getMinY(),
            heightfield.getMaxY(),
            walkableHeight,
            walkableClimb,
            heightfield.getWidth(), 
            heightfield.getDepth(), 
            heightfield.getCellSize(),
            heightfield.getCellHeight(),
            cells,
            spans
        );
    }

    private static void buildFreeSpaces(Heightfield heightfield, int walkableHeight, ArrayList<CompactCell> cells, ArrayList<CompactSpan> spans) {
        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var cellStart = spans.size();

                var cell = heightfield.getCell(x, z);

                var solidSpans = cell.getSpans();

                for (var i = 0; i < solidSpans.size(); i++) {
                    var solid = solidSpans.get(i);

                    var freeMin = solid.getSMax();

                    var freeMax = i + 1 < solidSpans.size() 
                        ? solidSpans.get(i + 1).getSMin()
                        : SPAN_MAX_HEIGHT;

                    var freeHeight = freeMax - freeMin;

                    if (solid.getArea() == NavigationAreas.NULL.get())
                        continue;

                    if (freeHeight < walkableHeight)
                        continue;

                    spans.add(new CompactSpan(freeMin, freeHeight, solid.getArea()));
                }

                cells.add(
                    new CompactCell(cellStart, spans.size() - cellStart)
                );
            }
        }
    } 

    private static void buildConnections(int width, int depth, int walkableHeight, int walkableClimb, ArrayList<CompactCell> cells, ArrayList<CompactSpan> spans) {
        for (var z = 0; z < depth; z++) {
            for (var x = 0; x < width; x++) {
                var cell = cells.get(z * width + x);

                for (var i = 0; i < cell.getCount(); i++) {
                    var spanIndex = cell.getIndex() + i;

                    var span = spans.get(spanIndex);

                    for (var dir : CompactDirection.values()) {
                        var neighborX = x + dir.getOffsetX();
                        var neighborZ = z + dir.getOffsetZ();

                        if (neighborX < 0 || neighborX >= width || neighborZ < 0 || neighborZ >= depth)
                            continue;

                        var neighbor = cells.get(neighborZ * width + neighborX);

                        var neighborIndex = findFirstValidNeighbor(span, neighbor, spans, walkableHeight, walkableClimb);

                        if (neighborIndex >= 0)
                            span.setConnection(dir, neighborIndex);
                    }
                }
            }
        }
    }

    private static int findFirstValidNeighbor(CompactSpan source, CompactCell targetCell, ArrayList<CompactSpan> spans, int walkableHeight, int walkableClimb) {
        var sourceBot = source.getY();

        var sourceTop = sourceBot + source.getHeight();

        for (var i = 0; i < targetCell.getCount(); i++) {
            var targetIndex = targetCell.getIndex() + i;

            var target = spans.get(targetIndex);

            var floorDiff = Math.abs(source.getY() - target.getY());

            if (floorDiff > walkableClimb)
                continue;

            var targetBot = target.getY();

            var targetTop = targetBot + target.getHeight();

            var overlap = Math.min(sourceTop, targetTop) - Math.max(sourceBot, targetBot);

            if (overlap < walkableHeight)
                continue;

            return targetIndex;
        }

        return -1;
    }
}
