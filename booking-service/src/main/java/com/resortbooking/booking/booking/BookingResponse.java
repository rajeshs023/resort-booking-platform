package com.resortbooking.booking.booking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record BookingResponse(
        UUID id,
        UUID userId,
        UUID roomId,
        LocalDate checkIn,
        LocalDate checkOut,
        int guests,
        BigDecimal totalPrice,
        BookingStatus status) {

    static BookingResponse from(Booking b) {
        return new BookingResponse(b.getId(), b.getUserId(), b.getRoomId(), b.getCheckIn(),
                b.getCheckOut(), b.getGuests(), b.getTotalPrice(), b.getStatus());
    }
}
