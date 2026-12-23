package com.kakum.lodge.service;

import com.kakum.lodge.model.Cabin;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Decides what a stay costs. Seasonal pricing would be another implementation. */
public interface PricingPolicy {

    /**
     * @param checkOut must be after {@code checkIn}
     * @return the price of the stay, with exactly two decimals
     * @throws IllegalArgumentException if check-out is not after check-in
     */
    BigDecimal priceFor(Cabin cabin, LocalDate checkIn, LocalDate checkOut);
}
