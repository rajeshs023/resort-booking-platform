package com.resortbooking.inventory.room;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RoomRequest(
        @NotBlank @Size(max = 20) String roomNumber,
        @NotNull RoomType type,
        @Size(max = 500) String description,
        @Min(1) int capacity,
        @NotNull @DecimalMin("0.01") BigDecimal pricePerNight,
        @Size(max = 500) @Pattern(regexp = "^$|^(https://|/).*$", message = "must be https URLs or site paths") String imageUrl,
        @Size(max = 500) String amenities) {
}
