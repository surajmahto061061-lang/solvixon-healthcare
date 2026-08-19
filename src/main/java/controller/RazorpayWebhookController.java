package controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.json.JSONObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import enums.AppointmentStatus;
import repository.AppointmentRepository;
import service.BankDetailsService;
import service.RazorpayService;

// Razorpay Dashboard > Account & Settings > Webhooks me ye URL register karein:
//   https://<aapka-domain>/api/public/webhooks/razorpay
// Events: payment.captured, payment.failed, account.activated, account.under_review,
//         account.needs_clarification, account.rejected
@RestController
@RequestMapping("/api/public/webhooks")
@RequiredArgsConstructor
@Slf4j
public class RazorpayWebhookController {

    private final RazorpayService razorpayService;
    private final AppointmentRepository appointmentRepository;
    private final BankDetailsService bankDetailsService;

    @PostMapping("/razorpay")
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
            // BankDetailsService.applyKycStatusFromWebhook() status mapping + doctor
            // availability sync dono ek hi jagah (BankDetailsService) se karta hai —
            // yahan duplicate logic nahi rakhte, taaki availability-sync ye path bhi
            // guaranteed cover kare.
            JSONObject account = event.getJSONObject("payload").getJSONObject("account").getJSONObject("entity");
            String accountId = account.optString("id");
            String status = account.optString("status",
                    account.optString("activation_status", ""));

            bankDetailsService.applyKycStatusFromWebhook(accountId, status);
        }

        return ResponseEntity.ok("ok");
    }
}