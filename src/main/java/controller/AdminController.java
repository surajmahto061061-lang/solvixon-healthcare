package controller;


import lombok.RequiredArgsConstructor;
import service.AdminService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import dto.request.ApprovalRequest;
import dto.response.ApiResponse;
import dto.response.UserProfileResponse;

import java.util.List;

@RestController
@RequestMapping("/api/auth/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/doctors")
    public ResponseEntity<ApiResponse<List<UserProfileResponse>>> getDoctors(
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(ApiResponse.success(adminService.getDoctors(status)));
    }

    @PutMapping("/doctors/{userId}/approval")
    public ResponseEntity<ApiResponse<String>> approveDoctor(
            @PathVariable Long userId,
            @RequestBody ApprovalRequest request) {
        adminService.approveDoctor(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Doctor status updated"));
    }

    @GetMapping("/ambulances")
    public ResponseEntity<ApiResponse<List<UserProfileResponse>>> getAmbulances() {
        return ResponseEntity.ok(ApiResponse.success(adminService.getAmbulanceDrivers()));
    }
}
