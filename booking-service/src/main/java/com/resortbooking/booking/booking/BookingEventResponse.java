package com.resortbooking.booking.booking;

import java.time.Instant;

public record BookingEventResponse(String eventType, String details, Instant at) {

    static BookingEventResponse from(BookingEvent e) {
        return new BookingEventResponse(e.getEventType(), e.getDetails(), e.getCreatedAt());
    }
}
