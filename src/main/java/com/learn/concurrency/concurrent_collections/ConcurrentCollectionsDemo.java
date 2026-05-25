package com.learn.concurrency.concurrent_collections;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * TOPIC: Concurrent Collections
 * Covers: ConcurrentHashMap, CopyOnWriteArrayList, BlockingQueue, ConcurrentLinkedQueue
 */
public class ConcurrentCollectionsDemo {

    // ─── 1. ConcurrentHashMap ─────────────────────────────────────────────────
    static void demoConcurrentHashMap() throws InterruptedException {
        System.out.println("\n=== ConcurrentHashMap Demo ===");

        ConcurrentHashMap<String, Integer> wordCount = new ConcurrentHashMap<>();
        String[] words = {"apple", "banana", "apple", "cherry", "banana", "apple", "date"};

        int THREADS = 4;
        CountDownLatch latch = new CountDownLatch(THREADS);

        // Multiple threads updating the map concurrently
        for (int t = 0; t < THREADS; t++) {
            new Thread(() -> {
                for (String word : words) {
                    // merge is atomic — read-modify-write in one operation
                    wordCount.merge(word, 1, Integer::sum);
                }
                latch.countDown();
            }).start();
        }
        latch.await();
        System.out.println("Word counts (4 threads × " + words.length + " words): " + wordCount);

        // Atomic compute operations
        ConcurrentHashMap<String, List<String>> groups = new ConcurrentHashMap<>();
        groups.computeIfAbsent("fruits", k -> new ArrayList<>()).add("mango");
        groups.computeIfAbsent("fruits", k -> new ArrayList<>()).add("kiwi"); // reuses existing
        System.out.println("computeIfAbsent: " + groups);

        // putIfAbsent — only puts if key not present
        wordCount.putIfAbsent("elderberry", 0);
        System.out.println("putIfAbsent elderberry: " + wordCount.get("elderberry"));

        // forEach — parallel processing
        System.out.print("Words with count > 2: ");
        wordCount.forEach(1, (k, v) -> { if (v > 2) System.out.print(k + "=" + v + " "); });
        System.out.println();

        // reduce — parallel aggregation
        long totalWords = wordCount.reduceValues(1, v -> (long)v, Long::sum);
        System.out.println("Total word occurrences: " + totalWords);
    }

