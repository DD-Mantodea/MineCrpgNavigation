package com.mantodea.minecrpg.navigation.mesh;

/**
 * 已发布 NavMesh 快照。
 *
 * 整改 N-05：构建态（NavigationMesh）与发布态（本类型）分离。
 * 构造时对传入网格做深拷贝并冻结，之后外部只能读取；查询线程持有快照引用即可获得稳定视图。
 */
public final class NavigationMeshSnapshot {
    private final NavigationMesh mesh;

    private final long version;

    public NavigationMeshSnapshot(NavigationMesh source, long version) {
        if (source == null)
            throw new IllegalArgumentException("Navigation mesh cannot be null");

        this.mesh = source.frozenCopy();
        this.version = version;
    }

    public NavigationMesh mesh() {
        return mesh;
    }

    public long version() {
        return version;
    }

    public int tileCount() {
        return mesh.tileCount();
    }

    public NavigationTile tile(int index) {
        return mesh.tile(index);
    }

    public NavigationTile tileAt(int tileX, int tileZ) {
        return mesh.tileAt(tileX, tileZ);
    }

    public NavigationPolygon polygon(long polygonRef) {
        return mesh.polygon(polygonRef);
    }

    public NavigationTile tileByRef(long polygonRef) {
        return mesh.tileByRef(polygonRef);
    }

    public int totalPolygonCount() {
        return mesh.totalPolygonCount();
    }

    @Override
    public String toString() {
        return "NavigationMeshSnapshot[version=" + version + ", tiles=" + mesh.tileCount() + "]";
    }
}
