package dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

// Step 2 of the "pay-first" guest flow — sent after Razorpay checkout succeeds.
// The Appointment is only created HERE, atomically with signature verification,
// slot booking, and token number assignment.
@Data
public class GuestVerifyRequest {
    @NotBlank(message = "razorpayOrderId is required")
    private String razorpayOrderId;

    @NotBlank(message = "razorpayPaymentId is required")
    private String razorpayPaymentId;

    @NotBlank(message = "razorpaySignature is required")
    private String razorpaySignature;

    @NotBlank(message = "Patient name is required")
    private String patientName;

    @NotBlank(message = "Patient phone is required")
    private String patientPhone;

    private String patientEmail;

    @NotNull(message = "Slot is required")
    private Long slotId;

    private String notes;
}