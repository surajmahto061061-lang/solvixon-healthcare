package controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import dto.response.ApiResponse;
import dto.response.ClinicDashboardResponse;
import service.DashboardService;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    // Docrize style clinic dashboard: today's appointments, live queue, new patients, today's revenue
    @GetMapping("/clinic/{clinicId}")
    public ResponseEntity<ApiResponse<ClinicDashboardResponse>> getClinicDashboard(@PathVariable Long clinicId) {
        return ResponseEntity.ok(ApiResponse.success(dashboardService.getClinicDashboard(clinicId)));
    }
}
