package service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import dto.request.InventoryItemRequest;
import dto.response.InventoryItemResponse;
import entity.Clinic;
import entity.Doctor;
import entity.InventoryItem;
import entity.User;
import enums.Role;
import exception.ResourceNotFoundException;
import exception.UnauthorizedException;
import repository.ClinicRepository;
import repository.DoctorRepository;
import repository.InventoryItemRepository;
import repository.UserRepository;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryItemRepository inventoryItemRepository;
    private final ClinicRepository clinicRepository;
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;

    // FIX: ownership check missing thi — koi bhi DOCTOR kisi bhi clinic ka
    // inventory add/update kar sakta tha, clinicId/itemId guess karke.
    private void verifyClinicOwnership(Clinic clinic, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.getRole() == Role.ADMIN) return;

        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new UnauthorizedException("Sirf clinic ka owner doctor ya admin ye kar sakta hai"));

        if (!clinic.getDoctor().getId().equals(doctor.getId())) {
            throw new UnauthorizedException("Ye clinic tumhari nahi hai");
        }
    }

    public InventoryItemResponse addItem(Long userId, InventoryItemRequest request) {
        Clinic clinic = clinicRepository.findById(request.getClinicId())
                .orElseThrow(() -> new ResourceNotFoundException("Clinic not found"));

        verifyClinicOwnership(clinic, userId);

        InventoryItem item = InventoryItem.builder()
                .clinic(clinic)
                .itemName(request.getItemName())
                .category(request.getCategory())
                .quantity(request.getQuantity() != null ? request.getQuantity() : 0)
                .unit(request.getUnit())
                .reorderLevel(request.getReorderLevel() != null ? request.getReorderLevel() : 10)
                .pricePerUnit(request.getPricePerUnit())
                .supplier(request.getSupplier())
                .expiryDate(request.getExpiryDate())
                .build();

        return toResponse(inventoryItemRepository.save(item));
    }

    public List<InventoryItemResponse> getClinicInventory(Long clinicId) {
        return inventoryItemRepository.findByClinicId(clinicId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public List<InventoryItemResponse> getLowStockItems(Long clinicId) {
        List<InventoryItem> all = inventoryItemRepository.findByClinicId(clinicId);
        return all.stream()
                .filter(i -> i.getQuantity() <= i.getReorderLevel())
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public InventoryItemResponse updateStock(Long itemId, Long userId, Integer quantityChange) {
        InventoryItem item = inventoryItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found"));

        verifyClinicOwnership(item.getClinic(), userId);

        item.setQuantity(Math.max(0, item.getQuantity() + quantityChange));
        return toResponse(inventoryItemRepository.save(item));
    }

    private InventoryItemResponse toResponse(InventoryItem item) {
        return InventoryItemResponse.builder()
                .id(item.getId())
                .clinicId(item.getClinic().getId())
                .itemName(item.getItemName())
                .category(item.getCategory())
                .quantity(item.getQuantity())
                .unit(item.getUnit())
                .reorderLevel(item.getReorderLevel())
                .pricePerUnit(item.getPricePerUnit())
                .supplier(item.getSupplier())
                .expiryDate(item.getExpiryDate())
                .lowStock(item.getQuantity() <= item.getReorderLevel())
                .build();
    }
}