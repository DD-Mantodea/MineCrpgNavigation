package com.mantodea.minecrpg.navigation.runtime;

/**
 * 异步任务句柄。
 *
 * 迁移文档 6.2：任务取消与生命周期管理由 MineCrpg 自己实现。
 */
public final class NavigationTaskHandle {
    private final long id;
    private final String type;
    private final Runnable cancelAction;
    private boolean cancelled;

    public NavigationTaskHandle(long id, String type, Runnable cancelAction) {
        if (type == null || type.isBlank())
            throw new IllegalArgumentException("Task type cannot be blank");

        this.id = id;
        this.type = type;
        this.cancelAction = cancelAction;
    }

    public long id() {
        return id;
    }

    public String type() {
        return type;
    }

    public boolean cancelled() {
        return cancelled;
    }

    public void cancel() {
        if (cancelled)
            return;

        cancelled = true;

        if (cancelAction != null)
            cancelAction.run();
    }

    @Override
    public String toString() {
        return "NavigationTaskHandle[" + type + "#" + id + ", cancelled=" + cancelled + "]";
    }
}
