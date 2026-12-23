package com.kakum.lodge.model;

import com.kakum.lodge.dto.NewBookingRequest;

/**
 * What makes two booking requests the same request: the cabin from the path and every body
 * field. Built from the parsed body, so whitespace, field order and ignored extra fields in
 * the raw JSON do not make a retry look different.
 */
public record BookingFingerprint(Long cabinId, NewBookingRequest request) {
}
