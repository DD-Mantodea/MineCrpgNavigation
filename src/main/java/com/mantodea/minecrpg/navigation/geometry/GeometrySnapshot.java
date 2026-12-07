package com.mantodea.minecrpg.navigation.geometry;

import java.util.ArrayList;

/**
 * 不可变几何快照。
 *
 * 迁移文档 1.3 原则 B / 8.1：主线程采集完成后，后台线程只接触该快照，
 * 不再访问 Level、BlockState、VoxelShape 等 Minecraft 对象。
 */
public final class GeometrySnapshot {
    private final ArrayList<GeometryMesh> meshes;
    private final GeometryBounds bounds;
    private final long geometryVersion;

    public GeometrySnapshot(ArrayList<GeometryMesh> meshes, GeometryBounds bounds, long geometryVersion) {
        if (meshes == null || bounds == null)
            throw new IllegalArgumentException("Geometry snapshot input cannot be null");

        for (var mesh : meshes)
            if (mesh == null)
                throw new IllegalArgumentException("Geometry snapshot cannot contain null meshes");

        var copy = new ArrayList<GeometryMesh>(meshes.size());

        copy.addAll(meshes);

        this.meshes = copy;
        this.bounds = bounds;
        this.geometryVersion = geometryVersion;
    }

    public static GeometrySnapshot empty(long geometryVersion) {
        return new GeometrySnapshot(new ArrayList<>(), new GeometryBounds(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f), geometryVersion);
    }

    public ArrayList<GeometryMesh> meshes() {
        var copy = new ArrayList<GeometryMesh>(meshes.size());

        copy.addAll(meshes);

        return copy;
    }

    public GeometryBounds bounds() {
        return bounds;
    }

    public long geometryVersion() {
        return geometryVersion;
    }

    public int meshCount() {
        return meshes.size();
    }

    public int totalTriangles() {
        var total = 0;

        for (var mesh : meshes)
            total += mesh.triangleCount();

        return total;
    }

    public int totalVertices() {
        var total = 0;

        for (var mesh : meshes)
            total += mesh.vertexCount();

        return total;
    }

    public boolean isEmpty() {
        return meshes.isEmpty();
    }
}
