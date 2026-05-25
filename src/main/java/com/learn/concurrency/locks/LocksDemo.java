package com.learn.concurrency.locks;

import java.util.concurrent.*;
import java.util.concurrent.locks.*;

/**
 * TOPIC: java.util.concurrent.locks
 * Covers: ReentrantLock, ReadWriteLock, StampedLock, Condition
 */
public class LocksDemo {

    // ─── 1. ReentrantLock — explicit lock with tryLock ─────────────────────────
    static class ReentrantCounter {
        private int count = 0;
        private final ReentrantLock lock = new ReentrantLock();

        public void increment() {
            lock.lock();
            try {
                count++;
            } finally {
                lock.unlock(); // ALWAYS unlock in finally!
            }
        }

        // tryLock — don't block, try or skip
        public boolean tryIncrement() {
            if (lock.tryLock()) {
                try {
                    count++;
                    return true;
                } finally {
                    lock.unlock();
                }
            }
            return false; // lock not available
        }

        public int getCount() { return count; }

        // Fair lock — threads acquire in FIFO order (prevents starvation)
        static ReentrantCounter fairCounter() {
            ReentrantCounter c = new ReentrantCounter();
            // To use fair lock: new ReentrantLock(true)
            return c;
        }
    }

    // ─── 2. ReadWriteLock — many readers OR one writer ─────────────────────────
    static class ReadWriteCache {
        private String data = "initial";
        private int readCount = 0;
        private final ReentrantReadWriteLock rwLock = new ReentrantReadWriteLock();
        private final Lock readLock  = rwLock.readLock();
        private final Lock writeLock = rwLock.writeLock();

        public String read(String reader) {
            readLock.lock(); // multiple threads can hold readLock simultaneously
            try {
                readCount++;
                System.out.printf("[%s] Reading: \"%s\" (concurrent readers: %d)%n",
                        reader, data, rwLock.getReadLockCount());
                Thread.sleep(100);
                return data;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return data;
            } finally {
                readCount--;
                readLock.unlock();
            }
        }

        public void write(String writer, String value) {
            writeLock.lock(); // exclusive — no readers or writers
            try {
                System.out.printf("[%s] Writing: \"%s\"%n", writer, value);
                Thread.sleep(150);
                data = value;
                System.out.printf("[%s] Write complete%n", writer);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                writeLock.unlock();
            }
        }
    }

    // ─── 3. StampedLock — optimistic reads ────────────────────────────────────
    static class StampedPoint {
        private double x, y;
        private final StampedLock sl = new StampedLock();

        public void move(double dx, double dy) {
            long stamp = sl.writeLock();
            try {
                x += dx;
                y += dy;
            } finally {
                sl.unlockWrite(stamp);
            }
        }

        public double distanceFromOrigin() {
            // 1. Try optimistic read first (no lock — very fast!)
            long stamp = sl.tryOptimisticRead();
            double cx = x, cy = y;

            // 2. Validate: did a writer modify x/y while we were reading?
            if (!sl.validate(stamp)) {
                // 3. Fall back to a real read lock
                stamp = sl.readLock();
                try {
                    cx = x;
                    cy = y;
                } finally {
                    sl.unlockRead(stamp);
                }
            }
            return Math.sqrt(cx * cx + cy * cy);
        }
    }

    // ─── 4. Condition — replacement for wait/notify ────────────────────────────
    static class ConditionBoundedBuffer {
        private final Object[] items;
        private int count = 0, putPtr = 0, takePtr = 0;
        private final ReentrantLock lock = new ReentrantLock();
        private final Condition notFull  = lock.newCondition(); // producer waits here
        private final Condition notEmpty = lock.newCondition(); // consumer waits here

        ConditionBoundedBuffer(int capacity) {
            items = new Object[capacity];
        }

        public void put(Object item) throws InterruptedException {
            lock.lock();
            try {
                while (count == items.length) {
                    System.out.println("[Producer] Full, awaiting notFull...");
                    notFull.await(); // releases lock, waits
                }
                items[putPtr] = item;
                putPtr = (putPtr + 1) % items.length;
                count++;
                System.out.printf("[Producer] Put: %s (count=%d)%n", item, count);
                notEmpty.signal(); // signal ONE waiting consumer
            } finally {
                lock.unlock();
            }
        }

        public Object take() throws InterruptedException {
            lock.lock();
            try {
                while (count == 0) {
                    System.out.println("[Consumer] Empty, awaiting notEmpty...");
                    notEmpty.await();
                }
                Object item = items[takePtr];
                takePtr = (takePtr + 1) % items.length;
                count--;
                System.out.printf("[Consumer] Took: %s (count=%d)%n", item, count);
                notFull.signal(); // signal ONE waiting producer
                return item;
            } finally {
                lock.unlock();
            }
        }
    }

    // ─── Demos ─────────────────────────────────────────────────────────────────

    static void demoReentrantLock() throws InterruptedException {
        System.out.println("\n=== ReentrantLock Demo ===");
        ReentrantCounter counter = new ReentrantCounter();
        int THREADS = 5, OPS = 200;

        CountDownLatch latch = new CountDownLatch(THREADS);
        for (int i = 0; i < THREADS; i++) {
            new Thread(() -> {
                for (int j = 0; j < OPS; j++) counter.increment();
                latch.countDown();
            }).start();
        }
        latch.await();
        System.out.printf("Expected: %d | Got: %d%n", THREADS * OPS, counter.getCount());
    }

    static void demoReadWriteLock() throws InterruptedException {
        System.out.println("\n=== ReadWriteLock Demo ===");
        ReadWriteCache cache = new ReadWriteCache();
        ExecutorService pool = Executors.newFixedThreadPool(6);

        // 4 readers (can run concurrently with each other)
        for (int i = 1; i <= 4; i++) {
            final int id = i;
            pool.submit(() -> cache.read("Reader-" + id));
        }

        // 1 writer (must wait for all readers)
        pool.submit(() -> cache.write("Writer-1", "updated data"));

        // More readers after write
        pool.submit(() -> cache.read("Reader-5"));

        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
    }

    static void demoStampedLock() throws InterruptedException {
        System.out.println("\n=== StampedLock Optimistic Read Demo ===");
        StampedPoint point = new StampedPoint();

        Thread mover = new Thread(() -> {
            for (int i = 0; i < 5; i++) {
                point.move(3, 4);
                try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        });

        Thread reader = new Thread(() -> {
            for (int i = 0; i < 10; i++) {
                System.out.printf("Distance from origin: %.2f%n", point.distanceFromOrigin());
                try { Thread.sleep(30); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        });

        mover.start();
        reader.start();
        mover.join();
        reader.join();
    }

    static void demoCondition() throws InterruptedException {
        System.out.println("\n=== Condition Variable Demo ===");
        ConditionBoundedBuffer buffer = new ConditionBoundedBuffer(3);

        Thread producer = new Thread(() -> {
            try {
                for (int i = 1; i <= 5; i++) {
                    buffer.put("Item-" + i);
                    Thread.sleep(50);
                }
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });

        Thread consumer = new Thread(() -> {
            try {
                for (int i = 0; i < 5; i++) {
                    buffer.take();
                    Thread.sleep(200);
                }
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });

        consumer.start();
        producer.start();
        producer.join();
        consumer.join();
    }

    public static void main(String[] args) throws Exception {
        demoReentrantLock();
        demoReadWriteLock();
        demoStampedLock();
        demoCondition();
    }
}
