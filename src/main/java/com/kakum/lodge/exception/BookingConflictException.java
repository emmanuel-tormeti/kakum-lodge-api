package com.kakum.lodge.exception;

/** The cabin is already booked for some of the requested nights; answered with 409. */
public class BookingConflictException extends RuntimeException {
    public BookingConflictException(String message) { super(message); }
}
