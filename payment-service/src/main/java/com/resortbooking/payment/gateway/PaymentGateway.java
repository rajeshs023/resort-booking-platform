package com.resortbooking.payment.gateway;

import java.math.BigDecimal;

/** Seam for a real provider (Stripe, Razorpay). Only a simulated, test-mode one exists here. */
public interface PaymentGateway {

    ChargeResult charge(String cardNumber, BigDecimal amount);

    record ChargeResult(boolean success, String failureReason) {
        public static ChargeResult ok() {
            return new ChargeResult(true, null);
        }

        public static ChargeResult declined(String reason) {
            return new ChargeResult(false, reason);
        }
    }
}
