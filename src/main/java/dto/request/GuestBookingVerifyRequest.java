package dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

// Payment safal hone ke baad frontend Razorpay ke 3 values ke saath-saath
// booking details bhi wapas bhejta hai — kyunki payment se PEHLE koi
// Appointment row DB mein exist hi nahi karti (booking sirf payment verify
// hone ke baad banti hai, isliye koi appointmentId reference karne ko nahi hai).
@Data
public class GuestBookingVerifyRequest {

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

    @NotNull(message = "Slot ID is required")
    private Long slotId;

    private String notes;
}