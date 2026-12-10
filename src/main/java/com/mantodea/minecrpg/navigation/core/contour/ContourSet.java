package com.mantodea.minecrpg.navigation.core.contour;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.core.compact.CompactHeightfield;

public final class ContourSet {
    private final ArrayList<Contour> contours;

    private final double originX;

    private final double originZ;

    private final double minY;

    private final double maxY;

    private final int width;

    private final int depth;

    private final double cellSize;

    private final double cellHeight;

    private final double maxError;

    public ContourSet(ArrayList<Contour> contours, CompactHeightfield heightfield, double maxError) {
        if (contours == null)
            throw new IllegalArgumentException("Contours must be non-null");

        if (heightfield == null)
            throw new IllegalArgumentException("CompactHeightfield must be non-null");

        if (!Double.isFinite(maxError) || maxError < 0)
            throw new IllegalArgumentException("Max error must be non-negative and finite");

        var contourCopy = new ArrayList<>(contours);

        for (var contour : contourCopy) 
            if (contour == null)
                throw new IllegalArgumentException("Contour must be non-null");

        this.contours = contourCopy;
        this.originX = heightfield.getOriginX();
        this.originZ = heightfield.getOriginZ();
        this.minY = heightfield.getMinY();
        this.maxY = heightfield.getMaxY();
        this.width = heightfield.getWidth();
        this.depth = heightfield.getDepth();
        this.cellSize = heightfield.getCellSize();
        this.cellHeight = heightfield.getCellHeight();
        this.maxError = maxError;
    }

    public ArrayList<Contour> getContours() {
        return new ArrayList<>(contours);
    }

    public Contour getContour(int index) {
        if (index < 0 || index >= contours.size())
            throw new IndexOutOfBoundsException("Index out of bounds: " + index);

        return contours.get(index);
    }

    public int getContourCount() {
        return contours.size();
    }

    public boolean isEmpty() {
        return contours.isEmpty();
    }

    public double getOriginX() {
        return originX;
    }

    public double getOriginZ() {
        return originZ;
    }

    public double getMinY() {
        return minY;
    }

    public double getMaxY() {
        return maxY;
    }

    public int getWidth() {
        return width;
    }

    public int getDepth() {
        return depth;
    }

    public double getCellSize() {
        return cellSize;
    }

    public double getCellHeight() {
        return cellHeight;
    }

    public double getMaxError() {
        return maxError;
    }
}
