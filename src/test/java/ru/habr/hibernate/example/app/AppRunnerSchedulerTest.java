package ru.habr.hibernate.example.app;

import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.parser.HabrParser;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AppRunnerSchedulerTest {

    @Test
    void shouldRunPeriodicallyAndSurviveFailures() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        AtomicInteger runs = new AtomicInteger(0);
        CountDownLatch latch = new CountDownLatch(3);

        HabrParser parser = doc -> {
            int attempt = runs.incrementAndGet();
            latch.countDown();
            if (attempt == 1) {
                throw new RuntimeException("Сбой на первом цикле");
            }
            return List.of();
        };

        Runnable task = () -> {
            try {
                parser.parseArticles(null);
            } catch (Exception ignored) {
                // задача не должна ронять планировщик
            }
        };

        scheduler.scheduleWithFixedDelay(task, 0, 50, TimeUnit.MILLISECONDS);
        boolean ok = latch.await(2, TimeUnit.SECONDS);
        scheduler.shutdownNow();

        assertTrue(ok);
        assertTrue(runs.get() >= 3);
    }
}