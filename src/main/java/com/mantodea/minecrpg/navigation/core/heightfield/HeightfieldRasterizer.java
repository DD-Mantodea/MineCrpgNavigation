package com.mantodea.minecrpg.navigation.core.heightfield;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class HeightfieldRasterizer {
    private HeightfieldRasterizer() {}

    public static void rasterize(AABB aabb, Heightfield heightfield, NavigationArea area, int flagMergeThreshold) {
        if (aabb == null || heightfield == null || area == null)
            throw new IllegalArgumentException("Arugments must be non-null");

        if (flagMergeThreshold < 0)
            throw new IllegalArgumentException("FlagMergeThreshold must be non-negative");

        if (!isValidAABB(aabb))
            return;

        var fieldMinX = heightfield.getOriginX();
        var fieldMinZ = heightfield.getOriginZ();

        var fieldMaxX = fieldMinX + heightfield.getWidth() * heightfield.getCellSize();
        var fieldMaxZ = fieldMinZ + heightfield.getDepth() * heightfield.getCellSize();

        if (aabb.maxX <= fieldMinX || aabb.minX >= fieldMaxX || aabb.maxZ <= fieldMinZ || aabb.minZ >= fieldMaxZ)
            return;

        var clippedMinX = Math.max(aabb.minX, fieldMinX);
        var clippedMaxX = Math.min(aabb.maxX, fieldMaxX);
        var clippedMinZ = Math.max(aabb.minZ, fieldMinZ);
        var clippedMaxZ = Math.min(aabb.maxZ, fieldMaxZ);

        var minCellX = floorToInt((clippedMinX - fieldMinX) / heightfield.getCellSize());
        var maxCellX = ceilToInt((clippedMaxX - fieldMinX) / heightfield.getCellSize());
        var minCellZ = floorToInt((clippedMinZ - fieldMinZ) / heightfield.getCellSize());
        var maxCellZ = ceilToInt((clippedMaxZ - fieldMinZ) / heightfield.getCellSize());

        minCellX = clamp(minCellX, 0, heightfield.getWidth());
        maxCellX = clamp(maxCellX, 0, heightfield.getWidth());
        minCellZ = clamp(minCellZ, 0, heightfield.getDepth());
        maxCellZ = clamp(maxCellZ, 0, heightfield.getDepth());

        for (var z = minCellZ; z < maxCellZ; z++)
            for (var x = minCellX; x < maxCellX; x++)
                heightfield.addSpan(x, z, aabb.minY, aabb.maxY, area, flagMergeThreshold);
    }

    public static void rasterize(AABB aabb, Heightfield heightfield, NavigationArea area) {
        rasterize(aabb, heightfield, area, 0);
    }

    public static void rasterize(AABB aabb, Heightfield heightfield) {
        rasterize(aabb, heightfield, NavigationAreas.NULL.get());
    }

    public static void rasterize(VoxelShape shape, double offsetX, double offsetY, double offsetZ, Heightfield heightfield, NavigationArea area, int flagMergeThreshold) {
        if (shape == null || heightfield == null || area == null)
            throw new IllegalArgumentException("Arugments must be non-null");

        if (flagMergeThreshold < 0)
            throw new IllegalArgumentException("FlagMergeThreshold must be a non-negative integer");

        for (var aabb : shape.toAabbs())
            rasterize(aabb.move(offsetX, offsetY, offsetZ), heightfield, area, flagMergeThreshold);
    }

    public static void rasterize(VoxelShape shape, double offsetX, double offsetY, double offsetZ, Heightfield heightfield, NavigationArea area) {
        rasterize(shape, offsetX, offsetY, offsetZ, heightfield, area, 0);
    }

    public static void rasterize(VoxelShape shape, double offsetX, double offsetY, double offsetZ, Heightfield heightfield) {
        rasterize(shape, offsetX, offsetY, offsetZ, heightfield, NavigationAreas.NULL.get());
    }

    public static void rasterize(VoxelShape shape, Heightfield heightfield) {
        rasterize(shape, 0, 0, 0, heightfield);
    }

    private static boolean isValidAABB(AABB aabb) {
        return Double.isFinite(aabb.minX)
        && Double.isFinite(aabb.minY)
        && Double.isFinite(aabb.minZ)
        && Double.isFinite(aabb.maxX)
        && Double.isFinite(aabb.maxY)
        && Double.isFinite(aabb.maxZ)
        && aabb.maxX > aabb.minX
        && aabb.maxY > aabb.minY
        && aabb.maxZ > aabb.minZ;
    }

    private static int floorToInt(double value) {
        return (int) Math.floor(value);
    }

    private static int ceilToInt(double value) {
        return (int) Math.ceil(value);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
