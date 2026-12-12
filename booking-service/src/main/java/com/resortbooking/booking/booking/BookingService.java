package com.resortbooking.booking.booking;

import com.resortbooking.booking.inventory.InventoryClient;
import com.resortbooking.booking.inventory.RoomInfo;
import com.resortbooking.booking.messaging.BookingChanged;
import com.resortbooking.booking.messaging.BookingEventMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class BookingService {

    static final int MAX_NIGHTS = 30;
    /** A room is held by bookings in these states. The DB exclusion constraint uses the same set. */
    static final List<BookingStatus> ACTIVE_STATUSES =
            List.of(BookingStatus.PENDING_PAYMENT, BookingStatus.CONFIRMED);
    private static final String ALREADY_BOOKED = "Room is already booked for these dates";
    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final BookingRepository bookings;
    private final BookingEventRepository events;
    private final InventoryClient inventory;
    private final Clock clock;
    private final ApplicationEventPublisher publisher;
    private final long paymentWindowMinutes;

    public BookingService(BookingRepository bookings,
                          BookingEventRepository events,
                          InventoryClient inventory,
                          Clock clock,
                          ApplicationEventPublisher publisher,
                          @Value("${app.booking.payment-window-minutes:15}") long paymentWindowMinutes) {
        this.bookings = bookings;
        this.events = events;
        this.inventory = inventory;
        this.clock = clock;
        this.publisher = publisher;
        this.paymentWindowMinutes = paymentWindowMinutes;
    }

    /**
     * Creates a booking in PENDING_PAYMENT and holds the room. The overlap check gives a friendly
     * error; the real guarantee against double booking is the PostgreSQL exclusion constraint on
     * (room_id, date range), which also holds when two requests race each other.
     */
    public BookingResponse create(UUID userId, String email, CreateBookingRequest request) {
        LocalDate checkIn = request.checkIn();
        LocalDate checkOut = request.checkOut();
        validateDates(checkIn, checkOut);
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights > MAX_NIGHTS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A stay cannot be longer than " + MAX_NIGHTS + " nights");
        }

        RoomInfo room = inventory.getRoom(request.roomId());
        if (!room.active()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Room is not available for booking");
        }
        if (request.guests() > room.capacity()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Room sleeps at most " + room.capacity() + " guests");
        }
        if (bookings.existsOverlap(request.roomId(), ACTIVE_STATUSES, checkIn, checkOut)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ALREADY_BOOKED);
        }

        Booking booking = new Booking();
        booking.setUserId(userId);
        booking.setUserEmail(email);
        booking.setRoomId(request.roomId());
        booking.setCheckIn(checkIn);
        booking.setCheckOut(checkOut);
        booking.setGuests(request.guests());
        booking.setTotalPrice(room.pricePerNight().multiply(BigDecimal.valueOf(nights)));
        booking.setStatus(BookingStatus.PENDING_PAYMENT);

        Booking saved;
        try {
            saved = bookings.saveAndFlush(booking);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ALREADY_BOOKED);
        }

        events.save(new BookingEvent(saved.getId(), "BOOKING_CREATED",
                "Room " + room.roomNumber() + " held for " + nights + " night(s), "
                        + checkIn + " to " + checkOut + ", total " + saved.getTotalPrice()
                        + ". Awaiting payment within " + paymentWindowMinutes + " minutes"));
        publish("booking.created", saved);
        return BookingResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> listMine(UUID userId) {
        return bookings.findByUserIdOrderByCheckInDesc(userId).stream().map(BookingResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminBookingResponse> listAll(boolean staff) {
        if (!staff) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Staff access required");
        }
        return bookings.findAllByOrderByCreatedAtDesc().stream().map(AdminBookingResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BookingResponse get(UUID id, UUID userId, boolean staff) {
        return BookingResponse.from(loadAuthorized(id, userId, staff));
    }

    @Transactional(readOnly = true)
    public List<BookingEventResponse> timeline(UUID id, UUID userId, boolean staff) {
        Booking booking = loadAuthorized(id, userId, staff);
        return events.findByBookingIdOrderByCreatedAtAsc(booking.getId()).stream()
                .map(BookingEventResponse::from)
                .toList();
    }

    public BookingResponse cancel(UUID id, UUID userId, boolean staff) {
        Booking booking = loadAuthorized(id, userId, staff);
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Booking is already cancelled");
        }
        if (!booking.getCheckIn().isAfter(LocalDate.now(clock))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A booking that has started cannot be cancelled");
        }
        booking.setStatus(BookingStatus.CANCELLED);
        Booking saved = bookings.save(booking);
        events.save(new BookingEvent(saved.getId(), "BOOKING_CANCELLED",
                "Cancelled by " + (staff ? "staff" : "guest")));
        publish("booking.cancelled", saved);
        return BookingResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<UUID> unavailableRoomIds(LocalDate checkIn, LocalDate checkOut) {
        validateDates(checkIn, checkOut);
        return bookings.findBookedRoomIds(ACTIVE_STATUSES, checkIn, checkOut);
    }

    /** Called when payment-service reports a successful payment. Safe to call more than once. */
    public void onPaymentSucceeded(UUID bookingId, String details) {
        Optional<Booking> found = bookings.findById(bookingId);
        if (found.isEmpty()) {
            log.warn("Payment received for unknown booking {}", bookingId);
            return;
        }
        Booking booking = found.get();
        if (booking.getStatus() == BookingStatus.PENDING_PAYMENT) {
            booking.setStatus(BookingStatus.CONFIRMED);
            Booking saved = bookings.save(booking);
            events.save(new BookingEvent(saved.getId(), "PAYMENT_RECEIVED", details));
            events.save(new BookingEvent(saved.getId(), "BOOKING_CONFIRMED", "Booking confirmed"));
            publish("booking.confirmed", saved);
        } else if (booking.getStatus() == BookingStatus.CANCELLED) {
            events.save(new BookingEvent(booking.getId(), "PAYMENT_AFTER_CANCELLATION",
                    "Payment received after the booking was cancelled; a refund is required"));
        }
    }

    public void onPaymentFailed(UUID bookingId, String reason) {
        if (bookings.findById(bookingId).isEmpty()) {
            log.warn("Payment failure reported for unknown booking {}", bookingId);
            return;
        }
        events.save(new BookingEvent(bookingId, "PAYMENT_FAILED", reason));
    }

    /** Releases rooms held by bookings that were not paid within the payment window. */
    public int expireUnpaid() {
        Instant cutoff = clock.instant().minus(Duration.ofMinutes(paymentWindowMinutes));
        List<Booking> stale = bookings.findByStatusAndCreatedAtBefore(BookingStatus.PENDING_PAYMENT, cutoff);
        for (Booking booking : stale) {
            booking.setStatus(BookingStatus.CANCELLED);
            Booking saved = bookings.save(booking);
            events.save(new BookingEvent(saved.getId(), "BOOKING_EXPIRED",
                    "Payment not received within " + paymentWindowMinutes + " minutes; room released"));
            publish("booking.cancelled", saved);
        }
        return stale.size();
    }

    /** Published after the transaction commits, so consumers never see a booking that was rolled back. */
    private void publish(String routingKey, Booking booking) {
        publisher.publishEvent(new BookingChanged(routingKey, BookingEventMessage.from(booking)));
    }

    private void validateDates(LocalDate checkIn, LocalDate checkOut) {
        if (checkIn.isBefore(LocalDate.now(clock))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Check-in cannot be in the past");
        }
        if (!checkOut.isAfter(checkIn)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Check-out must be after check-in");
        }
    }

    private Booking loadAuthorized(UUID id, UUID userId, boolean staff) {
        Booking booking = bookings.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        if (!staff && !booking.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot access this booking");
        }
        return booking;
    }
}
