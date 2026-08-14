package controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import dto.request.BedAssignRequest;
import dto.request.BedRequest;
import dto.request.ExpectedDischargeRequest;
import dto.response.ApiResponse;
import dto.response.BedResponse;
import dto.response.BedStatsResponse;
import service.BedService;

import java.util.List;

@RestController
@RequestMapping("/api/beds")
@RequiredArgsConstructor
public class BedController {

    private final BedService bedService;

    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<BedResponse>> addBed(
            HttpServletRequest request, @Valid @RequestBody BedRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bedService.addBed(userId, body)));
    }

    @GetMapping("/clinic/{clinicId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<BedResponse>>> getClinicBeds(@PathVariable Long clinicId) {
        return ResponseEntity.ok(ApiResponse.success(bedService.getClinicBeds(clinicId)));
    }

    // Dashboard summary — total/occupied/available/reserved/maintenance/leavingSoon + fill %.
    @GetMapping("/clinic/{clinicId}/stats")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BedStatsResponse>> getBedStats(@PathVariable Long clinicId) {
        return ResponseEntity.ok(ApiResponse.success(bedService.getBedStats(clinicId)));
    }

    @PutMapping("/{bedId}/admit")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<BedResponse>> admitPatient(
            HttpServletRequest request, @PathVariable Long bedId, @RequestBody BedAssignRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bedService.admitPatient(userId, bedId, body)));
    }

    // Set/update the expected discharge date after admission (e.g. decided a day later).
    @PutMapping("/{bedId}/expected-discharge")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<BedResponse>> updateExpectedDischarge(
            HttpServletRequest request, @PathVariable Long bedId, @RequestBody ExpectedDischargeRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bedService.updateExpectedDischarge(userId, bedId, body)));
    }

    @PutMapping("/{bedId}/discharge")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<BedResponse>> dischargePatient(
            HttpServletRequest request, @PathVariable Long bedId) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bedService.dischargePatient(userId, bedId)));
    }
}