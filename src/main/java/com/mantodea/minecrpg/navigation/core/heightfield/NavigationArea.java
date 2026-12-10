package com.mantodea.minecrpg.navigation.core.heightfield;

public final class NavigationArea {
    private final boolean walkable;

    private final int mergePriority;

    public NavigationArea(boolean walkable, int mergePriority) {
        if (mergePriority < 0) 
            throw new IllegalArgumentException("Merge priority must be non-negative");

        this.walkable = walkable;
        this.mergePriority = mergePriority;
    }
    
    public boolean isWalkable() {
        return walkable;
    }

    public int getMergePriority() {
        return mergePriority;
    }
}
