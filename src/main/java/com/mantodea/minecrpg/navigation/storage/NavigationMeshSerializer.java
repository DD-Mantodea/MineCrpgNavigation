package com.mantodea.minecrpg.navigation.storage;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import com.mantodea.minecrpg.navigation.build.NavigationBuildConfig;
import com.mantodea.minecrpg.navigation.geometry.GeometryBounds;
import com.mantodea.minecrpg.navigation.mesh.NavigationLink;
import com.mantodea.minecrpg.navigation.mesh.NavigationMesh;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygon;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygonDetail;
import com.mantodea.minecrpg.navigation.mesh.NavigationPolygonRef;
import com.mantodea.minecrpg.navigation.mesh.NavigationTile;
import com.mantodea.minecrpg.navigation.mesh.NavigationVertex;

/**
 * 网格二进制序列化。
 *
 * 迁移文档 6.3：吸收 PolyNav NavMeshStorage 的 Magic Number、文件版本、边界、数量与数据块设计，
 * 但保存的是 Tile / 顶点 / 多边形 / Detail Mesh / 邻接 / 构建参数 / Agent Profile / 几何版本。
 *
 * 严禁序列化运行时对象引用：TraversalLink 只保存稳定 ID（保存在 TraversalRegistry 侧）。
 */
public final class NavigationMeshSerializer {
    public static final int MAGIC = 0x4D_43_4E_56;

    public static final int FORMAT_VERSION = 2;

    /** 兼容读取的最小格式版本。 */
    public static final int MIN_SUPPORTED_VERSION = 1;

    public byte[] serialize(NavigationMesh mesh, NavigationBuildConfig config) throws IOException {
        if (mesh == null)
            throw new IllegalArgumentException("Navigation mesh cannot be null");

        var buffer = new ByteArrayOutputStream();

        try (var output = new DataOutputStream(buffer)) {
            output.writeInt(MAGIC);
            output.writeInt(FORMAT_VERSION);
            output.writeInt(mesh.tileCount());
            output.writeBoolean(config != null);

            if (config != null)
                writeConfig(output, config);

            for (var tileIndex = 0; tileIndex < mesh.tileCount(); tileIndex++)
                writeTile(output, mesh.tile(tileIndex), tileIndex);
        }

        return buffer.toByteArray();
    }

    public byte[] serialize(NavigationMesh mesh) throws IOException {
        return serialize(mesh, null);
    }

    public NavigationMesh deserialize(byte[] data) throws IOException {
        if (data == null || data.length == 0)
            throw new IllegalArgumentException("Serialized navigation mesh cannot be empty");

        try (var input = new DataInputStream(new ByteArrayInputStream(data))) {
            var magic = input.readInt();

            if (magic != MAGIC)
                throw new IOException("Invalid navigation mesh magic: " + Integer.toHexString(magic));

            var version = input.readInt();

            if (version < MIN_SUPPORTED_VERSION || version > FORMAT_VERSION)
                throw new IOException("Unsupported navigation mesh format version: " + version);

            var tileCount = input.readInt();

            if (tileCount < 0)
                throw new IOException("Invalid tile count: " + tileCount);

            if (input.readBoolean())
                readConfig(input, version);

            var mesh = new NavigationMesh();

            for (var index = 0; index < tileCount; index++)
                mesh.addTile(readTile(input));

            // 跨 Tile 邻接由几何重建（迁移文档 4.1）：序列化只保存 Tile 内部邻接，避免旧 Tile 索引失效。
            mesh.rebuildCrossTileLinks();

            return mesh;
        }
    }

    private void writeConfig(DataOutputStream output, NavigationBuildConfig config) throws IOException {
        output.writeFloat(config.agentHeight());
        output.writeFloat(config.agentRadius());
        output.writeFloat(config.agentMaxClimb());
        output.writeFloat(config.agentMaxDrop());
        output.writeFloat(config.agentMaxSlopeDegrees());
        output.writeFloat(config.cellSize());
        output.writeFloat(config.cellHeight());
        output.writeFloat(config.maxSimplificationError());
        output.writeInt(config.maxEdgeLength());
        output.writeInt(config.maxVertsPerPoly());
        output.writeFloat(config.detailSampleDistance());
        output.writeFloat(config.detailSampleMaxError());
        output.writeInt(config.minRegionArea());
        output.writeInt(config.mergeRegionArea());
        output.writeUTF(config.partitionType().name());
    }

