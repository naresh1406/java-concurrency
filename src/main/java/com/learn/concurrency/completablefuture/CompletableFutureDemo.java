package com.learn.concurrency.completablefuture;

import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * TOPIC: CompletableFuture
 * Covers: async pipelines, combining, error handling, allOf/anyOf
 */
public class CompletableFutureDemo {

    // Simulated async services
    static String fetchUser(int userId) throws InterruptedException {
        Thread.sleep(200);
        return "User-" + userId;
    }

    static String fetchProfile(String username) throws InterruptedException {
        Thread.sleep(150);
        return "Profile[" + username + "]";
    }

    static String fetchOrders(int userId) throws InterruptedException {
        Thread.sleep(300);
        return "Orders[userId=" + userId + ", count=5]";
    }

    static String mergeData(String profile, String orders) {
        return profile + " + " + orders;
    }

    // ─── 1. Basic async chain ─────────────────────────────────────────────────
    static void demoBasicChain() throws Exception {
        System.out.println("\n=== Basic CompletableFuture Chain ===");

        CompletableFuture<String> pipeline =
                CompletableFuture
                        .supplyAsync(() -> {                    // async start
                            try { return fetchUser(1); }
                            catch (InterruptedException e) { throw new CompletionException(e); }
                        })
                        .thenApply(user -> user.toUpperCase())  // sync transform
                        .thenApplyAsync(user -> {               // async transform
                            try { return fetchProfile(user); }
                            catch (InterruptedException e) { throw new CompletionException(e); }
                        })
                        .thenApply(profile -> "Final: " + profile);

        System.out.println(pipeline.get(5, TimeUnit.SECONDS));
    }

    // ─── 2. thenCombine — wait for TWO futures in parallel ────────────────────
    static void demoCombine() throws Exception {
        System.out.println("\n=== thenCombine (parallel fetch) ===");

        // These run in PARALLEL — not sequentially!
        CompletableFuture<String> profileFuture = CompletableFuture.supplyAsync(() -> {
            try { return fetchProfile("User-1"); }
            catch (InterruptedException e) { throw new CompletionException(e); }
        });

        CompletableFuture<String> ordersFuture = CompletableFuture.supplyAsync(() -> {
            try { return fetchOrders(1); }
            catch (InterruptedException e) { throw new CompletionException(e); }
        });

        long start = System.currentTimeMillis();
        String merged = profileFuture.thenCombine(ordersFuture, CompletableFutureDemo::mergeData).get();
        long elapsed = System.currentTimeMillis() - start;

        System.out.println("Result: " + merged);
        System.out.printf("Time: %dms (profile=150ms + orders=300ms ran in parallel → ~300ms)%n", elapsed);
    }

    // ─── 3. allOf — wait for ALL futures ─────────────────────────────────────
    static void demoAllOf() throws Exception {
        System.out.println("\n=== allOf Demo ===");

        List<CompletableFuture<String>> futures = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            final int userId = i;
            futures.add(CompletableFuture.supplyAsync(() -> {
                try {
                    Thread.sleep((long)(Math.random() * 300));
                    return "User-" + userId;
                } catch (InterruptedException e) { throw new CompletionException(e); }
            }));
        }

        // allOf returns Void — we need to collect separately
        CompletableFuture<Void> all = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
        all.join(); // wait for all

        List<String> results = futures.stream()
                .map(CompletableFuture::join) // all done, no blocking
                .collect(Collectors.toList());

