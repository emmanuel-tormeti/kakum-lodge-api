package com.kakum.lodge.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.BookingChange;
import com.kakum.lodge.model.BookingHistoryEntry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class BookingHistoryRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-12-17T09:00:00Z");
    private static final Booking BOOKING = new Booking(3L, 3L, LocalDate.of(2027, 1, 8),
            LocalDate.of(2027, 1, 11), 5, "Nana Asante", "0277001122");

    private final BookingHistoryRepository history =
            new BookingHistoryRepository(Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void returnsTheEntriesInTheOrderTheyWereAdded() {
        history.append(BookingChange.CREATED, BOOKING);
        history.append(BookingChange.UPDATED, BOOKING);
        history.append(BookingChange.REMOVED, BOOKING);

        assertEquals(List.of(BookingChange.CREATED, BookingChange.UPDATED, BookingChange.REMOVED),
                history.findByBookingId(3L).stream().map(BookingHistoryEntry::change).toList());
    }

    @Test
    void returnsNothingForAnUnknownBooking() {
        assertTrue(history.findByBookingId(99L).isEmpty());
    }

    @Test
    void neverLetsACallerChangeTheStoredEntries() {
        history.append(BookingChange.CREATED, BOOKING);
        List<BookingHistoryEntry> before = history.findByBookingId(3L);

        tryToClear(history.findByBookingId(3L));

        assertEquals(before, history.findByBookingId(3L));
        history.append(BookingChange.UPDATED, BOOKING);
        assertEquals(1, before.size());
        assertEquals(2, history.findByBookingId(3L).size());
    }

    // Whether the returned list refuses the change or takes it, the stored history must not move.
    private static void tryToClear(List<BookingHistoryEntry> returned) {
        try {
            returned.clear();
        } catch (UnsupportedOperationException readOnlyCopy) {
            // an accepted outcome: the assertion is on the stored history, not on the copy
        }
    }

    @Test
    void stampsEachEntryWithTheClock() {
        history.append(BookingChange.CREATED, BOOKING);

        assertEquals(NOW, history.findByBookingId(3L).getFirst().at());
    }
}
