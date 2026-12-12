package com.resortbooking.inventory.room;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoomServiceTest {

    @Mock
    private RoomRepository rooms;

    private RoomService service;

    @BeforeEach
    void setUp() {
        service = new RoomService(rooms);
    }

    private RoomRequest request(String number) {
        return new RoomRequest(number, RoomType.DELUXE, "Sea view", 3, new BigDecimal("5500.00"), "  ", " Wi-Fi,Balcony ");
    }

    @Test
    void createSavesNewRoom() {
        when(rooms.existsByRoomNumber("201")).thenReturn(false);
        when(rooms.save(any(Room.class))).thenAnswer(inv -> {
            Room r = inv.getArgument(0);
            ReflectionTestUtils.setField(r, "id", UUID.randomUUID());
            return r;
        });

        RoomResponse response = service.create(request("201"));

        assertEquals("201", response.roomNumber());
        assertEquals(RoomType.DELUXE, response.type());
        assertEquals(3, response.capacity());
        assertEquals(new BigDecimal("5500.00"), response.pricePerNight());
        assertEquals("Wi-Fi,Balcony", response.amenities());
        assertNull(response.imageUrl());
    }

    @Test
    void createRejectsDuplicateRoomNumber() {
        when(rooms.existsByRoomNumber("201")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(request("201")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(rooms, never()).save(any());
    }

    @Test
    void getThrowsNotFoundForUnknownId() {
        UUID id = UUID.randomUUID();
        when(rooms.findById(id)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.get(id));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void listAllIncludesInactiveRooms() {
        Room active = new Room();
        active.setRoomNumber("101");
        Room inactive = new Room();
        inactive.setRoomNumber("102");
        inactive.setActive(false);
        when(rooms.findAll(any(Sort.class))).thenReturn(List.of(active, inactive));

        List<RoomResponse> result = service.listAll();

        assertEquals(2, result.size());
        assertFalse(result.get(1).active());
    }

    @Test
    void activateBringsDeactivatedRoomBack() {
        UUID id = UUID.randomUUID();
        Room room = new Room();
        room.setRoomNumber("101");
        room.setActive(false);
        when(rooms.findById(id)).thenReturn(Optional.of(room));
        when(rooms.save(room)).thenReturn(room);

        RoomResponse response = service.activate(id);

        assertTrue(response.active());
    }

    @Test
    void activateUnknownRoomIsNotFound() {
        UUID id = UUID.randomUUID();
        when(rooms.findById(id)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.activate(id));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void deactivateMarksRoomInactiveInsteadOfDeleting() {
        UUID id = UUID.randomUUID();
        Room room = new Room();
        room.setRoomNumber("101");
        when(rooms.findById(id)).thenReturn(Optional.of(room));

        service.deactivate(id);

        ArgumentCaptor<Room> saved = ArgumentCaptor.forClass(Room.class);
        verify(rooms).save(saved.capture());
        assertFalse(saved.getValue().isActive());
        verify(rooms, never()).delete(any(Room.class));
    }
}
