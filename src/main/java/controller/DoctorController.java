package controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import service.DoctorService;

import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import dto.request.DoctorProfileRequest;
import dto.request.LocationUpdateRequest;
import dto.response.ApiResponse;
import dto.response.DoctorLocationResponse;
import dto.response.DoctorResponse;
import dto.response.DoctorSearchResponse;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/doctors")
@RequiredArgsConstructor
public class DoctorController {

    private final DoctorService doctorService;

    // ─── Public search / discovery ───────────────────────────────────────────

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Page<DoctorSearchResponse>>> search(
            @RequestParam(required = false) String specialization,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean available,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                doctorService.searchDoctors(specialization, q, available, sortBy, lat, lng, page, size)));
    }

    // App open hote hi patient ki location se nearest doctors (auto-filter, no login needed)
    @GetMapping("/nearby")
    public ResponseEntity<ApiResponse<Page<DoctorSearchResponse>>> nearby(
            @RequestParam Double lat,
            @RequestParam Double lng,
            @RequestParam(required = false) String specialization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                doctorService.searchDoctors(specialization, null, null, "distance", lat, lng, page, size)));
    }

    @GetMapping("/specializations")
    public ResponseEntity<ApiResponse<List<String>>> specializations() {
        return ResponseEntity.ok(ApiResponse.success(doctorService.getAllSpecializations()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DoctorResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(doctorService.getDoctorById(id)));
    }

    // Fixed: returns only lat/lng/available — not the full profile object
    @GetMapping("/{id}/location")
    public ResponseEntity<ApiResponse<DoctorLocationResponse>> getLocation(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(doctorService.getDoctorLocation(id)));
    }

    // Removed stub; slot info lives exclusively at /api/slots/{doctorId}/available
    // (kept as a forward pointer so old clients get a clear 308 redirect)
    @GetMapping("/{id}/slots")
    public ResponseEntity<Void> slotsRedirect(@PathVariable Long id) {
        return ResponseEntity.status(308)
                .header("Location", "/api/slots/" + id + "/available")
                .build();
    }

    // ─── Doctor profile management (authenticated) ───────────────────────────

    @PostMapping("/profile")
    public ResponseEntity<ApiResponse<DoctorResponse>> createProfile(
            HttpServletRequest request,
            @RequestBody DoctorProfileRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(doctorService.createProfile(userId, body)));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<DoctorResponse>> updateProfile(
            HttpServletRequest request,
            @RequestBody DoctorProfileRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(doctorService.updateProfile(userId, body)));
    }

    @GetMapping("/profile/me")
    public ResponseEntity<ApiResponse<DoctorResponse>> myProfile(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(doctorService.getMyProfile(userId)));
    }

    @PatchMapping("/profile/availability")
    public ResponseEntity<ApiResponse<String>> toggleAvailability(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        doctorService.toggleAvailability(userId);
        return ResponseEntity.ok(ApiResponse.success("Availability updated"));
    }

    @PostMapping("/unavailable")
    public ResponseEntity<ApiResponse<String>> addUnavailable(
            HttpServletRequest request,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Long userId = (Long) request.getAttribute("userId");
        doctorService.addUnavailableDate(userId, date);
        return ResponseEntity.ok(ApiResponse.success("Date marked unavailable"));
    }

    @PatchMapping("/location")
    public ResponseEntity<ApiResponse<String>> updateLocation(
            HttpServletRequest request,
            @RequestBody LocationUpdateRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        doctorService.updateLocation(userId, body);
        return ResponseEntity.ok(ApiResponse.success("Location updated"));
    }

    // NOTE: Clinic CRUD lives exclusively in /api/clinics — no duplicate endpoints here.
    // Use GET /api/clinics/doctor/{id} for public doctor-clinic listing,
    // and GET /api/clinics/my for the logged-in doctor's own clinics.
}