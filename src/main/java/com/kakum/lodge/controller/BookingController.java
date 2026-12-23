package com.kakum.lodge.controller;

import com.kakum.lodge.dto.BookingRequest;
import com.kakum.lodge.dto.BookingResponse;
import com.kakum.lodge.service.BookingService;
import com.kakum.lodge.web.openapi.InvalidParameterResponse;
import com.kakum.lodge.web.openapi.InvalidRequestResponse;
import com.kakum.lodge.web.openapi.NotFoundResponse;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService service;

    public BookingController(BookingService service) { this.service = service; }

    @ApiResponse(responseCode = "200", description = "OK")
    @InvalidParameterResponse
    @GetMapping
    public List<BookingResponse> list(@RequestParam(required = false) Long cabinId) {
        return service.list(cabinId);
    }

    @ApiResponse(responseCode = "200", description = "OK")
    @InvalidParameterResponse
    @NotFoundResponse
    @GetMapping("/{id}")
    public BookingResponse get(@PathVariable Long id) { return service.get(id); }

    @ApiResponse(responseCode = "201", description = "Created",
            headers = @Header(name = "Location", description = "URI of the new resource",
                    schema = @Schema(type = "string", format = "uri")))
    @InvalidRequestResponse
    @NotFoundResponse
    @PostMapping
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody BookingRequest request) {
        BookingResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @ApiResponse(responseCode = "200", description = "OK")
    @InvalidRequestResponse
    @NotFoundResponse
    @PutMapping("/{id}")
    public BookingResponse update(@PathVariable Long id, @Valid @RequestBody BookingRequest request) {
        return service.update(id, request);
    }

    @ApiResponse(responseCode = "204", description = "Deleted")
    @InvalidParameterResponse
    @NotFoundResponse
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
