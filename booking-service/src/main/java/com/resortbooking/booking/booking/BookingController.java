package com.resortbooking.booking.booking;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * The API gateway validates the JWT and sends the caller's identity in the
 * X-User-Id, X-User-Email and X-User-Roles headers. This service must only be reachable
 * through the gateway.
 */
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private static final String USER_ID = "X-User-Id";
    private static final String USER_EMAIL = "X-User-Email";
    private static final String USER_ROLES = "X-User-Roles";

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse create(@RequestHeader(USER_ID) UUID userId,
                                  @RequestHeader(value = USER_EMAIL, required = false) String email,
                                  @Valid @RequestBody CreateBookingRequest request) {
        return bookingService.create(userId, email, request);
    }

    @GetMapping("/my")
    public List<BookingResponse> mine(@RequestHeader(USER_ID) UUID userId) {
        return bookingService.listMine(userId);
    }

    @GetMapping
    public List<AdminBookingResponse> all(@RequestHeader(USER_ROLES) String roles) {
        return bookingService.listAll(isStaff(roles));
    }

    @GetMapping("/unavailable-rooms")
    public List<UUID> unavailableRooms(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut) {
        return bookingService.unavailableRoomIds(checkIn, checkOut);
    }

    @GetMapping("/{id}")
    public BookingResponse get(@PathVariable UUID id,
                               @RequestHeader(USER_ID) UUID userId,
                               @RequestHeader(USER_ROLES) String roles) {
        return bookingService.get(id, userId, isStaff(roles));
    }

    @GetMapping("/{id}/events")
    public List<BookingEventResponse> timeline(@PathVariable UUID id,
                                               @RequestHeader(USER_ID) UUID userId,
                                               @RequestHeader(USER_ROLES) String roles) {
        return bookingService.timeline(id, userId, isStaff(roles));
    }

    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(@PathVariable UUID id,
                                  @RequestHeader(USER_ID) UUID userId,
                                  @RequestHeader(USER_ROLES) String roles) {
        return bookingService.cancel(id, userId, isStaff(roles));
    }

    private boolean isStaff(String roles) {
        return "ADMIN".equals(roles) || "STAFF".equals(roles);
    }
}
