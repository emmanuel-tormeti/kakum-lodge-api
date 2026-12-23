package com.kakum.lodge.repository;

import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.BookingChange;
import com.kakum.lodge.model.BookingHistoryEntry;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Every write to every booking, in order, by booking id. Entries are only ever appended:
 * there is no way to edit or remove one, so a disputed stay can always be reconstructed.
 */
@Repository
public class BookingHistoryRepository {

    private final Map<Long, List<BookingHistoryEntry>> entries = new ConcurrentHashMap<>();
    private final Clock clock;

    public BookingHistoryRepository(Clock clock) { this.clock = clock; }

    public void append(BookingChange change, Booking snapshot) {
        entries.computeIfAbsent(snapshot.getId(), id -> new CopyOnWriteArrayList<>())
                .add(new BookingHistoryEntry(change, clock.instant(), snapshot));
    }

    /** @return the entries oldest first, as an unmodifiable copy; empty for an unknown id */
    public List<BookingHistoryEntry> findByBookingId(Long bookingId) {
        return List.copyOf(entries.getOrDefault(bookingId, List.of()));
    }
}
