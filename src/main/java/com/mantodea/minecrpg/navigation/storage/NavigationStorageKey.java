package com.mantodea.minecrpg.navigation.storage;

/**
 * 网格存储键。
 *
 * 迁移文档 6.3：按维度、Tile 坐标与 Agent Profile 定位持久化文件。
 */
public final class NavigationStorageKey {
    private final String dimensionId;
    private final int tileX;
    private final int tileZ;
    private final String agentProfileId;

    public NavigationStorageKey(String dimensionId, int tileX, int tileZ, String agentProfileId) {
        if (dimensionId == null || dimensionId.isBlank())
            throw new IllegalArgumentException("Storage key dimension id cannot be blank");

        if (agentProfileId == null || agentProfileId.isBlank())
            throw new IllegalArgumentException("Storage key agent profile id cannot be blank");

        this.dimensionId = dimensionId;
        this.tileX = tileX;
        this.tileZ = tileZ;
        this.agentProfileId = agentProfileId;
    }

    public String dimensionId() {
        return dimensionId;
    }

    public int tileX() {
        return tileX;
    }

    public int tileZ() {
        return tileZ;
    }

    public String agentProfileId() {
        return agentProfileId;
    }

    public String fileName() {
        return sanitize(dimensionId) + "_" + tileX + "_" + tileZ + "_" + sanitize(agentProfileId) + ".navmesh";
    }

    private String sanitize(String value) {
        var builder = new StringBuilder(value.length());

        for (var index = 0; index < value.length(); index++) {
            var character = value.charAt(index);

            builder.append(Character.isLetterOrDigit(character) || character == '-' || character == '_' ? character : '_');
        }

        return builder.toString();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other)
            return true;

        if (!(other instanceof NavigationStorageKey key))
            return false;

        return tileX == key.tileX
            && tileZ == key.tileZ
            && dimensionId.equals(key.dimensionId)
            && agentProfileId.equals(key.agentProfileId);
    }

    @Override
    public int hashCode() {
        var result = dimensionId.hashCode();

        result = 31 * result + tileX;
        result = 31 * result + tileZ;
        result = 31 * result + agentProfileId.hashCode();

        return result;
    }

    @Override
    public String toString() {
        return "NavigationStorageKey[" + fileName() + "]";
    }
}
