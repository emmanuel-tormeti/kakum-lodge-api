package com.kakum.lodge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kakum.lodge.dto.BookingOutcome;
import com.kakum.lodge.dto.NewBookingRequest;
import com.kakum.lodge.exception.BookingConflictException;
import com.kakum.lodge.exception.IdempotencyKeyReuseException;
import com.kakum.lodge.exception.InvalidFieldException;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.Cabin;
import com.kakum.lodge.repository.BookingHistoryRepository;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.CabinRepository;
import com.kakum.lodge.repository.ChargedPriceRepository;
import com.kakum.lodge.repository.IdempotencyKeyRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The new booking flow built from plain objects, with the seeded data and a test clock. */
class CabinBookingServiceTest {

    private static final String SAMPLE_IDEMPOTENCY_KEY = "00000000-0000-4000-8000-000000000001";
    private static final Duration RETENTION = Duration.ofHours(24);
    private static final long CANOPY = 1L;
    private static final long FOREST_FAMILY = 3L;
    private static final long RIVERSIDE = 2L;
    private static final long UNKNOWN_CABIN = 99L;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-17T09:00:00Z"));
    private final BookingRepository bookings =
            new BookingRepository(new BookingHistoryRepository(clock));
    private final ChargedPriceRepository chargedPrices = new ChargedPriceRepository();
    private final CabinRepository cabins = new CabinRepository();
    private final CabinBookingService service = new CabinBookingService(bookings,
            cabins, new IdempotencyRecords(new IdempotencyKeyRepository(),
                    new IdempotencyKeyValidator(), clock, RETENTION),
            new BookingWriteGuard(bookings), new NightlyRatePricingPolicy(), chargedPrices);

    @Test
    void recordsThePriceChargedUnderTheNewBookingsId() {
        BookingOutcome created = bookForestFamily(SAMPLE_IDEMPOTENCY_KEY);

        assertEquals(Optional.of(new BigDecimal("3600.00")),
                chargedPrices.findByBookingId(created.response().id()));
    }

    @Test
    void returnsThePriceCharged() {
        BookingOutcome created = bookForestFamily(SAMPLE_IDEMPOTENCY_KEY);

        assertEquals(new BigDecimal("3600.00"), created.response().totalPrice());
    }

    // Seeded booking 1 holds Riverside from 2026-12-20 to 2026-12-23.
    @Test
    void recordsNeitherABookingNorAPriceOnAConflict() {
        assertThrows(BookingConflictException.class, () -> service.create(RIVERSIDE,
                SAMPLE_IDEMPOTENCY_KEY, request("2026-12-21", "2026-12-22")));

        assertEquals(2, bookings.findAll().size());
        assertTrue(chargedPrices.findByBookingId(3L).isEmpty());
    }

    @Test
    void answersARetryWithTheSameBookingAndWritesNothing() {
        BookingOutcome first = bookForestFamily(SAMPLE_IDEMPOTENCY_KEY);
        BookingOutcome retry = bookForestFamily(SAMPLE_IDEMPOTENCY_KEY);

        assertFalse(first.replayed());
        assertTrue(retry.replayed());
        assertEquals(first.response(), retry.response());
        assertEquals(first.location(), retry.location());
        assertEquals(3, bookings.findAll().size());
    }

    @Test
    void replaysTheOriginalAnswerAfterTheBookingIsDeleted() {
        BookingOutcome first = bookForestFamily(SAMPLE_IDEMPOTENCY_KEY);
        bookings.deleteById(first.response().id());

        BookingOutcome retry = bookForestFamily(SAMPLE_IDEMPOTENCY_KEY);

        assertEquals(first.response(), retry.response());
        assertEquals(2, bookings.findAll().size());
    }

    @Test
    void refusesTheKeyForADifferentRequest() {
        bookForestFamily(SAMPLE_IDEMPOTENCY_KEY);

        assertThrows(IdempotencyKeyReuseException.class, () -> service.create(FOREST_FAMILY,
                SAMPLE_IDEMPOTENCY_KEY, request("2027-02-01", "2027-02-03")));
        assertEquals(3, bookings.findAll().size());
    }

    @Test
    void storesNoKeyForAConflict() {
        assertThrows(BookingConflictException.class, () -> service.create(RIVERSIDE,
                SAMPLE_IDEMPOTENCY_KEY, request("2026-12-21", "2026-12-22")));

        assertFalse(bookForestFamily(SAMPLE_IDEMPOTENCY_KEY).replayed());
    }