    // ─── 2. CopyOnWriteArrayList ───────────────────────────────────────────────
    static void demoCopyOnWriteList() throws InterruptedException {
        System.out.println("\n=== CopyOnWriteArrayList Demo ===");

        CopyOnWriteArrayList<String> listeners = new CopyOnWriteArrayList<>();
        listeners.add("Listener-1");
        listeners.add("Listener-2");
        listeners.add("Listener-3");

        // Safe to iterate while other threads modify
        CountDownLatch latch = new CountDownLatch(2);

        // Thread 1: iterate (reads snapshot)
        new Thread(() -> {
            System.out.print("Iterating: ");
            for (String listener : listeners) { // snapshot taken at iterator creation
                System.out.print(listener + " ");
                try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
            System.out.println();
            latch.countDown();
        }).start();

        // Thread 2: modify (creates a new copy)
        new Thread(() -> {
            try {
                Thread.sleep(75); // modify mid-iteration
                listeners.add("Listener-4"); // iterator in Thread 1 won't see this
                System.out.println("Added Listener-4");
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            latch.countDown();
        }).start();

        latch.await();
        System.out.println("Final list: " + listeners);
        System.out.println("(Note: iteration saw snapshot WITHOUT Listener-4 — that's correct!)");
    }

    // ─── 3. BlockingQueue — Producer-Consumer ─────────────────────────────────
    static void demoBlockingQueue() throws InterruptedException {
        System.out.println("\n=== BlockingQueue Demo (Producer-Consumer) ===");

        // ArrayBlockingQueue — bounded, FIFO
        BlockingQueue<Integer> queue = new ArrayBlockingQueue<>(5);
        AtomicInteger produced = new AtomicInteger(0);
        AtomicInteger consumed = new AtomicInteger(0);

        // Producer thread
        Thread producer = new Thread(() -> {
            try {
                for (int i = 1; i <= 10; i++) {
                    queue.put(i); // blocks if full
                    System.out.printf("[Producer] Put: %d (queue size: %d)%n", i, queue.size());
                    produced.incrementAndGet();
                    Thread.sleep(50);
                }
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }, "Producer");

        // Consumer thread (slower)
        Thread consumer = new Thread(() -> {
            try {
                while (true) {
                    Integer val = queue.poll(500, TimeUnit.MILLISECONDS); // blocks if empty, timeout after 500ms
                    if (val == null) break; // no more items
                    System.out.printf("[Consumer] Took: %d%n", val);
                    consumed.incrementAndGet();
                    Thread.sleep(120);
                }
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }, "Consumer");

        producer.start();
        consumer.start();
        producer.join();
        consumer.join();
        System.out.printf("Produced: %d | Consumed: %d%n", produced.get(), consumed.get());
    }

    // ─── 4. PriorityBlockingQueue ─────────────────────────────────────────────
    static void demoPriorityBlockingQueue() throws InterruptedException {
        System.out.println("\n=== PriorityBlockingQueue Demo ===");

        record Task(String name, int priority) implements Comparable<Task> {
            @Override
            public int compareTo(Task other) {
                return Integer.compare(other.priority, this.priority); // higher priority first
            }
        }

        PriorityBlockingQueue<Task> queue = new PriorityBlockingQueue<>();
        queue.put(new Task("Low priority task",    1));
        queue.put(new Task("High priority task",   10));
        queue.put(new Task("Medium priority task", 5));
        queue.put(new Task("Critical task",        100));

        System.out.println("Processing in priority order:");
        while (!queue.isEmpty()) {
            Task t = queue.take();
            System.out.printf("  [Priority=%3d] %s%n", t.priority(), t.name());
        }
    }

    // ─── 5. ConcurrentLinkedQueue — lock-free queue ────────────────────────────
    static void demoConcurrentLinkedQueue() throws InterruptedException {
        System.out.println("\n=== ConcurrentLinkedQueue Demo ===");

        ConcurrentLinkedQueue<String> queue = new ConcurrentLinkedQueue<>();

        // Multiple producers
        CountDownLatch latch = new CountDownLatch(3);
        for (int i = 1; i <= 3; i++) {
            final int id = i;
            new Thread(() -> {
                for (int j = 0; j < 3; j++) {
                    queue.offer("P" + id + "-item" + j); // never blocks
                }
                latch.countDown();
            }).start();
        }
        latch.await();

        System.out.println("Queue size: " + queue.size());
        System.out.print("Contents: ");
        String item;
        while ((item = queue.poll()) != null) System.out.print(item + " ");
        System.out.println();
    }

    // ─── 6. SynchronousQueue — direct hand-off ────────────────────────────────
    static void demoSynchronousQueue() throws InterruptedException {
        System.out.println("\n=== SynchronousQueue Demo (direct hand-off) ===");

        SynchronousQueue<String> sync = new SynchronousQueue<>();

        Thread sender = new Thread(() -> {
            try {
                System.out.println("[Sender] Waiting for receiver...");
                sync.put("Hello from sender!"); // blocks until receiver is ready
                System.out.println("[Sender] Hand-off complete");
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });

        Thread receiver = new Thread(() -> {
            try {
                Thread.sleep(200);
                System.out.println("[Receiver] Picking up...");
                String msg = sync.take(); // blocks until sender is ready
                System.out.println("[Receiver] Got: " + msg);
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });

        sender.start();
        receiver.start();
        sender.join();
        receiver.join();
    }

    public static void main(String[] args) throws Exception {
        demoConcurrentHashMap();
        demoCopyOnWriteList();
        demoBlockingQueue();
        demoPriorityBlockingQueue();
        demoConcurrentLinkedQueue();
        demoSynchronousQueue();
    }
}
