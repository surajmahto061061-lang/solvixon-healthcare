package controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import dto.request.LabTestRequest;
import dto.request.LabTestResultRequest;
import dto.response.ApiResponse;
import dto.response.LabTestResponse;
import service.LabTestService;

import java.util.List;

@RestController
@RequestMapping("/api/lab-tests")
@RequiredArgsConstructor
public class LabTestController {

    private final LabTestService labTestService;

    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<LabTestResponse>> orderTest(@RequestBody LabTestRequest request) {
        return ResponseEntity.ok(ApiResponse.success(labTestService.orderTest(request)));
    }

    @GetMapping("/patient/{patientId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<LabTestResponse>>> getPatientTests(@PathVariable Long patientId) {
        return ResponseEntity.ok(ApiResponse.success(labTestService.getPatientTests(patientId)));
    }

    @GetMapping("/clinic/{clinicId}")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<LabTestResponse>>> getClinicTests(@PathVariable Long clinicId) {
        return ResponseEntity.ok(ApiResponse.success(labTestService.getClinicTests(clinicId)));
    }

    @PutMapping("/{testId}/status")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<LabTestResponse>> updateStatus(
            @PathVariable Long testId, @RequestParam String status) {
        return ResponseEntity.ok(ApiResponse.success(labTestService.updateStatus(testId, status)));
    }

    @PutMapping("/{testId}/result")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<LabTestResponse>> addResult(
            @PathVariable Long testId, @RequestBody LabTestResultRequest request) {
        return ResponseEntity.ok(ApiResponse.success(labTestService.addResult(testId, request)));
    }
}
