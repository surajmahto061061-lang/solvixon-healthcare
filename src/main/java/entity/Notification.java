package entity;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Kis user ko notification gayi
    private Long userId;

    private String email;
    private String phone;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    // Email sent tha ya SMS
    private String type; // EMAIL / SMS / BOTH

    // Reminder channel — EMAIL / SMS / WHATSAPP
    @Builder.Default
    private String channel = "EMAIL";

    @Builder.Default
    private Boolean delivered = false;

    private LocalDateTime sentAt;

    @CreationTimestamp
    private LocalDateTime createdAt;
}
