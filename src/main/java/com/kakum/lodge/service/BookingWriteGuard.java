package com.kakum.lodge.service;

import com.kakum.lodge.exception.BookingConflictException;
import com.kakum.lodge.model.Stay;
import com.kakum.lodge.repository.BookingRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * The one lock shared by every booking write, and the overlap check that must run under it.
 * Spring injects the same instance into every service, so the lock covers all of them.
 */
@Component
public class BookingWriteGuard {

    private final ReentrantLock lock = new ReentrantLock();
    private final BookingRepository bookings;

    public BookingWriteGuard(BookingRepository bookings) { this.bookings = bookings; }

    /** Runs the write while holding the lock; whatever it throws passes through unchanged. */
    public <T> T callExclusively(Supplier<T> write) {
        lock.lock();
        try {
            return write.get();
        } finally {
            lock.unlock();
        }
    }

    /** As {@link #callExclusively(Supplier)}, for a write that returns nothing. */
    public void runExclusively(Runnable write) {
        callExclusively(() -> {
            write.run();
            return null;
        });
    }

    /**
     * Two stays overlap when each starts before the other ends, so a check-in on another
     * guest's check-out day is allowed.
     *
     * @throws BookingConflictException if any booking of the cabin overlaps the given nights
     * @throws IllegalStateException if called outside {@link #callExclusively(Supplier)}, where
     *         another write could book the same nights between this check and the save
     */
    public void requireFree(Long cabinId, LocalDate checkIn, LocalDate checkOut) {
        if (!lock.isHeldByCurrentThread()) {
            throw new IllegalStateException("requireFree must run inside the write lock");
        }
        Stay requested = new Stay(checkIn, checkOut);
        boolean taken = bookings.findByCabinId(cabinId).stream()
                .anyMatch(existing -> requested.overlaps(Stay.of(existing)));
        if (taken) {
            throw new BookingConflictException("Cabin " + cabinId + " is already booked for some"
                    + " of the nights from " + checkIn + " to " + checkOut);
        }
    }
}
