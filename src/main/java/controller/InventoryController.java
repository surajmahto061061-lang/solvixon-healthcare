package controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import dto.request.InventoryItemRequest;
import dto.response.ApiResponse;
import dto.response.InventoryItemResponse;
import service.InventoryService;

import java.util.List;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<InventoryItemResponse>> addItem(
            HttpServletRequest httpRequest, @RequestBody InventoryItemRequest request) {
        Long userId = (Long) httpRequest.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(inventoryService.addItem(userId, request)));
    }

    @GetMapping("/clinic/{clinicId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<InventoryItemResponse>>> getClinicInventory(@PathVariable Long clinicId) {
        return ResponseEntity.ok(ApiResponse.success(inventoryService.getClinicInventory(clinicId)));
    }

    @GetMapping("/clinic/{clinicId}/low-stock")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<InventoryItemResponse>>> getLowStock(@PathVariable Long clinicId) {
        return ResponseEntity.ok(ApiResponse.success(inventoryService.getLowStockItems(clinicId)));
    }

    @PutMapping("/{itemId}/stock")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<InventoryItemResponse>> updateStock(
            HttpServletRequest httpRequest,
            @PathVariable Long itemId, @RequestParam Integer change) {
        Long userId = (Long) httpRequest.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(inventoryService.updateStock(itemId, userId, change)));
    }
}