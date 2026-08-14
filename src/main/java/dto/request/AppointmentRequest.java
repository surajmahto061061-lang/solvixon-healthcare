package dto.request;



import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AppointmentRequest {

    @NotNull(message = "Slot ID is required")
    private Long slotId;

    // Optional patient notes
    private String notes;

    // NOTE: this app is ONLINE-payment-only (Razorpay). Every appointment must be
    // paid via Razorpay Checkout before it's confirmed — there is no cash option.
}