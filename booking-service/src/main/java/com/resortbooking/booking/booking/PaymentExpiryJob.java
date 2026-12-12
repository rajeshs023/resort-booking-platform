package com.resortbooking.booking.booking;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Periodically releases rooms held by bookings that were never paid. */
@Component
public class PaymentExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(PaymentExpiryJob.class);

    private final BookingService bookingService;

    public PaymentExpiryJob(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @Scheduled(fixedDelayString = "${app.booking.expiry-check-ms:60000}")
    public void releaseUnpaidBookings() {
        int released = bookingService.expireUnpaid();
        if (released > 0) {
            log.info("Released {} unpaid booking(s)", released);
        }
    }
}
