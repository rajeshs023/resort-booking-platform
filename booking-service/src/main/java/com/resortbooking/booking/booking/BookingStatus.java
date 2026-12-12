package com.resortbooking.booking.booking;

public enum BookingStatus {
    /** Room is held for the guest until payment arrives or the payment window expires. */
    PENDING_PAYMENT,
    CONFIRMED,
    CANCELLED
}
