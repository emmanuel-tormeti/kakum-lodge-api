package com.kakum.lodge.service;

import com.kakum.lodge.dto.BookingOutcome;
import com.kakum.lodge.dto.NewBookingRequest;
import com.kakum.lodge.dto.NewBookingResponse;
import com.kakum.lodge.dto.ValidationMessages;
import com.kakum.lodge.exception.BookingConflictException;
import com.kakum.lodge.exception.IdempotencyKeyReuseException;
import com.kakum.lodge.exception.InvalidFieldException;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.BookingFingerprint;
import com.kakum.lodge.model.Cabin;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.CabinRepository;
import com.kakum.lodge.repository.ChargedPriceRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Books a cabin through the new endpoint.
 * The front desk endpoints stay in {@link BookingService}, unchanged.
 */
@Service
public class CabinBookingService {

    static final String CHECK_OUT_NOT_AFTER_CHECK_IN = "must be after checkIn";

    private final BookingRepository bookings;
    private final CabinRepository cabins;
    private final IdempotencyRecords idempotency;
    private final BookingWriteGuard writeGuard;
    private final PricingPolicy pricingPolicy;
    private final ChargedPriceRepository chargedPrices;

    public CabinBookingService(BookingRepository bookings, CabinRepository cabins,
                               IdempotencyRecords idempotency, BookingWriteGuard writeGuard,
                               PricingPolicy pricingPolicy, ChargedPriceRepository chargedPrices) {
        this.bookings = bookings;
        this.cabins = cabins;
        this.idempotency = idempotency;
        this.writeGuard = writeGuard;
        this.pricingPolicy = pricingPolicy;
        this.chargedPrices = chargedPrices;
    }

    /**
     * Checks run in this order: key format, cabin, date order, then under the lock the stored
     * answer for the key, and only for a new key the guest count and the overlap. A failed
     * request stores no key.
     *
     * @param request already passed Bean Validation, so its fields are not null
     * @throws InvalidFieldException if the key is invalid, check-out is not after check-in, or
     *         there are more guests than the cabin sleeps
     * @throws NotFoundException if the cabin does not exist
     * @throws IdempotencyKeyReuseException if the key was used for a different request
     * @throws BookingConflictException if the cabin is already booked for some of the nights
     */
    public BookingOutcome create(Long cabinId, String idempotencyKey, NewBookingRequest request) {
        idempotency.requireValidKey(idempotencyKey);
        Cabin cabin = findCabin(cabinId);
        requireCheckOutAfterCheckIn(request);
        BookingFingerprint fingerprint = new BookingFingerprint(cabinId, request);
        return writeGuard.callExclusively(() -> idempotency.replay(idempotencyKey, fingerprint)
                .orElseGet(() -> idempotency.remember(idempotencyKey, fingerprint,
                        BookingOutcome.created(bookIfFree(cabin, request)))));
    }

    /**
     * Must run under the write lock, so that no other write lands between check and save.
     * The price is worked out before the save, so a pricing failure leaves no booking behind.
     */
    private NewBookingResponse bookIfFree(Cabin cabin, NewBookingRequest request) {
        requireRoomFor(cabin, request);
        writeGuard.requireFree(cabin.getId(), request.checkIn(), request.checkOut());
        BigDecimal price = pricingPolicy.priceFor(cabin, request.checkIn(), request.checkOut());
        Booking saved = bookings.save(new Booking(null, cabin.getId(), request.checkIn(),
                request.checkOut(), request.guests(), request.guestName(), request.phone()));
        chargedPrices.save(saved.getId(), price);
        return toResponse(saved, price);
    }

    private Cabin findCabin(Long cabinId) {
        return cabins.findById(cabinId)
                .orElseThrow(() -> new NotFoundException("Cabin " + cabinId + " not found"));
    }

    // Checked after the key lookup, so a retry still gets its stored answer even if the
    // cabin was later changed to sleep fewer guests.
    private static void requireRoomFor(Cabin cabin, NewBookingRequest request) {
        if (request.guests() > cabin.getSleeps()) {
            throw new InvalidFieldException("guests",
                    String.format(ValidationMessages.AT_MOST, cabin.getSleeps()));
        }
    }

    private static void requireCheckOutAfterCheckIn(NewBookingRequest request) {
        if (!request.checkOut().isAfter(request.checkIn())) {
            throw new InvalidFieldException("checkOut", CHECK_OUT_NOT_AFTER_CHECK_IN);
        }
    }

    private static NewBookingResponse toResponse(Booking b, BigDecimal price) {
        return new NewBookingResponse(b.getId(), b.getCabinId(), b.getCheckIn(), b.getCheckOut(),
                b.getGuests(), b.getGuestName(), b.getPhone(), price);
    }
}
