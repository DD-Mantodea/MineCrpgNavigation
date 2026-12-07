package com.mantodea.minecrpg.navigation.obstacle;

import com.mantodea.minecrpg.navigation.geometry.GeometryBounds;

/**
 * 动态障碍物。
 *
 * 迁移文档 8.4：拥有空间范围、形状、所属对象、状态、影响范围、是否允许绕行与版本；
 * 不进入静态 NavMesh。
 */
public final class DynamicObstacle {
    public enum Shape {
        CUBOID,
        CYLINDER
    }

    private final int id;
    private GeometryBounds bounds;
    private final Shape shape;
    private final Object owner;
    private final boolean blocking;
    private final boolean avoidable;
    private int version;
    private boolean active = true;

    public DynamicObstacle(
        int id,
        GeometryBounds bounds,
        Shape shape,
        Object owner,
        boolean blocking,
        boolean avoidable
    ) {
        if (bounds == null || shape == null)
            throw new IllegalArgumentException("Dynamic obstacle input cannot be null");

        this.id = id;
        this.bounds = bounds;
        this.shape = shape;
        this.owner = owner;
        this.blocking = blocking;
        this.avoidable = avoidable;
        this.version = 1;
    }

    public int id() {
        return id;
    }

    public GeometryBounds bounds() {
        return bounds;
    }

    public Shape shape() {
        return shape;
    }

    public Object owner() {
        return owner;
    }

    public boolean blocking() {
        return blocking;
    }

    public boolean avoidable() {
        return avoidable;
    }

    public int version() {
        return version;
    }

    public boolean active() {
        return active;
    }

    public void setActive(boolean value) {
        active = value;
        version++;
    }

    public void updateBounds(GeometryBounds value) {
        if (value == null)
            throw new IllegalArgumentException("Dynamic obstacle bounds cannot be null");

        bounds = value;
        version++;
    }

    @Override
    public String toString() {
        return "DynamicObstacle[" + id + ", " + shape + ", blocking=" + blocking + "]";
    }
}
