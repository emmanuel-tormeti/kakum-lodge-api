package com.kakum.lodge.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kakum.lodge.model.Booking;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChargedPriceRepositoryTest {

    private static final BigDecimal PRICE = new BigDecimal("3600.00");

    private final ChargedPriceRepository chargedPrices = new ChargedPriceRepository();

    @Test
    void findsTheChargeRecordedForABooking() {
        chargedPrices.save(3L, PRICE);

        assertEquals(Optional.of(PRICE), chargedPrices.findByBookingId(3L));
    }

    @Test
    void findsNothingForABookingWithNoCharge() {
        assertTrue(chargedPrices.findByBookingId(1L).isEmpty());
    }

    @Test
    void neverOverwritesARecordedCharge() {
        chargedPrices.save(3L, PRICE);

        assertThrows(IllegalStateException.class,
                () -> chargedPrices.save(3L, new BigDecimal("1.00")));
        assertEquals(Optional.of(PRICE), chargedPrices.findByBookingId(3L));
    }

    // A charge records what happened, so deleting the booking must not remove it.
    @Test
    void keepsTheChargeAfterTheBookingIsDeleted() {
        BookingRepository bookings =
                new BookingRepository(new BookingHistoryRepository(Clock.systemUTC()));
        Booking saved = bookings.save(new Booking(null, 3L, LocalDate.of(2027, 1, 8),
                LocalDate.of(2027, 1, 11), 5, "Nana Asante", "0277001122"));
        chargedPrices.save(saved.getId(), PRICE);

        bookings.deleteById(saved.getId());

        assertEquals(Optional.of(PRICE), chargedPrices.findByBookingId(saved.getId()));
    }
}
