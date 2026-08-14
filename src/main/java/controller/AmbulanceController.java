package controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import service.AmbulanceService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import dto.request.AmbulanceRegisterRequest;
import dto.request.LocationUpdateRequest;
import dto.response.AmbulanceResponse;
import dto.response.ApiResponse;

import java.util.List;

@RestController
@RequestMapping("/api/ambulance")
@RequiredArgsConstructor
public class AmbulanceController {

    private final AmbulanceService ambulanceService;

    // Public — patients search for available/nearest ambulances
    @GetMapping("/available")
    public ResponseEntity<ApiResponse<List<AmbulanceResponse>>> available() {
        return ResponseEntity.ok(ApiResponse.success(ambulanceService.getAvailable()));
    }

    @GetMapping("/nearest")
    public ResponseEntity<ApiResponse<List<AmbulanceResponse>>> nearest(
            @RequestParam Double lat,
            @RequestParam Double lng) {
        return ResponseEntity.ok(ApiResponse.success(ambulanceService.getNearest(lat, lng)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AmbulanceResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(ambulanceService.getById(id)));
    }

    // Fixed: restricted to ADMIN — full fleet list is sensitive operational data
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<AmbulanceResponse>>> getAll() {
        return ResponseEntity.ok(ApiResponse.success(ambulanceService.getAll()));
    }

    // Ambulance driver endpoints
    @GetMapping("/my")
    public ResponseEntity<ApiResponse<AmbulanceResponse>> myAmbulance(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(ambulanceService.getMyAmbulance(userId)));
    }

    @PatchMapping("/my/location")
    public ResponseEntity<ApiResponse<String>> updateLocation(
            HttpServletRequest request,
            @RequestBody LocationUpdateRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        ambulanceService.updateLocation(userId, body);
        return ResponseEntity.ok(ApiResponse.success("Location updated"));
    }

    @PatchMapping("/my/status")
    public ResponseEntity<ApiResponse<String>> updateStatus(
            HttpServletRequest request,
            @RequestParam String status) {
        Long userId = (Long) request.getAttribute("userId");
        ambulanceService.updateStatus(userId, status);
        return ResponseEntity.ok(ApiResponse.success("Status updated"));
    }

    // ADMIN only — matches SecurityConfig rule
    @PostMapping("/register")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AmbulanceResponse>> register(
            @RequestBody AmbulanceRegisterRequest body) {
        return ResponseEntity.ok(ApiResponse.success(ambulanceService.register(body)));
    }

    // NOTE: live/last-known location endpoints live in LocationController
    // (/api/ambulance/location/**) so there is a single owner of that route.
}
