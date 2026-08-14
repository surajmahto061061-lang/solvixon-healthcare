package controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import dto.request.BankDetailsRequest;
import dto.response.ApiResponse;
import dto.response.BankDetailsResponse;
import service.BankDetailsService;

// Doctor bank KYC — onboards the doctor as a Razorpay Route linked account so
// appointment payments can be auto-split (platform fee stays, doctor's share transfers
// straight to their bank once Razorpay approves KYC).
@RestController
@RequestMapping("/api/doctors/bank-details")
@RequiredArgsConstructor
public class BankDetailsController {

    private final BankDetailsService bankDetailsService;

    @PostMapping
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<ApiResponse<BankDetailsResponse>> submit(
            HttpServletRequest request, @Valid @RequestBody BankDetailsRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bankDetailsService.submitBankDetails(userId, body)));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<ApiResponse<BankDetailsResponse>> me(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bankDetailsService.getMyBankDetails(userId)));
    }

    // KYC review happens on Razorpay's side and can take time — doctor can hit this to
    // re-check whether it's been approved yet instead of waiting for a webhook.
    @PostMapping("/refresh-status")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<ApiResponse<BankDetailsResponse>> refresh(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bankDetailsService.refreshKycStatus(userId)));
    }
}