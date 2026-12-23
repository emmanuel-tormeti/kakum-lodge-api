package com.kakum.lodge;

import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/** The new booking endpoint, POST /api/cabins/{cabinId}/bookings, before overlap and retry. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CabinBookingApiTest {

    private static final String KEY_HEADER = "Idempotency-Key";
    private static final String SAMPLE_IDEMPOTENCY_KEY = "00000000-0000-4000-8000-000000000001";
    private static final String BODY = """
            {"checkIn":"2027-01-08","checkOut":"2027-01-11","guests":5,
             "guestName":"Nana Asante","phone":"0277001122"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void createsABookingForTheCabinInThePath() throws Exception {
        book(3, SAMPLE_IDEMPOTENCY_KEY, BODY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.cabinId").value(3))
                .andExpect(jsonPath("$.checkIn").value("2027-01-08"))
                .andExpect(jsonPath("$.checkOut").value("2027-01-11"))
                .andExpect(jsonPath("$.guests").value(5))
                .andExpect(jsonPath("$.guestName").value("Nana Asante"))
                .andExpect(jsonPath("$.phone").value("0277001122"));
    }

    @Test
    void pointsLocationAtTheBookingResource() throws Exception {
        String location = book(3, SAMPLE_IDEMPOTENCY_KEY, BODY)
                .andExpect(header().string("Location", endsWith("/api/bookings/3")))
                .andReturn().getResponse().getHeader("Location");

        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.guestName").value("Nana Asante"));
    }

    @Test
    void listsTheNewBookingUnderItsCabin() throws Exception {
        book(3, SAMPLE_IDEMPOTENCY_KEY, BODY).andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings").param("cabinId", "3"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].guestName").value("Nana Asante"));
    }

    @Test
    void takesTheCabinFromThePathNotTheBody() throws Exception {
        String bodyNamingCabin1 = BODY.replace("{", "{\"cabinId\":1,");

        book(3, SAMPLE_IDEMPOTENCY_KEY, bodyNamingCabin1)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cabinId").value(3));
    }

    @Test
    void refusesAnUnknownCabin() throws Exception {
        book(99, SAMPLE_IDEMPOTENCY_KEY, BODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cabin 99 not found"));
    }

    @ParameterizedTest(name = "check-in {0}, check-out {1}")
    @CsvSource({"2027-01-08, 2027-01-08", "2027-01-08, 2027-01-07"})
    void refusesACheckOutThatIsNotAfterCheckIn(String checkIn, String checkOut) throws Exception {
        String body = BODY.replace("2027-01-08", checkIn).replace("2027-01-11", checkOut);

        book(3, SAMPLE_IDEMPOTENCY_KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid request"))
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields.checkOut").value("must be after checkIn"));
    }

    @Test
    void checksTheCabinBeforeTheDates() throws Exception {
        String badDates = BODY.replace("2027-01-11", "2027-01-08");

        book(99, SAMPLE_IDEMPOTENCY_KEY, badDates).andExpect(status().isNotFound());
    }

    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource({
            "checkIn,   '\"checkIn\":\"2027-01-08\",',  '',                   must not be empty",
            "checkOut,  '\"checkOut\":\"2027-01-11\",', '',                   must not be empty",
            "guests,    '\"guests\":5',                 '\"guests\":0',       must be at least 1",
            "guestName, 'Nana Asante',                  ' ',                  must not be empty",
            "phone,     '0277001122',                   '',                   must not be empty"
    })
    void namesEachInvalidField(String field, String valid, String invalid, String message)
            throws Exception {
        book(3, SAMPLE_IDEMPOTENCY_KEY, BODY.replace(valid, invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields." + field).value(message));
    }

    // Canopy (cabin 1) sleeps 2.
    @Test
    void namesTooManyGuestsAndCreatesNothing() throws Exception {
        book(1, SAMPLE_IDEMPOTENCY_KEY, BODY.replace("\"guests\":5", "\"guests\":3"))
                .andExpect(status().isBadRequest())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(header().doesNotExist("Idempotent-Replayed"))
                .andExpect(jsonPath("$.message").value("Invalid request"))
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields.guests").value("must be at most 2"));
    }

    @Test
    void refusesAMissingKey() throws Exception {
        mockMvc.perform(post("/api/cabins/3/bookings")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid request"))
                .andExpect(jsonPath("$.fields['Idempotency-Key']").value("must not be empty"));
    }

    @Test
    void refusesABlankKey() throws Exception {
        book(3, " ", BODY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['Idempotency-Key']").value("must not be empty"));
    }

    @Test
    void refusesAKeyThatIsNotAUuid() throws Exception {
        book(3, "1-1-1-1-1", BODY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['Idempotency-Key']").value("must be a UUID"));
    }

    @Test
    void checksTheBodyBeforeTheKey() throws Exception {
        String noGuests = BODY.replace("\"guests\":5", "\"guests\":0");

        mockMvc.perform(post("/api/cabins/3/bookings")
                        .contentType(MediaType.APPLICATION_JSON).content(noGuests))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields.guests").exists());
    }

    @Test
    void checksTheKeyBeforeTheCabin() throws Exception {
        book(99, "not-a-key", BODY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['Idempotency-Key']").exists());
    }

    @Test
    void writesNothingWhenItRefuses() throws Exception {
        book(3, "not-a-key", BODY).andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/bookings")).andExpect(jsonPath("$.length()").value(2));
    }

    private ResultActions book(long cabinId, String key, String body) throws Exception {
        return mockMvc.perform(post("/api/cabins/{cabinId}/bookings", cabinId)
                .header(KEY_HEADER, key)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
