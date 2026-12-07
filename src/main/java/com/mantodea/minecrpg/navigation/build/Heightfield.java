package com.mantodea.minecrpg.navigation.build;

import java.util.ArrayList;

/**
 * 体素高度场。
 *
 * 迁移文档 3.1 / 10.1：Recast Heightfield 的内部化。
 * 只保存纯几何体素数据，不持有任何世界对象。
 */
public final class Heightfield {
    private final int width;
    private final int depth;
    private final float[] boundsMin;
    private final float[] boundsMax;
    private final float cellSize;
    private final float cellHeight;
    private final ArrayList<HeightfieldCell> cells;

    public Heightfield(int width, int depth, float[] boundsMin, float[] boundsMax, float cellSize, float cellHeight) {
        if (width <= 0 || depth <= 0)
            throw new IllegalArgumentException("Heightfield dimensions must be positive");

        if (boundsMin == null || boundsMax == null || boundsMin.length < 3 || boundsMax.length < 3)
            throw new IllegalArgumentException("Heightfield bounds must contain three components");

        if (!Float.isFinite(cellSize) || cellSize <= 0.0f)
            throw new IllegalArgumentException("Heightfield cell size must be finite and positive");

        if (!Float.isFinite(cellHeight) || cellHeight <= 0.0f)
            throw new IllegalArgumentException("Heightfield cell height must be finite and positive");

        this.width = width;
        this.depth = depth;
        this.boundsMin = boundsMin.clone();
        this.boundsMax = boundsMax.clone();
        this.cellSize = cellSize;
        this.cellHeight = cellHeight;

        cells = new ArrayList<>(width * depth);

        for (var index = 0; index < width * depth; index++)
            cells.add(new HeightfieldCell());
    }

    public int width() {
        return width;
    }

    public int depth() {
        return depth;
    }

    public float[] boundsMin() {
        return boundsMin.clone();
    }

    public float[] boundsMax() {
        return boundsMax.clone();
    }

    public float cellSize() {
        return cellSize;
    }

    public float cellHeight() {
        return cellHeight;
    }

    public boolean inBounds(int x, int z) {
        return x >= 0 && z >= 0 && x < width && z < depth;
    }

    public HeightfieldCell cell(int x, int z) {
        if (!inBounds(x, z))
            throw new IllegalArgumentException("Heightfield cell is out of bounds");

        return cells.get(x + z * width);
    }

    public int columnSpanCount(int x, int z) {
        return inBounds(x, z) ? cell(x, z).spanCount() : 0;
    }

    public Span span(int x, int z, int index) {
        return cell(x, z).span(index);
    }

    public int spanCount() {
        var total = 0;

        for (var cell : cells)
            total += cell.spanCount();

        return total;
    }

    /**
     * 写入一个实心柱段并保持列内有序、合并重叠区间。
     *
     * 迁移文档 3.1：多层 Span 表示允许同一列存在地板、墙体与天花板等多个区间。
     */
    public void addSpan(int x, int z, int min, int max, int area) {
        if (!inBounds(x, z))
            throw new IllegalArgumentException("Heightfield span is out of bounds");

        if (max < min)
            max = min;

        var spans = cell(x, z).spans();
        var insert = 0;

        while (insert < spans.size() && spans.get(insert).min() <= min)
            insert++;

        spans.add(insert, new Span(min, max, area));

        mergeSpans(spans);
    }

    private void mergeSpans(ArrayList<Span> spans) {
        if (spans.size() < 2)
            return;

        for (var index = 1; index < spans.size(); ) {
            var previous = spans.get(index - 1);
            var current = spans.get(index);

            // 相邻或重叠区间合并。区域类型取“最高表面”的类型：
            // 台阶顶面与侧面在同一列合并后仍保持可行走，而墙脚下的地板会被墙体覆盖为不可行走。
            if (current.min() <= previous.max() + 1) {
                var currentIsHigher = current.max() > previous.max();
                var sameHeight = current.max() == previous.max();

                previous.setMax(Math.max(previous.max(), current.max()));

                if (currentIsHigher)
                    previous.setArea(current.area());
                else if (sameHeight
                    && previous.area() == NavigationBuildConfig.NULL_AREA
                    && current.area() != NavigationBuildConfig.NULL_AREA
                )
                    previous.setArea(current.area());

                spans.remove(index);

                continue;
            }

            index++;
        }
    }

    @Override
    public String toString() {
        return "Heightfield[" + width + "x" + depth + ", spans=" + spanCount() + "]";
    }
}
