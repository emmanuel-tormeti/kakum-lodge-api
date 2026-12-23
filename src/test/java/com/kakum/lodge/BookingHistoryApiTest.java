package com.kakum.lodge;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** GET /api/booking-history/{bookingId}, and old responses unchanged by the recording. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BookingHistoryApiTest {

    private static final String SEEDED_BOOKING_1 = """
            {"id":1,"cabinId":2,"checkIn":"2026-12-20","checkOut":"2026-12-23",
             "guests":3,"guestName":"Efua Sarpong","phone":"0246677889"}""";
    private static final String MOVED_BOOKING_1 = SEEDED_BOOKING_1
            .replace("2026-12-23", "2026-12-24");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void showsTheHistoryOfASeededBooking() throws Exception {
        mockMvc.perform(get("/api/booking-history/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(1))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(content().string(containsString("\"chargedPrice\":null")))
                .andExpect(jsonPath("$.entries.length()").value(1))
                .andExpect(jsonPath("$.entries[0].change").value("CREATED"))
                .andExpect(jsonPath("$.entries[0].at").isString())
                .andExpect(jsonPath("$.entries[0].booking.guestName").value("Efua Sarpong"));
    }

    @Test
    void reportsAnUnknownBookingWithTheStandardErrorBody() throws Exception {
        mockMvc.perform(get("/api/booking-history/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Booking 99 not found"));
    }

    @Test
    void keepsTheHistoryOfABookingTheFrontDeskDeleted() throws Exception {
        mockMvc.perform(delete("/api/bookings/1")).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/bookings/1")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/booking-history/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REMOVED"))
                .andExpect(jsonPath("$.entries[1].change").value("REMOVED"));
    }

    @Test
    void recordsAFrontDeskChangeWithoutChangingTheOldResponses() throws Exception {
        mockMvc.perform(put("/api/bookings/1").contentType(MediaType.APPLICATION_JSON)
                        .content(MOVED_BOOKING_1.replace("\"id\":1,", "")))
                .andExpect(status().isOk())
                .andExpect(content().json(MOVED_BOOKING_1, JsonCompareMode.STRICT));
        mockMvc.perform(get("/api/bookings/1"))
                .andExpect(content().json(MOVED_BOOKING_1, JsonCompareMode.STRICT));

        mockMvc.perform(get("/api/booking-history/1"))
                .andExpect(jsonPath("$.entries[0].booking.checkOut").value("2026-12-23"))
                .andExpect(jsonPath("$.entries[1].change").value("UPDATED"))
                .andExpect(jsonPath("$.entries[1].booking.checkOut").value("2026-12-24"));
    }

    @Test
    void answersANonNumericIdWithBadRequest() throws Exception {
        mockMvc.perform(get("/api/booking-history/abc")).andExpect(status().isBadRequest());
    }
}
