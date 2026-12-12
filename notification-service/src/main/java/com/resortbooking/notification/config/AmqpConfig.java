package com.resortbooking.notification.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AmqpConfig {

    public static final String EXCHANGE = "resort.events";
    public static final String QUEUE = "notification.events";

    @Bean
    public TopicExchange resortExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue notificationQueue() {
        return QueueBuilder.durable(QUEUE).build();
    }

    @Bean
    public Binding bookingBinding(Queue notificationQueue, TopicExchange resortExchange) {
        return BindingBuilder.bind(notificationQueue).to(resortExchange).with("booking.*");
    }

    @Bean
    public Binding paymentBinding(Queue notificationQueue, TopicExchange resortExchange) {
        return BindingBuilder.bind(notificationQueue).to(resortExchange).with("payment.*");
    }

    @Bean
    public Binding authBinding(Queue notificationQueue, TopicExchange resortExchange) {
        return BindingBuilder.bind(notificationQueue).to(resortExchange).with("auth.*");
    }

    /** Reads into this service's own DTO instead of the sender's class. */
    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED);
        typeMapper.setTrustedPackages("*");
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }
}
