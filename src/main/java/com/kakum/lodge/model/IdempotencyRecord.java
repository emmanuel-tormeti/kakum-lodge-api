package com.kakum.lodge.model;

import com.kakum.lodge.dto.NewBookingResponse;

import java.time.Instant;

/**
 * The answer given to the first request with a key, kept so that a retry gets the same answer.
 *
 * @param key the key in lower case
 * @param location the path of the booking, such as {@code /api/bookings/3}
 */
public record IdempotencyRecord(String key, BookingFingerprint fingerprint,
                                NewBookingResponse response, String location,
                                Instant createdAt) {
}
