package com.kakum.lodge.repository;

import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The price charged for each booking made through the new endpoint, kept by booking id.
 * A charge is a record of what happened, so it is never overwritten, even after the booking
 * is changed or deleted.
 */
@Repository
public class ChargedPriceRepository {

    private final Map<Long, BigDecimal> store = new ConcurrentHashMap<>();

    /** @throws IllegalStateException if this booking already has a recorded charge */
    public void save(Long bookingId, BigDecimal price) {
        BigDecimal earlier = store.putIfAbsent(bookingId, price);
        if (earlier != null) {
            throw new IllegalStateException("Booking " + bookingId + " already has a charge");
        }
    }

    /** @return empty for a booking with no recorded charge, such as a front desk booking */
    public Optional<BigDecimal> findByBookingId(Long bookingId) {
        return Optional.ofNullable(store.get(bookingId));
    }
}
