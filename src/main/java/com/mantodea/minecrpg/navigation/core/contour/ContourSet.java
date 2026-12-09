package com.mantodea.minecrpg.navigation.core.contour;

import java.util.ArrayList;

public final class ContourSet {
    private final ArrayList<Contour> contours;

    public ContourSet(ArrayList<Contour> contours) {
        if (contours == null)
            throw new IllegalArgumentException("Contours must be non-null");

        var contourCopy = new ArrayList<>(contours);

        for (var contour : contourCopy) 
            if (contour == null)
                throw new IllegalArgumentException("Contour must be non-null");

        this.contours = contourCopy;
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
}
