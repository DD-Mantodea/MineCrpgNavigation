package com.mantodea.minecrpg.navigation.build;

/**
 * 紧凑高度场 Span。
 *
 * 迁移文档 3.2：y 为可行走表面体素高度，height 为头顶净空体素高度，
 * connections 记录四个方向的相邻 Span 索引，region 记录区域划分结果。
 */
public final class CompactSpan {
    /** 方向顺序：+X、+Z、-X、-Z。 */
    public static final int DIRECTION_COUNT = 4;

    private int y;
    private int height;
    private int area;
    private int region;
    private final int[] connections = {-1, -1, -1, -1};

    public CompactSpan(int y, int height, int area) {
        this.y = y;
        this.height = height;
        this.area = area;
    }

    public int y() {
        return y;
    }

    public int height() {
        return height;
    }

    public int area() {
        return area;
    }

    public int region() {
        return region;
    }

    public void setY(int value) {
        y = value;
    }

    public void setHeight(int value) {
        height = value;
    }

    public void setArea(int value) {
        area = value;
    }

    public void setRegion(int value) {
        region = value;
    }

    public int connection(int direction) {
        return connections[direction];
    }

    public void setConnection(int direction, int value) {
        connections[direction] = value;
    }

    public int[] connections() {
        return connections;
    }

    public void clearConnections() {
        for (var direction = 0; direction < DIRECTION_COUNT; direction++)
            connections[direction] = -1;
    }

    public boolean walkable() {
        return area != NavigationBuildConfig.NULL_AREA;
    }

    @Override
    public String toString() {
        return "CompactSpan[y=" + y + ", h=" + height + ", area=" + area + ", region=" + region + "]";
    }
}
