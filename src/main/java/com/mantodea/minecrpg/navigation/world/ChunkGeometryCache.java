package com.mantodea.minecrpg.navigation.world;

import java.util.LinkedHashMap;

import com.mantodea.minecrpg.navigation.geometry.GeometryMesh;

/**
 * Section 几何缓存。
 *
 * 迁移文档 3.1 / 6.1：Section 级缓存的重新实现，避免重复采集同一片方块几何。
 */
public final class ChunkGeometryCache {
    private static final int DEFAULT_CAPACITY = 4096;

    private final LinkedHashMap<SectionCoordinate, GeometryMesh> entries;

    public ChunkGeometryCache() {
        this(DEFAULT_CAPACITY);
    }

    public ChunkGeometryCache(int capacity) {
        if (capacity <= 0)
            throw new IllegalArgumentException("Cache capacity must be positive");

        entries = new LinkedHashMap<>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(java.util.Map.Entry<SectionCoordinate, GeometryMesh> eldest) {
                return size() > capacity;
            }
        };
    }

    public GeometryMesh get(SectionCoordinate section) {
        return entries.get(section);
    }

    public void put(SectionCoordinate section, GeometryMesh mesh) {
        if (section == null || mesh == null)
            throw new IllegalArgumentException("Cache input cannot be null");

        entries.put(section, mesh);
    }

    public void invalidate(SectionCoordinate section) {
        entries.remove(section);
    }

    public void clear() {
        entries.clear();
    }

    public int size() {
        return entries.size();
    }
}
