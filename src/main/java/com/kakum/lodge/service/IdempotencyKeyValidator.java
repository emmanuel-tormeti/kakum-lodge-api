package com.kakum.lodge.service;

import com.kakum.lodge.dto.ValidationMessages;
import com.kakum.lodge.exception.InvalidFieldException;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/** Checks the format of an {@code Idempotency-Key} header before it is used. */
@Component
public class IdempotencyKeyValidator {

    public static final String HEADER = "Idempotency-Key";

    static final String NOT_A_UUID = "must be a UUID";

    // UUID.fromString is lenient (it accepts "1-1-1-1-1"), so the canonical form is matched here.
    private static final Pattern UUID_FORMAT = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    // The canonical form is always 36 characters, so a key of any other length is refused
    // without running the pattern.
    private static final int UUID_LENGTH = 36;

    /**
     * @param key the header value as sent, or {@code null} when the header is absent
     * @throws InvalidFieldException if the key is missing, blank or not an 8-4-4-4-12 hex UUID
     */
    public void requireValid(String key) {
        if (key == null || key.isBlank()) {
            throw new InvalidFieldException(HEADER, ValidationMessages.NOT_EMPTY);
        }
        if (key.length() != UUID_LENGTH || !UUID_FORMAT.matcher(key).matches()) {
            throw new InvalidFieldException(HEADER, NOT_A_UUID);
        }
    }
}
