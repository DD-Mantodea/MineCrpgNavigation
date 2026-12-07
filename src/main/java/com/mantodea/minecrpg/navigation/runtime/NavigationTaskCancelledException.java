package com.mantodea.minecrpg.navigation.runtime;

/**
 * 导航任务被取消时抛出的受控异常。
 *
 * 整改 N-06：后台构建在耗时阶段之间检查线程中断，取消后不再继续计算，也不发布结果。
 */
public final class NavigationTaskCancelledException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public NavigationTaskCancelledException(String message) {
        super(message);
    }
}
