package com.kakum.lodge.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.kakum.lodge.dto.NewBookingRequest;
import java.time.LocalDate;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class BookingFingerprintTest {

    private static final LocalDate JAN_8 = LocalDate.of(2027, 1, 8);
    private static final LocalDate JAN_11 = LocalDate.of(2027, 1, 11);
    private static final NewBookingRequest REQUEST =
            new NewBookingRequest(JAN_8, JAN_11, 5, "Nana Asante", "0277001122");

    @Test
    void matchesTheSameCabinAndTheSameFields() {
        NewBookingRequest copy = new NewBookingRequest(LocalDate.of(2027, 1, 8),
                LocalDate.of(2027, 1, 11), 5, "Nana Asante", "0277001122");

        assertEquals(new BookingFingerprint(3L, REQUEST), new BookingFingerprint(3L, copy));
    }

    @Test
    void differsForAnotherCabin() {
        assertNotEquals(new BookingFingerprint(3L, REQUEST), new BookingFingerprint(2L, REQUEST));
    }

    @ParameterizedTest(name = "a different {0}")
    @MethodSource("requestsWithOneFieldChanged")
    void differsWhenAnyFieldChanges(String field, NewBookingRequest changed) {
        assertNotEquals(new BookingFingerprint(3L, REQUEST), new BookingFingerprint(3L, changed));
    }

    static Stream<Arguments> requestsWithOneFieldChanged() {
        return Stream.of(
                Arguments.of("checkIn", new NewBookingRequest(
                        JAN_8.plusDays(1), JAN_11, 5, "Nana Asante", "0277001122")),
                Arguments.of("checkOut", new NewBookingRequest(
                        JAN_8, JAN_11.plusDays(1), 5, "Nana Asante", "0277001122")),
                Arguments.of("guests", new NewBookingRequest(
                        JAN_8, JAN_11, 6, "Nana Asante", "0277001122")),
                Arguments.of("guestName", new NewBookingRequest(
                        JAN_8, JAN_11, 5, "Ama Mensah", "0277001122")),
                Arguments.of("phone", new NewBookingRequest(
                        JAN_8, JAN_11, 5, "Nana Asante", "0244000111")));
    }
}
