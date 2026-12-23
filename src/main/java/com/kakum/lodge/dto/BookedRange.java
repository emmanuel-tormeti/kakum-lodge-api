package com.kakum.lodge.dto;

import java.time.LocalDate;

/** The dates of an existing booking, and nothing about who made it. */
public record BookedRange(LocalDate checkIn, LocalDate checkOut) {
}
