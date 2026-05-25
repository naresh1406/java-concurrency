package com.learn.concurrency.virtual_threads;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.locks.ReentrantLock;

/**
 * TOPIC: Virtual Threads (Java 21)
 * Covers: Creating virtual threads, VT vs Platform threads, pinning, structured concurrency
 */
public class VirtualThreadsDemo {

    // ─── 1. Creating virtual threads ──────────────────────────────────────────
    static void demoCreation() throws InterruptedException {
        System.out.println("\n=== Virtual Thread Creation ===");

        // Way 1: Thread.ofVirtual()
        Thread vt1 = Thread.ofVirtual()
                .name("my-virtual-thread")
                .start(() -> System.out.println("VT1: " + Thread.currentThread() + " | virtual=" + Thread.currentThread().isVirtual()));
        vt1.join();

        // Way 2: Thread.startVirtualThread()
        Thread vt2 = Thread.startVirtualThread(() ->
                System.out.println("VT2: running on carrier " + Thread.currentThread().getName()));
        vt2.join();

        // Way 3: ExecutorService (recommended for many tasks)
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            exec.submit(() -> System.out.println("VT3: via executor"));
        } // auto-shutdown + await
    }

    // ─── 2. Scale: 100,000 virtual threads vs platform threads ────────────────
    static void demoScale() throws Exception {
        System.out.println("\n=== Scale Demo: 100K Virtual Threads ===");
        int TASK_COUNT = 100_000;
        long sleepMs   = 100; // simulate I/O wait

        // Platform threads — would need 100K OS threads (OOM or very slow)
        // We test with a fixed pool instead
        System.out.println("Platform thread pool (1000 threads):");
        long ptStart = System.currentTimeMillis();
        try (ExecutorService platformPool = Executors.newFixedThreadPool(1000)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < TASK_COUNT; i++) {
                futures.add(platformPool.submit(() -> {
                    Thread.sleep(sleepMs);
                    return null;
                }));
            }
            for (Future<?> f : futures) f.get();
        }
        long ptElapsed = System.currentTimeMillis() - ptStart;
        System.out.printf("  Time: %dms%n", ptElapsed);

        // Virtual threads — one per task, JVM handles scheduling
        System.out.println("Virtual threads (one per task):");
        long vtStart = System.currentTimeMillis();
        try (ExecutorService vtPool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < TASK_COUNT; i++) {
                futures.add(vtPool.submit(() -> {
                    Thread.sleep(sleepMs);
                    return null;
                }));
            }
            for (Future<?> f : futures) f.get();
        }
        long vtElapsed = System.currentTimeMillis() - vtStart;
        System.out.printf("  Time: %dms%n", vtElapsed);
        System.out.printf("Virtual threads were %.1fx faster for I/O-bound tasks!%n",
                (double) ptElapsed / vtElapsed);
    }

    // ─── 3. Pinning problem — synchronized pins VT to carrier ─────────────────
    static void demoPinning() throws InterruptedException {
        System.out.println("\n=== Pinning Demo: synchronized vs ReentrantLock ===");
        System.out.println("(With virtual threads, ReentrantLock is preferred over synchronized)");

        Object monitor = new Object();
        ReentrantLock lock = new ReentrantLock();

        // ❌ synchronized — pins the virtual thread to its carrier during sleep
        Thread syncVT = Thread.ofVirtual().name("pinned-vt").start(() -> {
            synchronized (monitor) {
                System.out.println("[Pinned VT] Inside synchronized — carrier thread is PINNED");
                try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                System.out.println("[Pinned VT] Released synchronized block");
            }
        });

        // ✅ ReentrantLock — virtual thread can unmount from carrier during sleep
        Thread lockVT = Thread.ofVirtual().name("unpinned-vt").start(() -> {
            lock.lock();
            try {
                System.out.println("[Unpinned VT] Inside ReentrantLock — carrier thread is FREE during sleep");
                try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                System.out.println("[Unpinned VT] Released ReentrantLock");
            } finally {
                lock.unlock();
            }
        });

        syncVT.join();
        lockVT.join();
        System.out.println("Recommendation: Use ReentrantLock in virtual-thread-heavy code.");
    }

    // ─── 4. ThreadLocal with virtual threads ─────────────────────────────────
    static void demoThreadLocal() throws InterruptedException {
        System.out.println("\n=== ThreadLocal with Virtual Threads ===");

        ThreadLocal<String> requestId = new ThreadLocal<>();

        // With virtual threads, ThreadLocal still works but:
        // - Virtual threads are cheap — don't pool them, so ThreadLocal "caching" is wasteful
        // - Prefer ScopedValue (Java 21 preview) for better performance
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 1; i <= 3; i++) {
                final int reqId = i;
                exec.submit(() -> {
                    requestId.set("REQ-" + reqId);
                    System.out.println("Processing: " + requestId.get() +
                            " on virtual=" + Thread.currentThread().isVirtual());
                    // Always clean up to avoid memory leaks (though VTs are short-lived)
                    requestId.remove();
                });
            }
        }
    }

    // ─── 5. Virtual threads for I/O simulation ────────────────────────────────
    static String simulateHttpCall(int id) throws InterruptedException {
        Thread.sleep(200); // simulates blocking I/O (HTTP, DB query)
        return "Response-" + id;
    }

    static void demoIOBound() throws Exception {
        System.out.println("\n=== Virtual Threads for I/O-Bound Tasks ===");

        int REQUESTS = 20;

        System.out.println("Sending " + REQUESTS + " simulated HTTP requests concurrently...");
        long start = System.currentTimeMillis();

        List<Future<String>> futures = new ArrayList<>();
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 1; i <= REQUESTS; i++) {
                final int reqId = i;
                futures.add(exec.submit(() -> simulateHttpCall(reqId)));
            }
            for (Future<String> f : futures) {
                System.out.println("  Got: " + f.get());
            }
        }

        long elapsed = System.currentTimeMillis() - start;
        System.out.printf("All %d requests done in %dms (each 200ms, ran concurrently → ~200ms total)%n",
                REQUESTS, elapsed);
    }

    // ─── 6. Virtual thread info ────────────────────────────────────────────────
    static void demoVTInfo() throws InterruptedException {
        System.out.println("\n=== Virtual Thread Metadata ===");

        Thread vt = Thread.ofVirtual().name("info-demo").start(() -> {
            Thread t = Thread.currentThread();
            System.out.println("Name:      " + t.getName());
            System.out.println("isVirtual: " + t.isVirtual());
            System.out.println("isDaemon:  " + t.isDaemon()); // virtual threads are always daemon
            System.out.println("State:     " + t.getState());
            // Thread group is the "VirtualThreads" group
        });
        vt.join();
    }

    public static void main(String[] args) throws Exception {
        demoCreation();
        demoVTInfo();
        demoPinning();
        demoThreadLocal();
        demoIOBound();
        demoScale(); // put last since it's the heavy benchmark
    }
}
