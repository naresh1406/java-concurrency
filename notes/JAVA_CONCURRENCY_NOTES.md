# Java Concurrency — Complete Learning Notes
> Java 21 | Java Memory Model | Virtual Threads

---

## Table of Contents

1. [Why Concurrency?](#1-why-concurrency)
2. [Thread Basics](#2-thread-basics)
3. [Thread Lifecycle](#3-thread-lifecycle)
4. [Java Memory Model (JMM)](#4-java-memory-model-jmm)
5. [Synchronization](#5-synchronization)
6. [volatile Keyword](#6-volatile-keyword)
7. [wait / notify / notifyAll](#7-wait--notify--notifyall)
8. [Locks (java.util.concurrent.locks)](#8-locks-javautilconcurrentlocks)
9. [Atomic Variables](#9-atomic-variables)
10. [Executor Framework](#10-executor-framework)
11. [Future & CompletableFuture](#11-future--completablefuture)
12. [Concurrent Collections](#12-concurrent-collections)
13. [Coordination Utilities](#13-coordination-utilities)
14. [Fork/Join Framework](#14-forkjoin-framework)
15. [Virtual Threads (Java 21)](#15-virtual-threads-java-21)
16. [Common Concurrency Problems](#16-common-concurrency-problems)
17. [Best Practices & Cheat Sheet](#17-best-practices--cheat-sheet)

---

## 1. Why Concurrency?

| Problem | Single-Threaded | Multi-Threaded |
|---|---|---|
| CPU utilisation | One core used | All cores used |
| I/O blocking | Whole app stalls | Other tasks continue |
| Throughput | Low | High |
| Complexity | Simple | Hard (race, deadlock…) |

**Key Trade-off**: Performance ↔ Correctness complexity.

---

## 2. Thread Basics

### 2.1 Creating Threads — 4 Ways

```java
// Way 1: extend Thread
class MyThread extends Thread {
    public void run() { System.out.println("Hello from Thread"); }
}
new MyThread().start();

// Way 2: implement Runnable (preferred over extending Thread)
Thread t = new Thread(() -> System.out.println("Runnable lambda"));
t.start();

// Way 3: implement Callable (returns a value, throws checked exceptions)
Callable<Integer> callable = () -> 42;

// Way 4: Executor (preferred in production)
ExecutorService executor = Executors.newFixedThreadPool(4);
executor.submit(() -> System.out.println("via Executor"));
executor.shutdown();
```

### 2.2 Thread vs Runnable
- Extending `Thread` prevents extending another class (Java is single inheritance).
- Prefer `Runnable`/`Callable` — separates task from execution mechanism.

### 2.3 Important Thread Methods

| Method | Description |
|---|---|
| `start()` | Starts thread (calls `run()` in new thread) |
| `run()` | Task body — don't call directly! |
| `join()` | Wait for thread to finish |
| `sleep(ms)` | Sleep current thread (releases CPU, NOT lock) |
| `interrupt()` | Request thread to stop (sets interrupt flag) |
| `isInterrupted()` | Check interrupt flag |
| `Thread.currentThread()` | Get reference to current thread |
| `setDaemon(true)` | Mark as daemon (JVM exits when only daemons remain) |

### 2.4 Thread Priority
```java
thread.setPriority(Thread.MIN_PRIORITY);  // 1
thread.setPriority(Thread.NORM_PRIORITY); // 5 (default)
thread.setPriority(Thread.MAX_PRIORITY);  // 10
```
> ⚠️ Priority is a *hint* to the OS scheduler, not a guarantee.

---

## 3. Thread Lifecycle

```
NEW ──start()──► RUNNABLE ──► RUNNING
                    ▲              │
                    │         sleep/wait/block
                    │              │
                    └──────── BLOCKED/WAITING/TIMED_WAITING
                                   │
                              TERMINATED ◄─ run() finishes
```

| State | Description |
|---|---|
| `NEW` | Thread created, `start()` not called yet |
| `RUNNABLE` | Ready to run or running |
| `BLOCKED` | Waiting for a monitor lock |
| `WAITING` | Waiting indefinitely (`wait()`, `join()`) |
| `TIMED_WAITING` | Waiting with timeout (`sleep()`, `wait(ms)`) |
| `TERMINATED` | `run()` completed or exception thrown |

---

## 4. Java Memory Model (JMM)

### 4.1 The Problem
Each thread has its own **CPU cache**. Changes in one thread may not be visible to another — this is the **visibility problem**.

```
Thread 1 (CPU Core 1)     Thread 2 (CPU Core 2)
   int x = 0 (cached)         reads x → sees 0 !!
   x = 5 (in cache)           (Thread 1's write not flushed to main memory)
```

### 4.2 Happens-Before Relationship
The JMM defines **happens-before** guarantees. If action A *happens-before* action B, then A's effects are visible to B.

Key happens-before rules:
1. **Program order** — each action in a thread happens-before the next
2. **Monitor lock** — unlock of a monitor happens-before every subsequent lock of that monitor
3. **volatile** — write to volatile happens-before every subsequent read of that variable
4. **Thread start** — `thread.start()` happens-before any action in the started thread
5. **Thread join** — all actions in a thread happen-before `thread.join()` returns

### 4.3 Reordering
The JVM and CPU may **reorder** instructions for performance. The JMM defines when reordering is safe vs. observable.

---

## 5. Synchronization

### 5.1 The Problem (Race Condition)
```java
int count = 0;
// Thread 1: count++ (read 0, increment, write 1)
// Thread 2: count++ (read 0, increment, write 1)
// Result: count = 1  ← WRONG! Expected 2
```

### 5.2 synchronized keyword

```java
// Method-level lock (locks on 'this')
public synchronized void increment() {
    count++;
}

// Block-level lock (preferred — minimal critical section)
public void increment() {
    synchronized (this) {
        count++;
    }
}

// Static method — locks on Class object
public static synchronized void staticMethod() { }

// Lock on specific object
private final Object lock = new Object();
public void doWork() {
    synchronized (lock) {
        // critical section
    }
}
```

### 5.3 What synchronized Guarantees
1. **Mutual exclusion** — only one thread in the block at a time
2. **Visibility** — changes before unlock are visible after next lock
3. **Atomicity** — the block executes as-if atomic

### 5.4 synchronized Gotchas
```java
// ❌ Wrong — synchronizing on different objects
synchronized (new Object()) { }  // new object each time = no protection

// ❌ Wrong — lock on String literal (shared intern pool)
synchronized ("lock") { }

// ✅ Use a private final dedicated lock object
private final Object LOCK = new Object();
```

---

## 6. volatile Keyword

### When to Use volatile
- One writer, multiple readers (or single reader)
- Flag/status variables
- **NOT** for compound operations like `i++`

```java
private volatile boolean running = true;

// Thread 1:
running = false;  // guaranteed visible to Thread 2

// Thread 2:
while (running) { doWork(); }  // sees updated value
```

### volatile vs synchronized

| | volatile | synchronized |
|---|---|---|
| Visibility | ✅ | ✅ |
| Atomicity | ❌ (single read/write only) | ✅ |
| Mutual exclusion | ❌ | ✅ |
| Performance | Faster | Slower |

---

## 7. wait / notify / notifyAll

Used for **inter-thread communication** within synchronized blocks.

```java
// Producer-Consumer pattern
class Buffer {
    private final Queue<Integer> queue = new LinkedList<>();
    private final int CAPACITY = 5;

    public synchronized void produce(int value) throws InterruptedException {
        while (queue.size() == CAPACITY) {
            wait(); // releases lock, waits
        }
        queue.add(value);
        notifyAll(); // wake up waiting consumers
    }

    public synchronized int consume() throws InterruptedException {
        while (queue.isEmpty()) {
            wait();
        }
        int value = queue.poll();
        notifyAll(); // wake up waiting producers
        return value;
    }
}
```

### Rules
- `wait()`, `notify()`, `notifyAll()` **must** be called inside `synchronized` block
- Always use `while` (not `if`) to re-check condition after waking (spurious wakeups)
- `notify()` wakes one random waiting thread; `notifyAll()` wakes all

---

## 8. Locks (java.util.concurrent.locks)

More flexible than `synchronized`.

### 8.1 ReentrantLock

```java
private final ReentrantLock lock = new ReentrantLock();

public void doWork() {
    lock.lock();
    try {
        // critical section
    } finally {
        lock.unlock(); // ALWAYS in finally!
    }
}

// Try to acquire without blocking
if (lock.tryLock()) {
    try { /* ... */ } finally { lock.unlock(); }
} else {
    // do something else
}

// Try with timeout
if (lock.tryLock(100, TimeUnit.MILLISECONDS)) { ... }
```

### 8.2 ReentrantReadWriteLock
Multiple readers OR one writer at a time.

```java
private final ReentrantReadWriteLock rwLock = new ReentrantReadWriteLock();
private final Lock readLock  = rwLock.readLock();
private final Lock writeLock = rwLock.writeLock();

// Many threads can read simultaneously
public String read() {
    readLock.lock();
    try { return data; } finally { readLock.unlock(); }
}

// Only one thread writes
public void write(String data) {
    writeLock.lock();
    try { this.data = data; } finally { writeLock.unlock(); }
}
```

### 8.3 StampedLock (Java 8+)
Even more performance for read-heavy workloads. Supports **optimistic reads**.

```java
StampedLock sl = new StampedLock();

// Optimistic read (no lock, just check later)
long stamp = sl.tryOptimisticRead();
int val = x;
if (!sl.validate(stamp)) {
    // someone wrote — fall back to real read lock
    stamp = sl.readLock();
    try { val = x; } finally { sl.unlockRead(stamp); }
}
```

### 8.4 Condition (replacement for wait/notify)

```java
Lock lock = new ReentrantLock();
Condition notFull  = lock.newCondition();
Condition notEmpty = lock.newCondition();

// Producer
lock.lock();
try {
    while (isFull()) notFull.await();
    add(item);
    notEmpty.signal();
} finally { lock.unlock(); }

// Consumer
lock.lock();
try {
    while (isEmpty()) notEmpty.await();
    take();
    notFull.signal();
} finally { lock.unlock(); }
```

---

## 9. Atomic Variables

Lock-free thread-safe operations using **CAS (Compare-And-Swap)** CPU instructions.

### 9.1 Common Atomic Classes

| Class | Use for |
|---|---|
| `AtomicInteger` | int counter |
| `AtomicLong` | long counter |
| `AtomicBoolean` | boolean flag |
| `AtomicReference<T>` | object reference |
| `AtomicIntegerArray` | array of ints |
| `LongAdder` | High-contention counter (faster than AtomicLong) |

```java
AtomicInteger counter = new AtomicInteger(0);

counter.incrementAndGet();    // ++i
counter.getAndIncrement();    // i++
counter.addAndGet(5);         // i += 5
counter.compareAndSet(5, 10); // if i==5, set to 10 (CAS)

// LongAdder — better under heavy contention
LongAdder adder = new LongAdder();
adder.increment();
long total = adder.sum();
```

### 9.2 AtomicReference — Lock-free linked list / stack

```java
AtomicReference<Node> head = new AtomicReference<>();

public void push(T value) {
    Node newNode = new Node(value);
    do {
        newNode.next = head.get();
    } while (!head.compareAndSet(newNode.next, newNode));
}
```

> ⚠️ **ABA Problem**: CAS can miss intermediate changes (A→B→A looks unchanged). Use `AtomicStampedReference` to track version.

---

## 10. Executor Framework

Never create threads manually in production — use Executors.

### 10.1 ExecutorService

```java
// Fixed thread pool
ExecutorService pool = Executors.newFixedThreadPool(4);

// Cached (creates threads on demand, reuses idle ones)
ExecutorService cached = Executors.newCachedThreadPool();

// Single thread — tasks run sequentially
ExecutorService single = Executors.newSingleThreadExecutor();

// Scheduled tasks
ScheduledExecutorService scheduled = Executors.newScheduledThreadPool(2);
scheduled.scheduleAtFixedRate(task, 0, 1, TimeUnit.SECONDS);

// Submit tasks
Future<Integer> future = pool.submit(() -> heavyComputation());
pool.execute(() -> fireAndForget()); // no return value

// Shutdown
pool.shutdown();           // finish pending tasks, then stop
pool.shutdownNow();        // cancel pending, interrupt running
pool.awaitTermination(10, TimeUnit.SECONDS);
```

### 10.2 ThreadPoolExecutor (custom pools)

```java
ThreadPoolExecutor executor = new ThreadPoolExecutor(
    2,                          // corePoolSize
    10,                         // maximumPoolSize
    60L, TimeUnit.SECONDS,      // keepAliveTime
    new ArrayBlockingQueue<>(100), // work queue
    new ThreadFactory() { ... },   // custom thread factory
    new ThreadPoolExecutor.CallerRunsPolicy() // rejection policy
);
```

### 10.3 Rejection Policies

| Policy | Behaviour |
|---|---|
| `AbortPolicy` (default) | Throws `RejectedExecutionException` |
| `CallerRunsPolicy` | Caller thread runs the task |
| `DiscardPolicy` | Silently discard |
| `DiscardOldestPolicy` | Discard oldest queued task, retry |

### 10.4 Choosing Pool Size
- **CPU-bound tasks**: `poolSize = #cores + 1`
- **I/O-bound tasks**: `poolSize = #cores × (1 + waitTime/computeTime)`

---

## 11. Future & CompletableFuture

### 11.1 Future

```java
Future<String> future = executor.submit(() -> fetchFromDB());

// Block until result
String result = future.get();

// Block with timeout
String result = future.get(5, TimeUnit.SECONDS);

// Cancel
future.cancel(true); // true = interrupt if running

future.isDone();      // completed (success/failure/cancel)?
future.isCancelled();
```

### 11.2 CompletableFuture (Java 8+)

The real power — non-blocking async pipelines.

```java
// Create
CompletableFuture<String> cf = CompletableFuture.supplyAsync(() -> fetchData());
CompletableFuture<Void> cf2 = CompletableFuture.runAsync(() -> doWork());

// Transform
cf.thenApply(data -> data.toUpperCase())       // sync transform
  .thenApplyAsync(data -> process(data))       // async transform
  .thenAccept(result -> System.out.println(result)) // consume
  .thenRun(() -> cleanup());                   // run after

// Combine two futures
CompletableFuture<String> f1 = fetchUser();
CompletableFuture<String> f2 = fetchProfile();

// Both must complete
f1.thenCombine(f2, (user, profile) -> user + profile);

// Either completes
f1.applyToEither(f2, result -> result.toUpperCase());

// Wait for all
CompletableFuture.allOf(f1, f2, f3).join();

// Wait for any
CompletableFuture.anyOf(f1, f2, f3).thenAccept(System.out::println);

// Error handling
cf.exceptionally(ex -> "default value")
  .handle((result, ex) -> ex != null ? "error" : result);

// Complete manually
CompletableFuture<String> manual = new CompletableFuture<>();
manual.complete("done");
manual.completeExceptionally(new RuntimeException("oops"));
```

---

## 12. Concurrent Collections

### 12.1 Overview

| Collection | Thread-safe version | Notes |
|---|---|---|
| `HashMap` | `ConcurrentHashMap` | Segment-level locking, no null keys/values |
| `ArrayList` | `CopyOnWriteArrayList` | Copy on write, fast read, slow write |
| `LinkedList` | `ConcurrentLinkedQueue/Deque` | Lock-free |
| `TreeMap` | `ConcurrentSkipListMap` | Sorted, lock-free |
| N/A | `BlockingQueue` | Producer-consumer |

### 12.2 ConcurrentHashMap

```java
ConcurrentHashMap<String, Integer> map = new ConcurrentHashMap<>();

map.put("key", 1);
map.putIfAbsent("key", 2);              // atomic
map.computeIfAbsent("key", k -> 0);    // atomic compute
map.compute("key", (k, v) -> v + 1);   // atomic update
map.merge("key", 1, Integer::sum);     // atomic merge
```

### 12.3 BlockingQueue

```java
BlockingQueue<Task> queue = new ArrayBlockingQueue<>(100);

// Producer (blocks if full)
queue.put(task);
queue.offer(task, 100, TimeUnit.MILLISECONDS); // with timeout

// Consumer (blocks if empty)
Task task = queue.take();
Task task = queue.poll(100, TimeUnit.MILLISECONDS); // with timeout
```

Types of BlockingQueue:
- `ArrayBlockingQueue` — bounded, backed by array
- `LinkedBlockingQueue` — optionally bounded, backed by linked list
- `PriorityBlockingQueue` — priority-ordered, unbounded
- `SynchronousQueue` — no storage, handoff between threads
- `DelayQueue` — elements only available after delay

### 12.4 CopyOnWriteArrayList
```java
CopyOnWriteArrayList<String> list = new CopyOnWriteArrayList<>();
list.add("item");  // creates a new copy of the array internally
// Iterating is always safe (snapshot at time of iterator creation)
// Use when reads >>> writes
```

---

## 13. Coordination Utilities

### 13.1 CountDownLatch
One-time gate — wait for N events to happen.

```java
CountDownLatch latch = new CountDownLatch(3); // count = 3

// 3 threads each call:
latch.countDown(); // count becomes 2, 1, 0

// Main thread waits until count == 0
latch.await();
latch.await(5, TimeUnit.SECONDS); // with timeout
```
**Use case**: Wait for services to start before running tests.

### 13.2 CyclicBarrier
Reusable — all threads wait at a barrier point, then proceed together.

```java
CyclicBarrier barrier = new CyclicBarrier(3, () -> {
    System.out.println("All threads reached barrier!"); // optional action
});

// Each thread calls:
barrier.await(); // blocks until all 3 threads call await()
// After all 3 arrive, all proceed simultaneously
// barrier resets automatically for reuse
```
**Use case**: Phases in a parallel algorithm (all finish phase 1 before phase 2).

### 13.3 Semaphore
Control access to a limited pool of resources.

```java
Semaphore semaphore = new Semaphore(3); // 3 permits

semaphore.acquire(); // get a permit (blocks if 0 available)
try {
    useResource();
} finally {
    semaphore.release(); // return permit
}

// Non-blocking
if (semaphore.tryAcquire()) { ... }
```
**Use case**: Connection pool, rate limiting.

### 13.4 Exchanger
Two threads swap data at a synchronisation point.

```java
Exchanger<String> exchanger = new Exchanger<>();

// Thread 1:
String result = exchanger.exchange("data from T1");

// Thread 2:
String result = exchanger.exchange("data from T2");
// Thread 1 gets "data from T2", Thread 2 gets "data from T1"
```

### 13.5 Phaser (Java 7+)
Flexible barrier that supports dynamic party registration and multiple phases.

```java
Phaser phaser = new Phaser(3); // 3 parties

// Each thread:
phaser.arriveAndAwaitAdvance(); // arrive + wait for all parties

// Deregister when done
phaser.arriveAndDeregister();
```

---

## 14. Fork/Join Framework

Designed for **recursive divide-and-conquer** tasks that split into smaller tasks.

```java
class SumTask extends RecursiveTask<Long> {
    private final long[] arr;
    private final int start, end;
    private static final int THRESHOLD = 1000;

    @Override
    protected Long compute() {
        if (end - start <= THRESHOLD) {
            // Base case: compute directly
            long sum = 0;
            for (int i = start; i < end; i++) sum += arr[i];
            return sum;
        }
        // Split
        int mid = (start + end) / 2;
        SumTask left  = new SumTask(arr, start, mid);
        SumTask right = new SumTask(arr, mid, end);
        left.fork();               // submit left to pool
        long rightResult = right.compute(); // compute right in current thread
        long leftResult  = left.join();     // wait for left
        return leftResult + rightResult;
    }
}

ForkJoinPool pool = new ForkJoinPool();
long result = pool.invoke(new SumTask(array, 0, array.length));
```

**Work Stealing**: Idle threads steal tasks from busy threads' queues — high utilisation.

---

## 15. Virtual Threads (Java 21)

### The Problem with Platform Threads
- Platform threads map 1:1 to OS threads
- Each costs ~1MB stack memory
- Blocking I/O blocks the OS thread
- Thousands of platform threads → high memory + context switch overhead

### Virtual Threads Solution
- JVM-managed, extremely lightweight (few KB)
- Millions can exist simultaneously
- Blocking a virtual thread **does not block** the underlying OS thread (carrier thread)
- JVM automatically "unmounts" a blocked virtual thread and mounts another

```java
// Create virtual thread
Thread vt = Thread.ofVirtual().start(() -> System.out.println("Virtual!"));

// Virtual thread executor (one thread per task)
try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
    for (int i = 0; i < 10_000; i++) {
        exec.submit(() -> { Thread.sleep(1000); return "done"; });
    }
} // auto-close awaits all tasks

// Named virtual threads
Thread.ofVirtual()
      .name("worker-", 0)
      .start(() -> doWork());
```

### Virtual Threads — Key Points
- ✅ Great for **I/O-bound** workloads (HTTP, DB, file)
- ❌ Don't help for **CPU-bound** workloads (still need platform threads)
- ❌ Avoid `synchronized` blocks (they pin virtual thread to carrier) — use `ReentrantLock`
- ❌ Avoid thread-local caching patterns — virtual threads are cheap, create new ones

### Pinning (Gotcha)
```java
// ❌ This pins the virtual thread to a carrier thread
synchronized (lock) {
    Thread.sleep(1000); // blocks carrier thread too!
}

// ✅ Use ReentrantLock instead
lock.lock();
try {
    Thread.sleep(1000); // virtual thread unmounts, carrier is free
} finally { lock.unlock(); }
```

---

## 16. Common Concurrency Problems

### 16.1 Race Condition
Two threads access shared data concurrently and the result depends on timing.
- **Fix**: synchronized, Lock, or atomic variables

### 16.2 Deadlock
Thread A holds Lock 1, waits for Lock 2. Thread B holds Lock 2, waits for Lock 1.
```
T1: lock(A) → wait for B
T2: lock(B) → wait for A → DEADLOCK
```
**Prevention**:
- Always acquire locks in the **same order**
- Use `tryLock()` with timeout
- Use higher-level abstractions

### 16.3 Livelock
Threads keep responding to each other but make no progress (like two people in a hallway stepping aside for each other).

### 16.4 Starvation
A thread never gets CPU time because higher-priority threads always win.
- **Fix**: Fair locks `new ReentrantLock(true)` (fair = FIFO ordering)

### 16.5 Memory Visibility Problem
A thread's changes are not seen by other threads.
- **Fix**: volatile, synchronized, or happens-before guarantees

### 16.6 False Sharing
Two threads modify different variables that happen to share a CPU cache line → cache invalidation storms.
- **Fix**: `@Contended` annotation (JVM flag: `-XX:-RestrictContended`)

---

## 17. Best Practices & Cheat Sheet

### Lock Hierarchy
```
Lower overhead ←──────────────────────────────► Higher overhead
volatile → Atomic → synchronized → ReentrantLock → ReadWriteLock
```
Use the lowest overhead option that meets your correctness requirements.

### Quick Decision Guide

| Scenario | Use |
|---|---|
| Single flag, one writer | `volatile` |
| Counter, one operation | `AtomicInteger` |
| Short critical section | `synchronized` |
| Long critical section or tryLock needed | `ReentrantLock` |
| Read >> Write | `ReadWriteLock` or `CopyOnWriteArrayList` |
| Producer-consumer | `BlockingQueue` |
| Wait for N events | `CountDownLatch` |
| All threads sync at barrier | `CyclicBarrier` |
| Resource pool | `Semaphore` |
| Async pipeline | `CompletableFuture` |
| I/O-bound, many tasks | Virtual Threads |
| Divide-and-conquer compute | Fork/Join |

### Golden Rules
1. **Minimise shared mutable state** — immutability is the easiest concurrency fix
2. **Minimise scope of locks** — smallest critical section
3. **Never call user code inside a lock** — risk of deadlock
4. **Prefer higher-level concurrency abstractions** over raw threads
5. **Always handle InterruptedException** — restore interrupt flag or propagate
6. **Use `shutdown()` + `awaitTermination()`** — don't let executor thread leak
7. **Document thread-safety** — say whether a class is thread-safe and how
8. **Test with thread-safety tools**: `ThreadSanitizer`, `FindBugs`, `jcstress`

### InterruptedException Handling
```java
// ✅ Option 1: propagate
public void doWork() throws InterruptedException {
    Thread.sleep(1000);
}

// ✅ Option 2: restore interrupt flag
try {
    Thread.sleep(1000);
} catch (InterruptedException e) {
    Thread.currentThread().interrupt(); // restore flag!
    // handle gracefully
}

// ❌ Never swallow silently
try { Thread.sleep(1000); } catch (InterruptedException e) { } // BAD!
```

---

## Learning Path

```
Week 1: Thread basics → Lifecycle → JMM → synchronized → volatile
Week 2: Locks → Atomic → Executor framework → Future
Week 3: CompletableFuture → Concurrent Collections → BlockingQueue
Week 4: CountDownLatch → CyclicBarrier → Semaphore → Fork/Join
Week 5: Virtual Threads → Deadlock analysis → Performance tuning
```

---

*Generated for Java 21 | Reference: Java Concurrency in Practice (Goetz et al.)*
