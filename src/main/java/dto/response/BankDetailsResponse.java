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
public class BankDetailsResponse {
    private Long id;
    private String accountHolderName;
    // Masked for display — never send the full account number back to the client
    private String maskedAccountNumber;
    private String ifscCode;
    private String bankName;
    private String upiId;
    private String kycStatus;      // NOT_STARTED / PENDING / NEEDS_CLARIFICATION / ACTIVATED / REJECTED
    private String kycMessage;
    private LocalDateTime kycUpdatedAt;

    // Doctor's current availability, synced with kycStatus (ACTIVATED = available).
    // Sent here so the frontend can update the dashboard's Available/Unavailable
    // toggle straight from this response, without a separate profile refetch —
    // that extra fetch was why the toggle used to only update after a manual reload.
    private Boolean doctorAvailable;
}