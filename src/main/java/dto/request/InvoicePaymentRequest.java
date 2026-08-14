package dto.request;

import lombok.Data;

@Data
public class InvoicePaymentRequest {
    private Double amount;
    private String paymentMethod;
}
