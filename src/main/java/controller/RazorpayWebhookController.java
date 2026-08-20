package controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.json.JSONObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import entity.Appointment;
import entity.BankDetails;
import enums.AppointmentStatus;
import enums.KycStatus;
import repository.AppointmentRepository;
import repository.BankDetailsRepository;
import service.RazorpayService;

import java.time.LocalDateTime;

// Razorpay Dashboard > Account & Settings > Webhooks me ye URL register karein:
//   https://<aapka-domain>/api/public/webhooks/razorpay
// Events: payment.captured, payment.failed, account.activated, account.under_review,
//         account.needs_clarification, account.rejected
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Slf4j
public class RazorpayWebhookController {

	    private final RazorpayService razorpayService;
	    private final AppointmentRepository appointmentRepository;
	    private final BankDetailsRepository bankDetailsRepository;
	    private final service.BankDetailsService bankDetailsService;

    @PostMapping("/webhook")
    public ResponseEntity<String> handleWebhook(
            @RequestBody String payload,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) {

        if (signature == null || !razorpayService.verifyWebhookSignature(payload, signature)) {
            log.warn("Razorpay webhook signature invalid — ignore kar rahe hai");
            return ResponseEntity.status(400).body("invalid signature");
        }

        JSONObject event = new JSONObject(payload);
        String eventType = event.optString("event");
        log.info("[Razorpay Webhook] event received: {}", eventType);

        if ("payment.captured".equals(eventType)) {
            JSONObject payment = event.getJSONObject("payload").getJSONObject("payment").getJSONObject("entity");
            String orderId = payment.optString("order_id");
            String paymentId = payment.optString("id");

            appointmentRepository.findByRazorpayOrderId(orderId)
                    .ifPresent(a -> {
                        if (a.getStatus() == AppointmentStatus.PENDING_PAYMENT) {
                            a.setStatus(AppointmentStatus.CONFIRMED);
                            a.setPaymentId(paymentId);
                            appointmentRepository.save(a);
                            log.info("Webhook se appointment {} confirm ho gayi (payment {})", a.getId(), paymentId);
                        }
                    });

        } else if (eventType.startsWith("account.")) {
            // account.activated / account.under_review / account.needs_clarification / account.rejected
            JSONObject account = event.getJSONObject("payload").getJSONObject("account").getJSONObject("entity");
            String accountId = account.optString("id");
            String status = account.optString("status",
                    account.optString("activation_status", ""));
            bankDetailsRepository.findByRazorpayAccountId(accountId).ifPresent(bank -> {
                KycStatus mapped = switch (status.toLowerCase()) {
                    case "activated" -> KycStatus.ACTIVATED;
                    case "rejected" -> KycStatus.REJECTED;
                    case "needs_clarification" -> KycStatus.NEEDS_CLARIFICATION;
                    default -> KycStatus.PENDING;
                };
                bank.setKycStatus(mapped);
                bank.setKycMessage(status);
                bank.setKycUpdatedAt(LocalDateTime.now());
                bankDetailsRepository.save(bank);
                log.info("[Razorpay Webhook] account {} -> status={}, mapped={}", accountId, status, mapped);
            });
        
        }

        return ResponseEntity.ok("ok");
    }
}