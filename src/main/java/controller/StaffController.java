package controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import dto.request.StaffRequest;
import dto.response.ApiResponse;
import dto.response.StaffResponse;
import service.StaffService;

import java.util.List;

@RestController
@RequestMapping("/api/staff")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService staffService;

    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<StaffResponse>> addStaff(
            HttpServletRequest httpRequest, @RequestBody StaffRequest request) {
        Long userId = (Long) httpRequest.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(staffService.addStaff(userId, request)));
    }

    @GetMapping("/clinic/{clinicId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<StaffResponse>>> getClinicStaff(@PathVariable Long clinicId) {
        return ResponseEntity.ok(ApiResponse.success(staffService.getClinicStaff(clinicId)));
    }

    @PutMapping("/{staffId}")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<StaffResponse>> updateStaff(
            HttpServletRequest httpRequest,
            @PathVariable Long staffId, @RequestBody StaffRequest request) {
        Long userId = (Long) httpRequest.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(staffService.updateStaff(staffId, userId, request)));
    }

    @DeleteMapping("/{staffId}")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<String>> deactivateStaff(
            HttpServletRequest httpRequest, @PathVariable Long staffId) {
        Long userId = (Long) httpRequest.getAttribute("userId");
        staffService.deactivateStaff(staffId, userId);
        return ResponseEntity.ok(ApiResponse.success("Staff deactivated"));
    }
}