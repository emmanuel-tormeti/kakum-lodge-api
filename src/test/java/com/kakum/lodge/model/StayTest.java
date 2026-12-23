package com.kakum.lodge.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The overlap rule, against an existing stay from 2026-12-20 to 2026-12-23. */
class StayTest {

    private static final Stay EXISTING =
            new Stay(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 23));

    @ParameterizedTest(name = "{0}: {1} to {2}")
    @CsvSource({
            "partial overlap at the start,  2026-12-19, 2026-12-21",
            "partial overlap at the end,    2026-12-22, 2026-12-25",
            "same dates,                    2026-12-20, 2026-12-23",
            "inside the existing stay,      2026-12-21, 2026-12-22",
            "around the existing stay,      2026-12-19, 2026-12-24"
    })
    void overlaps(String shape, LocalDate checkIn, LocalDate checkOut) {
        assertTrue(new Stay(checkIn, checkOut).overlaps(EXISTING));
    }

    @ParameterizedTest(name = "{0}: {1} to {2}")
    @CsvSource({
            "check-in on the other check-out day, 2026-12-23, 2026-12-25",
            "check-out on the other check-in day, 2026-12-18, 2026-12-20"
    })
    void allowsBackToBackStays(String shape, LocalDate checkIn, LocalDate checkOut) {
        assertFalse(new Stay(checkIn, checkOut).overlaps(EXISTING));
    }

    @Test
    void doesNotOverlapASeparateStay() {
        assertFalse(new Stay(LocalDate.of(2027, 1, 8), LocalDate.of(2027, 1, 11))
                .overlaps(EXISTING));
    }

    @ParameterizedTest(name = "{0} to {1}")
    @CsvSource({
            "2026-12-19, 2026-12-21",
            "2026-12-23, 2026-12-25",
            "2027-01-08, 2027-01-11"
    })
    void givesTheSameAnswerWhicheverStayAsks(LocalDate checkIn, LocalDate checkOut) {
        Stay other = new Stay(checkIn, checkOut);

        assertEquals(other.overlaps(EXISTING), EXISTING.overlaps(other));
    }

    @ParameterizedTest(name = "check-out {1} for check-in {0}")
    @CsvSource({"2026-12-20, 2026-12-20", "2026-12-20, 2026-12-19"})
    void refusesACheckOutThatIsNotAfterCheckIn(LocalDate checkIn, LocalDate checkOut) {
        assertThrows(IllegalArgumentException.class, () -> new Stay(checkIn, checkOut));
    }
}
