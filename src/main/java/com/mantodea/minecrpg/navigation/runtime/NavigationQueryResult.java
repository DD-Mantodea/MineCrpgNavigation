package com.mantodea.minecrpg.navigation.runtime;

import com.mantodea.minecrpg.navigation.query.NavigationPath;

/**
 * 寻路结果。
 */
public final class NavigationQueryResult {
    private final NavigationPath path;
    private final long requestVersion;

    public NavigationQueryResult(NavigationPath path, long requestVersion) {
        if (path == null)
            throw new IllegalArgumentException("Query result path cannot be null");

        this.path = path;
        this.requestVersion = requestVersion;
    }

    public NavigationPath path() {
        return path;
    }

    public long requestVersion() {
        return requestVersion;
    }
}
