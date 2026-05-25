package com.learn.concurrency.memory_model;

import java.util.concurrent.*;
import java.util.concurrent.locks.*;

/**
 * TOPIC: Common Concurrency Problems
 * Covers: Deadlock (detect & fix), Livelock, Starvation
 */
public class DeadlockDemo {

    // ─── 1. Deadlock — BROKEN (for illustration) ──────────────────────────────
    static class BankAccountDeadlock {
        final int id;
        int balance;

        BankAccountDeadlock(int id, int balance) {
            this.id = id;
            this.balance = balance;
        }

        // ❌ This can deadlock!
        // T1: transfer(A→B) locks A, waits for B
        // T2: transfer(B→A) locks B, waits for A
        synchronized void transferBroken(BankAccountDeadlock to, int amount) throws InterruptedException {
            synchronized (to) {
                Thread.sleep(10); // simulate work
                balance -= amount;
                to.balance += amount;
            }
        }
    }

    // ─── 2. Fix 1: Always lock in consistent order ─────────────────────────────
    static class BankAccountFixed1 {
        final int id;
        int balance;

        BankAccountFixed1(int id, int balance) {
            this.id = id;
            this.balance = balance;
        }

        // ✅ Lock by account ID order — consistent across all threads
        static void transfer(BankAccountFixed1 from, BankAccountFixed1 to, int amount) {
            // Determine lock order by ID
            BankAccountFixed1 first  = from.id < to.id ? from : to;
            BankAccountFixed1 second = from.id < to.id ? to   : from;

            synchronized (first) {
                synchronized (second) {
                    from.balance -= amount;
                    to.balance   += amount;
                    System.out.printf("[Fixed1] Transferred %d: Account-%d(%d) → Account-%d(%d)%n",
                            amount, from.id, from.balance, to.id, to.balance);
                }
            }
        }
    }

    // ─── 3. Fix 2: tryLock with timeout ───────────────────────────────────────
    static class BankAccountFixed2 {
        final int id;
        int balance;
        final ReentrantLock lock = new ReentrantLock();

        BankAccountFixed2(int id, int balance) {
            this.id = id;
            this.balance = balance;
        }

        // ✅ tryLock with timeout — never blocks forever
        static boolean transfer(BankAccountFixed2 from, BankAccountFixed2 to, int amount) throws InterruptedException {
            long deadline = System.currentTimeMillis() + 500; // 500ms timeout

            while (System.currentTimeMillis() < deadline) {
                if (from.lock.tryLock(50, TimeUnit.MILLISECONDS)) {
                    try {
                        if (to.lock.tryLock(50, TimeUnit.MILLISECONDS)) {
                            try {
                                from.balance -= amount;
                                to.balance   += amount;
                                System.out.printf("[Fixed2] Transferred %d: A%d(%d) → A%d(%d)%n",
                                        amount, from.id, from.balance, to.id, to.balance);
                                return true;
                            } finally {
                                to.lock.unlock();
                            }
                        }
                    } finally {
                        from.lock.unlock();
                    }
                }
                Thread.sleep(10 + (long)(Math.random() * 20)); // back-off before retry
            }
            System.out.println("[Fixed2] Transfer timed out — retrying later");
            return false;
        }
    }

    // ─── 4. Starvation — fair lock ────────────────────────────────────────────
    static void demoStarvationFix() throws InterruptedException {
        System.out.println("\n=== Starvation Fix: Fair Lock ===");

        // Unfair lock (default) — no guarantee of order, high-priority threads may starve others
        ReentrantLock unfairLock = new ReentrantLock(false);

        // Fair lock — threads acquire in FIFO order (prevents starvation)
        ReentrantLock fairLock = new ReentrantLock(true);

        CountDownLatch done = new CountDownLatch(5);
        for (int i = 1; i <= 5; i++) {
            final int threadId = i;
            new Thread(() -> {
                fairLock.lock();
                try {
                    System.out.printf("[Thread-%d] Acquired fair lock%n", threadId);
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    fairLock.unlock();
                    done.countDown();
                }
            }).start();
        }
        done.await();
        System.out.println("Fair lock ensures FIFO ordering — no starvation.");
    }

    // ─── 5. Detect deadlock at runtime ────────────────────────────────────────
    static void demoDeadlockDetection() {
        System.out.println("\n=== Deadlock Detection (ThreadMXBean) ===");

        java.lang.management.ThreadMXBean tmx =
                java.lang.management.ManagementFactory.getThreadMXBean();

        long[] deadlocked = tmx.findDeadlockedThreads();
        if (deadlocked != null) {
            System.out.println("DEADLOCKED THREADS FOUND:");
            java.lang.management.ThreadInfo[] infos = tmx.getThreadInfo(deadlocked, true, true);
            for (java.lang.management.ThreadInfo info : infos) {
                System.out.println("  " + info.getThreadName() +
                        " waiting for: " + info.getLockName());
            }
        } else {
            System.out.println("No deadlocks detected (good!)");
        }

        System.out.println("Tip: Schedule this check periodically in production to detect deadlocks.");
    }

    public static void main(String[] args) throws Exception {
        System.out.println("=== Deadlock & Common Problems Demo ===");

        // ── Demo Deadlock Detection (no actual deadlock created — it would hang!) ──
        System.out.println("\n=== Consistent Lock Ordering Fix ===");
        BankAccountFixed1 a1 = new BankAccountFixed1(1, 1000);
        BankAccountFixed1 a2 = new BankAccountFixed1(2, 1000);

        CountDownLatch latch = new CountDownLatch(2);
        // T1: A→B, T2: B→A — with consistent ordering, no deadlock!
        new Thread(() -> {
            for (int i = 0; i < 5; i++) BankAccountFixed1.transfer(a1, a2, 10);
            latch.countDown();
        }).start();

        new Thread(() -> {
            for (int i = 0; i < 5; i++) BankAccountFixed1.transfer(a2, a1, 5);
            latch.countDown();
        }).start();

        latch.await();
        System.out.printf("Final balances: A1=%d, A2=%d%n", a1.balance, a2.balance);

        // ── Demo tryLock fix ──
        System.out.println("\n=== tryLock Timeout Fix ===");
        BankAccountFixed2 b1 = new BankAccountFixed2(1, 1000);
        BankAccountFixed2 b2 = new BankAccountFixed2(2, 1000);

        CountDownLatch latch2 = new CountDownLatch(2);
        new Thread(() -> {
            try {
                for (int i = 0; i < 5; i++) BankAccountFixed2.transfer(b1, b2, 10);
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            latch2.countDown();
        }).start();

        new Thread(() -> {
            try {
                for (int i = 0; i < 5; i++) BankAccountFixed2.transfer(b2, b1, 5);
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            latch2.countDown();
        }).start();

        latch2.await();
        System.out.printf("Final balances: B1=%d, B2=%d%n", b1.balance, b2.balance);

        demoStarvationFix();
        demoDeadlockDetection();
    }
}
