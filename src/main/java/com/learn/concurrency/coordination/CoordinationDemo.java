package com.learn.concurrency.coordination;

import java.util.concurrent.*;

/**
 * TOPIC: Coordination Utilities
 * Covers: CountDownLatch, CyclicBarrier, Semaphore, Phaser, Exchanger
 */
public class CoordinationDemo {

    // ─── 1. CountDownLatch — wait for N events ─────────────────────────────────
    static void demoCountDownLatch() throws InterruptedException {
        System.out.println("\n=== CountDownLatch Demo ===");

        // Pattern: wait for all services to start before proceeding
        int serviceCount = 3;
        CountDownLatch startLatch = new CountDownLatch(serviceCount);

        String[] services = {"DatabaseService", "CacheService", "MessageBroker"};
        for (String service : services) {
            new Thread(() -> {
                try {
                    Thread.sleep((long)(Math.random() * 400 + 100));
                    System.out.println("[" + service + "] Started!");
                    startLatch.countDown(); // signal ready
                } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }, service).start();
        }

        System.out.println("[Main] Waiting for all services to start...");
        startLatch.await(); // blocks until count reaches 0
        System.out.println("[Main] All services ready! Starting application...\n");

        // Pattern: signal multiple threads to start simultaneously
        CountDownLatch startGun = new CountDownLatch(1);
        CountDownLatch finishLine = new CountDownLatch(5);

        for (int i = 1; i <= 5; i++) {
            final int runnerId = i;
            new Thread(() -> {
                try {
                    System.out.println("[Runner-" + runnerId + "] At starting line...");
                    startGun.await(); // all runners wait
                    System.out.println("[Runner-" + runnerId + "] GO!");
                    Thread.sleep((long)(Math.random() * 500));
                    System.out.println("[Runner-" + runnerId + "] Finished!");
                    finishLine.countDown();
                } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }).start();
        }

        Thread.sleep(100); // let all runners reach the line
        System.out.println("[Starter] Ready... Set... FIRE!");
        startGun.countDown(); // release all runners at once
        finishLine.await();
        System.out.println("[Race] All runners finished!");
    }

