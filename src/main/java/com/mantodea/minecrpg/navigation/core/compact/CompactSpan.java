package com.mantodea.minecrpg.navigation.core.compact;

import java.util.Arrays;

public final class CompactSpan {
    private final int y;

    private final int height;

    private final int[] connections = {-1, -1, -1, -1};

    public CompactSpan(int y, int height) {
        if (y < 0)
            throw new IllegalArgumentException("Y must be non-negative");

        if (height <= 0)
            throw new IllegalArgumentException("Height must be positive");

        this.y = y;
        this.height = height;
    }

    public int getY() {
        return y;
    }

    public int getHeight() {
        return height;
    }

    public int getConnection(CompactDirection direction) {
        return connections[direction.ordinal()];
    }

    void setConnection(CompactDirection direction, int spanIndex) {
        connections[direction.ordinal()] = spanIndex;
    }

    public boolean hasConnection(CompactDirection direction) {
        return getConnection(direction) >= 0;
    }

    @Override
    public String toString() {
        return "CompactSpan{" +
            "y=" + y +
            ", height=" + height +
            ", connections=" + Arrays.toString(connections) +
            '}';
    }
}
