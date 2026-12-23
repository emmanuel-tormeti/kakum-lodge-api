package com.kakum.lodge.service;

import com.kakum.lodge.dto.BookingHistoryEntryResponse;
import com.kakum.lodge.dto.BookingHistoryResponse;
import com.kakum.lodge.dto.BookingStatus;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.BookingChange;
import com.kakum.lodge.model.BookingHistoryEntry;
import com.kakum.lodge.repository.BookingHistoryRepository;
import com.kakum.lodge.repository.ChargedPriceRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/** Reads a booking's history, including bookings that have since been deleted. */
@Service
public class BookingHistoryService {

    private final BookingHistoryRepository history;
    private final ChargedPriceRepository chargedPrices;

    public BookingHistoryService(BookingHistoryRepository history,
                                 ChargedPriceRepository chargedPrices) {
        this.history = history;
        this.chargedPrices = chargedPrices;
    }

    /** @throws NotFoundException if no booking with this id was ever recorded */
    public BookingHistoryResponse historyOf(Long bookingId) {
        List<BookingHistoryEntry> entries = history.findByBookingId(bookingId);
        if (entries.isEmpty()) {
            throw new NotFoundException("Booking " + bookingId + " not found");
        }
        return new BookingHistoryResponse(bookingId, statusAfter(entries),
                chargedPrices.findByBookingId(bookingId).orElse(null),
                entries.stream().map(BookingHistoryService::toResponse).toList());
    }

    private static BookingStatus statusAfter(List<BookingHistoryEntry> entries) {
        BookingChange last = entries.getLast().change();
        return last == BookingChange.REMOVED ? BookingStatus.REMOVED : BookingStatus.ACTIVE;
    }

    private static BookingHistoryEntryResponse toResponse(BookingHistoryEntry entry) {
        return new BookingHistoryEntryResponse(entry.change(), entry.at(),
                BookingService.toResponse(entry.snapshot()));
    }
}
