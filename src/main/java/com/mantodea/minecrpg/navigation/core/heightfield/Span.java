package com.mantodea.minecrpg.navigation.core.heightfield;

public final class Span {
    private final int sMin;

    private final int sMax;

    private NavigationArea area;

    public Span(int sMin, int sMax, NavigationArea area) {
        if (sMin < 0)
            throw new IllegalArgumentException("sMin must be non-negative");

        if (sMax <= sMin)
            throw new IllegalArgumentException("sMax must be greater than sMin");

        if (area == null)
            throw new IllegalArgumentException("Area cannot be null");

        this.sMin = sMin;
        this.sMax = sMax;
        this.area = area;
    }

    public int getSMin() {
        return sMin;
    }

    public int getSMax() {
        return sMax;
    }

    public NavigationArea getArea() {
        return area;
    }

    void setArea(NavigationArea area) {
        if (area == null)
            throw new IllegalArgumentException("Area cannot be null");

        this.area = area;
    }

    public int getHeight() {
        return sMax - sMin;
    }

    public boolean overlapsOrTouches(Span other) {
        return sMin <= other.sMax && other.sMin <= sMax;
    }
}
