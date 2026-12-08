package com.mantodea.minecrpg.navigation.core.heightfield;

public final class Span {
    private final int sMin;

    private final int sMax;

    public Span(int sMin, int sMax) {
        if (sMin < 0)
            throw new IllegalArgumentException("sMin must be non-negative");

        if (sMax <= sMin)
            throw new IllegalArgumentException("sMax must be greater than sMin");

        this.sMin = sMin;
        this.sMax = sMax;
    }

    public int getSMin() {
        return sMin;
    }

    public int getSMax() {
        return sMax;
    }

    public int getHeight() {
        return sMax - sMin;
    }

    public boolean overlapsOrTouches(Span other) {
        return sMin <= other.sMax && other.sMin <= sMax;
    }
}
