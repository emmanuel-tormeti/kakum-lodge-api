package com.kakum.lodge.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A booking made through the new endpoint: the fields of {@link BookingResponse} and its price. */
public record NewBookingResponse(
        Long id, Long cabinId, LocalDate checkIn, LocalDate checkOut,
        int guests, String guestName, String phone, BigDecimal totalPrice) {
}
