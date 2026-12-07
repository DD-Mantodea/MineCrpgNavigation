package com.mantodea.minecrpg.navigation.build;

import java.util.ArrayList;

/**
 * 区域轮廓。
 *
 * 迁移文档 3.4：Contour 是多边形构建之前的中间数据，保留区域标识与边界连接信息。
 */
public final class Contour {
    private final int regionId;
    private final int areaType;
    private final ArrayList<ContourVertex> vertices;

    public Contour(int regionId, int areaType) {
        if (regionId <= 0)
            throw new IllegalArgumentException("Contour region id must be positive");

        this.regionId = regionId;
        this.areaType = areaType;
        this.vertices = new ArrayList<>();
    }

    public int regionId() {
        return regionId;
    }

    public int areaType() {
        return areaType;
    }

    public ArrayList<ContourVertex> vertices() {
        return vertices;
    }

    public int vertexCount() {
        return vertices.size();
    }

    public void addVertex(ContourVertex vertex) {
        if (vertex == null)
            throw new IllegalArgumentException("Contour vertex cannot be null");

        vertices.add(vertex);
    }

    @Override
    public String toString() {
        return "Contour[region=" + regionId + ", vertices=" + vertices.size() + "]";
    }
}
