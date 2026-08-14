package dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BedRequest {
    @NotNull(message = "clinicId is required")
    private Long clinicId;

    @NotBlank(message = "Bed number is required")
    private String bedNumber;

    private String ward;
    private Double chargePerDay;
}