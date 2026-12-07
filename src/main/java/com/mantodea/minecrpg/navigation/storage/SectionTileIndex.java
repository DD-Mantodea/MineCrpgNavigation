package com.mantodea.minecrpg.navigation.storage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;

import com.mantodea.minecrpg.navigation.geometry.NavigationBounds;
import com.mantodea.minecrpg.navigation.world.SectionCoordinate;

/**
 * Section → Tile 依赖索引。
 *
 * 迁移文档 6.1 / 6.2：几何失效以 Section 为单位，构建/持久化以 Tile 为单位，
 * 该索引负责把“哪个 Section 变了”翻译成“哪些 Tile 需要重建”。
 */
public final class SectionTileIndex {
    private static final float BOUNDARY_EPSILON = 1.0E-4f;

    private final HashMap<SectionCoordinate, HashSet<NavigationStorageKey>> index = new HashMap<>();

    /**
     * 把 Tile 的范围绑定到覆盖它的 Section 上。
     */
    public void bind(NavigationBounds bounds, int sectionSize, NavigationStorageKey key) {
        if (bounds == null || key == null)
            throw new IllegalArgumentException("Section tile index input cannot be null");

        if (sectionSize <= 0)
            throw new IllegalArgumentException("Section size must be positive");

        var minSectionX = (int) Math.floor(bounds.minX() / sectionSize);
        var maxSectionX = (int) Math.floor((bounds.maxX() - BOUNDARY_EPSILON) / sectionSize);
        var minSectionY = (int) Math.floor(bounds.minY() / sectionSize);
        var maxSectionY = (int) Math.floor((bounds.maxY() - BOUNDARY_EPSILON) / sectionSize);
        var minSectionZ = (int) Math.floor(bounds.minZ() / sectionSize);
        var maxSectionZ = (int) Math.floor((bounds.maxZ() - BOUNDARY_EPSILON) / sectionSize);

        for (var sectionX = minSectionX; sectionX <= maxSectionX; sectionX++)
            for (var sectionY = minSectionY; sectionY <= maxSectionY; sectionY++)
                for (var sectionZ = minSectionZ; sectionZ <= maxSectionZ; sectionZ++)
                    index.computeIfAbsent(
                        new SectionCoordinate(sectionX, sectionY, sectionZ),
                        ignored -> new HashSet<>()
                    ).add(key);
    }

    public void unbind(NavigationStorageKey key) {
        if (key == null)
            return;

        var iterator = index.values().iterator();

        while (iterator.hasNext()) {
            var keys = iterator.next();

            keys.remove(key);

            if (keys.isEmpty())
                iterator.remove();
        }
    }

    public ArrayList<NavigationStorageKey> tilesFor(SectionCoordinate section) {
        var keys = index.get(section);

        return keys == null ? new ArrayList<>() : new ArrayList<>(keys);
    }

    public int sectionCount() {
        return index.size();
    }

    public int boundTileCount() {
        var keys = new HashSet<NavigationStorageKey>();

        for (var entry : index.values())
            keys.addAll(entry);

        return keys.size();
    }

    public void clear() {
        index.clear();
    }
}
