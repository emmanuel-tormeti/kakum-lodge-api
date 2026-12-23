package com.kakum.lodge;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Overlap refusal on the new endpoint, checked against seeded booking 1:
 * cabin 2, check-in 2026-12-20, check-out 2026-12-23.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CabinBookingOverlapTest {

    private static final String SAMPLE_IDEMPOTENCY_KEY = "00000000-0000-4000-8000-000000000001";
    private static final String OTHER_SAMPLE_IDEMPOTENCY_KEY =
            "00000000-0000-4000-8000-000000000002";
    private static final long BOOKED_CABIN = 2;
    private static final long FREE_CABIN = 3;

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest(name = "{0}: {1} to {2}")
    @CsvSource({
            "partial overlap at the start,  2026-12-19, 2026-12-21",
            "partial overlap at the end,    2026-12-22, 2026-12-25",
            "same dates,                    2026-12-20, 2026-12-23",
            "new range inside the existing, 2026-12-21, 2026-12-22",
            "existing range inside the new, 2026-12-19, 2026-12-24"
    })
    void refusesOverlappingNights(String overlap, String checkIn, String checkOut)
            throws Exception {
        book(BOOKED_CABIN, checkIn, checkOut).andExpect(status().isConflict());
    }

    @Test
    void allowsCheckInOnTheOtherGuestsCheckOutDay() throws Exception {
        book(BOOKED_CABIN, "2026-12-23", "2026-12-25").andExpect(status().isCreated());
    }

    @Test
    void allowsCheckOutOnTheOtherGuestsCheckInDay() throws Exception {
        book(BOOKED_CABIN, "2026-12-18", "2026-12-20").andExpect(status().isCreated());
    }

    @Test
    void allowsTheSameNightsInAnotherCabin() throws Exception {
        book(FREE_CABIN, "2026-12-20", "2026-12-23").andExpect(status().isCreated());
    }

    @Test
    void storesNothingOnAConflict() throws Exception {
        book(BOOKED_CABIN, "2026-12-20", "2026-12-23").andExpect(status().isConflict());

        mockMvc.perform(get("/api/bookings")).andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void answersWithTheStandardErrorBodyAndNoGuestData() throws Exception {
        book(BOOKED_CABIN, "2026-12-21", "2026-12-22")
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Cabin 2 is already booked for some"
                        + " of the nights from 2026-12-21 to 2026-12-22"))
                .andExpect(jsonPath("$.fields").isEmpty())
                .andExpect(content().string(not(containsString("Efua"))));
    }

    @Test
    void refusesNightsTakenThroughTheNewEndpoint() throws Exception {
        book(FREE_CABIN, "2027-01-08", "2027-01-11").andExpect(status().isCreated());

        book(FREE_CABIN, OTHER_SAMPLE_IDEMPOTENCY_KEY, "2027-01-10", "2027-01-12")
                .andExpect(status().isConflict());
    }

    @Test
    void refusesNightsTakenByTheFrontDesk() throws Exception {
        frontDeskCreate(FREE_CABIN, "2027-01-08", "2027-01-11").andExpect(status().isCreated());

        book(FREE_CABIN, "2027-01-09", "2027-01-10").andExpect(status().isConflict());
    }

    @Test
    void freesTheNightsOfADeletedBooking() throws Exception {
        mockMvc.perform(delete("/api/bookings/1")).andExpect(status().isNoContent());

        book(BOOKED_CABIN, "2026-12-20", "2026-12-23").andExpect(status().isCreated());
    }

    @Test
    void checksTheDateOrderBeforeTheOverlap() throws Exception {
        book(BOOKED_CABIN, "2026-12-22", "2026-12-21")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.checkOut").exists());
    }

    // Known gap, kept on purpose: the front desk endpoints have no overlap check.
    @Test
    void stillLetsTheFrontDeskCreateAnOverlappingBooking() throws Exception {
        frontDeskCreate(BOOKED_CABIN, "2026-12-20", "2026-12-23").andExpect(status().isCreated());
    }

    @Test
    void stillLetsTheFrontDeskMoveABookingOntoTakenNights() throws Exception {
        mockMvc.perform(put("/api/bookings/2").contentType(MediaType.APPLICATION_JSON)
                        .content(frontDeskBody(BOOKED_CABIN, "2026-12-21", "2026-12-22")))
                .andExpect(status().isOk());
    }

    @RepeatedTest(20)
    void letsOnlyOneOfTwoSimultaneousOverlappingBookingsThrough() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> statuses;
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Integer> first = pool.submit(attempt(start, SAMPLE_IDEMPOTENCY_KEY,
                    "2027-01-08", "2027-01-11"));
            Future<Integer> second = pool.submit(attempt(start, OTHER_SAMPLE_IDEMPOTENCY_KEY,
                    "2027-01-09", "2027-01-12"));
            start.countDown();
            statuses = List.of(first.get(10, SECONDS), second.get(10, SECONDS));
        }

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        mockMvc.perform(get("/api/bookings").param("cabinId", String.valueOf(FREE_CABIN)))
                .andExpect(jsonPath("$.length()").value(1));
    }

    private Callable<Integer> attempt(CountDownLatch start, String key, String checkIn,
                                      String checkOut) {
        return () -> {
            start.await();
            return book(FREE_CABIN, key, checkIn, checkOut).andReturn().getResponse().getStatus();
        };
    }

    private ResultActions book(long cabinId, String checkIn, String checkOut) throws Exception {
        return book(cabinId, SAMPLE_IDEMPOTENCY_KEY, checkIn, checkOut);
    }

    private ResultActions book(long cabinId, String key, String checkIn, String checkOut)
            throws Exception {
        String body = """
                {"checkIn":"%s","checkOut":"%s","guests":2,
                 "guestName":"Nana Asante","phone":"0277001122"}
                """.formatted(checkIn, checkOut);
        return mockMvc.perform(post("/api/cabins/{cabinId}/bookings", cabinId)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions frontDeskCreate(long cabinId, String checkIn, String checkOut)
            throws Exception {
        return mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                .content(frontDeskBody(cabinId, checkIn, checkOut)));
    }

    private static String frontDeskBody(long cabinId, String checkIn, String checkOut) {
        return """
                {"cabinId":%d,"checkIn":"%s","checkOut":"%s","guests":2,
                 "guestName":"Ama Mensah","phone":"0244000111"}
                """.formatted(cabinId, checkIn, checkOut);
    }
}
