package com.kakum.lodge.web.openapi;

import com.kakum.lodge.web.GlobalExceptionHandler.ApiError;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Documents the 422 returned when an Idempotency-Key was used for a different request. */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponse(responseCode = "422",
        description = "The Idempotency-Key was already used for a different request",
        content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = ApiError.class)))
public @interface UnprocessableResponse {
}
