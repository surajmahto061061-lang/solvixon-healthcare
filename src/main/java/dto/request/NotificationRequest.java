package dto.request;


import lombok.Data;

@Data
public class NotificationRequest {

    private Long userId;

    // Email notification
    private String email;
    private String subject;

    // SMS notification
    private String phone;

    // Message body
    private String message;

    // EMAIL / SMS / BOTH
    private String type;

    // Reminder channel — EMAIL / SMS / WHATSAPP
    private String channel;
}
