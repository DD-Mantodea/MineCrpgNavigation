package com.mantodea.minecrpg.navigation.runtime;

/**
 * 主线程调度器。
 *
 * 迁移文档 6.2：后台任务完成后的结果必须回到服务端主线程发布，
 * 由 MineCrpg 侧提供具体实现（例如 server.execute(...)）。
 */
public interface NavigationMainThreadDispatcher {
    void execute(Runnable task);
}
