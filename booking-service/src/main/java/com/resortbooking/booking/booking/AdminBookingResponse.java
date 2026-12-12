package com.resortbooking.booking.booking;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A booking as staff see it: the same facts a guest sees, plus who booked and when. */
public record AdminBookingResponse(
        UUID id,
        UUID userId,
        String userEmail,
        UUID roomId,
        LocalDate checkIn,
        LocalDate checkOut,
        int guests,
        BigDecimal totalPrice,
        BookingStatus status,
        Instant createdAt) {

    static AdminBookingResponse from(Booking b) {
        return new AdminBookingResponse(b.getId(), b.getUserId(), b.getUserEmail(), b.getRoomId(),
                b.getCheckIn(), b.getCheckOut(), b.getGuests(), b.getTotalPrice(), b.getStatus(),
                b.getCreatedAt());
    }
}
