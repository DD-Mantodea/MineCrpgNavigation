package com.mantodea.minecrpg.navigation.core.compact;

import java.util.ArrayList;

public final class CompactHeightfield {
    private final double originX;

    private final double originZ;

    private final double minY;

    private final double maxY;

    private final int walkableHeight;

    private final int walkableClimb;

    private final int width;

    private final int depth;

    private final double cellSize;

    private final double cellHeight;

    private final ArrayList<CompactCell> cells;

    private final ArrayList<CompactSpan> spans;

    CompactHeightfield(double originX, double originZ, double minY, double maxY, int walkableHeight, int walkableClimb, int width, int depth, double cellSize, double cellHeight, ArrayList<CompactCell> cells, ArrayList<CompactSpan> spans) {
        this.originX = originX;
        this.originZ = originZ;
        this.minY = minY;
        this.maxY = maxY;
        this.walkableHeight = walkableHeight;
        this.walkableClimb = walkableClimb;
        this.width = width;
        this.depth = depth;
        this.cellSize = cellSize;
        this.cellHeight = cellHeight;
        this.cells = new ArrayList<>(cells);
        this.spans = new ArrayList<>(spans);
    }

    public CompactCell getCell(int x, int z) {
        if (x < 0 || z < 0 || x >= width || z >= depth) 
            return null;

        return cells.get(z * width + x);
    }

    public CompactSpan getSpan(int index) {
        return spans.get(index);
    }

    public ArrayList<CompactSpan> getSpans() {
        return new ArrayList<>(spans);
    }

    public ArrayList<CompactSpan> getSpans(int x, int z) {
        var cell = getCell(x, z);

        var result = new ArrayList<CompactSpan>();

        if (cell == null)
            return result;

        for (var i = 0; i < cell.getCount(); i++) 
            result.add(spans.get(cell.getIndex() + i));

        return result;
    }

    public int getSpanCount() {
        return spans.size();
    }

    public double getOriginX() {
        return originX;
    }

    public double getOriginZ() {
        return originZ;
    }

    public int getWidth() {
        return width;
    } 

    public int getDepth() {
        return depth;
    }

    public double getMinY() {
        return minY;
    }

    public double getMaxY() {
        return maxY;
    }

    public int getWalkableHeight() {
        return walkableHeight;
    }

    public int getWalkableClimb() {
        return walkableClimb;
    }

    public double getCellSize() {
        return cellSize;
    }

    public double getCellHeight() {
        return cellHeight;
    }

    public double getWorldY(int heightIndex) {
        return minY + heightIndex * cellHeight;
    }
}
