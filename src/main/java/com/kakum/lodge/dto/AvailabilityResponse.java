package com.kakum.lodge.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Whether a cabin is free for the requested dates, and the booked ranges that overlap them,
 * sorted by check-in.
 */
public record AvailabilityResponse(Long cabinId, LocalDate checkIn, LocalDate checkOut,
                                   boolean available, List<BookedRange> bookedRanges) {
}
