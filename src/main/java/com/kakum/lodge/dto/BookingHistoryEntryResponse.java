package com.kakum.lodge.dto;

import com.kakum.lodge.model.BookingChange;

import java.time.Instant;

/** One write to a booking, with the booking as it was after that write. */
public record BookingHistoryEntryResponse(BookingChange change, Instant at,
                                          BookingResponse booking) {
}
