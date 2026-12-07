package com.mantodea.minecrpg.navigation.world;

import com.mantodea.minecrpg.navigation.geometry.GeometryMesh;
import com.mantodea.minecrpg.navigation.geometry.GeometrySnapshot;
import com.mantodea.minecrpg.navigation.geometry.GeometrySnapshotBuilder;
import com.mantodea.minecrpg.navigation.geometry.NavigationBounds;

/**
 * Minecraft 几何采集器。
 *
 * 迁移文档 3.1 / 8.1：按 Tile 范围收集 Section 几何，使用缓存与几何版本，
 * 输出不可变 GeometrySnapshot；后台线程只需该快照。
 *
 * 该类本身不导入任何 Minecraft 类型，实际方块读取由 MinecraftGeometryBridge 提供。
 */
public final class MinecraftGeometryProvider implements WorldGeometryProvider {
    private final MinecraftGeometryBridge bridge;

    private final ChunkGeometryCache cache;

    private final GeometryInvalidationHandler invalidation;

    public MinecraftGeometryProvider(
        MinecraftGeometryBridge bridge,
        ChunkGeometryCache cache,
        GeometryInvalidationHandler invalidation
    ) {
        if (bridge == null || cache == null || invalidation == null)
            throw new IllegalArgumentException("Geometry provider input cannot be null");

        this.bridge = bridge;
        this.cache = cache;
        this.invalidation = invalidation;
    }

    @Override
    public GeometrySnapshot capture(NavigationBounds bounds) {
        if (bounds == null)
            throw new IllegalArgumentException("Navigation bounds cannot be null");

        var sectionSize = bridge.sectionSize();

        if (sectionSize <= 0)
            throw new IllegalStateException("Section size must be positive");

        var minSectionX = (int) Math.floor(bounds.minX() / sectionSize);
        var maxSectionX = (int) Math.floor((bounds.maxX() - 1.0E-4f) / sectionSize);
        var minSectionY = (int) Math.floor(bounds.minY() / sectionSize);
        var maxSectionY = (int) Math.floor((bounds.maxY() - 1.0E-4f) / sectionSize);
        var minSectionZ = (int) Math.floor(bounds.minZ() / sectionSize);
        var maxSectionZ = (int) Math.floor((bounds.maxZ() - 1.0E-4f) / sectionSize);

        var builder = new GeometrySnapshotBuilder();

        for (var sectionX = minSectionX; sectionX <= maxSectionX; sectionX++)
            for (var sectionY = minSectionY; sectionY <= maxSectionY; sectionY++)
                for (var sectionZ = minSectionZ; sectionZ <= maxSectionZ; sectionZ++) {
                    var segment = new SectionCoordinate(sectionX, sectionY, sectionZ);
                    var mesh = cache.get(segment);

                    if (mesh == null || invalidation.isDirty(segment)) {
                        mesh = loadSection(segment);

                        if (mesh != null)
                            cache.put(segment, mesh);

                        invalidation.consumeDirty(segment);
                    }

                    if (mesh == null || mesh.triangleCount() == 0)
                        continue;

                    builder.addMesh(mesh);
                }

        return builder.build(invalidation.version());
    }

    private GeometryMesh loadSection(SectionCoordinate section) {
        var boxes = bridge.collectSectionBoxes(section);

        if (boxes == null || boxes.isEmpty())
            return null;

        var builder = new GeometrySnapshotBuilder();

        for (var box : boxes)
            builder.addBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());

        var snapshot = builder.build(invalidation.version());

        return snapshot.isEmpty() ? null : snapshot.meshes().get(0);
    }

    public ChunkGeometryCache cache() {
        return cache;
    }

    public GeometryInvalidationHandler invalidation() {
        return invalidation;
    }
}
