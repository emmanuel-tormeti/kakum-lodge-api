package com.kakum.lodge;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** The price appears on the new endpoint's 201 only; every old response keeps its exact shape. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CabinBookingPriceTest {

    private static final String NEW_BOOKING_BODY = """
            {"checkIn":"2027-01-08","checkOut":"2027-01-11","guests":5,
             "guestName":"Nana Asante","phone":"0277001122"}
            """;
    private static final String SEEDED_BOOKING_1 = """
            {"id":1,"cabinId":2,"checkIn":"2026-12-20","checkOut":"2026-12-23",
             "guests":3,"guestName":"Efua Sarpong","phone":"0246677889"}""";
    private static final String SEEDED_BOOKING_2 = """
            {"id":2,"cabinId":1,"checkIn":"2026-12-27","checkOut":"2026-12-29",
             "guests":2,"guestName":"Kwame Owusu","phone":"0201234567"}""";
    private static final String NEW_BOOKING_3 = """
            {"id":3,"cabinId":3,"checkIn":"2027-01-08","checkOut":"2027-01-11",
             "guests":5,"guestName":"Nana Asante","phone":"0277001122"}""";

    @Autowired
    private MockMvc mockMvc;

    // jsonPath and content().json compare numbers by value; only the raw text shows the decimals.
    @Test
    void showsThePriceWithTwoDecimalsOnTheNewEndpoint() throws Exception {
        bookThroughTheNewEndpoint()
                .andExpect(status().isCreated())
                .andExpect(content().string(containsString("\"totalPrice\":3600.00")));
    }

    @Test
    void leavesThePriceOutOfTheOldGet() throws Exception {
        bookThroughTheNewEndpoint().andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings/3"))
                .andExpect(status().isOk())
                .andExpect(content().json(NEW_BOOKING_3, JsonCompareMode.STRICT));
    }

    @Test
    void leavesThePriceOutOfTheOldList() throws Exception {
        bookThroughTheNewEndpoint().andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings"))
                .andExpect(status().isOk())
                .andExpect(content().json(
                        "[" + SEEDED_BOOKING_1 + "," + SEEDED_BOOKING_2 + "," + NEW_BOOKING_3 + "]",
                        JsonCompareMode.STRICT));
    }

    @Test
    void keepsTheOldPostResponseExactlyAsItWas() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(NEW_BOOKING_BODY.replace("{", "{\"cabinId\":3,")))
                .andExpect(status().isCreated())
                .andExpect(content().json(NEW_BOOKING_3, JsonCompareMode.STRICT));
    }

    private ResultActions bookThroughTheNewEndpoint()
            throws Exception {
        return mockMvc.perform(post("/api/cabins/3/bookings")
                .header("Idempotency-Key", "00000000-0000-4000-8000-000000000001")
                .contentType(MediaType.APPLICATION_JSON).content(NEW_BOOKING_BODY));
    }
}
