package com.resortbooking.booking.messaging;

import com.resortbooking.booking.config.AmqpConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Known limitation: the DB commit and the broker publish are two separate steps, so a broker outage
 * right after commit loses the message. A transactional outbox table would close that gap.
 */
@Component
public class BookingEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(BookingEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public BookingEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(BookingChanged event) {
        try {
            rabbitTemplate.convertAndSend(AmqpConfig.EXCHANGE, event.routingKey(), event.message());
        } catch (AmqpException e) {
            log.error("Could not publish {} for booking {}", event.routingKey(), event.message().bookingId(), e);
        }
    }
}