        System.out.println("All results: " + results);
    }

    // ─── 4. anyOf — first to complete wins ────────────────────────────────────
    static void demoAnyOf() throws Exception {
        System.out.println("\n=== anyOf Demo (fastest wins) ===");

        CompletableFuture<Object> fastest = CompletableFuture.anyOf(
                CompletableFuture.supplyAsync(() -> { sleep(500); return "Slow (500ms)"; }),
                CompletableFuture.supplyAsync(() -> { sleep(100); return "Fast (100ms)"; }),
                CompletableFuture.supplyAsync(() -> { sleep(300); return "Medium (300ms)"; })
        );

        System.out.println("First result: " + fastest.get());
    }

    // ─── 5. Error handling ────────────────────────────────────────────────────
    static void demoErrorHandling() throws Exception {
        System.out.println("\n=== Error Handling Demo ===");

        // exceptionally — provide fallback on failure
        String result1 = CompletableFuture.<String>supplyAsync(() -> { throw new RuntimeException("Service unavailable"); })
                .exceptionally(ex -> "Default value (fallback)")
                .get();
        System.out.println("exceptionally: " + result1);

        // handle — process both success and failure
        String result2 = CompletableFuture
                .supplyAsync(() -> {
                    if (Math.random() > 0.5) throw new RuntimeException("Random failure");
                    return "Success!";
                })
                .handle((value, ex) -> ex != null ? "Handled error: " + ex.getMessage() : value)
                .get();
        System.out.println("handle: " + result2);

        // whenComplete — side effect (logging), doesn't transform
        CompletableFuture.supplyAsync(() -> "done")
                .whenComplete((v, ex) -> {
                    if (ex != null) System.out.println("Error: " + ex);
                    else System.out.println("whenComplete — value: " + v);
                })
                .get();
    }

    // ─── 6. thenCompose — flat-map (sequential async calls) ──────────────────
    static void demoThenCompose() throws Exception {
        System.out.println("\n=== thenCompose (sequential async, no nesting) ===");

        // Wrong: thenApply gives CompletableFuture<CompletableFuture<String>> (nested!)
        // Right: thenCompose flattens it → CompletableFuture<String>
        String result = CompletableFuture
                .supplyAsync(() -> {
                    try { return fetchUser(1); }
                    catch (InterruptedException e) { throw new CompletionException(e); }
                })
                .thenCompose(user -> CompletableFuture.supplyAsync(() -> {
                    try { return fetchProfile(user); } // depends on user
                    catch (InterruptedException e) { throw new CompletionException(e); }
                }))
                .get();

        System.out.println("Composed result: " + result);
    }

    // ─── 7. Real-world: Async HTTP-like pipeline ──────────────────────────────
    static void demoRealWorldPipeline() throws Exception {
        System.out.println("\n=== Real-World Async Pipeline ===");

        long start = System.currentTimeMillis();

        // Step 1: fetch user (async)
        CompletableFuture<String> userFuture = CompletableFuture.supplyAsync(() -> {
            try { return fetchUser(42); }
            catch (InterruptedException e) { throw new CompletionException(e); }
        });

        // Step 2a & 2b: fetch profile AND orders in parallel (both depend on user)
        CompletableFuture<String> combinedFuture = userFuture.thenCompose(user -> {
            CompletableFuture<String> profile = CompletableFuture.supplyAsync(() -> {
                try { return fetchProfile(user); }
                catch (InterruptedException e) { throw new CompletionException(e); }
            });
            CompletableFuture<String> orders = CompletableFuture.supplyAsync(() -> {
                try { return fetchOrders(42); }
                catch (InterruptedException e) { throw new CompletionException(e); }
            });
            return profile.thenCombine(orders, (p, o) -> "User=" + user + " | " + p + " | " + o);
        });

        // Step 3: transform result
        String finalResult = combinedFuture
                .thenApply(data -> "[DASHBOARD] " + data)
                .exceptionally(ex -> "[ERROR] " + ex.getMessage())
                .get(5, TimeUnit.SECONDS);

        long elapsed = System.currentTimeMillis() - start;
        System.out.println(finalResult);
        System.out.printf("Total time: %dms (user=200ms, then profile+orders in parallel ~300ms)%n", elapsed);
    }

    static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    public static void main(String[] args) throws Exception {
        demoBasicChain();
        demoCombine();
        demoAllOf();
        demoAnyOf();
        demoErrorHandling();
        demoThenCompose();
        demoRealWorldPipeline();
    }
}
