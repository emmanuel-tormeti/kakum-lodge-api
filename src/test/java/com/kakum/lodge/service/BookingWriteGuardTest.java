package com.kakum.lodge.service;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kakum.lodge.repository.BookingHistoryRepository;
import com.kakum.lodge.repository.BookingRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class BookingWriteGuardTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 1, 8);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 1, 11);

    private final BookingWriteGuard guard = new BookingWriteGuard(
            new BookingRepository(new BookingHistoryRepository(Clock.systemUTC())));

    @Test
    void refusesAnOverlapCheckOutsideTheLock() {
        assertThrows(IllegalStateException.class,
                () -> guard.requireFree(3L, CHECK_IN, CHECK_OUT));
    }

    @Test
    void releasesTheLockWhenTheWriteThrows() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> guard.callExclusively(() -> {
            throw new IllegalArgumentException("write failed");
        }));

        // The lock is reentrant, so only another thread can show it was released.
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<Boolean> next = pool.submit(() -> guard.callExclusively(() -> true));
            assertTrue(next.get(5, SECONDS));
        }
    }

    @Test
    void makesASecondWriterWaitUntilTheFirstFinishes() throws Exception {
        CountDownLatch firstHoldsLock = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch secondRan = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<?> first = pool.submit(() -> guard.runExclusively(() -> {
                firstHoldsLock.countDown();
                awaitOrFail(releaseFirst);
            }));
            awaitOrFail(firstHoldsLock);
            Future<?> second = pool.submit(() -> guard.runExclusively(secondRan::countDown));

            assertFalse(secondRan.await(300, MILLISECONDS), "second writer ran inside the lock");
            releaseFirst.countDown();
            assertTrue(secondRan.await(5, SECONDS), "second writer never ran");
            first.get(5, SECONDS);
            second.get(5, SECONDS);
        }
    }

    private static void awaitOrFail(CountDownLatch latch) {
        try {
            assertTrue(latch.await(5, SECONDS), "timed out waiting for the other thread");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("interrupted while waiting", e);
        }
    }
}
