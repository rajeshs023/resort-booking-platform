package com.resortbooking.payment.messaging;

public record PaymentChanged(String routingKey, PaymentEventMessage message) {
}
