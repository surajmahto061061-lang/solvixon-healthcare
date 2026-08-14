package controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import dto.request.PrescriptionRequest;
import dto.response.ApiResponse;
import dto.response.PrescriptionResponse;
import service.PrescriptionService;

import java.util.List;

@RestController
@RequestMapping("/api/prescriptions")
@RequiredArgsConstructor
public class PrescriptionController {

    private final PrescriptionService prescriptionService;

    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<PrescriptionResponse>> create(@RequestBody PrescriptionRequest request) {
        return ResponseEntity.ok(ApiResponse.success(prescriptionService.createPrescription(request)));
    }

    @GetMapping("/patient/{patientId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<PrescriptionResponse>>> getPatientPrescriptions(@PathVariable Long patientId) {
        return ResponseEntity.ok(ApiResponse.success(prescriptionService.getPatientPrescriptions(patientId)));
    }

    @GetMapping("/doctor/{doctorId}")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<PrescriptionResponse>>> getDoctorPrescriptions(@PathVariable Long doctorId) {
        return ResponseEntity.ok(ApiResponse.success(prescriptionService.getDoctorPrescriptions(doctorId)));
    }

    @PutMapping("/{prescriptionId}/follow-up-done")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<PrescriptionResponse>> markFollowUpDone(@PathVariable Long prescriptionId) {
        return ResponseEntity.ok(ApiResponse.success(prescriptionService.markFollowUpDone(prescriptionId)));
    }
}
