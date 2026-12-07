package com.mantodea.minecrpg.navigation.runtime;

import com.mantodea.minecrpg.navigation.mesh.NavigationMesh;
import com.mantodea.minecrpg.navigation.query.NavigationQueryFilter;

/**
 * 寻路请求。
 *
 * 迁移文档 6.2：异步寻路只携带不可变查询参数与已发布网格。
 */
public final class NavigationQueryRequest {
    private final NavigationMesh mesh;
    private final float[] start;
    private final float[] end;
    private final float[] extents;
    private final NavigationQueryFilter filter;
    private final long requestVersion;

    public NavigationQueryRequest(
        NavigationMesh mesh,
        float[] start,
        float[] end,
        float[] extents,
        NavigationQueryFilter filter,
        long requestVersion
    ) {
        if (mesh == null || start == null || end == null || extents == null)
            throw new IllegalArgumentException("Query request input cannot be null");

        if (start.length < 3 || end.length < 3 || extents.length < 3)
            throw new IllegalArgumentException("Query request vectors must contain three components");

        this.mesh = mesh;
        this.start = start.clone();
        this.end = end.clone();
        this.extents = extents.clone();
        this.filter = filter;
        this.requestVersion = requestVersion;
    }

    public NavigationMesh mesh() {
        return mesh;
    }

    public float[] start() {
        return start.clone();
    }

    public float[] end() {
        return end.clone();
    }

    public float[] extents() {
        return extents.clone();
    }

    public NavigationQueryFilter filter() {
        return filter;
    }

    public long requestVersion() {
        return requestVersion;
    }
}
