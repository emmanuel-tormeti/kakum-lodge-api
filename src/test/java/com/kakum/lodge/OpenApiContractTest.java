package com.kakum.lodge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.jayway.jsonpath.JsonPath;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** The published API description must list the status codes the API really returns. */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiContractTest {

    private static final Path COMMITTED_SPEC = Path.of("docs", "openapi.json");

    @Autowired
    private MockMvc mockMvc;

    // Parsed into maps and lists, so key order does not matter; servers names the export port.
    @Test
    void matchesTheCommittedSpecFile() throws Exception {
        String live = mockMvc.perform(get("/v3/api-docs"))
                .andReturn().getResponse().getContentAsString();

        assertEquals(withoutServers(Files.readString(COMMITTED_SPEC)), withoutServers(live),
                COMMITTED_SPEC + " is out of date: export /v3/api-docs again");
    }

    private static Object withoutServers(String spec) {
        return JsonPath.parse(spec).delete("$.servers").json();
    }

    @ParameterizedTest(name = "{1} {0} answers {2}")
    @CsvSource({
            "/api/cabins,        get,    200",
            "/api/cabins,        post,   201 400",
            "/api/cabins/{id},   get,    200 400 404",
            "/api/cabins/{id},   put,    200 400 404",
            "/api/cabins/{id},   delete, 204 400 404",
            "/api/bookings,      get,    200 400",
            "/api/bookings,      post,   201 400 404",
            "/api/bookings/{id}, get,    200 400 404",
            "/api/bookings/{id}, put,    200 400 404",
            "/api/bookings/{id}, delete, 204 400 404",
            "/api/cabins/{cabinId}/bookings, post, 201 400 404 409 422",
            "/api/booking-history/{bookingId}, get, 200 400 404",
            "/api/cabins/{cabinId}/availability, get, 200 400 404"
    })
    void listsTheStatusCodes(String path, String verb, String codes) throws Exception {
        String spec = mockMvc.perform(get("/v3/api-docs"))
                .andReturn().getResponse().getContentAsString();

        Map<String, Object> responses =
                JsonPath.read(spec, "$.paths['" + path + "']." + verb + ".responses");

        assertEquals(Set.of(codes.split(" ")), responses.keySet());
    }

    @Test
    void describesTheStandardErrorBody() throws Exception {
        String schema = "$.paths['/api/bookings/{id}'].get.responses['404']"
                + ".content['application/json'].schema['$ref']";

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(schema).value("#/components/schemas/ApiError"))
                .andExpect(jsonPath("$.components.schemas.ApiError.properties.fields").exists());
    }

    @Test
    void describesTheLocationHeaderOfACreatedResource() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(
                        "$.paths['/api/bookings'].post.responses['201'].headers.Location")
                        .exists());
    }

    @Test
    void describesTheNewBookingEndpoint() throws Exception {
        String post = "$.paths['/api/cabins/{cabinId}/bookings'].post";
        String key = post + ".parameters[?(@.name == 'Idempotency-Key')]";

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(post + ".responses['201'].headers.Location").exists())
                .andExpect(jsonPath(key + ".in").value("header"))
                .andExpect(jsonPath(key + ".required").value(true))
                .andExpect(jsonPath(key + ".schema.format").value("uuid"));
    }

    @Test
    void describesThePriceOnTheNewEndpointOnly() throws Exception {
        String created = "$.paths['/api/cabins/{cabinId}/bookings'].post.responses['201']"
                + ".content['*/*'].schema['$ref']";

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(created).value("#/components/schemas/NewBookingResponse"))
                .andExpect(jsonPath("$.components.schemas.NewBookingResponse.properties"
                        + ".totalPrice.type").value("number"))
                .andExpect(jsonPath("$.components.schemas.BookingResponse.properties"
                        + ".totalPrice").doesNotExist());
    }

    @Test
    void describesTheRetryAnswers() throws Exception {
        String post = "$.paths['/api/cabins/{cabinId}/bookings'].post.responses";

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(post + "['201'].headers['Idempotent-Replayed'].schema.type")
                        .value("boolean"))
                .andExpect(jsonPath(post + "['422'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/ApiError"));
    }

    @Test
    void describesTheHistoryEndpoint() throws Exception {
        String get = "$.paths['/api/booking-history/{bookingId}'].get.responses";

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(get + "['404'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/ApiError"))
                .andExpect(jsonPath("$.components.schemas.BookingHistoryResponse.properties"
                        + ".entries.type").value("array"));
    }

    @Test
    void describesTheAvailabilityEndpoint() throws Exception {
        String get = "$.paths['/api/cabins/{cabinId}/availability'].get";
        String schemas = "$.components.schemas";

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(get + ".parameters[?(@.name == 'checkIn')].required")
                        .value(true))
                .andExpect(jsonPath(get + ".parameters[?(@.name == 'checkOut')].schema.format")
                        .value("date"))
                .andExpect(jsonPath(get + ".responses['404'].content['application/json']"
                        + ".schema['$ref']").value("#/components/schemas/ApiError"))
                .andExpect(jsonPath(schemas + ".AvailabilityResponse.properties.available.type")
                        .value("boolean"))
                .andExpect(jsonPath(schemas + ".AvailabilityResponse.properties.bookedRanges"
                        + ".type").value("array"))
                .andExpect(jsonPath(schemas + ".BookedRange.properties.length()").value(2))
                .andExpect(jsonPath(schemas + ".BookedRange.properties.checkIn").exists())
                .andExpect(jsonPath(schemas + ".BookedRange.properties.checkOut").exists());
    }
}
