package dto.response;

import lombok.Builder;
import lombok.Data;

// Frontend/app isi data se Razorpay Checkout (checkout.js) kholega
@Data
@Builder
public class RazorpayOrderResponse {
    private Long appointmentId;
    private String razorpayOrderId;
    private String razorpayKeyId;
    private long amountInPaise;
    private String currency;
    private String name;        // Clinic/Doctor name — checkout widget me dikhega
    private String description;
    private String prefillName;
    private String prefillContact;
    private String prefillEmail;
}
