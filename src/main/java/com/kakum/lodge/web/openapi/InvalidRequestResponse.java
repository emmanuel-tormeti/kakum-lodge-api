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

/**
 * Documents the 400 returned for a request body that breaks a validation or business rule.
 * Unreadable JSON and badly typed values are also 400, but with Spring's default body.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponse(responseCode = "400",
        description = "Invalid request. Unreadable input returns a different body",
        content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = ApiError.class)))
public @interface InvalidRequestResponse {
}
