package dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

// Step 1 of the "pay-first" guest flow — create a Razorpay order directly from the
// booking form, WITHOUT creating an Appointment row yet (avoids orphaned
// PENDING_PAYMENT rows if the patient abandons checkout).
@Data
public class GuestOrderRequest {
    @NotBlank(message = "Patient name is required")
    private String patientName;

    @NotBlank(message = "Patient phone is required")
    private String patientPhone;

    private Integer patientAge;
    private String patientEmail;

    @NotNull(message = "Doctor is required")
    private Long doctorId;

    @NotNull(message = "Slot is required")
    private Long slotId;

    private String notes;
}