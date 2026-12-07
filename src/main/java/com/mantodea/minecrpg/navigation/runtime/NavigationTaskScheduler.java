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
 */
public final class NavigationTaskScheduler implements AutoCloseable {
    private final ExecutorService executor;

    private final NavigationMainThreadDispatcher dispatcher;

    private final NavigationBuildPipeline pipeline = new NavigationBuildPipeline();

    private final AtomicLong sequence = new AtomicLong();

    private final ConcurrentHashMap<Long, Future<?>> futures = new ConcurrentHashMap<>();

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
        return submitBuild(request, onSuccess, error -> {});
    }

    public NavigationTaskHandle submitBuild(
        NavigationBuildRequest request,
        Consumer<NavigationBuildResult> onSuccess,
        Consumer<Throwable> onFailure
    ) {
        if (request == null || onSuccess == null)
            throw new IllegalArgumentException("Build task input cannot be null");

        var id = sequence.incrementAndGet();
        var futureReference = new AtomicReference<Future<?>>();
        var handle = new NavigationTaskHandle(id, "build", () -> cancel(futureReference));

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

                var stale = isStale(request.snapshot().geometryVersion());
                var result = new NavigationBuildResult(tile, stale, request.requestVersion());

                dispatcher.execute(() -> onSuccess.accept(result));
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
        if (request == null || onSuccess == null)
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

                dispatcher.execute(() -> onSuccess.accept(result));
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
