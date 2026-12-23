package com.kakum.lodge.service;

import com.kakum.lodge.dto.BookingOutcome;
import com.kakum.lodge.exception.IdempotencyKeyReuseException;
import com.kakum.lodge.exception.InvalidFieldException;
import com.kakum.lodge.model.BookingFingerprint;
import com.kakum.lodge.model.IdempotencyRecord;
import com.kakum.lodge.repository.IdempotencyKeyRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

/**
 * Makes a booking request safe to retry: the first answer for a key is stored, and a retry
 * with the same request gets that answer back. {@link #replay} and {@link #remember} must run
 * under the booking write lock, so that two copies of a request cannot both miss the record.
 */
@Component
public class IdempotencyRecords {

    public static final String REPLAYED_HEADER = "Idempotent-Replayed";

    static final String KEY_REUSED = "Idempotency-Key was already used for a different request";

    private final IdempotencyKeyRepository records;
    private final IdempotencyKeyValidator keyValidator;
    private final Clock clock;
    private final Duration retention;

    public IdempotencyRecords(IdempotencyKeyRepository records,
                              IdempotencyKeyValidator keyValidator, Clock clock,
                              @Value("${lodge.idempotency.retention:24h}") Duration retention) {
        this.records = records;
        this.keyValidator = keyValidator;
        this.clock = clock;
        this.retention = retention;
    }

    /** @throws InvalidFieldException if the key is missing, blank or not a UUID */
    public void requireValidKey(String key) {
        keyValidator.requireValid(key);
    }

    /**
     * An expired record is removed and counts as absent, so the request is handled as new.
     *
     * @return the stored outcome, marked as replayed, or empty if the key has no live record
     * @throws IdempotencyKeyReuseException if the key's live record is for a different request
     */
    public Optional<BookingOutcome> replay(String key, BookingFingerprint fingerprint) {
        return findLive(normalise(key)).map(record -> replayOf(record, fingerprint));
    }

    /**
     * Stores the outcome of a successful booking under its key; call only after the save.
     *
     * @return the same outcome, so the caller can return it directly
     */
    public BookingOutcome remember(String key, BookingFingerprint fingerprint,
                                   BookingOutcome created) {
        records.save(new IdempotencyRecord(normalise(key), fingerprint, created.response(),
                created.location(), clock.instant()));
        return created;
    }

    private Optional<IdempotencyRecord> findLive(String key) {
        Optional<IdempotencyRecord> found = records.findByKey(key);
        if (found.isPresent() && isExpired(found.get())) {
            records.remove(found.get());
            return Optional.empty();
        }
        return found;
    }

    private boolean isExpired(IdempotencyRecord record) {
        return !clock.instant().isBefore(record.createdAt().plus(retention));
    }

    private static BookingOutcome replayOf(IdempotencyRecord record,
                                           BookingFingerprint fingerprint) {
        if (!record.fingerprint().equals(fingerprint)) {
            throw new IdempotencyKeyReuseException(KEY_REUSED);
        }
        return new BookingOutcome(record.response(), record.location(), true);
    }

    // A UUID is the same in upper or lower case, so both forms must find one record.
    private static String normalise(String key) {
        return key.toLowerCase(Locale.ROOT);
    }
}
