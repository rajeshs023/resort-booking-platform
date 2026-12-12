package com.resortbooking.notification.messaging;

import com.resortbooking.notification.config.AmqpConfig;
import com.resortbooking.notification.mail.NotificationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
public class NotificationListener {

    private final NotificationService notifications;

    public NotificationListener(NotificationService notifications) {
        this.notifications = notifications;
    }

    @RabbitListener(queues = AmqpConfig.QUEUE)
    public void onEvent(@Payload NotificationEvent event,
                        @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey) {
        notifications.handle(routingKey, event);
    }
}
