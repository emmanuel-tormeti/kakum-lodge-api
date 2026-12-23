package com.kakum.lodge.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Everything that happened to one booking, oldest first.
 *
 * @param chargedPrice the price charged when it was booked through the new endpoint;
 *        {@code null} for a front desk booking. Later changes never reprice it.
 */
public record BookingHistoryResponse(Long bookingId, BookingStatus status,
                                     BigDecimal chargedPrice,
                                     List<BookingHistoryEntryResponse> entries) {
}
