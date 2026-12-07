package com.mantodea.minecrpg.navigation.world;

/**
 * Section 坐标。
 *
 * 迁移文档 3.1 / 6.1：几何采集按 Minecraft Section 粒度缓存。
 */
public final class SectionCoordinate {
    private final int x;
    private final int y;
    private final int z;

    public SectionCoordinate(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int z() {
        return z;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other)
            return true;

        if (!(other instanceof SectionCoordinate coordinate))
            return false;

        return x == coordinate.x && y == coordinate.y && z == coordinate.z;
    }

    @Override
    public int hashCode() {
        var result = x;

        result = 31 * result + y;
        result = 31 * result + z;

        return result;
    }

    @Override
    public String toString() {
        return "SectionCoordinate[" + x + ", " + y + ", " + z + "]";
    }
}
