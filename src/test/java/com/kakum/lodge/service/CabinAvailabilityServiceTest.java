package com.kakum.lodge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kakum.lodge.dto.AvailabilityResponse;
import com.kakum.lodge.dto.BookedRange;
import com.kakum.lodge.dto.NewBookingRequest;
import com.kakum.lodge.exception.BookingConflictException;
import com.kakum.lodge.exception.InvalidFieldException;
import com.kakum.lodge.exception.InvalidFieldsException;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.repository.BookingHistoryRepository;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.CabinRepository;
import com.kakum.lodge.repository.ChargedPriceRepository;
import com.kakum.lodge.repository.IdempotencyKeyRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Seeded booking 1 holds cabin 2 (Riverside) from 2026-12-20 to 2026-12-23. */
class CabinAvailabilityServiceTest {

    private static final String NOT_EMPTY = "must not be empty";
    private static final String NOT_A_DATE = "must be a date in the form yyyy-MM-dd";
    private static final long RIVERSIDE = 2L;
    private static final long FOREST_FAMILY = 3L;
    private static final BookedRange SEEDED_STAY =
            new BookedRange(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 23));

    private final CabinRepository cabins = new CabinRepository();
    private final BookingRepository bookings =
            new BookingRepository(new BookingHistoryRepository(Clock.systemUTC()));
    private final CabinAvailabilityService service =
            new CabinAvailabilityService(cabins, bookings);

    @Test
    void reportsAFreeRangeWithNoBookedRanges() {
        AvailabilityResponse answer = service.availability(FOREST_FAMILY, "2027-01-08",
                "2027-01-11");

        assertTrue(answer.available());
        assertTrue(answer.bookedRanges().isEmpty());
    }

    @ParameterizedTest(name = "{0}: {1} to {2}")
    @CsvSource({
            "partial overlap at the start,  2026-12-19, 2026-12-21",
            "partial overlap at the end,    2026-12-22, 2026-12-25",
            "same dates,                    2026-12-20, 2026-12-23",
            "inside the existing stay,      2026-12-21, 2026-12-22",
            "around the existing stay,      2026-12-19, 2026-12-24"
    })
    void reportsTheBookedRangeThatOverlaps(String shape, String checkIn, String checkOut) {
        AvailabilityResponse answer = service.availability(RIVERSIDE, checkIn, checkOut);

        assertFalse(answer.available());
        assertEquals(List.of(SEEDED_STAY), answer.bookedRanges());
    }

    @ParameterizedTest(name = "{0} to {1}")
    @CsvSource({"2026-12-23, 2026-12-25", "2026-12-18, 2026-12-20"})
    void reportsBackToBackRangesAsFree(String checkIn, String checkOut) {
        assertTrue(service.availability(RIVERSIDE, checkIn, checkOut).available());
    }

    @Test
    void reportsTheSameNightsInAnotherCabinAsFree() {
        assertTrue(service.availability(FOREST_FAMILY, "2026-12-20", "2026-12-23").available());
    }

    @Test
    void stopsCountingABookingOnceItIsRemoved() {
        bookings.deleteById(1L);

        assertTrue(service.availability(RIVERSIDE, "2026-12-20", "2026-12-23").available());
    }

    @Test
    void sortsTheBookedRangesByCheckIn() {
        bookings.save(stay(FOREST_FAMILY, "2027-01-15", "2027-01-18"));
        bookings.save(stay(FOREST_FAMILY, "2027-01-08", "2027-01-11"));

        assertEquals(List.of(range("2027-01-08", "2027-01-11"), range("2027-01-15", "2027-01-18")),
                service.availability(FOREST_FAMILY, "2027-01-01", "2027-01-31").bookedRanges());
    }

    // The front desk endpoints can still double-book, so two ranges may share nights.
    @Test
    void listsEachOfTwoOverlappingFrontDeskBookings() {
        bookings.save(stay(RIVERSIDE, "2026-12-21", "2026-12-22"));

        assertEquals(List.of(SEEDED_STAY, range("2026-12-21", "2026-12-22")),
                service.availability(RIVERSIDE, "2026-12-20", "2026-12-23").bookedRanges());
    }

    @Test
    void refusesAnUnknownCabin() {
        NotFoundException ex = assertThrows(NotFoundException.class,
                () -> service.availability(99L, "2027-01-08", "2027-01-11"));

        assertEquals("Cabin 99 not found", ex.getMessage());
    }

    @ParameterizedTest(name = "checkIn [{0}], checkOut [{1}] names {2}")
    @CsvSource(value = {
            "NULL,       2027-01-11, checkIn",
            "'  ',       2027-01-11, checkIn",
            "2027-01-08, NULL,       checkOut",
            "2027-01-08, '',         checkOut"
    }, nullValues = "NULL")
    void namesAMissingDate(String checkIn, String checkOut, String parameter) {
        assertEquals(Map.of(parameter, NOT_EMPTY), problemsFor(checkIn, checkOut));
    }

    @Test
    void namesAnUnreadableDateAndKeepsTheParseError() {
        InvalidFieldsException ex = assertThrows(InvalidFieldsException.class,
                () -> service.availability(FOREST_FAMILY, "08/01/2027", "2027-01-11"));

        assertEquals(Map.of("checkIn", NOT_A_DATE), ex.getFields());
        assertEquals(1, ex.getSuppressed().length);
        assertInstanceOf(DateTimeParseException.class, ex.getSuppressed()[0]);
    }

    @Test
    void namesBothDatesWhenBothAreMissing() {
        assertEquals(List.of(Map.entry("checkIn", NOT_EMPTY), Map.entry("checkOut", NOT_EMPTY)),
                List.copyOf(problemsFor(null, " ").entrySet()));
    }

    @Test
    void namesBothDatesWhenBothAreUnreadableAndKeepsBothParseErrors() {
        InvalidFieldsException ex = assertThrows(InvalidFieldsException.class,
                () -> service.availability(FOREST_FAMILY, "08/01/2027", "11/01/2027"));

        assertEquals(List.of(Map.entry("checkIn", NOT_A_DATE), Map.entry("checkOut", NOT_A_DATE)),
                List.copyOf(ex.getFields().entrySet()));
        assertEquals(2, ex.getSuppressed().length);
    }

    @Test
    void namesBothDatesWhenOneIsMissingAndTheOtherUnreadable() {
        assertEquals(Map.of("checkIn", NOT_EMPTY, "checkOut", NOT_A_DATE),
                problemsFor(null, "11/01/2027"));
    }

    // With one date unreadable there is no order to check, so only that date is named.
    @Test
    void checksTheDateOrderOnlyWhenBothDatesAreRead() {
        assertEquals(Map.of("checkIn", NOT_A_DATE), problemsFor("2027-13-40", "2027-01-01"));
    }

    @ParameterizedTest(name = "check-out {0}")
    @CsvSource({"2027-01-08", "2027-01-07"})
    void namesACheckOutThatIsNotAfterCheckIn(String checkOut) {
        InvalidFieldException ex = assertThrows(InvalidFieldException.class,
                () -> service.availability(FOREST_FAMILY, "2027-01-08", checkOut));

        assertEquals("checkOut", ex.getField());
        assertEquals("must be after checkIn", ex.getMessage());
    }

    @Test
    void checksTheParametersBeforeTheCabin() {
        assertThrows(InvalidFieldsException.class,
                () -> service.availability(99L, "not-a-date", "2027-01-11"));
    }

    @Test
    void checksTheCabinBeforeTheDateOrder() {
        assertThrows(NotFoundException.class,
                () -> service.availability(99L, "2027-01-11", "2027-01-08"));
    }

    // Availability is advice: it holds nothing, so the 409 when booking is the guarantee.
    @Test
    void canSayFreeJustBeforeAnotherBookingTakesTheNights() {
        CabinBookingService booking = bookingServiceOverTheSameData();
        assertTrue(service.availability(FOREST_FAMILY, "2027-01-08", "2027-01-11").available());

        booking.create(FOREST_FAMILY, "00000000-0000-4000-8000-00000000000a",
                request("2027-01-08", "2027-01-11"));

        assertThrows(BookingConflictException.class, () -> booking.create(FOREST_FAMILY,
                "00000000-0000-4000-8000-00000000000b", request("2027-01-08", "2027-01-11")));
    }

    private Map<String, String> problemsFor(String checkIn, String checkOut) {
        return assertThrows(InvalidFieldsException.class,
                () -> service.availability(FOREST_FAMILY, checkIn, checkOut)).getFields();
    }

    private CabinBookingService bookingServiceOverTheSameData() {
        return new CabinBookingService(bookings, cabins,
                new IdempotencyRecords(new IdempotencyKeyRepository(),
                        new IdempotencyKeyValidator(), Clock.systemUTC(), Duration.ofHours(24)),
                new BookingWriteGuard(bookings), new NightlyRatePricingPolicy(),
                new ChargedPriceRepository());
    }

    private static Booking stay(long cabinId, String checkIn, String checkOut) {
        return new Booking(null, cabinId, LocalDate.parse(checkIn), LocalDate.parse(checkOut),
                2, "Ama Mensah", "0244000111");
    }

    private static BookedRange range(String checkIn, String checkOut) {
        return new BookedRange(LocalDate.parse(checkIn), LocalDate.parse(checkOut));
    }

    private static NewBookingRequest request(String checkIn, String checkOut) {
        return new NewBookingRequest(LocalDate.parse(checkIn), LocalDate.parse(checkOut), 2,
                "Nana Asante", "0277001122");
    }
}
