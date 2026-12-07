package com.mantodea.minecrpg.navigation.world;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 几何失效处理器。
 *
 * 迁移文档 3.1 / 6.1：几何版本号与 Section 级失效管理；
 * 后台构建任务依据版本号判断结果是否过期。
 */
public final class GeometryInvalidationHandler {
    private final AtomicLong version = new AtomicLong();

    private final HashSet<SectionCoordinate> dirtySections = new HashSet<>();

    private final ArrayList<Runnable> listeners = new ArrayList<>();

    public long version() {
        return version.get();
    }

    public void markDirty(SectionCoordinate section) {
        if (section == null)
            throw new IllegalArgumentException("Section coordinate cannot be null");

        synchronized (dirtySections) {
            dirtySections.add(section);
        }

        version.incrementAndGet();
        notifyListeners();
    }

    public void invalidateAll() {
        synchronized (dirtySections) {
            dirtySections.clear();
        }

        version.incrementAndGet();
        notifyListeners();
    }

    public boolean isDirty(SectionCoordinate section) {
        synchronized (dirtySections) {
            return dirtySections.contains(section);
        }
    }

    /**
     * 读取并清除指定 Section 的失效标记。
     */
    public boolean consumeDirty(SectionCoordinate section) {
        synchronized (dirtySections) {
            return dirtySections.remove(section);
        }
    }

    public int dirtyCount() {
        synchronized (dirtySections) {
            return dirtySections.size();
        }
    }

    public void addListener(Runnable listener) {
        if (listener != null)
            listeners.add(listener);
    }

    private void notifyListeners() {
        for (var listener : listeners)
            listener.run();
    }
}
