package com.kakum.lodge.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.kakum.lodge.dto.ValidationMessages;
import com.kakum.lodge.exception.InvalidFieldException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class IdempotencyKeyValidatorTest {

    private final IdempotencyKeyValidator validator = new IdempotencyKeyValidator();

    @ParameterizedTest
    @ValueSource(strings = {
            "3f2a9c1e-7b4d-4e8a-9c2f-1d5e6a7b8c9d",
            "3F2A9C1E-7B4D-4E8A-9C2F-1D5E6A7B8C9D",
            "3F2a9c1E-7b4D-4e8A-9c2F-1d5E6a7B8c9D"
    })
    void acceptsAUuidInAnyCase(String key) {
        assertDoesNotThrow(() -> validator.requireValid(key));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void refusesAMissingOrBlankKey(String key) {
        InvalidFieldException ex =
                assertThrows(InvalidFieldException.class, () -> validator.requireValid(key));

        assertEquals("Idempotency-Key", ex.getField());
        assertEquals(ValidationMessages.NOT_EMPTY, ex.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "1-1-1-1-1",
            "abc",
            "3f2a9c1e7b4d4e8a9c2f1d5e6a7b8c9d",
            "{3f2a9c1e-7b4d-4e8a-9c2f-1d5e6a7b8c9d}",
            " 3f2a9c1e-7b4d-4e8a-9c2f-1d5e6a7b8c9d",
            "3f2a9c1e-7b4d-4e8a-9c2f-1d5e6a7b8c9d0",
            "3f2a9c1e-7b4d-4e8a-9c2f-1d5e6a7b8c9g"
    })
    void refusesAKeyThatIsNotInTheCanonicalForm(String key) {
        InvalidFieldException ex =
                assertThrows(InvalidFieldException.class, () -> validator.requireValid(key));

        assertEquals("Idempotency-Key", ex.getField());
        assertEquals("must be a UUID", ex.getMessage());
    }

    @Test
    void refusesAVeryLongKeyAsNotAUuid() {
        String tooLong = "00000000-0000-4000-8000-000000000001".repeat(200);

        InvalidFieldException ex =
                assertThrows(InvalidFieldException.class, () -> validator.requireValid(tooLong));

        assertEquals("Idempotency-Key", ex.getField());
        assertEquals("must be a UUID", ex.getMessage());
    }
}
