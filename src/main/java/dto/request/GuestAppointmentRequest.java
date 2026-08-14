package dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

// QR scan karke bina login patient jo details bharega
@Data
public class GuestAppointmentRequest {

    @NotBlank(message = "Patient name is required")
    private String patientName;

    @NotBlank(message = "Patient phone is required")
    private String patientPhone;

    // Optional — email na ho to bhi chalega
    private String patientEmail;

    @NotNull(message = "Slot ID is required")
    private Long slotId;

    private String notes;

    // NOTE: online-only — guest completes Razorpay Checkout right after booking,
    // no cash-at-desk option.
}