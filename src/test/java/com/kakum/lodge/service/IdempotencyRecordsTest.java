package com.kakum.lodge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kakum.lodge.dto.BookingOutcome;
import com.kakum.lodge.dto.NewBookingRequest;
import com.kakum.lodge.dto.NewBookingResponse;
import com.kakum.lodge.exception.IdempotencyKeyReuseException;
import com.kakum.lodge.exception.InvalidFieldException;
import com.kakum.lodge.model.BookingFingerprint;
import com.kakum.lodge.repository.IdempotencyKeyRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class IdempotencyRecordsTest {

    private static final String SAMPLE_IDEMPOTENCY_KEY = "0000000a-0000-4000-8000-00000000000b";
    private static final Duration DAY = Duration.ofHours(24);
    private static final NewBookingRequest REQUEST = new NewBookingRequest(
            LocalDate.of(2027, 1, 8), LocalDate.of(2027, 1, 11), 5, "Nana Asante", "0277001122");
    private static final BookingFingerprint FINGERPRINT = new BookingFingerprint(3L, REQUEST);
    private static final BookingOutcome CREATED = BookingOutcome.created(new NewBookingResponse(
            3L, 3L, REQUEST.checkIn(), REQUEST.checkOut(), 5, "Nana Asante", "0277001122",
            new BigDecimal("3600.00")));

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-17T09:00:00Z"));
    private final IdempotencyKeyRepository repository = new IdempotencyKeyRepository();
    private final IdempotencyRecords records = recordsKeptFor(DAY);

    @Test
    void replaysNothingForAnUnknownKey() {
        assertTrue(records.replay(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT).isEmpty());
    }

    @Test
    void replaysTheStoredAnswerForTheSameRequest() {
        records.remember(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT, CREATED);

        BookingOutcome replay = records.replay(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT).orElseThrow();

        assertEquals(CREATED.response(), replay.response());
        assertEquals("/api/bookings/3", replay.location());
        assertTrue(replay.replayed());
    }

    @Test
    void marksAFreshAnswerAsNotReplayed() {
        assertFalse(records.remember(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT, CREATED).replayed());
    }

    @Test
    void treatsUpperAndLowerCaseFormsAsOneKey() {
        records.remember(SAMPLE_IDEMPOTENCY_KEY.toUpperCase(), FINGERPRINT, CREATED);

        assertTrue(records.replay(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT).isPresent());
        assertTrue(repository.findByKey(SAMPLE_IDEMPOTENCY_KEY).isPresent());
    }

    @Test
    void refusesTheKeyForADifferentRequestAndKeepsTheOriginal() {
        records.remember(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT, CREATED);
        BookingFingerprint otherCabin = new BookingFingerprint(2L, REQUEST);

        assertThrows(IdempotencyKeyReuseException.class,
                () -> records.replay(SAMPLE_IDEMPOTENCY_KEY, otherCabin));
        assertEquals(CREATED.response(),
                records.replay(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT).orElseThrow().response());
    }

    @Test
    void stillReplaysOneSecondBeforeTheRetentionEnds() {
        records.remember(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT, CREATED);
        clock.advance(DAY.minusSeconds(1));

        assertTrue(records.replay(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT).isPresent());
    }

    @Test
    void forgetsTheKeyWhenTheRetentionEnds() {
        records.remember(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT, CREATED);
        clock.advance(DAY);

        assertTrue(records.replay(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT).isEmpty());
        assertTrue(repository.findByKey(SAMPLE_IDEMPOTENCY_KEY).isEmpty());
    }

    @Test
    void acceptsAnExpiredKeyForANewRequest() {
        records.remember(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT, CREATED);
        clock.advance(DAY);
        BookingFingerprint otherCabin = new BookingFingerprint(2L, REQUEST);

        assertEquals(Optional.empty(), records.replay(SAMPLE_IDEMPOTENCY_KEY, otherCabin));
        records.remember(SAMPLE_IDEMPOTENCY_KEY, otherCabin, CREATED);
        assertTrue(records.replay(SAMPLE_IDEMPOTENCY_KEY, otherCabin).isPresent());
    }

    @Test
    void usesTheConfiguredRetention() {
        IdempotencyRecords keptForAnHour = recordsKeptFor(Duration.ofHours(1));
        keptForAnHour.remember(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT, CREATED);
        clock.advance(Duration.ofHours(1));

        assertTrue(keptForAnHour.replay(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT).isEmpty());
    }

    @Test
    void neverStoresTheSameKeyTwice() {
        records.remember(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT, CREATED);

        assertThrows(IllegalStateException.class,
                () -> records.remember(SAMPLE_IDEMPOTENCY_KEY, FINGERPRINT, CREATED));
    }

    @Test
    void checksTheKeyFormat() {
        assertThrows(InvalidFieldException.class, () -> records.requireValidKey(null));
        assertThrows(InvalidFieldException.class, () -> records.requireValidKey("1-1-1-1-1"));
    }

    private IdempotencyRecords recordsKeptFor(Duration retention) {
        return new IdempotencyRecords(repository, new IdempotencyKeyValidator(), clock, retention);
    }
}
