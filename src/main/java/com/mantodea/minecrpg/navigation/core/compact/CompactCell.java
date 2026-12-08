package com.mantodea.minecrpg.navigation.core.compact;

public final class CompactCell {
    private final int index;

    private final int count;

    public CompactCell(int index, int count) {
        if (index < 0 || count < 0) {
            throw new IllegalArgumentException("Index and count must be non-negative");
        }

        this.index = index;
        this.count = count;
    }

    public int getIndex() {
        return index;
    }

    public int getCount() {
        return count;
    }
}