    private void readConfig(DataInputStream input, int version) throws IOException {
        input.readFloat();
        input.readFloat();
        input.readFloat();

        // 整改 N-04：格式版本 2 起记录 agentMaxDrop。
        if (version >= 2)
            input.readFloat();

        input.readFloat();
        input.readFloat();
        input.readFloat();
        input.readFloat();
        input.readInt();
        input.readInt();
        input.readFloat();
        input.readFloat();
        input.readInt();
        input.readInt();
        input.readUTF();
    }

    private void writeTile(DataOutputStream output, NavigationTile tile, int tileIndex) throws IOException {
        output.writeInt(tile.tileX());
        output.writeInt(tile.tileZ());
        output.writeInt(tile.salt());
        output.writeLong(tile.geometryVersion());
        output.writeUTF(tile.agentProfileId());

        var bounds = tile.bounds();

        output.writeFloat(bounds.minX());
        output.writeFloat(bounds.minY());
        output.writeFloat(bounds.minZ());
        output.writeFloat(bounds.maxX());
        output.writeFloat(bounds.maxY());
        output.writeFloat(bounds.maxZ());

        output.writeInt(tile.vertexCount());

        for (var vertex : tile.vertices()) {
            output.writeFloat(vertex.x());
            output.writeFloat(vertex.y());
            output.writeFloat(vertex.z());
        }

        output.writeInt(tile.polygonCount());

        for (var polygon : tile.polygons()) {
            output.writeInt(polygon.id());
            output.writeInt(polygon.areaType());
            output.writeInt(polygon.flags());
            output.writeInt(polygon.regionId());

            var indices = polygon.vertexIndices();

            output.writeInt(indices.length);

            for (var index : indices)
                output.writeInt(index);

            var selfLinks = 0;

            for (var link : polygon.links())
                if (!link.external())
                    selfLinks++;

            output.writeInt(selfLinks);

            for (var link : polygon.links()) {
                if (link.external())
                    continue;

                output.writeLong(link.targetPolygonRef());
                output.writeInt(link.edgeIndex());
            }
        }

        output.writeInt(tile.details().size());

        for (var detail : tile.details()) {
            output.writeInt(detail.polygonId());

            var vertices = detail.vertices();
            var indices = detail.indices();

            output.writeInt(vertices.length / 3);

            for (var value : vertices)
                output.writeFloat(value);

            output.writeInt(indices.length);

            for (var value : indices)
                output.writeInt(value);
        }
    }

    private NavigationTile readTile(DataInputStream input) throws IOException {
        var tileX = input.readInt();
        var tileZ = input.readInt();
        var salt = input.readInt();
        var geometryVersion = input.readLong();
        var agentProfileId = input.readUTF();

        var bounds = new GeometryBounds(
            input.readFloat(),
            input.readFloat(),
            input.readFloat(),
            input.readFloat(),
            input.readFloat(),
            input.readFloat()
        );

        var tile = new NavigationTile(tileX, tileZ, salt, bounds, agentProfileId, geometryVersion);

        var vertexCount = input.readInt();

        for (var index = 0; index < vertexCount; index++)
            tile.addVertex(new NavigationVertex(input.readFloat(), input.readFloat(), input.readFloat()));

        var polygonCount = input.readInt();

        for (var index = 0; index < polygonCount; index++) {
            var id = input.readInt();
            var areaType = input.readInt();
            var flags = input.readInt();
            var regionId = input.readInt();
            var vertexIndices = new int[input.readInt()];

            for (var vertex = 0; vertex < vertexIndices.length; vertex++)
                vertexIndices[vertex] = input.readInt();

            var polygon = new NavigationPolygon(id, vertexIndices, areaType, flags, regionId);
            var linkCount = input.readInt();

            for (var link = 0; link < linkCount; link++) {
                var target = input.readLong();
                var edgeIndex = input.readInt();

                polygon.addLink(new NavigationLink(target, edgeIndex));
            }

            tile.addPolygon(polygon);
        }

        var detailCount = input.readInt();

        for (var index = 0; index < detailCount; index++) {
            var polygonId = input.readInt();
            var detailVertices = new float[input.readInt() * 3];

            for (var vertex = 0; vertex < detailVertices.length; vertex++)
                detailVertices[vertex] = input.readFloat();

            var detailIndices = new int[input.readInt()];

            for (var vertex = 0; vertex < detailIndices.length; vertex++)
                detailIndices[vertex] = input.readInt();

            tile.addDetail(new NavigationPolygonDetail(polygonId, detailVertices, detailIndices));
        }

        return tile;
    }
}
