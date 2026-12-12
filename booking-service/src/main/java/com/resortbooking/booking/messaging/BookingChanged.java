package com.resortbooking.booking.messaging;

/** In-process Spring event, turned into a RabbitMQ message only after the DB transaction commits. */
public record BookingChanged(String routingKey, BookingEventMessage message) {
}
