package dto.request;

import lombok.Data;

import java.time.LocalDate;

@Data
public class InventoryItemRequest {
    private Long clinicId;
    private String itemName;
    private String category;
    private Integer quantity;
    private String unit;
    private Integer reorderLevel;
    private Double pricePerUnit;
    private String supplier;
    private LocalDate expiryDate;
}
