package com.mantodea.minecrpg.navigation.mesh;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 发布器。
 *
 * 整改 N-05：以 {@link AtomicReference} 持有当前发布快照。
 * 构建线程完成新网格后调用 {@link #publish(NavigationMesh)} 原子替换；
 * 查询线程通过 {@link #snapshot()} 取得单一版本，避免读到构建中的半更新数据。
 */
public final class NavigationMeshPublisher {
    private final AtomicReference<NavigationMeshSnapshot> current = new AtomicReference<>();

    private final AtomicLong sequence = new AtomicLong();

    public NavigationMeshSnapshot publish(NavigationMesh mesh) {
        if (mesh == null)
            throw new IllegalArgumentException("Navigation mesh cannot be null");

        var snapshot = new NavigationMeshSnapshot(mesh, sequence.incrementAndGet());

        current.set(snapshot);

        return snapshot;
    }

    public NavigationMeshSnapshot snapshot() {
        return current.get();
    }

    public long version() {
        var snapshot = current.get();

        return snapshot == null ? 0L : snapshot.version();
    }

    public void clear() {
        current.set(null);
    }
}