    @Test
    void storesNoKeyForAnUnknownCabin() {
        assertThrows(NotFoundException.class, () -> service.create(UNKNOWN_CABIN,
                SAMPLE_IDEMPOTENCY_KEY, request("2027-01-08", "2027-01-11")));

        assertFalse(bookForestFamily(SAMPLE_IDEMPOTENCY_KEY).replayed());
    }

    @Test
    void storesNoKeyForBadDates() {
        assertThrows(InvalidFieldException.class, () -> service.create(FOREST_FAMILY,
                SAMPLE_IDEMPOTENCY_KEY, request("2027-01-11", "2027-01-08")));

        assertFalse(bookForestFamily(SAMPLE_IDEMPOTENCY_KEY).replayed());
    }

    // Once the key has expired the retry is a new request, and its own booking holds the nights.
    @Test
    void treatsARetryAfterTheRetentionAsANewRequest() {
        bookForestFamily(SAMPLE_IDEMPOTENCY_KEY);
        clock.advance(RETENTION);

        assertThrows(BookingConflictException.class,
                () -> bookForestFamily(SAMPLE_IDEMPOTENCY_KEY));
    }

    // Canopy (cabin 1) sleeps 2.
    @ParameterizedTest(name = "{0} guests: accepted {1}")
    @CsvSource({"1, true", "2, true", "3, false"})
    void acceptsNoMoreGuestsThanTheCabinSleeps(int guests, boolean accepted) {
        if (accepted) {
            assertEquals(guests, bookCanopy(SAMPLE_IDEMPOTENCY_KEY, guests).response().guests());
            return;
        }
        InvalidFieldException ex = assertThrows(InvalidFieldException.class,
                () -> bookCanopy(SAMPLE_IDEMPOTENCY_KEY, guests));

        assertEquals("guests", ex.getField());
        assertEquals("must be at most 2", ex.getMessage());
        assertEquals(2, bookings.findAll().size());
        assertTrue(chargedPrices.findByBookingId(3L).isEmpty());
    }

    @Test
    void storesNoKeyForTooManyGuests() {
        assertThrows(InvalidFieldException.class, () -> bookCanopy(SAMPLE_IDEMPOTENCY_KEY, 3));

        assertFalse(bookCanopy(SAMPLE_IDEMPOTENCY_KEY, 2).replayed());
    }

    // The guest count is checked after the key lookup, so a retry still gets its answer.
    @Test
    void replaysTheOriginalEvenIfTheCabinNowSleepsFewer() {
        BookingOutcome first = bookCanopy(SAMPLE_IDEMPOTENCY_KEY, 2);
        cabins.save(new Cabin(CANOPY, "Canopy", 1, new BigDecimal("650.00")));

        BookingOutcome retry = bookCanopy(SAMPLE_IDEMPOTENCY_KEY, 2);

        assertTrue(retry.replayed());
        assertEquals(first.response(), retry.response());
    }

    @Test
    void refusesAReusedKeyBeforeCountingGuests() {
        bookCanopy(SAMPLE_IDEMPOTENCY_KEY, 2);

        assertThrows(IdempotencyKeyReuseException.class,
                () -> bookCanopy(SAMPLE_IDEMPOTENCY_KEY, 3));
    }

    // Riverside (cabin 2) sleeps 4; seeded booking 1 holds it from 2026-12-20 to 2026-12-23.
    @Test
    void countsGuestsBeforeCheckingForAnOverlap() {
        InvalidFieldException ex = assertThrows(InvalidFieldException.class,
                () -> service.create(RIVERSIDE, SAMPLE_IDEMPOTENCY_KEY,
                        request(5, "2026-12-21", "2026-12-22")));

        assertEquals("guests", ex.getField());
    }

    private BookingOutcome bookCanopy(String key, int guests) {
        return service.create(CANOPY, key, request(guests, "2027-01-08", "2027-01-11"));
    }

    private BookingOutcome bookForestFamily(String key) {
        return service.create(FOREST_FAMILY, key, request("2027-01-08", "2027-01-11"));
    }

    private static NewBookingRequest request(String checkIn, String checkOut) {
        return request(2, checkIn, checkOut);
    }

    private static NewBookingRequest request(int guests, String checkIn, String checkOut) {
        return new NewBookingRequest(LocalDate.parse(checkIn), LocalDate.parse(checkOut), guests,
                "Nana Asante", "0277001122");
    }
}
