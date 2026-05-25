package com.learn.concurrency.synchronization;

import java.util.concurrent.*;

/**
 * TOPIC: Synchronization & Visibility
 * Covers: race conditions, synchronized, volatile, wait/notify
 */
public class SynchronizationDemo {

    // ─── 1. Race Condition (BROKEN — for illustration) ────────────────────────
    static class UnsafeCounter {
        private int count = 0;

        public void increment() {
            count++;
        } // NOT atomic: read → increment → write

        public int getCount() {
            return count;
        }
    }

    // ─── 2. synchronized method (FIXED) ───────────────────────────────────────
    static class SynchronizedCounter {
        private int count = 0;

        public synchronized void increment() {
            count++;
        }

        public synchronized int getCount() {
            return count;
        }
    }

    // ─── 3. synchronized block (more granular) ────────────────────────────────
    static class BlockSynchronizedCounter {
        private int count = 0;
        private final Object lock = new Object(); // dedicated lock object

        public void increment() {
            // only the critical section is locked
            synchronized (lock) {
                count++;
            }
        }

        public int getCount() {
            synchronized (lock) {
                return count;
            }
        }
    }

    // ─── 4. volatile — visibility without mutual exclusion ────────────────────
    static class VolatileFlag {
        private volatile boolean running = true; // changes are immediately visible to all threads

        public void stop() {
            running = false;
        }

        public boolean isRunning() {
            return running;
        }
    }

    // ─── 5. Producer-Consumer with wait/notify ────────────────────────────────
    static class BoundedBuffer {
        private final int[] buffer;
        private int count = 0, writeIdx = 0, readIdx = 0;
        private final int capacity;

        BoundedBuffer(int capacity) {
            this.capacity = capacity;
            this.buffer = new int[capacity];
        }

        // Producer calls this
        public synchronized void produce(int value) throws InterruptedException {
            while (count == capacity) {
                System.out.println("[Producer] Buffer full, waiting...");
                wait(); // releases lock, suspends thread
            }
            buffer[writeIdx] = value;
            writeIdx = (writeIdx + 1) % capacity;
            count++;
            System.out.printf("[Producer] Produced: %d (count=%d)%n", value, count);
            notifyAll(); // wake up waiting consumers
        }

        // Consumer calls this
        public synchronized int consume() throws InterruptedException {
            while (count == 0) {
                System.out.println("[Consumer] Buffer empty, waiting...");
                wait();
            }
            int value = buffer[readIdx];
            readIdx = (readIdx + 1) % capacity;
            count--;
            System.out.printf("[Consumer] Consumed: %d (count=%d)%n", value, count);
            notifyAll(); // wake up waiting producers
            return value;
        }
    }

    // ─── Demo Runners ──────────────────────────────────────────────────────────

    static void demoRaceCondition() throws InterruptedException {
        System.out.println("\n=== Race Condition Demo ===");
        UnsafeCounter unsafe = new UnsafeCounter();
        SynchronizedCounter safe = new SynchronizedCounter();
        BlockSynchronizedCounter block = new BlockSynchronizedCounter();

        int THREADS = 10, OPS = 1000;
        CountDownLatch latch = new CountDownLatch(THREADS * 3);

        for (int i = 0; i < THREADS; i++) {
            new Thread(() -> {
                for (int j = 0; j < OPS; j++) unsafe.increment();
                latch.countDown();
            }).start();
            new Thread(() -> {
                for (int j = 0; j < OPS; j++) safe.increment();
                latch.countDown();
            }).start();
            new Thread(() -> {
                for (int j = 0; j < OPS; j++) block.increment();
                latch.countDown();
            }).start();
        }

        latch.await();
        System.out.printf("Expected: %d%n", THREADS * OPS);
        System.out.printf("UnsafeCounter (race condition): %d ← likely wrong!%n", unsafe.getCount());
        System.out.printf("SynchronizedCounter: %d ← always correct%n", safe.getCount());
        System.out.printf("BlockSynchronizedCounter: %d ← always correct%n", block.getCount());
    }

    static void demoVolatile() throws InterruptedException {
        System.out.println("\n=== Volatile Flag Demo ===");
        VolatileFlag flag = new VolatileFlag();

        Thread worker = new Thread(() -> {
            int i = 0;
            while (flag.isRunning()) {
                i++;
            } // reads volatile each iteration
            System.out.println("[Worker] stopped after " + i + " iterations");
        });

        worker.start();
        Thread.sleep(100);
        System.out.println("[Main] Setting running = false");
        flag.stop();
        worker.join();
        System.out.println("[Main] Worker stopped.");
    }

    static void demoProducerConsumer() throws InterruptedException {
        System.out.println("\n=== Producer-Consumer with wait/notify ===");
        BoundedBuffer buffer = new BoundedBuffer(3);

        Thread producer = new Thread(() -> {
            try {
                for (int i = 1; i <= 6; i++) {
                    buffer.produce(i);
                    Thread.sleep(50);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "Producer");

        Thread consumer = new Thread(() -> {
            try {
                for (int i = 0; i < 6; i++) {
                    buffer.consume();
                    Thread.sleep(150); // slower consumer → buffer will fill up
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "Consumer");

        consumer.start();
        producer.start();
        producer.join();
        consumer.join();
        System.out.println("Producer-Consumer complete!");
    }

    public static void main(String[] args) throws Exception {
        demoRaceCondition();
        demoVolatile();
        demoProducerConsumer();
    }
}
