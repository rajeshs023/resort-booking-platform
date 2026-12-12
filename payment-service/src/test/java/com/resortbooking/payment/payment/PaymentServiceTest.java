package com.resortbooking.payment.payment;

import com.resortbooking.payment.booking.BookingClient;
import com.resortbooking.payment.booking.BookingInfo;
import com.resortbooking.payment.gateway.SimulatedCardGateway;
import com.resortbooking.payment.messaging.PaymentChanged;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final String EMAIL = "guest@example.com";

    @Mock
    private PaymentRepository payments;
    @Mock
    private BookingClient bookings;
    @Mock
    private ApplicationEventPublisher publisher;

    private PaymentService service;
    private final UUID userId = UUID.randomUUID();
    private final UUID bookingId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new PaymentService(payments, bookings, new SimulatedCardGateway(), publisher);
    }

    private BookingInfo booking(UUID owner, String status) {
        return new BookingInfo(bookingId, owner, new BigDecimal("9600.00"), status);
    }

    private PayRequest request(String card) {
        return new PayRequest(bookingId, card);
    }

    private void assertStatus(HttpStatus expected, Runnable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(expected, ex.getStatusCode());
    }

    @Test
    void successfulPaymentChargesBookingTotalAndPublishesSucceeded() {
        when(bookings.getBooking(bookingId, userId, "GUEST")).thenReturn(booking(userId, "PENDING_PAYMENT"));
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentResponse response = service.pay(userId, EMAIL, "GUEST", request("4242 4242 4242 4242"));

        assertEquals(PaymentStatus.SUCCEEDED, response.status());
        assertEquals(new BigDecimal("9600.00"), response.amount());
        assertEquals("4242", response.cardLast4());
        ArgumentCaptor<PaymentChanged> event = ArgumentCaptor.forClass(PaymentChanged.class);
        verify(publisher).publishEvent(event.capture());
        assertEquals("payment.succeeded", event.getValue().routingKey());
        assertEquals(EMAIL, event.getValue().message().email());
    }

    @Test
    void declinedCardIsRecordedAndPublishedAsFailed() {
        when(bookings.getBooking(bookingId, userId, "GUEST")).thenReturn(booking(userId, "PENDING_PAYMENT"));
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentResponse response = service.pay(userId, EMAIL, "GUEST", request("4000000000000002"));

        assertEquals(PaymentStatus.FAILED, response.status());
        assertEquals("Card declined", response.failureReason());
        ArgumentCaptor<PaymentChanged> event = ArgumentCaptor.forClass(PaymentChanged.class);
        verify(publisher).publishEvent(event.capture());
        assertEquals("payment.failed", event.getValue().routingKey());
    }

    @Test
    void cannotPayForSomeoneElsesBooking() {
        when(bookings.getBooking(bookingId, userId, "GUEST"))
                .thenReturn(booking(UUID.randomUUID(), "PENDING_PAYMENT"));

        assertStatus(HttpStatus.FORBIDDEN, () -> service.pay(userId, EMAIL, "GUEST", request("4242424242424242")));
        verify(payments, never()).saveAndFlush(any());
    }

    @Test
    void cannotPayForBookingThatIsNotPending() {
        when(bookings.getBooking(bookingId, userId, "GUEST")).thenReturn(booking(userId, "CANCELLED"));

        assertStatus(HttpStatus.CONFLICT, () -> service.pay(userId, EMAIL, "GUEST", request("4242424242424242")));
        verify(payments, never()).saveAndFlush(any());
    }

    @Test
    void cannotPayTwice() {
        when(bookings.getBooking(bookingId, userId, "GUEST")).thenReturn(booking(userId, "PENDING_PAYMENT"));
        when(payments.existsByBookingIdAndStatus(bookingId, PaymentStatus.SUCCEEDED)).thenReturn(true);

        assertStatus(HttpStatus.CONFLICT, () -> service.pay(userId, EMAIL, "GUEST", request("4242424242424242")));
    }

    @Test
    void concurrentDuplicatePaymentBecomesConflictAndPublishesNothing() {
        when(bookings.getBooking(bookingId, userId, "GUEST")).thenReturn(booking(userId, "PENDING_PAYMENT"));
        when(payments.saveAndFlush(any(Payment.class))).thenThrow(new DataIntegrityViolationException("uq"));

        assertStatus(HttpStatus.CONFLICT, () -> service.pay(userId, EMAIL, "GUEST", request("4242424242424242")));
        verify(publisher, never()).publishEvent(any(Object.class));
    }
}
