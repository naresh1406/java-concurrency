package com.learn.concurrency.executors;

import java.util.*;
import java.util.concurrent.*;

/**
 * TOPIC: Executor Framework
 * Covers: ExecutorService, ThreadPoolExecutor, ScheduledExecutor, Future
 */
public class ExecutorDemo {

    // ─── 1. Basic ExecutorService usage ───────────────────────────────────────
    static void demoFixedThreadPool() throws InterruptedException {
        System.out.println("\n=== Fixed Thread Pool Demo ===");

        ExecutorService pool = Executors.newFixedThreadPool(3);

        for (int i = 1; i <= 7; i++) {
            final int taskId = i;
            pool.execute(() -> { // fire and forget
                System.out.printf("[Task-%d] Running on %s%n", taskId, Thread.currentThread().getName());
                try { Thread.sleep(200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                System.out.printf("[Task-%d] Done%n", taskId);
            });
        }

        pool.shutdown(); // stops accepting new tasks
        boolean finished = pool.awaitTermination(5, TimeUnit.SECONDS);
        System.out.println("All tasks finished: " + finished);
    }

    // ─── 2. submit() + Future ─────────────────────────────────────────────────
    static void demoFutures() throws Exception {
        System.out.println("\n=== Future Demo ===");
        ExecutorService pool = Executors.newFixedThreadPool(4);

        // Submit multiple tasks, collect futures
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            final int id = i;
            futures.add(pool.submit(() -> {
                Thread.sleep(id * 100L); // tasks finish at different times
                return "Result-" + id;
            }));
        }

        // Collect results (blocks if not ready)
        for (Future<String> f : futures) {
            try {
                System.out.println("Got: " + f.get(2, TimeUnit.SECONDS));
            } catch (TimeoutException e) {
                System.out.println("Task timed out!");
                f.cancel(true);
            } catch (ExecutionException e) {
                System.out.println("Task failed: " + e.getCause().getMessage());
            }
        }

        pool.shutdown();
    }

    // ─── 3. invokeAll / invokeAny ─────────────────────────────────────────────
    static void demoInvokeAllAny() throws Exception {
        System.out.println("\n=== invokeAll / invokeAny Demo ===");
        ExecutorService pool = Executors.newFixedThreadPool(4);

        List<Callable<String>> tasks = List.of(
                () -> { Thread.sleep(300); return "Fast task (300ms)"; },
                () -> { Thread.sleep(100); return "Fastest task (100ms)"; },
                () -> { Thread.sleep(500); return "Slow task (500ms)"; }
        );

        // invokeAll: wait for ALL tasks to complete
        System.out.println("--- invokeAll ---");
        List<Future<String>> results = pool.invokeAll(tasks);
        for (Future<String> f : results) {
            System.out.println("  " + f.get());
        }

        // invokeAny: return result of FIRST completed task
        System.out.println("--- invokeAny ---");
        String first = pool.invokeAny(tasks); // fastest task wins
        System.out.println("  First completed: " + first);

        pool.shutdown();
    }

    // ─── 4. Custom ThreadPoolExecutor ─────────────────────────────────────────
    static void demoCustomThreadPool() throws InterruptedException {
        System.out.println("\n=== Custom ThreadPoolExecutor Demo ===");

        // Custom thread factory with named threads
        ThreadFactory namedFactory = new ThreadFactory() {
            private int counter = 0;
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "custom-worker-" + counter++);
                t.setDaemon(false);
                return t;
            }
        };

        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                2,                              // corePoolSize — always kept alive
                5,                              // maximumPoolSize — max threads under load
                30L, TimeUnit.SECONDS,          // keepAliveTime — idle thread TTL
                new ArrayBlockingQueue<>(10),   // bounded work queue
                namedFactory,                   // custom thread names
                new ThreadPoolExecutor.CallerRunsPolicy() // rejection: caller runs it
        );

        // Monitor pool stats
        for (int i = 0; i < 8; i++) {
            final int id = i;
            executor.submit(() -> {
                System.out.printf("[Task-%d] pool=%d active=%d queue=%d%n",
                        id,
                        executor.getPoolSize(),
                        executor.getActiveCount(),
                        executor.getQueue().size());
                try { Thread.sleep(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            });
        }

        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);
        System.out.println("Total tasks completed: " + executor.getCompletedTaskCount());
    }

    // ─── 5. ScheduledExecutorService ──────────────────────────────────────────
    static void demoScheduled() throws InterruptedException {
        System.out.println("\n=== Scheduled Executor Demo ===");
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);

        // One-shot delay
        scheduler.schedule(
                () -> System.out.println("[Scheduled] One-shot after 200ms delay"),
                200, TimeUnit.MILLISECONDS
        );

        // Fixed rate — executes every 300ms regardless of task duration
        ScheduledFuture<?> fixedRate = scheduler.scheduleAtFixedRate(
                () -> System.out.println("[FixedRate] tick at " + System.currentTimeMillis() % 10000),
                0, 300, TimeUnit.MILLISECONDS
        );

        // Fixed delay — waits 200ms AFTER each task completes
        ScheduledFuture<?> fixedDelay = scheduler.scheduleWithFixedDelay(
                () -> System.out.println("[FixedDelay] tick"),
                0, 200, TimeUnit.MILLISECONDS
        );

        Thread.sleep(1000);
        fixedRate.cancel(false);
        fixedDelay.cancel(false);
        scheduler.shutdown();
        System.out.println("Scheduler stopped.");
    }

    // ─── 6. Exception handling in executors ───────────────────────────────────
    static void demoExceptionHandling() throws Exception {
        System.out.println("\n=== Exception Handling in Executors ===");
        ExecutorService pool = Executors.newFixedThreadPool(2);

        // submit() — exceptions are wrapped in Future, not thrown immediately
        Future<?> f = pool.submit(() -> {
            throw new RuntimeException("Task blew up!");
        });

        try {
            f.get(); // exception surfaces HERE
        } catch (ExecutionException e) {
            System.out.println("Caught from Future.get(): " + e.getCause().getMessage());
        }

        // execute() with uncaught exception handler
        Thread.setDefaultUncaughtExceptionHandler((t, e) ->
                System.out.println("Uncaught in " + t.getName() + ": " + e.getMessage()));

        pool.execute(() -> { throw new RuntimeException("execute() exception"); });

        pool.shutdown();
        pool.awaitTermination(2, TimeUnit.SECONDS);
    }

    public static void main(String[] args) throws Exception {
        demoFixedThreadPool();
        demoFutures();
        demoInvokeAllAny();
        demoCustomThreadPool();
        demoScheduled();
        demoExceptionHandling();
    }
}
