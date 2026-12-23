package com.kakum.lodge.controller;

import com.kakum.lodge.dto.AvailabilityResponse;
import com.kakum.lodge.service.CabinAvailabilityService;
import com.kakum.lodge.web.GlobalExceptionHandler.ApiError;
import com.kakum.lodge.web.openapi.NotFoundResponse;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Whether a cabin is free for a range of dates, without any guest data. */
@RestController
@RequestMapping("/api/cabins/{cabinId}/availability")
public class CabinAvailabilityController {

    private final CabinAvailabilityService service;

    public CabinAvailabilityController(CabinAvailabilityService service) {
        this.service = service;
    }

    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400",
            description = "A date is missing or unreadable, or check-out is not after check-in."
                    + " A cabin id that is not a number returns a different body",
            content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = ApiError.class)))
    @NotFoundResponse
    @GetMapping
    public AvailabilityResponse availability(
            @PathVariable Long cabinId,
            // Read as text so that a missing or unreadable date gets the same body as other
            // field errors; the service parses them, and the spec still shows them as dates.
            @Parameter(in = ParameterIn.QUERY, name = "checkIn", required = true,
                    schema = @Schema(type = "string", format = "date"))
            @RequestParam(required = false) String checkIn,
            @Parameter(in = ParameterIn.QUERY, name = "checkOut", required = true,
                    schema = @Schema(type = "string", format = "date"))
            @RequestParam(required = false) String checkOut) {
        return service.availability(cabinId, checkIn, checkOut);
    }
}
