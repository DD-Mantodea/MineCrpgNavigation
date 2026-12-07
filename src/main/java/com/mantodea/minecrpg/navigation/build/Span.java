package com.mantodea.minecrpg.navigation.build;

/**
 * Heightfield 中的实心柱段。
 *
 * 迁移文档 3.1 / 10.1：Recast Span 数据结构的内部化，保留标准算法术语。
 * smin / smax 为体素坐标；area 为 0 时代表不可行走（墙体、太陡的斜面等）。
 */
public final class Span {
    private int min;
    private int max;
    private int area;

    public Span(int min, int max, int area) {
        this.min = min;
        this.max = max;
        this.area = area;
    }

    public int min() {
        return min;
    }

    public int max() {
        return max;
    }

    public int area() {
        return area;
    }

    public void setMin(int value) {
        min = value;
    }

    public void setMax(int value) {
        max = value;
    }

    public void setArea(int value) {
        area = value;
    }

    public boolean walkable() {
        return area != NavigationBuildConfig.NULL_AREA;
    }

    public int height() {
        return max - min;
    }

    @Override
    public String toString() {
        return "Span[" + min + ", " + max + ", area=" + area + "]";
    }
}
