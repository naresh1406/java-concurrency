# ☕ Java Concurrency Learning Project

Hands-on examples covering every major Java 21 concurrency topic — from basic thread creation through virtual threads, with working demos you can run individually or all at once.

---

## 📚 Topics Covered

| # | Topic | Class | Key Concepts |
|---|-------|-------|-------------|
| 1 | **Thread Basics** | `ThreadBasicsDemo` | Thread creation, lifecycle, `join`, `Callable`, `FutureTask` |
| 2 | **Synchronization** | `SynchronizationDemo` | Race conditions, `synchronized`, `volatile`, `wait`/`notify`, bounded buffer |
| 3 | **Locks** | `LocksDemo` | `ReentrantLock`, `ReadWriteLock`, `StampedLock`, `Condition` |
| 4 | **Atomic Variables** | `AtomicDemo` | CAS, `AtomicInteger`, `LongAdder`, ABA problem, lock-free stack |
| 5 | **Executor Framework** | `ExecutorDemo` | Thread pools, `Future`, `ScheduledExecutorService`, `ForkJoinPool` |
| 6 | **CompletableFuture** | `CompletableFutureDemo` | Async pipelines, chaining, combining, exception handling |
| 7 | **Concurrent Collections** | `ConcurrentCollectionsDemo` | `ConcurrentHashMap`, `BlockingQueue`, `CopyOnWriteArrayList` |
| 8 | **Coordination** | `CoordinationDemo` | `CountDownLatch`, `CyclicBarrier`, `Semaphore`, `Phaser`, `Exchanger` |
| 9 | **Virtual Threads** | `VirtualThreadsDemo` | Java 21 virtual threads, structured concurrency |
| 10 | **Deadlock & Problems** | `DeadlockDemo` | Deadlock demo, lock ordering fix, `tryLock` fix |

---

## 🚀 Getting Started

### Prerequisites
- Java 21+
- Maven 3.8+

### Clone & Build

```bash
git clone https://github.com/naresh1406/java-concurrency.git
cd java-concurrency
mvn compile
```

### Run Interactively (choose a topic from the menu)

```bash
mvn exec:java -Dexec.mainClass="com.learn.concurrency.Main"
```

### Run All Topics at Once

```bash
mvn exec:java -Dexec.mainClass="com.learn.concurrency.Main" -Dexec.args="0"
```

### Run a Specific Topic by Number

```bash
# e.g. Topic 9 — Virtual Threads
mvn exec:java -Dexec.mainClass="com.learn.concurrency.Main" -Dexec.args="9"
```

### Run a Demo Class Directly

```bash
mvn exec:java -Dexec.mainClass="com.learn.concurrency.virtual_threads.VirtualThreadsDemo"
mvn exec:java -Dexec.mainClass="com.learn.concurrency.completablefuture.CompletableFutureDemo"
# ... and so on for any class in the table above
```

---

## 📁 Project Structure

```
java-concurrency/
├── src/main/java/com/learn/concurrency/
│   ├── Main.java                          # Interactive menu entry point
│   ├── basics/           ThreadBasicsDemo.java
│   ├── synchronization/  SynchronizationDemo.java
│   ├── locks/            LocksDemo.java
│   ├── atomic/           AtomicDemo.java
│   ├── executors/        ExecutorDemo.java
│   ├── completablefuture/CompletableFutureDemo.java
│   ├── concurrent_collections/ ConcurrentCollectionsDemo.java
│   ├── coordination/     CoordinationDemo.java
│   ├── virtual_threads/  VirtualThreadsDemo.java
│   └── memory_model/     DeadlockDemo.java
├── notes/
│   ├── JAVA_CONCURRENCY_NOTES.md          # Detailed theory notes
│   └── JAVA_CONCURRENCY_NOTES.pdf         # PDF version
└── pom.xml
```

---

## 📝 Notes

Detailed theory notes covering all topics are available in the [`notes/`](notes/) folder:
- [`JAVA_CONCURRENCY_NOTES.md`](notes/JAVA_CONCURRENCY_NOTES.md) — Markdown (readable on GitHub)
- [`JAVA_CONCURRENCY_NOTES.pdf`](notes/JAVA_CONCURRENCY_NOTES.pdf) — PDF version

---

## 🛠 Tech Stack

- **Java 21** — Virtual threads, structured concurrency
- **Maven** — Build & dependency management
- **JUnit 5** — Testing concurrency code
- **Awaitility** — Async assertions in tests
