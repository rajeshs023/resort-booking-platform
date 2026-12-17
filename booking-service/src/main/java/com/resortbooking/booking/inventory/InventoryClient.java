package com.resortbooking.booking.inventory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Component
public class InventoryClient {

    private final RestClient restClient;

    /**
     * With INVENTORY_SERVICE_URL set (for example on Render, where there is no Eureka) the service is called
     * directly at that address. Otherwise the name "inventory-service" is resolved through Eureka.
     */
    public InventoryClient(@LoadBalanced RestClient.Builder loadBalanced,
                           @Value("${app.services.inventory-url:}") String inventoryUrl) {
        this.restClient = inventoryUrl.isBlank()
                ? loadBalanced.baseUrl("http://inventory-service").build()
                : RestClient.builder().baseUrl(inventoryUrl.strip().replaceAll("/+$", "")).build();
    }

    public RoomInfo getRoom(UUID roomId) {
        try {
            RoomInfo room = restClient.get()
                    .uri("/api/rooms/{id}", roomId)
                    .retrieve()
                    .body(RoomInfo.class);
            if (room == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found");
            }
            return room;
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Inventory service unavailable");
        }
    }
}
