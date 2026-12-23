package com.kakum.lodge.controller;

import com.kakum.lodge.dto.BookingHistoryResponse;
import com.kakum.lodge.service.BookingHistoryService;
import com.kakum.lodge.web.openapi.InvalidParameterResponse;
import com.kakum.lodge.web.openapi.NotFoundResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The history of a booking, kept even after the booking is deleted. */
@RestController
@RequestMapping("/api/booking-history/{bookingId}")
public class BookingHistoryController {

    private final BookingHistoryService service;

    public BookingHistoryController(BookingHistoryService service) { this.service = service; }

    @ApiResponse(responseCode = "200", description = "OK")
    @InvalidParameterResponse
    @NotFoundResponse
    @GetMapping
    public BookingHistoryResponse history(@PathVariable Long bookingId) {
        return service.historyOf(bookingId);
    }
}
