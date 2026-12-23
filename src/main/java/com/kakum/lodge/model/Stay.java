package com.kakum.lodge.model;

import java.time.LocalDate;

/**
 * The nights from check-in to check-out. This is the one place that decides whether two stays
 * overlap, for both the booking check and the availability answer.
 */
public record Stay(LocalDate checkIn, LocalDate checkOut) {

    /** @throws IllegalArgumentException if check-out is not after check-in */
    public Stay {
        if (!checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException("Check-out " + checkOut
                    + " is not after check-in " + checkIn);
        }
    }

    public static Stay of(Booking booking) {
        return new Stay(booking.getCheckIn(), booking.getCheckOut());
    }

    /** Each stay starts before the other ends, so back-to-back stays do not overlap. */
    public boolean overlaps(Stay other) {
        return checkIn.isBefore(other.checkOut) && other.checkIn.isBefore(checkOut);
    }
}
