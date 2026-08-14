package controller;

import lombok.RequiredArgsConstructor;
import service.NotificationService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import dto.request.NotificationRequest;
import dto.response.ApiResponse;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    // Fixed: restricted to ADMIN — prevents SMS/notification spam via open endpoint
    @PostMapping("/send")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> send(@RequestBody NotificationRequest request) {
        notificationService.sendNotification(request);
        return ResponseEntity.ok(ApiResponse.success("Notification sent"));
    }

    // Public — health check only (no sensitive data exposed)
    @GetMapping("/status")
    public ResponseEntity<ApiResponse<String>> status() {
        return ResponseEntity.ok(ApiResponse.success(notificationService.getStatus()));
    }

    // Fixed: restricted to ADMIN — was open and could be abused for SMS spam
    @GetMapping("/test")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> test(@RequestParam String phone) {
        return ResponseEntity.ok(ApiResponse.success("Test notification to: " + phone));
    }
}
