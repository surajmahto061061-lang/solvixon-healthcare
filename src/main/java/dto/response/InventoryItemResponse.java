package dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class InventoryItemResponse {
    private Long id;
    private Long clinicId;
    private String itemName;
    private String category;
    private Integer quantity;
    private String unit;
    private Integer reorderLevel;
    private Double pricePerUnit;
    private String supplier;
    private LocalDate expiryDate;
    private Boolean lowStock;
}
