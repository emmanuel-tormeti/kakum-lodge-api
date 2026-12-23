package com.kakum.lodge.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Several request values that are missing or unreadable at once; answered with 400 and a body
 * naming every one of them, in the order they were checked.
 */
public class InvalidFieldsException extends RuntimeException {

    private final Map<String, String> fields;

    /** @param fields each field's problem, in the order to report them; must not be empty */
    public InvalidFieldsException(Map<String, String> fields) {
        super("Invalid request");
        this.fields = Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }

    public Map<String, String> getFields() { return fields; }
}
