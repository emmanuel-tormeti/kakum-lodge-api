package com.kakum.lodge.controller;

import com.kakum.lodge.dto.CabinRequest;
import com.kakum.lodge.dto.CabinResponse;
import com.kakum.lodge.service.CabinService;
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
@RequestMapping("/api/cabins")
public class CabinController {

    private final CabinService service;

    public CabinController(CabinService service) { this.service = service; }

    @GetMapping
    public List<CabinResponse> list() { return service.list(); }

    @ApiResponse(responseCode = "200", description = "OK")
    @InvalidParameterResponse
    @NotFoundResponse
    @GetMapping("/{id}")
    public CabinResponse get(@PathVariable Long id) { return service.get(id); }

    @ApiResponse(responseCode = "201", description = "Created",
            headers = @Header(name = "Location", description = "URI of the new resource",
                    schema = @Schema(type = "string", format = "uri")))
    @InvalidRequestResponse
    @PostMapping
    public ResponseEntity<CabinResponse> create(@Valid @RequestBody CabinRequest request) {
        CabinResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @ApiResponse(responseCode = "200", description = "OK")
    @InvalidRequestResponse
    @NotFoundResponse
    @PutMapping("/{id}")
    public CabinResponse update(@PathVariable Long id, @Valid @RequestBody CabinRequest request) {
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
