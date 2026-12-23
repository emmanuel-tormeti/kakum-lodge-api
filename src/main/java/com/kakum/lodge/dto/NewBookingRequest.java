package com.kakum.lodge.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

import static com.kakum.lodge.dto.ValidationMessages.NOT_EMPTY;

public record NewBookingRequest(

        @NotNull(message = NOT_EMPTY)
        LocalDate checkIn,

        @NotNull(message = NOT_EMPTY)
        LocalDate checkOut,

        @Min(value = 1, message = "must be at least 1")
        int guests,

        @NotBlank(message = NOT_EMPTY)
        String guestName,

        @NotBlank(message = NOT_EMPTY)
        String phone
) {}
