package com.resortbooking.notification.mail;

import com.resortbooking.notification.messaging.NotificationEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private JavaMailSender mailSender;

    private NotificationEvent event(String email) {
        return new NotificationEvent(UUID.randomUUID(), email, LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 23), new BigDecimal("9600.00"), new BigDecimal("9600.00"),
                "CONFIRMED", "Card declined", "482913", 5L);
    }

    @Test
    void confirmedBookingSendsEmailToGuest() {
        NotificationService service = new NotificationService(mailSender, "no-reply@resort.local");

        service.handle("booking.confirmed", event("guest@example.com"));

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        assertEquals("guest@example.com", sent.getValue().getTo()[0]);
        assertTrue(sent.getValue().getSubject().contains("confirmed"));
    }

    @Test
    void failedPaymentEmailIncludesReason() {
        NotificationService service = new NotificationService(mailSender, "no-reply@resort.local");

        service.handle("payment.failed", event("guest@example.com"));

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        assertTrue(sent.getValue().getText().contains("Card declined"));
    }

    @Test
    void loginCodeEmailContainsCodeAndExpiry() {
        NotificationService service = new NotificationService(mailSender, "no-reply@resort.local");

        service.handle("auth.otp-requested", event("guest@example.com"));

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        assertTrue(sent.getValue().getText().contains("482913"));
        assertTrue(sent.getValue().getText().contains("5 minutes"));
    }

    @Test
    void missingEmailIsSkipped() {
        NotificationService service = new NotificationService(mailSender, "no-reply@resort.local");

        service.handle("booking.confirmed", event(null));

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void paymentSucceededNeedsNoEmail() {
        NotificationService service = new NotificationService(mailSender, "no-reply@resort.local");

        service.handle("payment.succeeded", event("guest@example.com"));

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }
}
