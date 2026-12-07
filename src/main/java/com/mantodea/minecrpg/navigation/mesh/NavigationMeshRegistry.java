package com.mantodea.minecrpg.navigation.mesh;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * NavMesh 注册表。
 *
 * 迁移文档 6.1：集中管理已构建网格，按维度、Agent Profile、Tile 组织；
 * 不复制 PolyNav 的 NavMeshManager，只吸收其区域管理思想。
 */
public final class NavigationMeshRegistry {
    private final HashMap<String, NavigationMesh> meshes = new HashMap<>();

    public void register(String dimensionId, String agentProfileId, NavigationMesh mesh) {
        if (mesh == null)
            throw new IllegalArgumentException("Navigation mesh cannot be null");

        mesh.rebuildCrossTileLinks();

        meshes.put(key(dimensionId, agentProfileId), mesh);
    }

    /**
     * 局部重建后以原子替换方式发布单个 Tile（迁移文档 6.2）。
     *
     * @return 被替换的旧 Tile；未找到同坐标 Tile 时返回 null
     */
    public NavigationTile replaceTile(String dimensionId, String agentProfileId, NavigationTile tile) {
        var mesh = mesh(dimensionId, agentProfileId);

        if (mesh == null || tile == null)
            return null;

        var existing = mesh.tileAt(tile.tileX(), tile.tileZ());

        if (!mesh.replaceTile(tile))
            return null;

        return existing;
    }

    public NavigationMesh mesh(String dimensionId, String agentProfileId) {
        return meshes.get(key(dimensionId, agentProfileId));
    }

    public NavigationMesh remove(String dimensionId, String agentProfileId) {
        return meshes.remove(key(dimensionId, agentProfileId));
    }

    public NavigationTile tileAt(String dimensionId, String agentProfileId, int tileX, int tileZ) {
        var mesh = mesh(dimensionId, agentProfileId);

        return mesh == null ? null : mesh.tileAt(tileX, tileZ);
    }

    /**
     * 返回覆盖指定世界坐标的 Tile；多个 Tile 命中时取第一个（边界重叠区域）。
     */
    public NavigationTile findTile(String dimensionId, String agentProfileId, float x, float z) {
        var mesh = mesh(dimensionId, agentProfileId);

        if (mesh == null)
            return null;

        for (var tile : mesh.tiles())
            if (tile.contains(x, z))
                return tile;

        return null;
    }

    public int size() {
        return meshes.size();
    }

    public ArrayList<String> keys() {
        return new ArrayList<>(meshes.keySet());
    }

    public void clear() {
        meshes.clear();
    }

    private String key(String dimensionId, String agentProfileId) {
        if (dimensionId == null || dimensionId.isBlank())
            throw new IllegalArgumentException("Dimension id cannot be blank");

        if (agentProfileId == null || agentProfileId.isBlank())
            throw new IllegalArgumentException("Agent profile id cannot be blank");

        return dimensionId + '\u0000' + agentProfileId;
    }
}
