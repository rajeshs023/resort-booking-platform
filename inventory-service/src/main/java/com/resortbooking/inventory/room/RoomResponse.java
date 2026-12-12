package com.resortbooking.inventory.room;

import java.math.BigDecimal;
import java.util.UUID;

public record RoomResponse(
        UUID id,
        String roomNumber,
        RoomType type,
        String description,
        int capacity,
        BigDecimal pricePerNight,
        String imageUrl,
        String amenities,
        boolean active) {

    static RoomResponse from(Room room) {
        return new RoomResponse(
                room.getId(),
                room.getRoomNumber(),
                room.getType(),
                room.getDescription(),
                room.getCapacity(),
                room.getPricePerNight(),
                room.getImageUrl(),
                room.getAmenities(),
                room.isActive());
    }
}
