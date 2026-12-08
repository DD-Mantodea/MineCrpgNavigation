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

    void addSpan(int sMin, int sMax, NavigationArea area) {
        var incoming = new Span(sMin, sMax, area);

        var mergedMin = incoming.getSMin();
        var mergedMax = incoming.getSMax();
        var mergedArea = incoming.getArea();

        var index = 0;

        while (index < spans.size()) {
            var current = spans.get(index);

            if (current.getSMax() < mergedMin) {
                index++;

                continue;
            }

            if (current.getSMin() > mergedMax)
                break;

            if (current.getSMax() > mergedMax) 
                mergedArea = current.getArea();
            else if (current.getSMax() == mergedMax)
                if (!current.getArea().isWalkable())
                    mergedArea = NavigationArea.NULL;

            mergedMin = Math.min(mergedMin, current.getSMin());
            mergedMax = Math.max(mergedMax, current.getSMax());

            spans.remove(index);
        }

        spans.add(index, new Span(mergedMin, mergedMax, mergedArea));
    }
}
