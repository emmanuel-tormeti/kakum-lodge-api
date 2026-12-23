package com.kakum.lodge.service;

import com.kakum.lodge.dto.AvailabilityResponse;
import com.kakum.lodge.dto.BookedRange;
import com.kakum.lodge.dto.ValidationMessages;
import com.kakum.lodge.exception.InvalidFieldException;
import com.kakum.lodge.exception.InvalidFieldsException;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.Stay;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.CabinRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Answers whether a cabin is free. It only reads, and never takes the booking write lock, so
 * the answer is advice: the 409 when booking is the guarantee.
 */
@Service
public class CabinAvailabilityService {

    static final String NOT_A_DATE = "must be a date in the form yyyy-MM-dd";

    private static final Comparator<Stay> BY_DATES =
            Comparator.comparing(Stay::checkIn).thenComparing(Stay::checkOut);

    private final CabinRepository cabins;
    private final BookingRepository bookings;

    public CabinAvailabilityService(CabinRepository cabins, BookingRepository bookings) {
        this.cabins = cabins;
        this.bookings = bookings;
    }

    /**
     * Checks run in this order: both date parameters, the cabin, then the date order, which
     * runs only once both dates have been read.
     *
     * @param checkIn the query parameter as sent, or {@code null} when it is absent
     * @param checkOut the query parameter as sent, or {@code null} when it is absent
     * @throws InvalidFieldsException naming every date that is missing or unreadable
     * @throws NotFoundException if the cabin does not exist
     * @throws InvalidFieldException if check-out is not after check-in
     */
    public AvailabilityResponse availability(Long cabinId, String checkIn, String checkOut) {
        DateParameters dates = new DateParameters();
        LocalDate from = dates.read("checkIn", checkIn);
        LocalDate to = dates.read("checkOut", checkOut);
        dates.throwIfAnyProblem();
        requireCabin(cabinId);
        if (!to.isAfter(from)) {
            throw new InvalidFieldException("checkOut",
                    CabinBookingService.CHECK_OUT_NOT_AFTER_CHECK_IN);
        }
        List<BookedRange> booked = bookedRangesOverlapping(cabinId, new Stay(from, to));
        return new AvailabilityResponse(cabinId, from, to, booked.isEmpty(), booked);
    }

    private List<BookedRange> bookedRangesOverlapping(Long cabinId, Stay requested) {
        return bookings.findByCabinId(cabinId).stream()
                .map(Stay::of)
                .filter(requested::overlaps)
                .sorted(BY_DATES)
                .map(stay -> new BookedRange(stay.checkIn(), stay.checkOut()))
                .toList();
    }

    private void requireCabin(Long cabinId) {
        if (!cabins.existsById(cabinId)) {
            throw new NotFoundException("Cabin " + cabinId + " not found");
        }
    }

    /** Reads every date parameter first, so one answer can name all of the bad ones. */
    private static final class DateParameters {

        private final Map<String, String> problems = new LinkedHashMap<>();
        private final List<DateTimeParseException> parseErrors = new ArrayList<>();

        /** @return the date, or {@code null} after recording why it could not be read */
        LocalDate read(String parameter, String value) {
            if (value == null || value.isBlank()) {
                problems.put(parameter, ValidationMessages.NOT_EMPTY);
                return null;
            }
            try {
                return LocalDate.parse(value);
            } catch (DateTimeParseException e) {
                problems.put(parameter, NOT_A_DATE);
                parseErrors.add(e);
                return null;
            }
        }

        // The parse errors travel as suppressed exceptions, so none of them is lost.
        void throwIfAnyProblem() {
            if (problems.isEmpty()) {
                return;
            }
            InvalidFieldsException invalid = new InvalidFieldsException(problems);
            parseErrors.forEach(invalid::addSuppressed);
            throw invalid;
        }
    }
}
