package com.resortbooking.booking.messaging;

import com.resortbooking.booking.booking.BookingService;
import com.resortbooking.booking.config.AmqpConfig;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentEventListener {

    private final BookingService bookingService;

    public PaymentEventListener(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @RabbitListener(queues = AmqpConfig.PAYMENT_QUEUE)
    public void onPaymentEvent(PaymentEventMessage message) {
        if ("SUCCEEDED".equals(message.status())) {
            bookingService.onPaymentSucceeded(message.bookingId(), "Payment of " + message.amount() + " received");
        } else if ("FAILED".equals(message.status())) {
            bookingService.onPaymentFailed(message.bookingId(), message.reason());
        }
    }
}
