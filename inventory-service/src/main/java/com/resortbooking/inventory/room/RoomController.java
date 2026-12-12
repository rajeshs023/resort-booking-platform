package com.resortbooking.inventory.room;

import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Reads are public. Writes require the ADMIN role, which the API gateway enforces
 * before the request reaches this service.
 */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;
    private final RoomImageStorage images;

    public RoomController(RoomService roomService, RoomImageStorage images) {
        this.roomService = roomService;
        this.images = images;
    }

    /** Admin only: the gateway guards everything under /api/rooms/admin. Returns the path to store on the room. */
    @PostMapping(path = "/admin/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> upload(@RequestParam("file") MultipartFile file) {
        return Map.of("url", images.save(file));
    }

    /** Public, like the rest of the room reads. File names are random ids, so they are cached for a year. */
    @GetMapping("/images/{name}")
    public ResponseEntity<Resource> image(@PathVariable String name) {
        Resource resource = images.load(name);
        return ResponseEntity.ok()
                .contentType(RoomImageStorage.mediaTypeOf(name))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }

    @GetMapping
    public List<RoomResponse> search(@RequestParam(required = false) RoomType type,
                                     @RequestParam(required = false) Integer minCapacity,
                                     @RequestParam(required = false) BigDecimal maxPrice) {
        return roomService.search(type, minCapacity, maxPrice);
    }

    /** All rooms including inactive ones. The gateway only lets ADMIN reach this path. */
    @GetMapping("/admin")
    public List<RoomResponse> all() {
        return roomService.listAll();
    }

    @GetMapping("/{id}")
    public RoomResponse get(@PathVariable UUID id) {
        return roomService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RoomResponse create(@Valid @RequestBody RoomRequest request) {
        return roomService.create(request);
    }

    @PutMapping("/{id}")
    public RoomResponse update(@PathVariable UUID id, @Valid @RequestBody RoomRequest request) {
        return roomService.update(id, request);
    }

    @PostMapping("/{id}/activate")
    public RoomResponse activate(@PathVariable UUID id) {
        return roomService.activate(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable UUID id) {
        roomService.deactivate(id);
    }
}
