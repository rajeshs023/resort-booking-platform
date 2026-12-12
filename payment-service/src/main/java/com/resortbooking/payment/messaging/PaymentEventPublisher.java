package com.resortbooking.payment.messaging;

import com.resortbooking.payment.config.AmqpConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Sends the message only after the payment row is committed. */
@Component
public class PaymentEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public PaymentEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(PaymentChanged event) {
        try {
            rabbitTemplate.convertAndSend(AmqpConfig.EXCHANGE, event.routingKey(), event.message());
        } catch (AmqpException e) {
            log.error("Could not publish {} for booking {}", event.routingKey(), event.message().bookingId(), e);
        }
    }
}
