package com.resortbooking.payment.gateway;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Test-mode gateway, no money moves. Card behaviour follows common test-card conventions:
 * 4242 4242 4242 4242 succeeds, 4000 0000 0000 0002 is declined, 4000 0000 0000 9995 has
 * insufficient funds. Any other number must still pass the Luhn check and is then approved.
 */
@Component
public class SimulatedCardGateway implements PaymentGateway {

    @Override
    public ChargeResult charge(String cardNumber, BigDecimal amount) {
        String digits = digitsOnly(cardNumber);
        if (!isLuhnValid(digits)) {
            return ChargeResult.declined("Invalid card number");
        }
        return switch (digits) {
            case "4000000000000002" -> ChargeResult.declined("Card declined");
            case "4000000000009995" -> ChargeResult.declined("Insufficient funds");
            default -> ChargeResult.ok();
        };
    }

    public static String digitsOnly(String cardNumber) {
        return cardNumber == null ? "" : cardNumber.replaceAll("\\D", "");
    }

    static boolean isLuhnValid(String digits) {
        if (digits.length() < 12 || digits.length() > 19) {
            return false;
        }
        int sum = 0;
        boolean doubleIt = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (doubleIt) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            doubleIt = !doubleIt;
        }
        return sum % 10 == 0;
    }
}
