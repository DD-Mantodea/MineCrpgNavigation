package com.mantodea.minecrpg.navigation.runtime;

import com.mantodea.minecrpg.navigation.query.NavigationPath;
import com.mantodea.minecrpg.navigation.query.NavigationPoint;

/**
 * 导航 Agent。
 *
 * 迁移文档 6.4 / 7.4 / 8.5：Agent 属于 RPG 运行时，不等同于 Minecraft Mob，
 * 只保存导航所需的稳定状态与当前路径。
 */
public final class NavigationAgent {
    private final long id;
    private final NavigationAgentProfile profile;

    private NavigationPoint position;
    private NavigationMovementMode movementMode = NavigationMovementMode.EXPLORATION;
    private float movementBudget;
    private NavigationPath path;

    public NavigationAgent(long id, NavigationAgentProfile profile, NavigationPoint position) {
        if (profile == null || position == null)
            throw new IllegalArgumentException("Navigation agent input cannot be null");

        this.id = id;
        this.profile = profile;
        this.position = position;
    }

    public long id() {
        return id;
    }

    public NavigationAgentProfile profile() {
        return profile;
    }

    public NavigationPoint position() {
        return position;
    }

    public void setPosition(NavigationPoint position) {
        if (position == null)
            throw new IllegalArgumentException("Navigation position cannot be null");

        this.position = position;
    }

    public NavigationMovementMode movementMode() {
        return movementMode;
    }

    public void setMovementMode(NavigationMovementMode mode) {
        if (mode == null)
            throw new IllegalArgumentException("Navigation movement mode cannot be null");

        movementMode = mode;
    }

    public float movementBudget() {
        return movementBudget;
    }

    public void setMovementBudget(float budget) {
        if (!Float.isFinite(budget) || budget < 0.0f)
            throw new IllegalArgumentException("Movement budget must be finite and non-negative");

        movementBudget = budget;
    }

    public NavigationPath path() {
        return path;
    }

    public void setPath(NavigationPath path) {
        this.path = path;
    }

    public void clearPath() {
        path = null;
    }

    @Override
    public String toString() {
        return "NavigationAgent[" + id + ", profile=" + profile.id() + ", position=" + position + "]";
    }
}
