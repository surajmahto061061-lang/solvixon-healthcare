package controller;


import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import service.SlotService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import dto.response.ApiResponse;
import dto.response.SlotResponse;
import dto.response.SlotSummaryResponse;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/slots")
@RequiredArgsConstructor
public class SlotController {

    private final SlotService slotService;

    @GetMapping("/{doctorId}/available")
    public ResponseEntity<ApiResponse<List<SlotResponse>>> getAllSlots(
            @PathVariable Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(slotService.getAllSlots(doctorId, date)));
    }

    @GetMapping("/{doctorId}/free")
    public ResponseEntity<ApiResponse<List<SlotResponse>>> getFreeSlots(
            @PathVariable Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(slotService.getFreeSlots(doctorId, date)));
    }

    @GetMapping("/{doctorId}/summary")
    public ResponseEntity<ApiResponse<List<SlotSummaryResponse>>> getSummary(
            @PathVariable Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            HttpServletRequest request) {
        return ResponseEntity.ok(ApiResponse.success(slotService.getSlotSummary(doctorId, date)));
    }
}
