package com.mantodea.minecrpg.navigation.core.heightfield;

import java.util.ArrayList;

public final class Heightfield {
    private final double originX;
    
    private final double originZ;

    private final int width;

    private final int depth;

    private final double minY;
    
    private final double maxY;

    private final double cellSize;

    private final double cellHeight;

    private final ArrayList<HeightfieldCell> cells = new ArrayList<>();

    public Heightfield(double originX, double originZ, int width, int depth, double minY, double maxY, double cellSize, double cellHeight) {
        if (!Double.isFinite(originX) || !Double.isFinite(originZ))
            throw new IllegalArgumentException("Invalid origin");

        if (width <= 0 || depth <= 0)
            throw new IllegalArgumentException("Invalid dimensions");

        if (!Double.isFinite(minY) || !Double.isFinite(maxY) || maxY <= minY)
            throw new IllegalArgumentException("Invalid vertical bounds");

        if (!Double.isFinite(cellSize) || cellSize <= 0)
            throw new IllegalArgumentException("Invalid cell size");

        if (!Double.isFinite(cellHeight) || cellHeight <= 0)
            throw new IllegalArgumentException("Invalid cell height");

        var cellCount = (long) width * depth;

        if (cellCount > Integer.MAX_VALUE)
            throw new IllegalArgumentException("Heightfield is too large");

        var heightCount = Math.ceil((maxY - minY) / cellHeight);

        if (heightCount > Integer.MAX_VALUE)
            throw new IllegalArgumentException("Heightfield vertical range is too large");

        this.originX = originX;
        this.originZ = originZ;
        this.width = width;
        this.depth = depth;
        this.minY = minY;
        this.maxY = maxY;
        this.cellSize = cellSize;
        this.cellHeight = cellHeight;

        for (var z = 0; z < depth; z++)
            for (var x = 0; x < width; x++)
                cells.add(new HeightfieldCell(x, z));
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

    public double getCellSize() {
        return cellSize;
    }

    public double getCellHeight() {
        return cellHeight;
    }

    public HeightfieldCell getCell(int x, int z) {
        if (x < 0 || x >= width || z < 0 || z >= depth)
            throw new IndexOutOfBoundsException("Cell outside Heightfield");

        return cells.get(z * width + x);
    }

    public HeightfieldCell getCellAt(double worldX, double worldZ) {
        if (!Double.isFinite(worldX) || !Double.isFinite(worldZ))
            return null;

        var x = (int) Math.floor((worldX - originX) / cellSize);
        var z = (int) Math.floor((worldZ - originZ) / cellSize);
        
        if (x < 0 || x >= width || z < 0 || z >= depth)
            return null;

        return getCell(x, z);
    }

    public void addSpan(int x, int z, double worldMinY, double worldMaxY, NavigationArea area, int flagMergeThreshold) {
        if (!Double.isFinite(worldMinY) || !Double.isFinite(worldMaxY))
            throw new IllegalArgumentException("Invalid span bounds");

        if (worldMaxY <= worldMinY)
            throw new IllegalArgumentException("Invalid span height");

        if (x < 0 || x >= width || z < 0 || z >= depth)
            throw new IndexOutOfBoundsException("Span outside Heightfield");

        if (area == null)
            throw new IllegalArgumentException("Area cannot be null");

        if (flagMergeThreshold < 0)
            throw new IllegalArgumentException("FlagMergeThreshold must be non-negative");

        var clippedMin = Math.max(worldMinY, minY);
        var clippedMax = Math.min(worldMaxY, maxY);

        if (clippedMax <= clippedMin)
            return;

        var sMin = (int) Math.floor((clippedMin - minY) / cellHeight);
        var sMax = (int) Math.ceil((clippedMax - minY) / cellHeight);

        var maxHeight = (int) Math.ceil((maxY - minY) / cellHeight);

        sMin = Math.max(sMin, 0);
        sMax = Math.min(sMax, maxHeight);

        if (sMax > sMin)
            getCell(x, z).addSpan(sMin, sMax, area, flagMergeThreshold);
    }

    public void addSpan(int x, int z, double worldMinY, double worldMaxY, NavigationArea area) {
        addSpan(x, z, worldMinY, worldMaxY, area, 0);
    }

    public void addSpan(int x, int z, double worldMinY, double worldMaxY) {
        addSpan(x, z, worldMinY, worldMaxY, NavigationAreas.NULL.get());
    }

    public double getWorldY(int heightIndex) {
        return minY + heightIndex * cellHeight;
    }
}
