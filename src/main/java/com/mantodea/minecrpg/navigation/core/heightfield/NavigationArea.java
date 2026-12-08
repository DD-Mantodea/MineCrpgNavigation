package com.mantodea.minecrpg.navigation.core.heightfield;

public enum NavigationArea {
    NULL(0),
    WALKABLE(1);

    private final int id;

    NavigationArea(int id) {
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public boolean isWalkable() {
        return this != NULL;
    }
}
