package com.resortbooking.notification.mail;

import com.resortbooking.notification.messaging.NotificationEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Delivery is at-least-once: a redelivered message can send the same email twice. That is
 * acceptable for notifications; payment and booking state are never changed here.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final JavaMailSender mailSender;
    private final String from;

    public NotificationService(JavaMailSender mailSender, @Value("${app.mail.from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    public void handle(String routingKey, NotificationEvent event) {
        if (event.email() == null || event.email().isBlank()) {
            log.warn("No email address for {} on booking {}; skipping", routingKey, event.bookingId());
            return;
        }
        Optional<EmailTemplates.Email> email = EmailTemplates.forEvent(routingKey, event);
        if (email.isEmpty()) {
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(event.email());
        message.setSubject(email.get().subject());
        message.setText(email.get().body());
        mailSender.send(message);
        // The subject is logged, never the body, because a login email carries a one-time code.
        log.info("Sent '{}' to {}", email.get().subject(), event.email());
    }
}
