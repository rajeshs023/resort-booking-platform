package com.resortbooking.booking.messaging;

import com.resortbooking.booking.booking.Booking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Published for booking.created, booking.confirmed and booking.cancelled. */
public record BookingEventMessage(
        UUID bookingId,
        UUID userId,
        String email,
        UUID roomId,
        LocalDate checkIn,
        LocalDate checkOut,
        BigDecimal totalPrice,
        String status) {

    public static BookingEventMessage from(Booking b) {
        return new BookingEventMessage(b.getId(), b.getUserId(), b.getUserEmail(), b.getRoomId(),
                b.getCheckIn(), b.getCheckOut(), b.getTotalPrice(), b.getStatus().name());
    }
}
