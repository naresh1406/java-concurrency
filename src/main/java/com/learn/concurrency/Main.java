package com.learn.concurrency;

import com.learn.concurrency.atomic.AtomicDemo;
import com.learn.concurrency.basics.ThreadBasicsDemo;
import com.learn.concurrency.completablefuture.CompletableFutureDemo;
import com.learn.concurrency.concurrent_collections.ConcurrentCollectionsDemo;
import com.learn.concurrency.coordination.CoordinationDemo;
import com.learn.concurrency.executors.ExecutorDemo;
import com.learn.concurrency.locks.LocksDemo;
import com.learn.concurrency.memory_model.DeadlockDemo;
import com.learn.concurrency.virtual_threads.VirtualThreadsDemo;

import java.util.Scanner;

/**
 * Main entry point — run any topic interactively.
 *
 * Usage:
 *   mvn exec:java -Dexec.mainClass="com.learn.concurrency.Main"
 *
 * Or run individual demos:
 *   mvn exec:java -Dexec.mainClass="com.learn.concurrency.basics.ThreadBasicsDemo"
 */
public class Main {

    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            runByNumber(Integer.parseInt(args[0]));
            return;
        }

        printMenu();
        Scanner scanner = new Scanner(System.in);
        System.out.print("\nEnter topic number (or 0 to run all): ");
        int choice = scanner.hasNextInt() ? scanner.nextInt() : 0;
        runByNumber(choice);
    }

    static void printMenu() {
        System.out.println("""
                ╔══════════════════════════════════════════════════╗
                ║       Java Concurrency Learning Project          ║
                ║              Java 21 Edition                     ║
                ╠══════════════════════════════════════════════════╣
                ║  1. Thread Basics (creation, lifecycle, join)    ║
                ║  2. Synchronization (race condition, wait/notify)║
                ║  3. Locks (ReentrantLock, RW, StampedLock)       ║
                ║  4. Atomic Variables (CAS, LongAdder, ABA)       ║
                ║  5. Executor Framework (pools, Future)           ║
                ║  6. CompletableFuture (async pipelines)          ║
                ║  7. Concurrent Collections (CHM, BlockingQueue)  ║
                ║  8. Coordination (Latch, Barrier, Semaphore)     ║
                ║  9. Virtual Threads (Java 21)                    ║
                ║ 10. Deadlock & Common Problems                   ║
                ║  0. Run ALL topics                               ║
                ╚══════════════════════════════════════════════════╝
                """);
    }

    static void runByNumber(int choice) throws Exception {
        switch (choice) {
            case 1  -> ThreadBasicsDemo.main(new String[]{});
            case 2  -> com.learn.concurrency.synchronization.SynchronizationDemo.main(new String[]{});
            case 3  -> LocksDemo.main(new String[]{});
            case 4  -> AtomicDemo.main(new String[]{});
            case 5  -> ExecutorDemo.main(new String[]{});
            case 6  -> CompletableFutureDemo.main(new String[]{});
            case 7  -> ConcurrentCollectionsDemo.main(new String[]{});
            case 8  -> CoordinationDemo.main(new String[]{});
            case 9  -> VirtualThreadsDemo.main(new String[]{});
            case 10 -> DeadlockDemo.main(new String[]{});
            case 0  -> {
                System.out.println("Running ALL topics...\n");
                ThreadBasicsDemo.main(new String[]{});
                com.learn.concurrency.synchronization.SynchronizationDemo.main(new String[]{});
                LocksDemo.main(new String[]{});
                AtomicDemo.main(new String[]{});
                ExecutorDemo.main(new String[]{});
                CompletableFutureDemo.main(new String[]{});
                ConcurrentCollectionsDemo.main(new String[]{});
                CoordinationDemo.main(new String[]{});
                VirtualThreadsDemo.main(new String[]{});
                DeadlockDemo.main(new String[]{});
            }
            default -> System.out.println("Invalid choice. Run with 0-10.");
        }
    }
}
