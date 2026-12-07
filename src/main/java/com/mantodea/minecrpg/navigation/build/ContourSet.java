package com.mantodea.minecrpg.navigation.build;

import java.util.ArrayList;

import com.mantodea.minecrpg.navigation.geometry.NavigationBounds;

/**
 * 轮廓集合。
 *
 * 迁移文档 3.4：携带体素网格元数据与 Tile 标识，供 PolygonMeshBuilder 生成 NavigationTile。
 */
public final class ContourSet {
    private final ArrayList<Contour> contours = new ArrayList<>();
    private final float[] boundsMin;
    private final float[] boundsMax;
    private final float cellSize;
    private final float cellHeight;
    private final int width;
    private final int depth;

    private int tileX;
    private int tileZ;
    private int salt;
    private String agentProfileId = "default";
    private long geometryVersion;
    private NavigationBounds clipBounds;

    public ContourSet(
        float[] boundsMin,
        float[] boundsMax,
        float cellSize,
        float cellHeight,
        int width,
        int depth
    ) {
        if (boundsMin == null || boundsMax == null || boundsMin.length < 3 || boundsMax.length < 3)
            throw new IllegalArgumentException("Contour set bounds must contain three components");

        this.boundsMin = boundsMin.clone();
        this.boundsMax = boundsMax.clone();
        this.cellSize = cellSize;
        this.cellHeight = cellHeight;
        this.width = width;
        this.depth = depth;
    }

    public ArrayList<Contour> contours() {
        return contours;
    }

    public int contourCount() {
        return contours.size();
    }

    public void addContour(Contour contour) {
        if (contour == null)
            throw new IllegalArgumentException("Contour cannot be null");

        contours.add(contour);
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

    public int width() {
        return width;
    }

    public int depth() {
        return depth;
    }

    public int tileX() {
        return tileX;
    }

    public int tileZ() {
        return tileZ;
    }

    public int salt() {
        return salt;
    }

    public String agentProfileId() {
        return agentProfileId;
    }

    public long geometryVersion() {
        return geometryVersion;
    }

    /**
     * 由构建流水线补充 Tile 标识（迁移文档 3.5：Tile 需要世界范围、Tile 坐标、Agent Profile 与几何版本）。
     */
    public void setTileIdentity(int tileX, int tileZ, int salt, String agentProfileId, long geometryVersion) {
        if (agentProfileId == null || agentProfileId.isBlank())
            throw new IllegalArgumentException("Agent profile id cannot be blank");

        this.tileX = tileX;
        this.tileZ = tileZ;
        this.salt = salt;
        this.agentProfileId = agentProfileId;
        this.geometryVersion = geometryVersion;
    }

    /**
     * 设置核心 Tile 范围。
     *
     * 迁移文档 3.1 / 6.1：分块构建时高度场会向四周扩张一个 margin（保证边缘不被半径侵蚀切掉），
     * 多边形必须再裁剪回核心范围，使相邻 Tile 恰好衔接且不重叠。
     */
    public void setClipBounds(NavigationBounds clipBounds) {
        this.clipBounds = clipBounds;
    }

    public NavigationBounds clipBounds() {
        return clipBounds;
    }

    public float worldX(float cornerX) {
        return boundsMin[0] + cornerX * cellSize;
    }

    public float worldY(int voxelY) {
        return boundsMin[1] + voxelY * cellHeight;
    }

    public float worldZ(float cornerZ) {
        return boundsMin[2] + cornerZ * cellSize;
    }

    @Override
    public String toString() {
        return "ContourSet[contours=" + contours.size() + ", " + width + "x" + depth + "]";
    }
}
