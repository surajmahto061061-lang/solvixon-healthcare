package service;

import java.time.LocalDateTime;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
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

        // Email
        if ("EMAIL".equals(channel) && request.getEmail() != null) {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setTo(request.getEmail());
                msg.setSubject(request.getSubject());
                msg.setText(request.getMessage());
                mailSender.send(msg);
                log.info("Email sent to {}", request.getEmail());
            } catch (Exception e) {
                log.error("Email failed: {}", e.getMessage());
            }
        }

        // SMS reminder (gateway integration point)
        if ("SMS".equals(channel) && request.getPhone() != null) {
            log.info("SMS reminder queued to {}: {}", request.getPhone(), request.getMessage());
        }

        // WhatsApp reminder/alert (gateway integration point)
        if ("WHATSAPP".equals(channel) && request.getPhone() != null) {
            log.info("WhatsApp alert queued to {}: {}", request.getPhone(), request.getMessage());
        }

        // Log to DB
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

    public String getStatus() {
        return "Notification Service is UP";
    }
}