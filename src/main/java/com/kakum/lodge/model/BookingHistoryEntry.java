package com.kakum.lodge.model;

import java.time.Instant;

/**
 * One write to a booking. The snapshot is the booking as saved, or as it was when deleted;
 * {@link Booking} is immutable, so the entry cannot change after it is recorded.
 */
public record BookingHistoryEntry(BookingChange change, Instant at, Booking snapshot) {
}
