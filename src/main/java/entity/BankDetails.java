package entity;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "bank_details")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BankDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @Column(nullable = false)
    private String accountHolderName;

    @Column(nullable = false)
    private String accountNumber;

    @Column(nullable = false)
    private String ifscCode;

    @Column(nullable = false)
    private String bankName;

    private String branchName;

    // UPI ID (optional)
    private String upiId;

    // ─── Razorpay Route — linked account for payment splitting ───
    // Set once we call POST /v2/accounts on Razorpay to onboard this doctor for Route.
    private String razorpayAccountId;

    // True once POST /v2/accounts/{id}/products (product_name=route) has been accepted
    // successfully at least once. Razorpay only accepts the full "configuration" object
    // on that FIRST call — resubmitting it afterwards (e.g. because the doctor updated
    // their bank details) is rejected with "configuration is/are not required and should
    // not be sent". We use this flag to avoid re-POSTing after the first success.
    @Builder.Default
    private Boolean routeProductRequested = false;

    // The Razorpay product id (e.g. acc_prd_HEgNpywUFctQ9e) returned by the product
    // REQUEST call — required to PATCH the settlement (bank account) details onto it.
    private String razorpayProductId;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private enums.KycStatus kycStatus = enums.KycStatus.NOT_STARTED;

    // Razorpay's own status string / rejection reason, kept for debugging & doctor-facing display
    @Column(columnDefinition = "TEXT")
    private String kycMessage;

    private LocalDateTime kycUpdatedAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}