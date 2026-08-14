package dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// Matches BankDetailsService's simplified Bank-only KYC flow (no PAN, no address —
// those aren't sent to Razorpay at all in this flow; account activates purely off
// bank-account verification / penny-drop via the settlement PATCH call).
@Data
public class BankDetailsRequest {

    @NotBlank(message = "Account holder name is required")
    private String accountHolderName;

    @NotBlank(message = "Account number is required")
    private String accountNumber;

    @NotBlank(message = "IFSC code is required")
    private String ifscCode;

    @NotBlank(message = "Bank name is required")
    private String bankName;

    private String branchName;

    // Optional UPI
    private String upiId;
}