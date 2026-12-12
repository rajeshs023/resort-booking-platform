package com.resortbooking.auth.mfa;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Hands the code to notification-service, which emails it. If the broker is down the user simply
 * logs in again to get a new code.
 */
@Component
public class OtpEventPublisher {

    public static final String EXCHANGE = "resort.events";
    public static final String ROUTING_KEY = "auth.otp-requested";

    private static final Logger log = LoggerFactory.getLogger(OtpEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public OtpEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(OtpRequested event) {
        try {
            rabbitTemplate.convertAndSend(EXCHANGE, ROUTING_KEY, event);
        } catch (AmqpException e) {
            log.error("Could not publish login code for {}", event.email(), e);
        }
    }
}
