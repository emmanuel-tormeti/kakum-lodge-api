package com.kakum.lodge;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** GET /api/cabins/{cabinId}/availability; it only reads, so one context serves every test. */
@SpringBootTest
@AutoConfigureMockMvc
class CabinAvailabilityApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void answersWithTheBookedRangeAndNoGuestData() throws Exception {
        mockMvc.perform(get("/api/cabins/2/availability")
                        .param("checkIn", "2026-12-19").param("checkOut", "2026-12-24"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"cabinId":2,"checkIn":"2026-12-19","checkOut":"2026-12-24",
                         "available":false,
                         "bookedRanges":[{"checkIn":"2026-12-20","checkOut":"2026-12-23"}]}
                        """, JsonCompareMode.STRICT))
                .andExpect(content().string(not(containsString("Efua"))));
    }

    @Test
    void reportsAnUnknownCabinWithTheStandardErrorBody() throws Exception {
        mockMvc.perform(get("/api/cabins/99/availability")
                        .param("checkIn", "2027-01-08").param("checkOut", "2027-01-11"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cabin 99 not found"));
    }

    @Test
    void namesAMissingCheckOut() throws Exception {
        mockMvc.perform(get("/api/cabins/2/availability").param("checkIn", "2027-01-08"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid request"))
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields.checkOut").value("must not be empty"));
    }

    @Test
    void namesAnUnreadableCheckIn() throws Exception {
        mockMvc.perform(get("/api/cabins/2/availability")
                        .param("checkIn", "08/01/2027").param("checkOut", "2027-01-11"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields.checkIn")
                        .value("must be a date in the form yyyy-MM-dd"));
    }

    @Test
    void namesBothDatesWhenBothAreMissing() throws Exception {
        mockMvc.perform(get("/api/cabins/2/availability"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid request"))
                .andExpect(jsonPath("$.fields.length()").value(2))
                .andExpect(jsonPath("$.fields.checkIn").value("must not be empty"))
                .andExpect(jsonPath("$.fields.checkOut").value("must not be empty"));
    }

    @Test
    void namesBothDatesWhenBothAreUnreadable() throws Exception {
        mockMvc.perform(get("/api/cabins/2/availability")
                        .param("checkIn", "08/01/2027").param("checkOut", "11/01/2027"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.length()").value(2))
                .andExpect(jsonPath("$.fields.checkIn")
                        .value("must be a date in the form yyyy-MM-dd"))
                .andExpect(jsonPath("$.fields.checkOut")
                        .value("must be a date in the form yyyy-MM-dd"));
    }

    @Test
    void namesBothDatesWhenOneIsMissingAndTheOtherUnreadable() throws Exception {
        mockMvc.perform(get("/api/cabins/2/availability").param("checkOut", "11/01/2027"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.length()").value(2))
                .andExpect(jsonPath("$.fields.checkIn").value("must not be empty"))
                .andExpect(jsonPath("$.fields.checkOut")
                        .value("must be a date in the form yyyy-MM-dd"));
    }

    @Test
    void answersANonNumericCabinIdWithBadRequest() throws Exception {
        mockMvc.perform(get("/api/cabins/abc/availability")
                        .param("checkIn", "2027-01-08").param("checkOut", "2027-01-11"))
                .andExpect(status().isBadRequest());
    }
}
