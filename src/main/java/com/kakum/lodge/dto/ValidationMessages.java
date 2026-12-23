package com.kakum.lodge.dto;

public final class ValidationMessages {

    public static final String NOT_EMPTY = "must not be empty";

    /** Filled with the upper limit, as in "must be at most 2". */
    public static final String AT_MOST = "must be at most %d";

    private ValidationMessages() {}
}
