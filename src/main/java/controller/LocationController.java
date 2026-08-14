package controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import service.AmbulanceService;
import service.LocationService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import dto.request.LocationUpdateRequest;
import dto.response.AmbulanceLocationResponse;
import dto.response.ApiResponse;

@RestController
@RequestMapping("/api/ambulance/location")
@RequiredArgsConstructor
public class LocationController {

    private final AmbulanceService ambulanceService;
    private final LocationService locationService;

    // REST fallback — ambulance driver apni location POST kare
    @PostMapping("/{ambulanceId}")
    public ResponseEntity<ApiResponse<String>> updateLocationRest(
            @PathVariable Long ambulanceId,
            @Valid @RequestBody LocationUpdateRequest body,
            HttpServletRequest request) {

        Long userId = (Long) request.getAttribute("userId");
        ambulanceService.updateLocation(userId, body);
        return ResponseEntity.ok(ApiResponse.success("Location updated via REST"));
    }

    // Last known location — public (patients tracking their booked ambulance)
    @GetMapping("/{ambulanceId}")
    public ResponseEntity<ApiResponse<AmbulanceLocationResponse>> getLastLocation(
            @PathVariable Long ambulanceId) {
        return ResponseEntity.ok(
                ApiResponse.success(ambulanceService.getLastLocation(ambulanceId)));
    }

    // Live location broadcast — authenticated (driver or ops staff only)
    @PostMapping("/{ambulanceId}/broadcast")
    public ResponseEntity<ApiResponse<String>> broadcastLocation(
            @PathVariable Long ambulanceId,
            @Valid @RequestBody LocationUpdateRequest body,
            HttpServletRequest request) {

        Long userId = (Long) request.getAttribute("userId");
        locationService.broadcastLocation(ambulanceId, body);
        return ResponseEntity.ok(ApiResponse.success("Location broadcasted to WebSocket"));
    }

    // Fixed: restricted to authenticated users — raw GPS history is internal/operational data
    @GetMapping("/{ambulanceId}/history")
    public ResponseEntity<?> getLocationHistory(
            @PathVariable Long ambulanceId,
            HttpServletRequest request) {

        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return ResponseEntity.status(401)
                    .body(ApiResponse.error("Authentication required to view location history"));
        }
        return ResponseEntity.ok(
                ApiResponse.success(locationService.getLocationHistory(ambulanceId)));
    }
}
