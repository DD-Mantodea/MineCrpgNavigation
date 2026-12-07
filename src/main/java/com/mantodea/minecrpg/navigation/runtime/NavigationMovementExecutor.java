package com.mantodea.minecrpg.navigation.runtime;

import com.mantodea.minecrpg.navigation.query.NavigationPath;
import com.mantodea.minecrpg.navigation.query.NavigationPoint;
import com.mantodea.minecrpg.navigation.query.NavigationSegmentType;

/**
 * 移动执行器。
 *
 * 迁移文档 8.5：负责路径跟随、速度控制、卡住检测与特殊通行执行；
 * 不依赖 NavMesh 构建算法，Minecraft Entity 仅是物理与碰撞载体。
 */
public final class NavigationMovementExecutor {
    private static final float ARRIVAL_EPSILON = 1.0E-3f;

    private static final int STUCK_TICK_LIMIT = 20;

    private NavigationAgent agent;

    private NavigationPath path;

    private int segmentIndex;

    private int pointIndex;

    private boolean finished;

    private boolean stuck;

    private int stuckTicks;

    public void start(NavigationAgent agent, NavigationPath path) {
        if (agent == null || path == null)
            throw new IllegalArgumentException("Movement executor input cannot be null");

        if (path.isEmpty())
            throw new IllegalArgumentException("Movement executor requires a non-empty path");

        this.agent = agent;
        this.path = path;
        this.segmentIndex = 0;
        this.pointIndex = 0;
        this.finished = false;
        this.stuck = false;
        this.stuckTicks = 0;
    }

    public boolean active() {
        return agent != null && path != null && !finished;
    }

    public boolean finished() {
        return finished;
    }

    public boolean stuck() {
        return stuck;
    }

    public NavigationPath path() {
        return path;
    }

    public int segmentIndex() {
        return segmentIndex;
    }

    public int pointIndex() {
        return pointIndex;
    }

    public boolean traversing() {
        if (path == null || segmentIndex >= path.segments().size())
            return false;

        return path.segments().get(segmentIndex).type() == NavigationSegmentType.TRAVERSAL;
    }

    /**
     * 当前正在前往的路径点。
     */
    public NavigationPoint target() {
        if (path == null)
            return null;

        var segments = path.segments();

        if (segmentIndex >= segments.size())
            return null;

        var points = segments.get(segmentIndex).points();

        return points.get(Math.min(pointIndex + 1, points.size() - 1));
    }

    public void tick(float speed, float deltaSeconds) {
        if (!active() || speed <= 0.0f || deltaSeconds <= 0.0f)
            return;

        var startPosition = agent.position();
        var remaining = speed * deltaSeconds;
        var guard = 0;

        while (remaining > 0.0f && !finished && guard++ < 64) {
            var segments = path.segments();

            if (segmentIndex >= segments.size()) {
                finished = true;

                break;
            }

            var points = segments.get(segmentIndex).points();

            if (pointIndex >= points.size() - 1) {
                segmentIndex++;
                pointIndex = 0;

                continue;
            }

            var target = points.get(pointIndex + 1);
            var position = agent.position();
            var distance = position.distance(target);

            if (distance <= ARRIVAL_EPSILON) {
                pointIndex++;

                continue;
            }

            var step = Math.min(remaining, distance);
            var ratio = step / distance;

            agent.setPosition(position.lerp(target, ratio));

            remaining -= step;

            if (step >= distance - ARRIVAL_EPSILON)
                pointIndex++;
        }

        var moved = agent.position().distance(startPosition);

        if (moved <= 1.0E-4f) {
            stuckTicks++;

            if (stuckTicks >= STUCK_TICK_LIMIT) {
                stuck = true;
                finished = true;
            }
        } else
            stuckTicks = 0;
    }

    public void cancel() {
        finished = true;
        path = null;
        agent = null;
    }
}
