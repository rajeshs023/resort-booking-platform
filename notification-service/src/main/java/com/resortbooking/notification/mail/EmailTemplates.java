package com.resortbooking.notification.mail;

import com.resortbooking.notification.messaging.NotificationEvent;

import java.util.Optional;

/** Maps an event to an email. Returns empty for events that need no email. */
public final class EmailTemplates {

    public record Email(String subject, String body) {
    }

    private EmailTemplates() {
    }

    public static Optional<Email> forEvent(String routingKey, NotificationEvent e) {
        String ref = e.bookingId() == null ? "" : e.bookingId().toString().substring(0, 8).toUpperCase();
        return switch (routingKey) {
            case "booking.created" -> Optional.of(new Email(
                    "Booking " + ref + " received - complete payment",
                    "Your room is held for " + e.checkIn() + " to " + e.checkOut() + ".\n"
                            + "Total: " + e.totalPrice() + "\n\n"
                            + "Please complete payment within 15 minutes or the room will be released."));
            case "booking.confirmed" -> Optional.of(new Email(
                    "Booking " + ref + " confirmed",
                    "Your stay is confirmed: " + e.checkIn() + " to " + e.checkOut() + ".\n"
                            + "Total paid: " + e.totalPrice() + "\n\nWe look forward to welcoming you.\n\nRysen Stays"));
            case "booking.cancelled" -> Optional.of(new Email(
                    "Booking " + ref + " cancelled",
                    "Your booking for " + e.checkIn() + " to " + e.checkOut() + " has been cancelled "
                            + "and the room released. If you paid, a refund will be processed by our team."));
            case "payment.failed" -> Optional.of(new Email(
                    "Payment for booking " + ref + " failed",
                    "Your payment of " + e.amount() + " did not go through: " + e.reason() + ".\n"
                            + "Your room is still held. Please try again with another card."));
            case "auth.otp-requested" -> Optional.of(new Email(
                    "Your Rysen Stays sign-in code",
                    "Your verification code is " + e.code() + ".\n"
                            + "It expires in " + e.expiresInMinutes() + " minutes and can be used once.\n\n"
                            + "If you did not try to log in, change your password."));
            default -> Optional.empty();
        };
    }
}
