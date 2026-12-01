# Concurrent Virtual-Thread File Manager (Pure Java 21)

A high-concurrency, asynchronous file management engine built from scratch in **pure Java 21** — deliberately engineered without frameworks like Spring so every concurrency primitive, locking boundary, asynchronous pipeline, and dependency-injection container is explicit and observable.

![Java](https://img.shields.io/badge/Java-21%2B-orange)
![Concurrency](https://img.shields.io/badge/Concurrency-Virtual%20Threads-blue)
![Locking](https://img.shields.io/badge/Locking-ReentrantReadWriteLock-green)
![Architecture](https://img.shields.io/badge/Design-SOLID%20%7C%20Zero%20Frameworks-purple)

---

## Why Pure Java?

Modern frameworks auto-configure thread pools, proxies, and dependency graphs behind annotations (`@Async`, `@Configuration`, `@Bean`). While convenient, that abstraction hides how concurrency works under the hood.

This project implements those patterns directly using standard JDK APIs:
- **Java 21 Virtual Threads** (`Executors.newVirtualThreadPerTaskExecutor()`) for lightweight, scalable blocking file I/O.
- **Per-Path `ReentrantReadWriteLock`** stored in a `ConcurrentHashMap` for fine-grained concurrency without carrier-thread pinning.
- **`CompletableFuture` pipelines** explicitly bound to the virtual-thread executor (bypassing `ForkJoinPool.commonPool()`).
- **Manual IoC / Configuration Container** (`FileManagerConfig` implementing `AutoCloseable`) following SOLID principles.

---

## Architecture Overview

```mermaid
flowchart TD
    Main["Main / Client"] --> Config["FileManagerConfig (Pure Java IoC + AutoCloseable)"]
    Config -->|provides| FM["FileManager (Interface)"]
    Impl["ConcurrentFileManagerImpl"] -.->|implements| FM
    Config -->|injects| LockMgr["PathLockManager (Per-Path ReentrantReadWriteLock)"]
    Config -->|injects| Exec["Virtual Thread ExecutorService"]
    Impl -->|uses| LockMgr
    Impl -->|schedules tasks on| Exec
    LockMgr -->|protects access to| FS[("Host File System (java.nio.file)")]
```

### Package & Module Breakdown

| Component | Responsibility | Principle / Pattern |
| :--- | :--- | :--- |
| `core/FileManager.java` | Async file operations contract returning `CompletableFuture` | **Interface Segregation (ISP)** & **Dependency Inversion (DIP)** |
| `core/ConcurrentFileManagerImpl.java` | Non-blocking file I/O implementation wired via constructor injection | **Single Responsibility (SRP)** & **Open/Closed (OCP)** |
| `lock/PathLockManager.java` | Path normalization, lock registry (`ConcurrentHashMap`), and safe lock wrappers | **Execute-Around Pattern** (guarantees `unlock()` in `finally`) |
| `config/FileManagerConfig.java` | Instantiates, wires, and cleanly shuts down singleton dependencies | **Pure Java IoC Container** & **`AutoCloseable` lifecycle** |
| `Main.java` | Entry point demonstrating async composition and concurrent execution | Bootstraps context via `try-with-resources` |

---

## Concurrency Design Deep Dive

### 1. Per-Path `ReentrantReadWriteLock`
A single global lock would needlessly block operations on unrelated files. Instead, `PathLockManager` normalizes each path (`path.toAbsolutePath().normalize()`) and maintains an isolated fair `ReentrantReadWriteLock(true)` per path inside a `ConcurrentHashMap`:
- **Different files, zero contention:** Writing to `fileA.txt` never blocks reading or writing `fileB.txt`.
- **Concurrent Readers:** Multiple virtual threads holding `readLock()` execute simultaneously on the same file.
- **Exclusive Writers:** A thread acquiring `writeLock()` waits for active readers/writers and blocks incoming readers until the write completes.

### 2. Virtual Threads + `j.u.c.locks` (No Carrier Pinning)
`ReentrantReadWriteLock` parks waiting threads via `LockSupport` rather than OS monitor locks (`synchronized`), allowing Java 21 virtual threads to unmount cleanly from their carrier platform threads while waiting for contested locks or file I/O.

### 3. Execute-Around Pattern for Leak-Free Locking
Instead of scattering `lock()` / `try` / `finally { unlock(); }` boilerplate across every service method, `PathLockManager` accepts `Supplier<T>` / `Runnable` lambdas:
```java
lockManager.executeWithReadLock(filePath, () -> Files.readString(filePath));
lockManager.executeWithWriteLock(filePath, () -> Files.writeString(filePath, content, ...));
```
Even if an `IOException` occurs during disk access, the `finally` block guarantees lock release before propagating an `UncheckedIOException` through the `CompletableFuture`.

### 4. Explicit Executor Routing & Clean Shutdown
`ConcurrentFileManagerImpl` passes the injected `ExecutorService` to `CompletableFuture.supplyAsync(task, executor)` and `CompletableFuture.runAsync(task, executor)`, ensuring tasks execute on virtual threads instead of `ForkJoinPool.commonPool()`. Wrapping `FileManagerConfig` in `try-with-resources` calls `ExecutorService.close()`, waiting for all in-flight virtual threads to finish before exiting.

---

## Currently Implemented API

```java
public interface FileManager {
    CompletableFuture<Boolean> createFolder(Path dirPath);
    CompletableFuture<Boolean> createFile(Path filePath);
    CompletableFuture<Void> writeFile(Path filePath, String content);
    CompletableFuture<String> readFile(Path filePath);
}
```

### Example Usage

```java
try (FileManagerConfig config = new FileManagerConfig()) {
    FileManager fileManager = config.fileManager();

    Path folder = Paths.get("demo-data");
    Path file = folder.resolve("sample.txt");

    // 1. Create folder and file asynchronously in sequence
    fileManager.createFolder(folder)
            .thenCompose(created -> fileManager.createFile(file))
            .join();

    // 2. Write content, then launch concurrent readers
    fileManager.writeFile(file, "Hello from SOLID Pure Java!").join();

    CompletableFuture<String> readTask1 = fileManager.readFile(file);
    CompletableFuture<String> readTask2 = fileManager.readFile(file);

    CompletableFuture.allOf(readTask1, readTask2).join();
    System.out.println("Result 1: " + readTask1.join());
    System.out.println("Result 2: " + readTask2.join());
}
```

---

## Getting Started

### Prerequisites
- **Java 21 or newer** (required for Virtual Threads `Executors.newVirtualThreadPerTaskExecutor()` and `ExecutorService.close()`)

### Compile & Run
From the repository root:

```bash
javac -d out Main.java config/*.java core/*.java lock/*.java
java -cp out multithreading.filemanager.Main
```

---

## Roadmap

- [ ] **Safe Lock Eviction:** Reference-counted cleanup of `PathLockManager` entries to prevent unbounded map growth after deletions.
- [ ] **Streaming Copy & Move:** Chunked `FileChannel` / `ByteBuffer` transfers with deadlock-free canonical path lock ordering (`src` vs `dest`).
- [ ] **Recursive Delete:** Parent-child hierarchical locking for directory tree deletion.
- [ ] **Real-Time File Watcher:** Background `java.nio.file.WatchService` running on virtual threads with event debouncing.
- [ ] **Parallel Search & Checksums:** Separating blocking I/O (virtual threads) from CPU-heavy hashing/compression (bounded platform thread pool).