    // ─── 2. CyclicBarrier — reusable sync point ────────────────────────────────
    static void demoCyclicBarrier() throws Exception {
        System.out.println("\n=== CyclicBarrier Demo (parallel phases) ===");

        int THREADS = 3;
        int PHASES   = 3;

        CyclicBarrier barrier = new CyclicBarrier(THREADS, () -> {
            // This runs when ALL threads reach the barrier (before they proceed)
            System.out.println("    *** All threads completed phase — starting next phase ***");
        });

        for (int t = 1; t <= THREADS; t++) {
            final int threadId = t;
            new Thread(() -> {
                try {
                    for (int phase = 1; phase <= PHASES; phase++) {
                        // Simulate work of varying duration
                        Thread.sleep((long)(Math.random() * 300 + 100));
                        System.out.printf("[Thread-%d] Completed phase %d, waiting at barrier...%n",
                                threadId, phase);
                        barrier.await(); // wait for all threads before next phase
                        System.out.printf("[Thread-%d] Proceeding to phase %d%n",
                                threadId, phase + 1);
                    }
                } catch (BrokenBarrierException | InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }).start();
        }

        // Wait enough time for all phases to complete
        Thread.sleep(4000);
    }

    // ─── 3. Semaphore — resource pool / rate limiting ─────────────────────────
    static void demoSemaphore() throws InterruptedException {
        System.out.println("\n=== Semaphore Demo (connection pool) ===");

        int MAX_CONNECTIONS = 3;
        Semaphore connectionPool = new Semaphore(MAX_CONNECTIONS);

        int CLIENTS = 8;
        CountDownLatch done = new CountDownLatch(CLIENTS);

        for (int i = 1; i <= CLIENTS; i++) {
            final int clientId = i;
            new Thread(() -> {
                try {
                    System.out.printf("[Client-%d] Requesting connection (available: %d)%n",
                            clientId, connectionPool.availablePermits());

                    connectionPool.acquire(); // blocks if no connections available
                    System.out.printf("[Client-%d] Got connection! (available: %d)%n",
                            clientId, connectionPool.availablePermits());

                    Thread.sleep((long)(Math.random() * 300 + 100)); // use connection

                    System.out.printf("[Client-%d] Releasing connection%n", clientId);
                    connectionPool.release(); // return to pool
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }, "Client-" + clientId).start();
        }

        done.await();
        System.out.println("All clients done. Final available permits: " + connectionPool.availablePermits());
    }

    // ─── 4. Semaphore — rate limiter ──────────────────────────────────────────
    static void demoRateLimiter() throws InterruptedException {
        System.out.println("\n=== Semaphore as Rate Limiter (max 2 per batch) ===");

        Semaphore rateLimiter = new Semaphore(2); // allow 2 concurrent
        CountDownLatch done = new CountDownLatch(6);

        for (int i = 1; i <= 6; i++) {
            final int reqId = i;
            new Thread(() -> {
                try {
                    if (rateLimiter.tryAcquire(1, TimeUnit.SECONDS)) {
                        System.out.println("[Request-" + reqId + "] Processing...");
                        Thread.sleep(300);
                        System.out.println("[Request-" + reqId + "] Done");
                        rateLimiter.release();
                    } else {
                        System.out.println("[Request-" + reqId + "] Rejected (rate limit)");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }).start();
        }
        done.await();
    }

    // ─── 5. Phaser — dynamic participant registration ─────────────────────────
    static void demoPhaser() throws InterruptedException {
        System.out.println("\n=== Phaser Demo ===");

        Phaser phaser = new Phaser(1); // register main thread as participant

        // Register and start 3 workers
        for (int i = 1; i <= 3; i++) {
            final int workerId = i;
            phaser.register(); // register new participant
            new Thread(() -> {
                System.out.printf("[Worker-%d] Phase 0: Initializing...%n", workerId);
                sleep(200 * workerId);
                phaser.arriveAndAwaitAdvance(); // arrive + wait for all

                System.out.printf("[Worker-%d] Phase 1: Processing...%n", workerId);
                sleep(100 * workerId);
                phaser.arriveAndAwaitAdvance();

                System.out.printf("[Worker-%d] Phase 2: Finalizing...%n", workerId);
                sleep(50);
                phaser.arriveAndDeregister(); // done — deregister
                System.out.printf("[Worker-%d] Complete!%n", workerId);
            }).start();
        }

        // Main thread drives the phases
        System.out.println("[Main] Waiting at phase 0...");
        phaser.arriveAndAwaitAdvance(); // end of phase 0
        System.out.println("[Main] Phase 1 started");
        phaser.arriveAndAwaitAdvance(); // end of phase 1
        System.out.println("[Main] Phase 2 started");
        phaser.arriveAndDeregister();   // main is done
        System.out.println("[Main] All phases complete!");
    }

    // ─── 6. Exchanger — two threads swap data ─────────────────────────────────
    static void demoExchanger() throws InterruptedException {
        System.out.println("\n=== Exchanger Demo ===");

        Exchanger<String> exchanger = new Exchanger<>();

        Thread thread1 = new Thread(() -> {
            try {
                String myData = "Data from Thread-1";
                System.out.println("[Thread-1] Offering: " + myData);
                String received = exchanger.exchange(myData); // blocks until Thread-2 is ready
                System.out.println("[Thread-1] Received: " + received);
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });

        Thread thread2 = new Thread(() -> {
            try {
                Thread.sleep(200); // arrive a bit later
                String myData = "Data from Thread-2";
                System.out.println("[Thread-2] Offering: " + myData);
                String received = exchanger.exchange(myData);
                System.out.println("[Thread-2] Received: " + received);
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });

        thread1.start();
        thread2.start();
        thread1.join();
        thread2.join();
    }

    static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    public static void main(String[] args) throws Exception {
        demoCountDownLatch();
        demoCyclicBarrier();
        demoSemaphore();
        demoRateLimiter();
        demoPhaser();
        demoExchanger();
    }
}
