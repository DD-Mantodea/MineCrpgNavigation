package com.mantodea.minecrpg.navigation.build;

/**
 * 紧凑高度场单元格：记录该列在 Span 数组中的起始位置与数量。
 *
 * 迁移文档 3.2：Recast CompactCell 的内部化。
 */
public final class CompactCell {
    private int index;
    private int count;

    public CompactCell(int index, int count) {
        this.index = index;
        this.count = count;
    }

    public int index() {
        return index;
    }

    public int count() {
        return count;
    }

    public void setIndex(int value) {
        index = value;
    }

    public void setCount(int value) {
        count = value;
    }
}
