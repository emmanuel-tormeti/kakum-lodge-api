package com.kakum.lodge.web.openapi;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Documents the 400 returned for an ID that is not a number. */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponse(responseCode = "400", description = "An ID is not a number",
        content = @Content(mediaType = "application/json", schema = @Schema(type = "object",
                description = "Spring Boot's default error body: "
                        + "timestamp, status, error and path")))
public @interface InvalidParameterResponse {
}
