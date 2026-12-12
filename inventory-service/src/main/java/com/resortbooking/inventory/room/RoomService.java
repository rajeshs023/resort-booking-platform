package com.resortbooking.inventory.room;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class RoomService {

    public static final int MAX_PHOTOS = 5;

    private final RoomRepository rooms;

    public RoomService(RoomRepository rooms) {
        this.rooms = rooms;
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> search(RoomType type, Integer minCapacity, BigDecimal maxPrice) {
        Specification<Room> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (minCapacity != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<Integer>get("capacity"), minCapacity));
            }
            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<BigDecimal>get("pricePerNight"), maxPrice));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return rooms.findAll(spec, Sort.by("pricePerNight")).stream().map(RoomResponse::from).toList();
    }

    /** Every room, including deactivated ones, for the admin screen. */
    @Transactional(readOnly = true)
    public List<RoomResponse> listAll() {
        return rooms.findAll(Sort.by("roomNumber")).stream().map(RoomResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public RoomResponse get(UUID id) {
        return RoomResponse.from(find(id));
    }

    public RoomResponse create(RoomRequest request) {
        if (rooms.existsByRoomNumber(request.roomNumber())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Room number already exists");
        }
        Room room = new Room();
        apply(room, request);
        return RoomResponse.from(rooms.save(room));
    }

    public RoomResponse update(UUID id, RoomRequest request) {
        Room room = find(id);
        if (!room.getRoomNumber().equals(request.roomNumber()) && rooms.existsByRoomNumber(request.roomNumber())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Room number already exists");
        }
        apply(room, request);
        return RoomResponse.from(rooms.save(room));
    }

    /** Rooms are deactivated, not deleted, so past bookings keep a valid reference. */
    public void deactivate(UUID id) {
        Room room = find(id);
        room.setActive(false);
        rooms.save(room);
    }

    /** Puts a deactivated room back on sale. Safe to call on a room that is already active. */
    public RoomResponse activate(UUID id) {
        Room room = find(id);
        room.setActive(true);
        return RoomResponse.from(rooms.save(room));
    }

    private Room find(UUID id) {
        return rooms.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found"));
    }

    private void apply(Room room, RoomRequest request) {
        room.setRoomNumber(request.roomNumber().trim());
        room.setType(request.type());
        room.setDescription(request.description());
        room.setCapacity(request.capacity());
        room.setPricePerNight(request.pricePerNight());
        String photos = blankToNull(request.imageUrl());
        if (photos != null && photos.split("[\\s,]+").length > MAX_PHOTOS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A room can have at most " + MAX_PHOTOS + " photos");
        }
        room.setImageUrl(photos);
        room.setAmenities(blankToNull(request.amenities()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
