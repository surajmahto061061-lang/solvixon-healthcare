package service;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// FIX: Pehle sendEmailAsync() NotificationService ke andar hi tha, aur usi
// class ke andar se (self-invocation) call ho raha tha. Spring ka @Async
// ek proxy ke through kaam karta hai — jab class apne hi method ko "this."
// (ya bina this. ke) call karti hai, proxy bypass ho jaata hai aur @Async
// silently ignore ho jaata hai. Method SYNCHRONOUSLY (blocking) chalta hai,
// bilkul normal method jaisa — jiski wajah se poora request Gmail SMTP ka
// wait karta reh jaata tha (connect/read/write timeout milke 15s tak).
// Ab ye ALAG bean/class mein hai — NotificationService isse inject karke
// call karega, jo asli Spring proxy ke through jaayega, aur @Async genuinely
// background thread par chalega.
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailSenderService {

    private final JavaMailSender mailSender;

    @Async
    public void sendAsync(String to, String subject, String body) {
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
}