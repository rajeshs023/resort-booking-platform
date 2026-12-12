package com.resortbooking.payment.payment;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Identity comes from gateway-set headers; this service must not be exposed directly. */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public PaymentResponse pay(@RequestHeader("X-User-Id") UUID userId,
                               @RequestHeader(value = "X-User-Email", required = false) String email,
                               @RequestHeader("X-User-Roles") String roles,
                               @Valid @RequestBody PayRequest request) {
        return paymentService.pay(userId, email, roles, request);
    }

    @GetMapping("/my")
    public List<PaymentResponse> mine(@RequestHeader("X-User-Id") UUID userId) {
        return paymentService.listMine(userId);
    }
}
