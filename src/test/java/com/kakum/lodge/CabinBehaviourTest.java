package com.kakum.lodge;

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
import org.springframework.test.web.servlet.MockMvc;

/** Behaviour of the cabin endpoints that new work must leave unchanged. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CabinBehaviourTest {

    private static final String BODY =
            "{\"name\":\"Treetop\",\"sleeps\":2,\"nightlyRate\":800.00}";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returnsEveryFieldOfACabin() throws Exception {
        mockMvc.perform(get("/api/cabins/1"))
                .andExpect(status().isOk())
                .andExpect(content().json(
                        "{\"id\":1,\"name\":\"Canopy\",\"sleeps\":2,\"nightlyRate\":650.00}"));
    }

    @Test
    void reportsAnUnknownCabinWithTheStandardErrorBody() throws Exception {
        mockMvc.perform(get("/api/cabins/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Cabin 99 not found"));
    }

    @Test
    void refusesToUpdateAnUnknownCabin() throws Exception {
        mockMvc.perform(put("/api/cabins/99")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void refusesToDeleteAnUnknownCabin() throws Exception {
        mockMvc.perform(delete("/api/cabins/99")).andExpect(status().isNotFound());
    }

    @Test
    void deletesACabinThatStillHasBookings() throws Exception {
        mockMvc.perform(delete("/api/cabins/2")).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/bookings/1")).andExpect(status().isOk());
    }
}
