package dto.request;

import lombok.Data;

@Data
public class InvoiceRequest {
    private Long patientId;
    private Long appointmentId;
    private Long clinicId;
    private Double totalAmount;
    private Double doctorShare;
    private Double clinicShare;
    private Double platformFee;
}
