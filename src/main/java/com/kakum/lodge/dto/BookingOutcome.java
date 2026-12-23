package com.kakum.lodge.dto;

/**
 * The result of a booking request: the response body, the booking's path for the Location
 * header, and whether this answers a retry with the stored original.
 */
public record BookingOutcome(NewBookingResponse response, String location, boolean replayed) {

    private static final String BOOKING_PATH = "/api/bookings/";

    /** The outcome of a booking that was just made, not a replay. */
    public static BookingOutcome created(NewBookingResponse response) {
        return new BookingOutcome(response, BOOKING_PATH + response.id(), false);
    }
}
