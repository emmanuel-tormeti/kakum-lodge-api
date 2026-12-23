package com.kakum.lodge;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** Retrying POST /api/cabins/{cabinId}/bookings with the same Idempotency-Key. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CabinBookingRetryTest {

    private static final String SAMPLE_IDEMPOTENCY_KEY = "00000000-0000-4000-8000-000000000001";
    private static final String REPLAYED = "Idempotent-Replayed";
    private static final String BODY = """
            {"checkIn":"2027-01-08","checkOut":"2027-01-11","guests":5,
             "guestName":"Nana Asante","phone":"0277001122"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void answersAnExactRetryWithTheOriginalResponse() throws Exception {
        MockHttpServletResponse first = book(BODY);
        MockHttpServletResponse retry = book(BODY);

        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(first.getHeader(REPLAYED)).isNull();
        assertThat(retry.getStatus()).isEqualTo(201);
        assertThat(retry.getHeader(REPLAYED)).isEqualTo("true");
        assertThat(retry.getContentAsString()).isEqualTo(first.getContentAsString());
        assertThat(retry.getHeader("Location")).isEqualTo(first.getHeader("Location"));
    }

    @Test
    void addsOnlyOneBookingForARetry() throws Exception {
        book(BODY);
        book(BODY);

        mockMvc.perform(get("/api/bookings")).andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void refusesTheKeyForADifferentBody() throws Exception {
        book(BODY);

        mockMvc.perform(post("/api/cabins/3/bookings")
                        .header("Idempotency-Key", SAMPLE_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("\"guests\":5", "\"guests\":4")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(header().doesNotExist(REPLAYED))
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.error").value("Unprocessable Content"))
                .andExpect(jsonPath("$.message")
                        .value("Idempotency-Key was already used for a different request"))
                .andExpect(jsonPath("$.fields").isEmpty());
    }

    // The replay answers "what happened to my request"; the current state is at Location.
    @Test
    void replaysTheOriginalAfterTheFrontDeskChangesTheBooking() throws Exception {
        book(BODY);
        mockMvc.perform(put("/api/bookings/3").contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("{", "{\"cabinId\":3,")
                                .replace("2027-01-11", "2027-01-12")))
                .andExpect(status().isOk());

        MockHttpServletResponse retry = book(BODY);

        assertThat(retry.getHeader(REPLAYED)).isEqualTo("true");
        assertThat(retry.getContentAsString()).contains("\"checkOut\":\"2027-01-11\"");
        mockMvc.perform(get("/api/bookings/3"))
                .andExpect(jsonPath("$.checkOut").value("2027-01-12"));
    }

    @RepeatedTest(20)
    void answersTwoSimultaneousCopiesWithOneBooking() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        Callable<MockHttpServletResponse> copy = () -> {
            start.await();
            return book(BODY);
        };
        List<MockHttpServletResponse> answers;
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<MockHttpServletResponse> first = pool.submit(copy);
            Future<MockHttpServletResponse> second = pool.submit(copy);
            start.countDown();
            answers = List.of(first.get(10, SECONDS), second.get(10, SECONDS));
        }

        assertThat(answers).extracting(MockHttpServletResponse::getStatus)
                .containsExactly(201, 201);
        assertThat(answers).extracting(answer -> answer.getHeader(REPLAYED))
                .containsExactlyInAnyOrder(null, "true");
        assertThat(answers.get(1).getContentAsString())
                .isEqualTo(answers.get(0).getContentAsString());
        mockMvc.perform(get("/api/bookings").param("cabinId", "3"))
                .andExpect(content().json("[{\"id\":3}]", JsonCompareMode.LENIENT));
    }

    private MockHttpServletResponse book(String body) throws Exception {
        return mockMvc.perform(post("/api/cabins/3/bookings")
                        .header("Idempotency-Key", SAMPLE_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse();
    }
}
