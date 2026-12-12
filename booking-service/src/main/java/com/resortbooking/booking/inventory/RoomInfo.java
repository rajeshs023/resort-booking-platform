package com.resortbooking.booking.inventory;

import java.math.BigDecimal;
import java.util.UUID;

/** The part of the inventory-service room response that booking needs. */
public record RoomInfo(
        UUID id,
        String roomNumber,
        int capacity,
        BigDecimal pricePerNight,
        boolean active) {
}
