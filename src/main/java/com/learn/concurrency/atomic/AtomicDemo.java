package com.learn.concurrency.atomic;

import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * TOPIC: Atomic Variables
 * Covers: AtomicInteger, AtomicLong, AtomicReference, LongAdder, CAS
 */
public class AtomicDemo {

    // ─── 1. AtomicInteger basics ───────────────────────────────────────────────
    static void demoAtomicInteger() throws InterruptedException {
        System.out.println("\n=== AtomicInteger Demo ===");

        AtomicInteger counter = new AtomicInteger(0);

        System.out.println("Initial: " + counter.get());
        System.out.println("incrementAndGet (++i): " + counter.incrementAndGet()); // 1
        System.out.println("getAndIncrement (i++): " + counter.getAndIncrement()); // 1, now 2
        System.out.println("addAndGet(+5):         " + counter.addAndGet(5));       // 7
        System.out.println("getAndAdd(-3):         " + counter.getAndAdd(-3));      // 7, now 4

        // CAS — Compare And Set (atomic)
        boolean swapped = counter.compareAndSet(4, 100); // if current==4, set to 100
        System.out.println("CAS(4→100) success: " + swapped + " | value: " + counter.get());

        boolean failed = counter.compareAndSet(4, 200); // if current==4 (it's 100 now!)
        System.out.println("CAS(4→200) success: " + failed + " | value: " + counter.get());

        // Thread-safe counting
        AtomicInteger sharedCounter = new AtomicInteger(0);
        int THREADS = 10, OPS = 1000;
        CountDownLatch latch = new CountDownLatch(THREADS);

        for (int i = 0; i < THREADS; i++) {
            new Thread(() -> {
                for (int j = 0; j < OPS; j++) sharedCounter.incrementAndGet();
                latch.countDown();
            }).start();
        }
        latch.await();
        System.out.printf("Expected: %d | Atomic result: %d%n", THREADS * OPS, sharedCounter.get());
    }

    // ─── 2. LongAdder — high-contention counter ────────────────────────────────
    static void demoLongAdder() throws InterruptedException {
        System.out.println("\n=== LongAdder Demo (better under contention) ===");

        LongAdder adder = new LongAdder();
        // LongAdder maintains separate cells per thread → less contention
        // Only combines them at sum() time

        int THREADS = 20, OPS = 10_000;
        CountDownLatch latch = new CountDownLatch(THREADS);

        long start = System.nanoTime();
        for (int i = 0; i < THREADS; i++) {
            new Thread(() -> {
                for (int j = 0; j < OPS; j++) adder.increment();
                latch.countDown();
            }).start();
        }
        latch.await();
        long elapsed = System.nanoTime() - start;

        System.out.printf("LongAdder result: %d (expected %d)%n", adder.sum(), (long) THREADS * OPS);
        System.out.printf("Time: %.2f ms%n", elapsed / 1_000_000.0);
    }

    // ─── 3. AtomicReference — lock-free object updates ────────────────────────
    static class Config {
        final String host;
        final int    port;
        Config(String host, int port) { this.host = host; this.port = port; }

        @Override public String toString() { return host + ":" + port; }
    }

    static void demoAtomicReference() throws InterruptedException {
        System.out.println("\n=== AtomicReference Demo ===");

        AtomicReference<Config> configRef = new AtomicReference<>(new Config("localhost", 8080));
        System.out.println("Initial config: " + configRef.get());

        // Atomically swap config (hot-reload pattern)
        Config oldConfig = configRef.get();
        Config newConfig = new Config("prod-server", 443);
        boolean updated = configRef.compareAndSet(oldConfig, newConfig);
        System.out.println("Updated: " + updated + " | Config: " + configRef.get());

        // updateAndGet — functional atomic update
        configRef.updateAndGet(c -> new Config(c.host + "-2", c.port));
        System.out.println("After updateAndGet: " + configRef.get());
    }

    // ─── 4. Lock-free stack using AtomicReference ──────────────────────────────
    static class LockFreeStack<T> {
        private static class Node<T> {
            final T      value;
            final Node<T> next;
            Node(T value, Node<T> next) { this.value = value; this.next = next; }
        }

        private final AtomicReference<Node<T>> top = new AtomicReference<>();

        public void push(T value) {
            Node<T> newNode;
            do {
                newNode = new Node<>(value, top.get()); // read current top
            } while (!top.compareAndSet(newNode.next, newNode)); // retry if changed
        }

        public T pop() {
            Node<T> current;
            do {
                current = top.get();
                if (current == null) return null;
            } while (!top.compareAndSet(current, current.next));
            return current.value;
        }
    }

    static void demoLockFreeStack() throws InterruptedException {
        System.out.println("\n=== Lock-Free Stack Demo ===");
        LockFreeStack<Integer> stack = new LockFreeStack<>();

        // Push from multiple threads
        int THREADS = 5;
        CountDownLatch pushLatch = new CountDownLatch(THREADS);
        for (int i = 0; i < THREADS; i++) {
            final int threadId = i;
            new Thread(() -> {
                for (int j = 0; j < 3; j++) stack.push(threadId * 10 + j);
                pushLatch.countDown();
            }).start();
        }
        pushLatch.await();

        // Pop all
        System.out.print("Stack contents: ");
        Integer val;
        while ((val = stack.pop()) != null) System.out.print(val + " ");
        System.out.println();
    }

    // ─── 5. AtomicStampedReference — solves ABA problem ──────────────────────
    static void demoABAFix() {
        System.out.println("\n=== ABA Problem & AtomicStampedReference Demo ===");

        AtomicStampedReference<Integer> ref = new AtomicStampedReference<>(1, 0);

        int[] stampHolder = new int[1];
        Integer initialValue = ref.get(stampHolder);
        int    initialStamp  = stampHolder[0];

        System.out.println("Initial: value=" + initialValue + " stamp=" + initialStamp);

        // Simulate ABA: change 1→2→1 (same value, but different version)
        ref.compareAndSet(1, 2, 0, 1); // v=1,stamp=0 → v=2,stamp=1
        ref.compareAndSet(2, 1, 1, 2); // v=2,stamp=1 → v=1,stamp=2

        Integer currentValue = ref.get(stampHolder);
        System.out.println("After ABA: value=" + currentValue + " stamp=" + stampHolder[0]);

        // Old CAS would succeed (sees value 1) but stamped CAS correctly fails
        boolean casResult = ref.compareAndSet(initialValue, 99, initialStamp, initialStamp + 1);
        System.out.println("Stale CAS with old stamp: " + casResult + " (correctly rejected)");
    }

    public static void main(String[] args) throws Exception {
        demoAtomicInteger();
        demoLongAdder();
        demoAtomicReference();
        demoLockFreeStack();
        demoABAFix();
    }
}
