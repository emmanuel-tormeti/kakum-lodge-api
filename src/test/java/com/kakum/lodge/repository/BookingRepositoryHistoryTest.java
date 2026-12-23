package com.kakum.lodge.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.BookingChange;
import com.kakum.lodge.model.BookingHistoryEntry;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Every write through BookingRepository, the seeds included, lands in the history. */
class BookingRepositoryHistoryTest {

    private static final LocalDate JAN_8 = LocalDate.of(2027, 1, 8);
    private static final LocalDate JAN_11 = LocalDate.of(2027, 1, 11);
    private static final LocalDate JAN_12 = LocalDate.of(2027, 1, 12);

    private final BookingHistoryRepository history =
            new BookingHistoryRepository(Clock.systemUTC());
    private final BookingRepository bookings = new BookingRepository(history);

    @Test
    void recordsTheSeededBookingsAsCreated() {
        assertEquals(List.of(BookingChange.CREATED), changesOf(1L));
        assertEquals(List.of(BookingChange.CREATED), changesOf(2L));
    }

    @Test
    void recordsANewBookingAsCreatedUnderItsNewId() {
        Booking saved = bookings.save(booking(null, JAN_11));

        assertEquals(3L, saved.getId());
        assertEquals(List.of(BookingChange.CREATED), changesOf(3L));
        assertEquals(saved.getId(), history.findByBookingId(3L).getFirst().snapshot().getId());
    }

    @Test
    void recordsAChangeAsUpdatedAndKeepsTheEarlierSnapshot() {
        bookings.save(booking(null, JAN_11));
        bookings.save(booking(3L, JAN_12));

        List<BookingHistoryEntry> entries = history.findByBookingId(3L);
        assertEquals(List.of(BookingChange.CREATED, BookingChange.UPDATED), changesOf(3L));
        assertEquals(JAN_11, entries.get(0).snapshot().getCheckOut());
        assertEquals(JAN_12, entries.get(1).snapshot().getCheckOut());
    }

    @Test
    void recordsADeleteAsRemovedWithTheLastSnapshotAndKeepsTheEntries() {
        bookings.save(booking(null, JAN_11));
        bookings.save(booking(3L, JAN_12));
        bookings.deleteById(3L);

        List<BookingHistoryEntry> entries = history.findByBookingId(3L);
        assertTrue(bookings.findById(3L).isEmpty());
        assertEquals(List.of(BookingChange.CREATED, BookingChange.UPDATED,
                BookingChange.REMOVED), changesOf(3L));
        assertEquals(JAN_12, entries.get(2).snapshot().getCheckOut());
    }

    @Test
    void recordsNothingWhenDeletingAnUnknownBooking() {
        bookings.deleteById(99L);

        assertTrue(history.findByBookingId(99L).isEmpty());
    }

    @Test
    void givesTheNextBookingANewIdAndItsOwnHistoryAfterADelete() {
        bookings.save(booking(null, JAN_11));
        bookings.deleteById(3L);

        Booking next = bookings.save(booking(null, JAN_11));

        assertEquals(4L, next.getId());
        assertEquals(List.of(BookingChange.CREATED), changesOf(4L));
        assertEquals(2, changesOf(3L).size());
    }

    private List<BookingChange> changesOf(Long bookingId) {
        return history.findByBookingId(bookingId).stream()
                .map(BookingHistoryEntry::change).toList();
    }

    private static Booking booking(Long id, LocalDate checkOut) {
        return new Booking(id, 3L, JAN_8, checkOut, 5, "Nana Asante", "0277001122");
    }
}
