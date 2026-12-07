package com.mantodea.minecrpg.navigation.runtime;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import com.mantodea.minecrpg.navigation.build.NavigationBuildPipeline;
import com.mantodea.minecrpg.navigation.query.NavigationQuery;

/**
 * 导航任务调度器。
 *
 * 迁移文档 6.2：独立线程池、异步构建与寻路、任务取消、主线程发布。
 * 任务参数全部为不可变对象，后台线程不接触 Minecraft World。
 *
 * 整改 N-06：
 * - 过期（几何版本变化）或已被更新请求取代的结果不进入成功回调；
 * - 取消的任务在后台被中断，且不会发布结果；
 * - 发布前在主线程再校验一次版本，避免旧结果覆盖新结果。
 */
public final class NavigationTaskScheduler implements AutoCloseable {
    private final ExecutorService executor;

    private final NavigationMainThreadDispatcher dispatcher;

    private final NavigationBuildPipeline pipeline = new NavigationBuildPipeline();

    private final AtomicLong sequence = new AtomicLong();

    private final ConcurrentHashMap<Long, Future<?>> futures = new ConcurrentHashMap<>();

    /** 每个 Tile 已提交的最大请求版本，用于判断“旧结果是否已被新请求取代”。 */
    private final ConcurrentHashMap<String, Long> latestRequestVersions = new ConcurrentHashMap<>();

    private final LongSupplier geometryVersionSupplier;

    public NavigationTaskScheduler(int threads, NavigationMainThreadDispatcher dispatcher) {
        this(threads, dispatcher, null);
    }

    public NavigationTaskScheduler(
        int threads,
        NavigationMainThreadDispatcher dispatcher,
        LongSupplier geometryVersionSupplier
    ) {
        if (threads <= 0)
            throw new IllegalArgumentException("Navigation worker count must be positive");

        if (dispatcher == null)
            throw new IllegalArgumentException("Main thread dispatcher cannot be null");

        this.dispatcher = dispatcher;
        this.geometryVersionSupplier = geometryVersionSupplier;
        this.executor = Executors.newFixedThreadPool(threads, runnable -> {
            var thread = new Thread(runnable, "minecrpg-navigation-worker");

            thread.setDaemon(true);

            return thread;
        });
    }

    public NavigationTaskHandle submitBuild(
        NavigationBuildRequest request,
        Consumer<NavigationBuildResult> onSuccess
    ) {
        return submitBuild(request, onSuccess, discarded -> {}, error -> {});
    }

    public NavigationTaskHandle submitBuild(
        NavigationBuildRequest request,
        Consumer<NavigationBuildResult> onSuccess,
        Consumer<Throwable> onFailure
    ) {
        return submitBuild(request, onSuccess, discarded -> {}, onFailure);
    }

    /**
     * 提交构建任务。
     *
     * @param onSuccess   仅当结果有效（未过期、未被新请求取代、未取消）时回调
     * @param onDiscarded 结果过期或被取消时回调，调用方可以据此记录/重试
     * @param onFailure   构建异常时回调
     */
    public NavigationTaskHandle submitBuild(
        NavigationBuildRequest request,
        Consumer<NavigationBuildResult> onSuccess,
        Consumer<NavigationBuildResult> onDiscarded,
        Consumer<Throwable> onFailure
    ) {
        if (request == null || onSuccess == null || onDiscarded == null || onFailure == null)
            throw new IllegalArgumentException("Build task input cannot be null");

        var id = sequence.incrementAndGet();
        var key = tileKey(request);
        var futureReference = new AtomicReference<Future<?>>();
        var handle = new NavigationTaskHandle(id, "build", () -> cancel(futureReference));

        latestRequestVersions.merge(key, request.requestVersion(), Math::max);

        var future = executor.submit(() -> {
            try {
                var tile = pipeline.build(
                    request.snapshot(),
                    request.bounds(),
                    request.config(),
                    request.agentProfileId(),
                    request.tileX(),
                    request.tileZ(),
                    request.salt()
                );
                var result = new NavigationBuildResult(tile, false, request.requestVersion());

                dispatcher.execute(() -> {
                    if (handle.cancelled()) {
                        onDiscarded.accept(new NavigationBuildResult(result.tile(), true, result.requestVersion()));

                        return;
                    }

                    var latest = latestRequestVersions.getOrDefault(key, Long.MIN_VALUE);

                    if (request.requestVersion() < latest || isStale(request.snapshot().geometryVersion())) {
                        onDiscarded.accept(new NavigationBuildResult(result.tile(), true, result.requestVersion()));

                        return;
                    }

                    onSuccess.accept(result);
                });
            } catch (NavigationTaskCancelledException cancelled) {
                // 整改 N-06：取消后不发布任何结果。
            } catch (Throwable error) {
                dispatcher.execute(() -> onFailure.accept(error));
            } finally {
                futures.remove(id);
            }
        });

        futureReference.set(future);
        futures.put(id, future);

        return handle;
    }

    public NavigationTaskHandle submitPathQuery(
        NavigationQueryRequest request,
        Consumer<NavigationQueryResult> onSuccess
    ) {
        return submitPathQuery(request, onSuccess, error -> {});
    }

    public NavigationTaskHandle submitPathQuery(
        NavigationQueryRequest request,
        Consumer<NavigationQueryResult> onSuccess,
        Consumer<Throwable> onFailure
    ) {
        if (request == null || onSuccess == null || onFailure == null)
            throw new IllegalArgumentException("Query task input cannot be null");

        var id = sequence.incrementAndGet();
        var futureReference = new AtomicReference<Future<?>>();
        var handle = new NavigationTaskHandle(id, "query", () -> cancel(futureReference));

        var future = executor.submit(() -> {
            try {
                var query = new NavigationQuery(request.mesh());
                var path = query.findPath(
                    request.start(),
                    request.end(),
                    request.extents(),
                    request.filter()
                );
                var result = new NavigationQueryResult(path, request.requestVersion());

                dispatcher.execute(() -> {
                    if (handle.cancelled())
                        return;

                    onSuccess.accept(result);
                });
            } catch (Throwable error) {
                if (handle.cancelled())
                    return;

                dispatcher.execute(() -> onFailure.accept(error));
            } finally {
                futures.remove(id);
            }
        });

        futureReference.set(future);
        futures.put(id, future);

        return handle;
    }

    private String tileKey(NavigationBuildRequest request) {
        return request.agentProfileId() + '\u0000' + request.tileX() + ',' + request.tileZ();
    }

    private boolean isStale(long expectedGeometryVersion) {
        if (geometryVersionSupplier == null)
            return false;

        var current = geometryVersionSupplier.getAsLong();

        return current >= 0 && current != expectedGeometryVersion;
    }

    private void cancel(AtomicReference<Future<?>> reference) {
        var future = reference.get();

        if (future != null)
            future.cancel(true);
    }

    public void cancel(long taskId) {
        var future = futures.remove(taskId);

        if (future != null)
            future.cancel(true);
    }

    public int pendingTasks() {
        return futures.size();
    }

    public void shutdown() {
        executor.shutdownNow();

        try {
            executor.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }

        futures.clear();
    }

    @Override
    public void close() {
        shutdown();
    }
}
