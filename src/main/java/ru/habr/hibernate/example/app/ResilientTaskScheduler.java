package ru.habr.hibernate.example.app;

import lombok.extern.slf4j.Slf4j;

import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Планировщик, который не прекращает периодические запуски после RuntimeException
 * в одной из итераций задачи.
 */
@Slf4j
public class ResilientTaskScheduler {

    private final ScheduledExecutorService executor;

    public ResilientTaskScheduler(ScheduledExecutorService executor) {
        this.executor = Objects.requireNonNull(executor, "executor");
    }

    public ScheduledFuture<?> scheduleWithFixedDelay(
            Runnable task,
            long initialDelay,
            long delay,
            TimeUnit unit
    ) {
        Objects.requireNonNull(task, "task");
        Objects.requireNonNull(unit, "unit");
        if (initialDelay < 0 || delay <= 0) {
            throw new IllegalArgumentException("Задержки должны быть неотрицательной и положительной соответственно");
        }

        return executor.scheduleWithFixedDelay(() -> {
            try {
                task.run();
            } catch (RuntimeException exception) {
                log.error("Ошибка периодической задачи; следующие запуски будут продолжены", exception);
            }
        }, initialDelay, delay, unit);
    }
}
