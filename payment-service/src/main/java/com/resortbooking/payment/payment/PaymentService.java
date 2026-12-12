package com.resortbooking.payment.payment;

import com.resortbooking.payment.booking.BookingClient;
import com.resortbooking.payment.booking.BookingInfo;
import com.resortbooking.payment.gateway.PaymentGateway;
import com.resortbooking.payment.gateway.PaymentGateway.ChargeResult;
import com.resortbooking.payment.gateway.SimulatedCardGateway;
import com.resortbooking.payment.messaging.PaymentChanged;
import com.resortbooking.payment.messaging.PaymentEventMessage;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository payments;
    private final BookingClient bookings;
    private final PaymentGateway gateway;
    private final ApplicationEventPublisher publisher;

    public PaymentService(PaymentRepository payments, BookingClient bookings,
                          PaymentGateway gateway, ApplicationEventPublisher publisher) {
        this.payments = payments;
        this.bookings = bookings;
        this.gateway = gateway;
        this.publisher = publisher;
    }

    /**
     * Charges the booking's own total. A failed charge is recorded and returned with 200 and
     * status FAILED, so the guest can retry with another card; request errors use HTTP errors.
     */
    @Transactional
    public PaymentResponse pay(UUID userId, String email, String roles, PayRequest request) {
        BookingInfo booking = bookings.getBooking(request.bookingId(), userId, roles);
        if (!userId.equals(booking.userId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only pay for your own booking");
        }
        if (!"PENDING_PAYMENT".equals(booking.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Booking is " + booking.status() + " and cannot be paid");
        }
        if (payments.existsByBookingIdAndStatus(booking.id(), PaymentStatus.SUCCEEDED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Booking is already paid");
        }

        ChargeResult result = gateway.charge(request.cardNumber(), booking.totalPrice());
        String digits = SimulatedCardGateway.digitsOnly(request.cardNumber());
        String last4 = digits.substring(Math.max(0, digits.length() - 4));

        Payment payment = new Payment(booking.id(), userId, booking.totalPrice(),
                result.success() ? PaymentStatus.SUCCEEDED : PaymentStatus.FAILED,
                last4, result.failureReason());
        Payment saved;
        try {
            saved = payments.saveAndFlush(payment);
        } catch (DataIntegrityViolationException e) {
            // Two requests paid the same booking at once; the unique index let only one through.
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Booking is already paid");
        }

        String routingKey = result.success() ? "payment.succeeded" : "payment.failed";
        publisher.publishEvent(new PaymentChanged(routingKey, PaymentEventMessage.from(saved, email)));
        return PaymentResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> listMine(UUID userId) {
        return payments.findByUserIdOrderByCreatedAtDesc(userId).stream().map(PaymentResponse::from).toList();
    }
}
