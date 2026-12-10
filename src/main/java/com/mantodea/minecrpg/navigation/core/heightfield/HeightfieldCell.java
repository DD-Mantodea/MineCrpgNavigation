package com.mantodea.minecrpg.navigation.core.heightfield;

import java.util.ArrayList;

public final class HeightfieldCell {
    private final int x;

    private final int z;

    private final ArrayList<Span> spans = new ArrayList<>();

    public HeightfieldCell(int x, int z) {
        this.x = x;
        this.z = z;
    }

    public int getX() {
        return x;
    }

    public int getZ() {
        return z;
    }

    public ArrayList<Span> getSpans() {
        return new ArrayList<>(spans);
    }

    void addSpan(int sMin, int sMax, NavigationArea area, int flagMergeThreshold) {
        if (flagMergeThreshold < 0)
            throw new IllegalArgumentException("FlagMergeThreshold must be non-negative");

        var mergedMin = sMin;

        var mergedMax = sMax;

        var mergedArea = area;

        var index = 0;

        while (index < spans.size()) {
            var current = spans.get(index);

            if (current.getSMax() < mergedMin) {
                index++;

                continue;
            }

            if (current.getSMin() > mergedMax)
                break;

            var previousTop = mergedMax;

            var currentTop = current.getSMax();

            mergedMin = Math.min(mergedMin, current.getSMin());
            
            mergedMax = Math.max(mergedMax, currentTop);
            
            if (Math.abs((long) mergedMax - currentTop) <= flagMergeThreshold) {
                if (previousTop == currentTop && (mergedArea == NavigationAreas.NULL.get() || current.getArea() == NavigationAreas.NULL.get()))
                    mergedArea = NavigationAreas.NULL.get();
                else if (mergedArea.getMergePriority() < current.getArea().getMergePriority())
                    mergedArea = current.getArea();
            }

            spans.remove(index);
        }

        spans.add(index, new Span(mergedMin, mergedMax, mergedArea));
    }
}
