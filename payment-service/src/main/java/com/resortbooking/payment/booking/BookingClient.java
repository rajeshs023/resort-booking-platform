package com.resortbooking.payment.booking;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Asks booking-service for the booking, forwarding the caller's identity headers so the booking
 * service applies its own ownership check. The amount charged always comes from here, never
 * from the client.
 */
@Component
public class BookingClient {

    private final RestClient client;

    public BookingClient(RestClient.Builder loadBalanced) {
        this.client = loadBalanced.baseUrl("http://booking-service").build();
    }

    public BookingInfo getBooking(UUID bookingId, UUID userId, String roles) {
        try {
            return client.get()
                    .uri("/api/bookings/{id}", bookingId)
                    .header("X-User-Id", userId.toString())
                    .header("X-User-Roles", roles)
                    .retrieve()
                    .body(BookingInfo.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found");
        } catch (HttpClientErrorException.Forbidden e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot pay for this booking");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Booking service is unavailable");
        }
    }
}
