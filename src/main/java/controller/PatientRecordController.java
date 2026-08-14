package controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import dto.request.PatientRecordRequest;
import dto.response.ApiResponse;
import dto.response.PatientRecordResponse;
import service.PatientRecordService;

import java.util.List;

@RestController
@RequestMapping("/api/patient-records")
@RequiredArgsConstructor
public class PatientRecordController {

    private final PatientRecordService patientRecordService;

    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<PatientRecordResponse>> addRecord(@RequestBody PatientRecordRequest request) {
        return ResponseEntity.ok(ApiResponse.success(patientRecordService.addRecord(request)));
    }

    @GetMapping("/patient/{patientId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<PatientRecordResponse>>> getHistory(@PathVariable Long patientId) {
        return ResponseEntity.ok(ApiResponse.success(patientRecordService.getPatientHistory(patientId)));
    }

    @GetMapping("/patient/{patientId}/type/{type}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<PatientRecordResponse>>> getHistoryByType(
            @PathVariable Long patientId, @PathVariable String type) {
        return ResponseEntity.ok(ApiResponse.success(patientRecordService.getPatientHistoryByType(patientId, type)));
    }

    @DeleteMapping("/{recordId}")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<String>> deleteRecord(@PathVariable Long recordId) {
        patientRecordService.deleteRecord(recordId);
        return ResponseEntity.ok(ApiResponse.success("Record deleted"));
    }
}
