package com.kakum.lodge.controller;

import com.kakum.lodge.dto.BookingOutcome;
import com.kakum.lodge.dto.NewBookingRequest;
import com.kakum.lodge.dto.NewBookingResponse;
import com.kakum.lodge.service.CabinBookingService;
import com.kakum.lodge.service.IdempotencyKeyValidator;
import com.kakum.lodge.service.IdempotencyRecords;
import com.kakum.lodge.web.openapi.ConflictResponse;
import com.kakum.lodge.web.openapi.InvalidRequestResponse;
import com.kakum.lodge.web.openapi.NotFoundResponse;
import com.kakum.lodge.web.openapi.UnprocessableResponse;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/** Books a cabin. The booking itself lives under {@code /api/bookings}. */
@RestController
@RequestMapping("/api/cabins/{cabinId}/bookings")
public class CabinBookingController {

    private final CabinBookingService service;

    public CabinBookingController(CabinBookingService service) { this.service = service; }

    @ApiResponse(responseCode = "201", description = "Created, or the original answer to a retry",
            headers = {
                    @Header(name = "Location", description = "URI of the new booking",
                            schema = @Schema(type = "string", format = "uri")),
                    @Header(name = IdempotencyRecords.REPLAYED_HEADER,
                            description = "true when this is the stored answer to a retry;"
                                    + " absent on the first answer",
                            schema = @Schema(type = "boolean"))})
    @InvalidRequestResponse
    @NotFoundResponse
    @ConflictResponse
    @UnprocessableResponse
    @PostMapping
    public ResponseEntity<NewBookingResponse> create(
            @PathVariable Long cabinId,
            // Not required here so a missing key gets the same 400 body as a malformed one;
            // the service rejects it.
            @Parameter(in = ParameterIn.HEADER, name = IdempotencyKeyValidator.HEADER,
                    required = true, description = "One UUID per booking attempt",
                    schema = @Schema(type = "string", format = "uuid"))
            @RequestHeader(name = IdempotencyKeyValidator.HEADER, required = false)
            String idempotencyKey,
            @Valid @RequestBody NewBookingRequest request) {
        BookingOutcome outcome = service.create(cabinId, idempotencyKey, request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path(outcome.location()).build().toUri();
        ResponseEntity.BodyBuilder created = ResponseEntity.created(location);
        if (outcome.replayed()) {
            created.header(IdempotencyRecords.REPLAYED_HEADER, "true");
        }
        return created.body(outcome.response());
    }
}
