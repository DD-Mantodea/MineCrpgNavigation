package com.mantodea.minecrpg.navigation.query;

/**
 * 多边形端口（Portal）。
 *
 * 迁移文档 4.4：Funnel 算法只处理普通连续地面区域，端口左右端点是 Funnel 的输入。
 */
public final class NavigationPortal {
    private final NavigationPoint left;
    private final NavigationPoint right;

    public NavigationPortal(NavigationPoint left, NavigationPoint right) {
        if (left == null || right == null)
            throw new IllegalArgumentException("Portal endpoints cannot be null");

        this.left = left;
        this.right = right;
    }

    public NavigationPoint left() {
        return left;
    }

    public NavigationPoint right() {
        return right;
    }

    @Override
    public String toString() {
        return "NavigationPortal[" + left + " | " + right + "]";
    }
}
