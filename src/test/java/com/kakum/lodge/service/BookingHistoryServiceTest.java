package com.kakum.lodge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.kakum.lodge.dto.BookingHistoryEntryResponse;
import com.kakum.lodge.dto.BookingHistoryResponse;
import com.kakum.lodge.dto.BookingStatus;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.BookingChange;
import com.kakum.lodge.repository.BookingHistoryRepository;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.ChargedPriceRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class BookingHistoryServiceTest {

    private static final LocalDate JAN_8 = LocalDate.of(2027, 1, 8);
    private static final LocalDate JAN_11 = LocalDate.of(2027, 1, 11);
    private static final LocalDate JAN_12 = LocalDate.of(2027, 1, 12);
    private static final BigDecimal CHARGED = new BigDecimal("3600.00");

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-17T09:00:00Z"));
    private final BookingHistoryRepository history = new BookingHistoryRepository(clock);
    private final BookingRepository bookings = new BookingRepository(history);
    private final ChargedPriceRepository chargedPrices = new ChargedPriceRepository();
    private final BookingHistoryService service = new BookingHistoryService(history,
            chargedPrices);

    @Test
    void refusesABookingThatNeverExisted() {
        assertThrows(NotFoundException.class, () -> service.historyOf(99L));
    }

    @Test
    void keepsTheFullHistoryOfADeletedBooking() {
        bookings.save(booking(null, JAN_11));
        bookings.deleteById(3L);

        BookingHistoryResponse response = service.historyOf(3L);

        assertEquals(BookingStatus.REMOVED, response.status());
        assertEquals(List.of(BookingChange.CREATED, BookingChange.REMOVED),
                response.entries().stream().map(BookingHistoryEntryResponse::change).toList());
    }

    @Test
    void showsThePriceChargedForAnOnlineBooking() {
        bookings.save(booking(null, JAN_11));
        chargedPrices.save(3L, CHARGED);

        assertEquals(CHARGED, service.historyOf(3L).chargedPrice());
    }

    @Test
    void showsNoPriceForAFrontDeskBooking() {
        BookingHistoryResponse seeded = service.historyOf(1L);

        assertNull(seeded.chargedPrice());
        assertEquals(BookingStatus.ACTIVE, seeded.status());
    }

    @Test
    void keepsTheOriginalChargeAndDatesAfterTheFrontDeskChangesThem() {
        bookings.save(booking(null, JAN_11));
        chargedPrices.save(3L, CHARGED);
        clock.advance(Duration.ofMinutes(5));
        bookings.save(booking(3L, JAN_12));

        BookingHistoryResponse response = service.historyOf(3L);

        assertEquals(CHARGED, response.chargedPrice());
        assertEquals(JAN_11, response.entries().get(0).booking().checkOut());
        assertEquals(JAN_12, response.entries().get(1).booking().checkOut());
        assertEquals(Instant.parse("2026-12-17T09:05:00Z"), response.entries().get(1).at());
    }

    private static Booking booking(Long id, LocalDate checkOut) {
        return new Booking(id, 3L, JAN_8, checkOut, 5, "Nana Asante", "0277001122");
    }
}
