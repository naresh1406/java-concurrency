package com.learn.concurrency.basics;

import java.util.concurrent.*;

/**
 * TOPIC: Thread Basics
 * Covers: Creating threads, lifecycle, daemon threads, join, sleep, interrupt
 */
public class ThreadBasicsDemo {

    // ─── 1. Extend Thread ─────────────────────────────────────────────────────
    static class MyThread extends Thread {
        private final String taskName;

        MyThread(String name) {
            super(name); // sets thread name
            this.taskName = name;
        }

        @Override
        public void run() {
            System.out.printf("[%s] Running in thread: %s%n", taskName, Thread.currentThread().getName());
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                System.out.printf("[%s] Interrupted!%n", taskName);
                Thread.currentThread().interrupt(); // restore flag
            }
        }
    }

    // ─── 2. Implement Runnable ─────────────────────────────────────────────────
    static class MyRunnable implements Runnable {
        @Override
        public void run() {
            System.out.println("[Runnable] Running in: " + Thread.currentThread().getName());
        }
    }

    // ─── 3. Implement Callable (returns value) ─────────────────────────────────
    static class MyCallable implements Callable<Integer> {
        @Override
        public Integer call() throws Exception {
            Thread.sleep(300);
            return 42;
        }
    }

    // ─── Demo: Join ────────────────────────────────────────────────────────────
    static void demoJoin() throws InterruptedException {
        System.out.println("\n=== Join Demo ===");
        Thread t = new Thread(() -> {
            try {
                System.out.println("Worker: starting long task...");
                Thread.sleep(500);
                System.out.println("Worker: done!");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        t.start();
        System.out.println("Main: waiting for worker to finish...");
        t.join(); // blocks main thread until t finishes
        System.out.println("Main: worker finished, continuing.");
    }

    // ─── Demo: Interrupt ───────────────────────────────────────────────────────
    static void demoInterrupt() throws InterruptedException {
        System.out.println("\n=== Interrupt Demo ===");
        Thread t = new Thread(() -> {
            try {
                System.out.println("Worker: sleeping for 10s...");
                Thread.sleep(10_000);
            } catch (InterruptedException e) {
                System.out.println("Worker: was interrupted, shutting down gracefully.");
                Thread.currentThread().interrupt();
            }
        });
        t.start();
        Thread.sleep(200); // let worker start
        System.out.println("Main: interrupting worker...");
        t.interrupt();
        t.join();
        System.out.println("Main: worker stopped.");
    }

    // ─── Demo: Daemon Thread ───────────────────────────────────────────────────
    static void demoDaemonThread() throws InterruptedException {
        System.out.println("\n=== Daemon Thread Demo ===");
        Thread daemon = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                System.out.println("Daemon: heartbeat (runs while non-daemon threads live)");
                try { Thread.sleep(200); } catch (InterruptedException e) { break; }
            }
        });
        daemon.setDaemon(true); // JVM won't wait for this thread to finish
        daemon.start();

        Thread.sleep(600); // non-daemon thread runs for 600ms
        System.out.println("Main: non-daemon thread finishing. JVM will exit soon.");
        // JVM exits here, killing daemon thread automatically
    }

    // ─── Demo: Thread State ────────────────────────────────────────────────────
    static void demoThreadState() throws InterruptedException {
        System.out.println("\n=== Thread State Demo ===");
        Object lock = new Object();

        Thread t = new Thread(() -> {
            synchronized (lock) {
                try { lock.wait(2000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        });

        System.out.println("Before start: " + t.getState()); // NEW
        t.start();
        Thread.sleep(50);
        System.out.println("After start (waiting on lock): " + t.getState()); // WAITING or TIMED_WAITING
        t.join();
        System.out.println("After finish: " + t.getState()); // TERMINATED
    }

    public static void main(String[] args) throws Exception {
        System.out.println("=== Thread Basics Demo ===");
        System.out.println("Available processors: " + Runtime.getRuntime().availableProcessors());

        // Way 1: Extend Thread
        System.out.println("\n--- Way 1: Extend Thread ---");
        MyThread t1 = new MyThread("ExtendThread");
        t1.start();
        t1.join();

        // Way 2: Runnable
        System.out.println("\n--- Way 2: Runnable ---");
        Thread t2 = new Thread(new MyRunnable(), "RunnableThread");
        t2.start();
        t2.join();

        // Way 3: Lambda Runnable
        System.out.println("\n--- Way 3: Lambda Runnable ---");
        Thread t3 = new Thread(() -> System.out.println("[Lambda] Running in: " + Thread.currentThread().getName()), "LambdaThread");
        t3.start();
        t3.join();

        // Way 4: Callable + Future
        System.out.println("\n--- Way 4: Callable + Future ---");
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<Integer> future = executor.submit(new MyCallable());
        System.out.println("Callable result: " + future.get()); // blocks until done
        executor.shutdown();

        // Demos
        demoJoin();
        demoInterrupt();
        demoThreadState();
        // Note: daemon demo is last as it exits JVM
        // demoDaemonThread();

        System.out.println("\n--- Way 5: Lambda Runnable Thread ---");
        Thread t4 = new Thread(() -> System.out.println("[Lambda Runnable] Running in: " + Thread.currentThread().getName()), "LambdaRunnableThread");
        t4.setPriority(Thread.MIN_PRIORITY);
        t4.start();
        t4.join();

    }
}
