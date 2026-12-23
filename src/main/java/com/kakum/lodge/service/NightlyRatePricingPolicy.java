package com.kakum.lodge.service;

import com.kakum.lodge.model.Cabin;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Charges the cabin's nightly rate for each night of the stay. */
@Component
public class NightlyRatePricingPolicy implements PricingPolicy {

    // Rates keep the scale they were sent with (1000 or 650.005),
    // so prices are fixed at two decimals.
    private static final int PRICE_SCALE = 2;

    @Override
    public BigDecimal priceFor(Cabin cabin, LocalDate checkIn, LocalDate checkOut) {
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights < 1) {
            throw new IllegalArgumentException("Check-out " + checkOut
                    + " is not after check-in " + checkIn);
        }
        return cabin.getNightlyRate().multiply(BigDecimal.valueOf(nights))
                .setScale(PRICE_SCALE, RoundingMode.HALF_UP);
    }
}
