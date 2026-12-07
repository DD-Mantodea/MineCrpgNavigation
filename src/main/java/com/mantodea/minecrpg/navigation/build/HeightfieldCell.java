package com.mantodea.minecrpg.navigation.build;

import java.util.ArrayList;

/**
 * Heightfield 单元格：一个 (x, z) 列上的多层 Span 集合（迁移文档 3.1 多层 Span 表示）。
 */
public final class HeightfieldCell {
    private final ArrayList<Span> spans = new ArrayList<>(1);

    public ArrayList<Span> spans() {
        return spans;
    }

    public int spanCount() {
        return spans.size();
    }

    public Span span(int index) {
        return spans.get(index);
    }
}
