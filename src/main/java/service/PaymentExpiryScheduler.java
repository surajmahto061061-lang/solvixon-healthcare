package service;

import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@EnableScheduling
@RequiredArgsConstructor
public class PaymentExpiryScheduler {

    private static final int PAYMENT_MINUTES = 15;

    private final BookingService bookingService;

    // har 1 minute mein chalta hai
    @Scheduled(fixedDelay = 60_000)
    public void expireUnpaid() {
        bookingService.expireUnpaidAppointments(PAYMENT_MINUTES);
    }
}