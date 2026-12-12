package com.resortbooking.booking.booking;

import com.resortbooking.booking.inventory.InventoryClient;
import com.resortbooking.booking.inventory.RoomInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);
    private static final String EMAIL = "guest@example.com";

    @Mock
    private BookingRepository bookings;
    @Mock
    private BookingEventRepository events;
    @Mock
    private InventoryClient inventory;
    @Mock
    private ApplicationEventPublisher publisher;

    private BookingService service;
    private final UUID userId = UUID.randomUUID();
    private final UUID roomId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC);
        service = new BookingService(bookings, events, inventory, clock, publisher, 15);
    }

    private RoomInfo room(boolean active, int capacity) {
        return new RoomInfo(roomId, "201", capacity, new BigDecimal("5000.00"), active);
    }

    private CreateBookingRequest request(LocalDate in, LocalDate out, int guests) {
        return new CreateBookingRequest(roomId, in, out, guests);
    }

    private Booking existing(UUID owner, BookingStatus status, LocalDate checkIn) {
        Booking b = new Booking();
        ReflectionTestUtils.setField(b, "id", UUID.randomUUID());
        b.setUserId(owner);
        b.setRoomId(roomId);
        b.setCheckIn(checkIn);
        b.setCheckOut(checkIn.plusDays(2));
        b.setGuests(2);
        b.setTotalPrice(new BigDecimal("10000.00"));
        b.setStatus(status);
        return b;
    }

    private void assertStatus(HttpStatus expected, Runnable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(expected, ex.getStatusCode());
    }

    @Test
    void createComputesTotalAndRecordsCreatedEvent() {
        when(inventory.getRoom(roomId)).thenReturn(room(true, 3));
        when(bookings.saveAndFlush(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            ReflectionTestUtils.setField(b, "id", UUID.randomUUID());
            return b;
        });

        BookingResponse response = service.create(userId, EMAIL,
                request(TODAY.plusDays(5), TODAY.plusDays(8), 2));

        assertEquals(new BigDecimal("15000.00"), response.totalPrice());
        assertEquals(BookingStatus.PENDING_PAYMENT, response.status());
        assertEquals(userId, response.userId());
        ArgumentCaptor<BookingEvent> event = ArgumentCaptor.forClass(BookingEvent.class);
        verify(events).save(event.capture());
        assertEquals("BOOKING_CREATED", event.getValue().getEventType());
    }

    @Test
    void createRejectsPastCheckIn() {
        assertStatus(HttpStatus.BAD_REQUEST,
                () -> service.create(userId, EMAIL, request(TODAY.minusDays(1), TODAY.plusDays(1), 2)));
        verifyNoInteractions(inventory);
    }

    @Test
    void createRejectsCheckOutNotAfterCheckIn() {
        assertStatus(HttpStatus.BAD_REQUEST,
                () -> service.create(userId, EMAIL, request(TODAY.plusDays(3), TODAY.plusDays(3), 2)));
    }

    @Test
    void createRejectsStayLongerThanMaximum() {
        assertStatus(HttpStatus.BAD_REQUEST,
                () -> service.create(userId, EMAIL, request(TODAY.plusDays(1), TODAY.plusDays(1 + 31), 2)));
        verifyNoInteractions(inventory);
    }

    @Test
    void createRejectsMoreGuestsThanCapacity() {
        when(inventory.getRoom(roomId)).thenReturn(room(true, 2));

        assertStatus(HttpStatus.BAD_REQUEST,
                () -> service.create(userId, EMAIL, request(TODAY.plusDays(2), TODAY.plusDays(4), 3)));
        verify(bookings, never()).saveAndFlush(any());
    }

    @Test
    void createRejectsInactiveRoom() {
        when(inventory.getRoom(roomId)).thenReturn(room(false, 3));

        assertStatus(HttpStatus.CONFLICT,
                () -> service.create(userId, EMAIL, request(TODAY.plusDays(2), TODAY.plusDays(4), 2)));
    }

    @Test
    void createRejectsOverlappingBooking() {
        LocalDate in = TODAY.plusDays(2);
        LocalDate out = TODAY.plusDays(4);
        when(inventory.getRoom(roomId)).thenReturn(room(true, 3));
        when(bookings.existsOverlap(roomId, BookingService.ACTIVE_STATUSES, in, out)).thenReturn(true);

        assertStatus(HttpStatus.CONFLICT, () -> service.create(userId, EMAIL, request(in, out, 2)));
        verify(bookings, never()).saveAndFlush(any());
    }

    @Test
    void databaseConstraintViolationFromRaceBecomesConflict() {
        when(inventory.getRoom(roomId)).thenReturn(room(true, 3));
        when(bookings.saveAndFlush(any(Booking.class)))
                .thenThrow(new DataIntegrityViolationException("no_overlapping_bookings"));

        assertStatus(HttpStatus.CONFLICT,
                () -> service.create(userId, EMAIL, request(TODAY.plusDays(2), TODAY.plusDays(4), 2)));
        verify(events, never()).save(any());
    }

    @Test
    void guestCannotCancelSomeoneElsesBooking() {
        Booking booking = existing(UUID.randomUUID(), BookingStatus.CONFIRMED, TODAY.plusDays(5));
        when(bookings.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertStatus(HttpStatus.FORBIDDEN, () -> service.cancel(booking.getId(), userId, false));
    }

    @Test
    void ownerCancelsBookingAndEventIsRecorded() {
        Booking booking = existing(userId, BookingStatus.CONFIRMED, TODAY.plusDays(5));
        when(bookings.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(bookings.save(booking)).thenReturn(booking);

        BookingResponse response = service.cancel(booking.getId(), userId, false);

        assertEquals(BookingStatus.CANCELLED, response.status());
        ArgumentCaptor<BookingEvent> event = ArgumentCaptor.forClass(BookingEvent.class);
        verify(events).save(event.capture());
        assertEquals("BOOKING_CANCELLED", event.getValue().getEventType());
    }

    @Test
    void staffCanCancelAnyBooking() {
        Booking booking = existing(UUID.randomUUID(), BookingStatus.CONFIRMED, TODAY.plusDays(5));
        when(bookings.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(bookings.save(booking)).thenReturn(booking);

        BookingResponse response = service.cancel(booking.getId(), userId, true);

        assertEquals(BookingStatus.CANCELLED, response.status());
    }

    @Test
    void cannotCancelBookingThatHasStarted() {
        Booking booking = existing(userId, BookingStatus.CONFIRMED, TODAY);
        when(bookings.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertStatus(HttpStatus.CONFLICT, () -> service.cancel(booking.getId(), userId, false));
        verify(bookings, never()).save(any());
    }

    @Test
    void cannotCancelTwice() {
        Booking booking = existing(userId, BookingStatus.CANCELLED, TODAY.plusDays(5));
        when(bookings.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertStatus(HttpStatus.CONFLICT, () -> service.cancel(booking.getId(), userId, false));
    }

    @Test
    void listAllRequiresStaff() {
        assertStatus(HttpStatus.FORBIDDEN, () -> service.listAll(false));
    }

    @Test
    void staffListsAllBookingsWithGuestEmail() {
        Booking booking = existing(UUID.randomUUID(), BookingStatus.CONFIRMED, TODAY.plusDays(5));
        booking.setUserEmail("someone@example.com");
        when(bookings.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(booking));

        List<AdminBookingResponse> result = service.listAll(true);

        assertEquals(1, result.size());
        assertEquals("someone@example.com", result.get(0).userEmail());
        assertEquals(BookingStatus.CONFIRMED, result.get(0).status());
    }

    @Test
    void paymentSuccessConfirmsPendingBookingOnce() {
        Booking booking = existing(userId, BookingStatus.PENDING_PAYMENT, TODAY.plusDays(5));
        when(bookings.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(bookings.save(booking)).thenReturn(booking);

        service.onPaymentSucceeded(booking.getId(), "Payment of 10000.00 received");
        service.onPaymentSucceeded(booking.getId(), "Payment of 10000.00 received");

        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        verify(bookings, times(1)).save(booking);
        verify(events, times(2)).save(any(BookingEvent.class));
    }

    @Test
    void paymentAfterCancellationIsRecordedButDoesNotReviveBooking() {
        Booking booking = existing(userId, BookingStatus.CANCELLED, TODAY.plusDays(5));
        when(bookings.findById(booking.getId())).thenReturn(Optional.of(booking));

        service.onPaymentSucceeded(booking.getId(), "late");

        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        ArgumentCaptor<BookingEvent> event = ArgumentCaptor.forClass(BookingEvent.class);
        verify(events).save(event.capture());
        assertEquals("PAYMENT_AFTER_CANCELLATION", event.getValue().getEventType());
    }

    @Test
    void expireUnpaidCancelsStaleBookings() {
        Booking stale = existing(userId, BookingStatus.PENDING_PAYMENT, TODAY.plusDays(5));
        when(bookings.findByStatusAndCreatedAtBefore(eq(BookingStatus.PENDING_PAYMENT), any(Instant.class)))
                .thenReturn(List.of(stale));
        when(bookings.save(stale)).thenReturn(stale);

        int released = service.expireUnpaid();

        assertEquals(1, released);
        assertEquals(BookingStatus.CANCELLED, stale.getStatus());
        ArgumentCaptor<BookingEvent> event = ArgumentCaptor.forClass(BookingEvent.class);
        verify(events).save(event.capture());
        assertEquals("BOOKING_EXPIRED", event.getValue().getEventType());
    }
}
