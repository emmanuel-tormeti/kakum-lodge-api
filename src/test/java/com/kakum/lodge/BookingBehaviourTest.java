package com.kakum.lodge;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.MockMvc;

/** Behaviour of the booking endpoints that new work must leave unchanged. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BookingBehaviourTest {

    private static final String BODY = """
            {"cabinId":3,"checkIn":"2027-01-08","checkOut":"2027-01-11","guests":5,
             "guestName":"Nana Asante","phone":"0277001122"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returnsEveryFieldOfABooking() throws Exception {
        mockMvc.perform(get("/api/bookings/1"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id":1,"cabinId":2,"checkIn":"2026-12-20","checkOut":"2026-12-23",
                         "guests":3,"guestName":"Efua Sarpong","phone":"0246677889"}
                        """));
    }

    @Test
    void reportsAnUnknownBookingWithTheStandardErrorBody() throws Exception {
        mockMvc.perform(get("/api/bookings/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Booking 99 not found"));
    }

    @Test
    void refusesToUpdateAnUnknownBooking() throws Exception {
        mockMvc.perform(put("/api/bookings/99")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void refusesToDeleteAnUnknownBooking() throws Exception {
        mockMvc.perform(delete("/api/bookings/99")).andExpect(status().isNotFound());
    }

    @Test
    void ignoresUnknownFieldsInABookingRequest() throws Exception {
        String bodyWithExtraFields = BODY.replaceFirst("\\{", "{\"id\":42,\"note\":\"late\",");

        mockMvc.perform(put("/api/bookings/2")
                        .contentType(MediaType.APPLICATION_JSON).content(bodyWithExtraFields))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2));
    }

    @Test
    void answersMalformedJsonWithBadRequest() throws Exception {
        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void answersAnUnreadableDateWithBadRequest() throws Exception {
        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("2027-01-08", "soon")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void answersANonNumericIdWithBadRequest() throws Exception {
        mockMvc.perform(get("/api/bookings/abc")).andExpect(status().isBadRequest());
    }
}
