package com.mantodea.minecrpg.navigation.build;

import java.util.ArrayList;

/**
 * 紧凑高度场。
 *
 * 迁移文档 3.2 / 10.1：Recast CompactHeightfield 的内部化。
 * 只保存可行走 Span，附带区域标识与距离场数据。
 */
public final class CompactHeightfield {
    private final int width;
    private final int depth;
    private final float[] boundsMin;
    private final float[] boundsMax;
    private final float cellSize;
    private final float cellHeight;
    private final int walkableHeight;
    private final int walkableRadius;
    private final int walkableClimb;
    private final int walkableDrop;
    private final ArrayList<CompactCell> cells;
    private final ArrayList<CompactSpan> spans;
    private int[] distances;
    private int maxDistance;

    public CompactHeightfield(
        int width,
        int depth,
        float[] boundsMin,
        float[] boundsMax,
        float cellSize,
        float cellHeight,
        int walkableHeight,
        int walkableRadius,
        int walkableClimb,
        int walkableDrop
    ) {
        if (width <= 0 || depth <= 0)
            throw new IllegalArgumentException("Compact heightfield dimensions must be positive");

        if (boundsMin == null || boundsMax == null || boundsMin.length < 3 || boundsMax.length < 3)
            throw new IllegalArgumentException("Compact heightfield bounds must contain three components");

        if (!Float.isFinite(cellSize) || cellSize <= 0.0f || !Float.isFinite(cellHeight) || cellHeight <= 0.0f)
            throw new IllegalArgumentException("Compact heightfield cell extents must be finite and positive");

        this.width = width;
        this.depth = depth;
        this.boundsMin = boundsMin.clone();
        this.boundsMax = boundsMax.clone();
        this.cellSize = cellSize;
        this.cellHeight = cellHeight;
        this.walkableHeight = walkableHeight;
        this.walkableRadius = walkableRadius;
        this.walkableClimb = walkableClimb;
        this.walkableDrop = walkableDrop;
        this.cells = new ArrayList<>(width * depth);
        this.spans = new ArrayList<>();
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

    public int walkableHeight() {
        return walkableHeight;
    }

    public int walkableRadius() {
        return walkableRadius;
    }

    public int walkableClimb() {
        return walkableClimb;
    }

    /**
     * 允许的最大下降高度（体素单位），整改 N-04。
     */
    public int walkableDrop() {
        return walkableDrop;
    }

    public int spanCount() {
        return spans.size();
    }

    public boolean inBounds(int x, int z) {
        return x >= 0 && z >= 0 && x < width && z < depth;
    }

    public CompactCell cell(int x, int z) {
        if (!inBounds(x, z))
            throw new IllegalArgumentException("Compact heightfield cell is out of bounds");

        return cells.get(x + z * width);
    }

    public int columnStart(int x, int z) {
        return inBounds(x, z) ? cell(x, z).index() : -1;
    }

    public int columnCount(int x, int z) {
        return inBounds(x, z) ? cell(x, z).count() : 0;
    }

    public int spanIndex(int x, int z, int index) {
        var start = columnStart(x, z);

        if (start < 0 || index < 0 || index >= columnCount(x, z))
            return -1;

        return start + index;
    }

    public CompactSpan span(int index) {
        if (index < 0 || index >= spans.size())
            throw new IllegalArgumentException("Compact span index is out of range");

        return spans.get(index);
    }

    public ArrayList<CompactSpan> spans() {
        return spans;
    }

    public ArrayList<CompactCell> cells() {
        return cells;
    }

    public int addSpan(CompactSpan span) {
        spans.add(span);

        return spans.size() - 1;
    }

    public void addCell(CompactCell cell) {
        cells.add(cell);
    }

    public int[] distances() {
        return distances;
    }

    public void allocateDistances() {
        distances = new int[spans.size()];
    }

    public int distance(int spanIndex) {
        if (distances == null)
            throw new IllegalStateException("Distance field has not been built yet");

        return distances[spanIndex];
    }

    public void setDistance(int spanIndex, int value) {
        distances[spanIndex] = value;
    }

    public int maxDistance() {
        return maxDistance;
    }

    public void setMaxDistance(int value) {
        maxDistance = value;
    }

    public boolean hasDistances() {
        return distances != null;
    }

    /**
     * 体素坐标转换为世界坐标。
     */
    public float worldX(int cellX) {
        return boundsMin[0] + cellX * cellSize;
    }

    public float worldY(int voxelY) {
        return boundsMin[1] + voxelY * cellHeight;
    }

    public float worldZ(int cellZ) {
        return boundsMin[2] + cellZ * cellSize;
    }

    @Override
    public String toString() {
        return "CompactHeightfield[" + width + "x" + depth + ", spans=" + spans.size() + "]";
    }
}
