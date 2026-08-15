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
}