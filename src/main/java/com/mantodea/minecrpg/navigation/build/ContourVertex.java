package com.mantodea.minecrpg.navigation.build;

/**
 * 轮廓顶点。
 *
 * 迁移文档 3.4：保存单元格角坐标、体素高度与边界标记，
 * 以便后续生成正确的多边形邻接关系。
 */
public final class ContourVertex {
    /** 该顶点位于区域交界处，简化时不得删除。 */
    public static final int FLAG_PORTAL = 1;

    private final float x;
    private final float z;
    private final int y;
    private final int flags;

    public ContourVertex(float x, float z, int y, int flags) {
        if (!Float.isFinite(x) || !Float.isFinite(z))
            throw new IllegalArgumentException("Contour vertex coordinates must be finite");

        this.x = x;
        this.z = z;
        this.y = y;
        this.flags = flags;
    }

    public float x() {
        return x;
    }

    public float z() {
        return z;
    }

    public int y() {
        return y;
    }

    public int flags() {
        return flags;
    }

    public boolean portal() {
        return (flags & FLAG_PORTAL) != 0;
    }

    public float distanceTo(ContourVertex other) {
        var dx = x - other.x;
        var dz = z - other.z;

        return (float) Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public String toString() {
        return "ContourVertex[" + x + ", " + z + ", y=" + y + ", portal=" + portal() + "]";
    }
}
