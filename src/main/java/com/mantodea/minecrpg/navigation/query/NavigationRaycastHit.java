package com.mantodea.minecrpg.navigation.query;

/**
 * 导航射线命中结果。
 *
 * 迁移文档 4.2：NavMesh 射线用于判断可达性，与 Minecraft 鼠标射线是两套系统。
 */
public final class NavigationRaycastHit {
    private final long polygonRef;
    private final NavigationPoint point;
    private final float distance;
    private final boolean hitWall;

    public NavigationRaycastHit(long polygonRef, NavigationPoint point, float distance, boolean hitWall) {
        if (point == null)
            throw new IllegalArgumentException("Raycast hit point cannot be null");

        this.polygonRef = polygonRef;
        this.point = point;
        this.distance = distance;
        this.hitWall = hitWall;
    }

    public static NavigationRaycastHit miss() {
        return new NavigationRaycastHit(0L, new NavigationPoint(0.0f, 0.0f, 0.0f), 0.0f, true);
    }

    public long polygonRef() {
        return polygonRef;
    }

    public NavigationPoint point() {
        return point;
    }

    public float distance() {
        return distance;
    }

    public boolean hitWall() {
        return hitWall;
    }

    public boolean hit() {
        return polygonRef != 0L;
    }
}
