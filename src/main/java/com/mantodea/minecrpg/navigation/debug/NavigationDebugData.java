package com.mantodea.minecrpg.navigation.debug;

import java.util.ArrayList;

/**
 * 调试绘制数据。
 *
 * 迁移文档 2.1 / 6.5：调试渲染与 Minecraft 客户端渲染解耦，
 * 这里只产出线段与点，由现有 PathPreviewRenderer / 客户端渲染系统消费。
 */
public final class NavigationDebugData {
    private final ArrayList<float[]> lineSegments = new ArrayList<>();

    private final ArrayList<float[]> points = new ArrayList<>();

    public void addLine(float startX, float startY, float startZ, float endX, float endY, float endZ) {
        lineSegments.add(new float[] {startX, startY, startZ, endX, endY, endZ});
    }

    public void addPoint(float x, float y, float z) {
        points.add(new float[] {x, y, z});
    }

    public ArrayList<float[]> lineSegments() {
        return lineSegments;
    }

    public ArrayList<float[]> points() {
        return points;
    }

    public int lineCount() {
        return lineSegments.size();
    }

    public int pointCount() {
        return points.size();
    }
}
