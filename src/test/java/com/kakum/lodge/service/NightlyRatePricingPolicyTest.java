package com.kakum.lodge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.kakum.lodge.model.Cabin;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NightlyRatePricingPolicyTest {

    private static final LocalDate JAN_8 = LocalDate.of(2027, 1, 8);

    private final NightlyRatePricingPolicy policy = new NightlyRatePricingPolicy();

    // BigDecimal.equals compares scale too, so "3600" would not equal "3600.00".
    @Test
    void chargesTheNightlyRateForEachNight() {
        assertEquals(new BigDecimal("3600.00"),
                policy.priceFor(cabinAt("1200.00"), JAN_8, LocalDate.of(2027, 1, 11)));
    }

    @Test
    void chargesOneNightAtTheNightlyRate() {
        assertEquals(new BigDecimal("650.00"),
                policy.priceFor(cabinAt("650.00"), JAN_8, LocalDate.of(2027, 1, 9)));
    }

    @Test
    void countsNightsAcrossTheYearEnd() {
        assertEquals(new BigDecimal("3600.00"), policy.priceFor(cabinAt("1200.00"),
                LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 2)));
    }

    @ParameterizedTest(name = "rate {0} for {1} nights costs {2}")
    @CsvSource({
            "1000,    3, 3000.00",
            "650.005, 1, 650.01",
            "650.004, 1, 650.00"
    })
    void givesThePriceTwoDecimalsRoundingHalfUp(String rate, int nights, String expected) {
        assertEquals(new BigDecimal(expected),
                policy.priceFor(cabinAt(rate), JAN_8, JAN_8.plusDays(nights)));
    }

    @ParameterizedTest(name = "check-out {0} days after check-in")
    @CsvSource({"0", "-1"})
    void refusesACheckOutThatIsNotAfterCheckIn(int days) {
        assertThrows(IllegalArgumentException.class,
                () -> policy.priceFor(cabinAt("1200.00"), JAN_8, JAN_8.plusDays(days)));
    }

    private static Cabin cabinAt(String nightlyRate) {
        return new Cabin(3L, "Forest Family", 6, new BigDecimal(nightlyRate));
    }
}
