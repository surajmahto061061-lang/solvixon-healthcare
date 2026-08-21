package service;

import java.time.LocalDateTime;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import dto.request.NotificationRequest;
import entity.Notification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import repository.NotificationRepository;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final JavaMailSender mailSender;

    public void sendNotification(NotificationRequest request) {
        String channel = request.getChannel() != null ? request.getChannel().toUpperCase() : "EMAIL";

        // Email — fire-and-forget on a background thread, response ab Gmail SMTP
        // round-trip ka wait nahi karta.
        if ("EMAIL".equals(channel) && request.getEmail() != null) {
            sendEmailAsync(request.getEmail(), request.getSubject(), request.getMessage());
        }

        if ("SMS".equals(channel) && request.getPhone() != null) {
            log.info("SMS reminder queued to {}: {}", request.getPhone(), request.getMessage());
        }

        if ("WHATSAPP".equals(channel) && request.getPhone() != null) {
            log.info("WhatsApp alert queued to {}: {}", request.getPhone(), request.getMessage());
        }

        // Note: delivered=true yahan optimistic hai — actual email delivery ab
        // background thread pe hoti hai aur fail bhi ho sakti hai (log.error dekho
        // sendEmailAsync mein). Agar tumhe accurate delivery status DB mein chahiye,
        // sendEmailAsync ke andar hi notification row ko update karna padega send
        // hone ke baad — abhi ke liye scope se bahar rakha hai.
        Notification notification = Notification.builder()
                .userId(request.getUserId())
                .email(request.getEmail())
                .phone(request.getPhone())
                .subject(request.getSubject())
                .message(request.getMessage())
                .type(request.getType())
                .channel(channel)
                .delivered(true)
                .sentAt(LocalDateTime.now())
                .build();
        notificationRepository.save(notification);
    }

    @Async
    public void sendEmailAsync(String to, String subject, String body) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(to);
            msg.setSubject(subject);
            msg.setText(body);
            mailSender.send(msg);
            log.info("Email sent to {}", to);
        } catch (Exception e) {
            log.error("Email failed: {}", e.getMessage());
        }
    }

    public String getStatus() {
        return "Notification Service is UP";
    }

    // ─── Booking payment-success ke baad confirmation email ─────────────────
    // BookingService ke dono flows (QR/guest + logged-in) se call hota hai,
    // appointment CONFIRMED hone ke turant baad.
    public void sendBookingConfirmation(Long userId, String patientName, String email,
                                         String doctorName, java.time.LocalDate appointmentDate,
                                         java.time.LocalTime startTime, int tokenNumber,
                                         double amountPaid) {
        if (email == null || email.isBlank()) {
            // Guest booking mein email optional hai (sirf phone bhi chal jaata hai) —
            // is case mein silently skip karo, SMS/WhatsApp reminder alag se chalta hai.
            log.info("Booking confirmation email skip \u2014 patient email nahi hai (token #{})", tokenNumber);
            return;
        }

        String formattedDate = appointmentDate.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"));
        String formattedTime = startTime.format(java.time.format.DateTimeFormatter.ofPattern("hh:mm a"));

        String subject = "Appointment Confirmed \u2014 Token #" + tokenNumber;
        String message = String.format(
                "Namaste %s,%n%n" +
                "Aapki appointment successfully confirm ho gayi hai. Details neeche hain:%n%n" +
                "Doctor:        Dr. %s%n" +
                "Date:          %s%n" +
                "Time:          %s%n" +
                "Token Number:  %d%n" +
                "Amount Paid:   Rs. %.2f%n%n" +
                "Kripya apne token number/time se thoda pehle clinic pahunch jaayein.%n%n" +
                "Dhanyavaad,%n" +
                "MediConnect Team",
                patientName, doctorName, formattedDate, formattedTime, tokenNumber, amountPaid);

        NotificationRequest request = new NotificationRequest();
        request.setUserId(userId);
        request.setEmail(email);
        request.setSubject(subject);
        request.setMessage(message);
        request.setType("EMAIL");
        request.setChannel("EMAIL");
        sendNotification(request);
    }
}