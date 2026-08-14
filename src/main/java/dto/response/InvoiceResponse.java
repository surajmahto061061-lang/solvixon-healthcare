package dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class InvoiceResponse {
    private Long id;
    private Long patientId;
    private String patientName;
    private Long appointmentId;
    private Long clinicId;
    private Double totalAmount;
    private Double doctorShare;
    private Double clinicShare;
    private Double platformFee;
    private Double paidAmount;
    private Double dueAmount;
    private String paymentMethod;
    private String status;
    private LocalDateTime createdAt;
}
