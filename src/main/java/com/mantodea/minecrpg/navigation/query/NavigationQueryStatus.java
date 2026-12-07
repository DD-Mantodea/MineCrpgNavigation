package com.mantodea.minecrpg.navigation.query;

/**
 * 查询结果状态。
 *
 * 迁移文档 4.3：路径查询需要表达成功、部分路径与失败状态。
 */
public enum NavigationQueryStatus {
    SUCCESS,
    PARTIAL,
    FAILURE
}
