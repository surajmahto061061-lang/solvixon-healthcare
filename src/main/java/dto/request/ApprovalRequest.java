package dto.request;


import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ApprovalRequest {

    // APPROVED / REJECTED / PENDING
    @NotBlank(message = "Status is required")
    private String status;

    // Admin ka reason (optional)
    private String reason;
}
