package enums;

// Doctor's Razorpay Route linked-account (bank KYC) status
public enum KycStatus {
    NOT_STARTED,        // doctor hasn't submitted bank details yet
    PENDING,             // linked account created on Razorpay, KYC under review
    NEEDS_CLARIFICATION, // Razorpay wants more info/documents
    ACTIVATED,            // KYC approved — payment splits (transfers) can now go to this doctor
    REJECTED
}