package com.mantodea.minecrpg.navigation.storage;

import java.util.HashMap;

import com.mantodea.minecrpg.navigation.mesh.NavigationMesh;

/**
 * 网格缓存。
 *
 * 迁移文档 6.3：内存缓存已加载网格，配合失效机制与异步重建使用。
 */
public final class NavigationCacheManager {
    private final HashMap<NavigationStorageKey, NavigationMesh> cache = new HashMap<>();

    public void put(NavigationStorageKey key, NavigationMesh mesh) {
        if (key == null || mesh == null)
            throw new IllegalArgumentException("Cache input cannot be null");

        cache.put(key, mesh);
    }

    public NavigationMesh get(NavigationStorageKey key) {
        return cache.get(key);
    }

    public NavigationMesh remove(NavigationStorageKey key) {
        return cache.remove(key);
    }

    public void invalidate(NavigationStorageKey key) {
        cache.remove(key);
    }

    public void invalidateAll() {
        cache.clear();
    }

    public int size() {
        return cache.size();
    }

    public boolean contains(NavigationStorageKey key) {
        return cache.containsKey(key);
    }
}
