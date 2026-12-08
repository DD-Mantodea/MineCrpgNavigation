package com.mantodea.minecrpg.navigation.core.compact;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.heightfield.Heightfield;

public final class CompactHeightfieldBuilder {
    private CompactHeightfieldBuilder() {}

    public static CompactHeightfield build(Heightfield heightfield, double walkableHeight, double walkableClimb) {
        if (heightfield == null)
            throw new IllegalArgumentException("Heightfield cannot be null");
        
        if (!Double.isFinite(walkableHeight) || walkableHeight <= 0)
            throw new IllegalArgumentException("Walkable height must be finite and positive");

        if (!Double.isFinite(walkableClimb) || walkableClimb < 0)
            throw new IllegalArgumentException("Walkable climb must be finite and non-negative");

        var minHeight = (int) Math.ceil(walkableHeight / heightfield.getCellHeight());

        var maxClimb = (int) Math.floor(walkableClimb / heightfield.getCellHeight());

        var maxHeight = (int) Math.ceil((heightfield.getMaxY() - heightfield.getMinY()) / heightfield.getCellHeight());

        var cells = new ArrayList<CompactCell>();

        var spans = new ArrayList<CompactSpan>();

        buildFreeSpaces(heightfield, maxHeight, minHeight, cells, spans);

        buildConnections(heightfield.getWidth(), heightfield.getDepth(), minHeight, maxClimb, cells, spans);

        return new CompactHeightfield(
            heightfield.getOriginX(), 
            heightfield.getOriginZ(), 
            heightfield.getMinY(),
            heightfield.getWidth(), 
            heightfield.getDepth(), 
            heightfield.getCellSize(),
            heightfield.getCellHeight(),
            cells,
            spans
        );
    }

    private static void buildFreeSpaces(Heightfield heightfield, int maxHeight, int minHeight, ArrayList<CompactCell> cells, ArrayList<CompactSpan> spans) {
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
                        : maxHeight;

                    var freeHeight = freeMax - freeMin;

                    if (freeHeight < minHeight)
                        continue;

                    spans.add(new CompactSpan(freeMin, freeHeight));
                }

                cells.add(
                    new CompactCell(cellStart, spans.size() - cellStart)
                );
            }
        }
    } 

    private static void buildConnections(int width, int depth, int minHeight, int maxClimb, ArrayList<CompactCell> cells, ArrayList<CompactSpan> spans) {
        for (var z = 0; z < depth; z++) {
            for (var x = 0; x < width; x++) {
                if (x + 1 < width)
                    connectCells(cells, spans, x, z, x + 1, z, width, CompactDirection.EAST, minHeight, maxClimb);

                if (z + 1 < depth)
                    connectCells(cells, spans, x, z, x, z + 1, width, CompactDirection.SOUTH, minHeight, maxClimb);
            }
        }
    }

    private static void connectCells(ArrayList<CompactCell> cells, ArrayList<CompactSpan> spans, int ax, int az, int bx, int bz, int width, CompactDirection direction, int minHeight, int maxClimb) {
        var cellA = cells.get(az * width + ax);

        var cellB = cells.get(bz * width + bx);
    
        if (cellA.getCount() == 0 || cellB.getCount() == 0)
            return;
        
        var opposite = direction.getOpposite();

        for (var i = 0; i < cellA.getCount(); i++) {
            var index = cellA.getIndex() + i;

            var spanA = spans.get(index);

            var bestB = findBestMatch(spanA, cellB, spans, minHeight, maxClimb);
        
            if (bestB < 0)
                continue;

            var spanB = spans.get(bestB);

            var bestA = findBestMatch(spanB, cellA, spans, minHeight, maxClimb);

            if (bestA != index)
                continue;

            spanA.setConnection(direction, bestB);

            spanB.setConnection(opposite, index);
        }
    }

    private static int findBestMatch(CompactSpan source, CompactCell targetCell, ArrayList<CompactSpan> spans, int minHeight, int maxClimb) {
        var bestIndex = -1;
        
        var bestOverlap = -1;
        
        var bestFloorDiff = Integer.MAX_VALUE;

        var sourceMin = source.getY();

        var sourceMax = sourceMin + source.getHeight();

        for (var i = 0; i < targetCell.getCount(); i++) {
            var index = targetCell.getIndex() + i;

            var target = spans.get(index);

            var floorDiff = Math.abs(source.getY() - target.getY());

            if (floorDiff > maxClimb)
                continue;

            var targetMin = target.getY();

            var targetMax = targetMin + target.getHeight();

            var overlap = Math.min(sourceMax, targetMax) - Math.max(sourceMin, targetMin);
        
            if (overlap < minHeight) 
                continue;

            if (overlap > bestOverlap || (overlap == bestOverlap && floorDiff < bestFloorDiff)) {
                bestIndex = index;

                bestOverlap = overlap;

                bestFloorDiff = floorDiff;
            }
        }

        return bestIndex;
    }
}
