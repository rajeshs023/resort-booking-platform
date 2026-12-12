package com.resortbooking.payment.gateway;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulatedCardGatewayTest {

    private final SimulatedCardGateway gateway = new SimulatedCardGateway();
    private final BigDecimal amount = new BigDecimal("100.00");

    @Test
    void approvesStandardTestCardWithSpaces() {
        assertTrue(gateway.charge("4242 4242 4242 4242", amount).success());
    }

    @Test
    void declinesKnownDeclineCard() {
        var result = gateway.charge("4000000000000002", amount);
        assertFalse(result.success());
        assertEquals("Card declined", result.failureReason());
    }

    @Test
    void reportsInsufficientFunds() {
        assertEquals("Insufficient funds", gateway.charge("4000000000009995", amount).failureReason());
    }

    @Test
    void rejectsNumberFailingLuhnCheck() {
        var result = gateway.charge("4242 4242 4242 4243", amount);
        assertFalse(result.success());
        assertEquals("Invalid card number", result.failureReason());
    }
}
