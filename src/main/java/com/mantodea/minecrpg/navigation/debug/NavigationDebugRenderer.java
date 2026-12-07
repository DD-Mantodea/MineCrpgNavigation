package com.mantodea.minecrpg.navigation.debug;

import com.mantodea.minecrpg.navigation.mesh.NavigationMesh;
import com.mantodea.minecrpg.navigation.mesh.NavigationTile;
import com.mantodea.minecrpg.navigation.query.NavigationPath;
import com.mantodea.minecrpg.navigation.query.NavigationPoint;

/**
 * 导航调试渲染器。
 *
 * 迁移文档 6.5：吸收 PolyNav PathRenderer 的“路径点可序列化、进度独立、调试与移动状态分离”思想，
 * 但绘制仍使用 MineCrpg 现有客户端渲染系统。
 */
public final class NavigationDebugRenderer {
    public NavigationDebugData renderMesh(NavigationMesh mesh, float heightOffset) {
        if (mesh == null)
            throw new IllegalArgumentException("Navigation mesh cannot be null");

        var data = new NavigationDebugData();

        for (var tile : mesh.tiles())
            renderTile(data, tile, heightOffset);

        return data;
    }

    private void renderTile(NavigationDebugData data, NavigationTile tile, float heightOffset) {
        for (var polygon : tile.polygons()) {
            for (var edge = 0; edge < polygon.edgeCount(); edge++) {
                var first = tile.vertices().get(polygon.vertex(edge));
                var second = tile.vertices().get(polygon.vertex((edge + 1) % polygon.edgeCount()));

                data.addLine(
                    first.x(), first.y() + heightOffset, first.z(),
                    second.x(), second.y() + heightOffset, second.z()
                );
            }
        }
    }

    public NavigationDebugData renderPath(NavigationPath path, float heightOffset) {
        if (path == null)
            throw new IllegalArgumentException("Navigation path cannot be null");

        var data = new NavigationDebugData();
        var points = path.points();

        for (var index = 1; index < points.size(); index++) {
            NavigationPoint previous = points.get(index - 1);
            NavigationPoint current = points.get(index);

            data.addLine(
                previous.x(), previous.y() + heightOffset, previous.z(),
                current.x(), current.y() + heightOffset, current.z()
            );
        }

        for (var point : points)
            data.addPoint(point.x(), point.y() + heightOffset, point.z());

        return data;
    }
}
