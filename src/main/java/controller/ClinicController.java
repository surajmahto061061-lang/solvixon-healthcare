package controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import service.ClinicService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import dto.request.ClinicRequest;
import dto.response.ApiResponse;
import dto.response.ClinicResponse;

import java.util.List;

@RestController
@RequestMapping("/api/clinics")
@RequiredArgsConstructor
public class ClinicController {

    private final ClinicService clinicService;

    // ─── Ek clinic ki poori detail dekho ───
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ClinicResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(clinicService.getClinicById(id)));
    }

    // ─── Kisi doctor ke saare clinics dekho (public) ───
    @GetMapping("/doctor/{doctorId}")
    public ResponseEntity<ApiResponse<List<ClinicResponse>>> getDoctorClinics(@PathVariable Long doctorId) {
        return ResponseEntity.ok(ApiResponse.success(clinicService.getDoctorClinics(doctorId)));
    }

    // ─── Logged-in doctor apni clinics dekhe ───
    @GetMapping("/my")
    public ResponseEntity<ApiResponse<List<ClinicResponse>>> getMyClinics(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(clinicService.getMyClinics(userId)));
    }

    // ─── Naya clinic add karo ───
    @PostMapping
    public ResponseEntity<ApiResponse<ClinicResponse>> addClinic(
            HttpServletRequest request,
            @RequestBody ClinicRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(clinicService.addClinic(userId, body)));
    }

    // ─── Poori clinic detail update karo ───
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ClinicResponse>> updateClinic(
            HttpServletRequest request,
            @PathVariable Long id,
            @RequestBody ClinicRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(clinicService.updateClinic(id, userId, body)));
    }

    // ─── Sirf location update karo ───
    @PatchMapping("/{id}/location")
    public ResponseEntity<ApiResponse<ClinicResponse>> updateLocation(
            HttpServletRequest request,
            @PathVariable Long id,
            @RequestBody ClinicRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(clinicService.updateClinicLocation(id, userId, body)));
    }

    // ─── Clinic deactivate/delete karo ───
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<String>> deleteClinic(HttpServletRequest request, @PathVariable Long id) {
        Long userId = (Long) request.getAttribute("userId");
        clinicService.deleteClinic(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Clinic deleted"));
    }
}
