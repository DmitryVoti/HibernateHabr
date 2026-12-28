package ru.habr.hibernate.example.app;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AppRunnerSchedulerTest {

    @Test
    void shouldRunTaskRepeatedlyWithConfiguredDelay() throws Exception {
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        try {
            AtomicInteger runs = new AtomicInteger();
            ConcurrentLinkedQueue<Long> runTimes = new ConcurrentLinkedQueue<>();
            CountDownLatch threeRuns = new CountDownLatch(3);
            ResilientTaskScheduler scheduler = new ResilientTaskScheduler(executor);

            scheduler.scheduleWithFixedDelay(() -> {
                runs.incrementAndGet();
                runTimes.add(System.nanoTime());
                threeRuns.countDown();
            }, 0, 100, TimeUnit.MILLISECONDS);

            assertTrue(threeRuns.await(2, TimeUnit.SECONDS), "Задача должна выполниться не менее трёх раз");
            assertTrue(runs.get() >= 3);
            List<Long> timestamps = List.copyOf(runTimes);
            long firstIntervalMillis = TimeUnit.NANOSECONDS.toMillis(timestamps.get(1) - timestamps.get(0));
            assertTrue(firstIntervalMillis >= 80, "Между циклами должна соблюдаться задержка 100 мс");
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(1, TimeUnit.SECONDS);
        }
    }

    @Test
    void shouldContinueSchedulingAfterFirstExecutionFails() throws Exception {
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        try {
            AtomicInteger runs = new AtomicInteger();
            CountDownLatch threeRuns = new CountDownLatch(3);
            ResilientTaskScheduler scheduler = new ResilientTaskScheduler(executor);

            scheduler.scheduleWithFixedDelay(() -> {
                int attempt = runs.incrementAndGet();
                threeRuns.countDown();
                if (attempt == 1) {
                    throw new IllegalStateException("Сбой в первом цикле");
                }
            }, 0, 50, TimeUnit.MILLISECONDS);

            assertTrue(threeRuns.await(2, TimeUnit.SECONDS), "Планировщик должен пережить первый сбой");
            assertTrue(runs.get() >= 3, "После сбоя должны состояться последующие циклы");
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(1, TimeUnit.SECONDS);
        }
    }
}
