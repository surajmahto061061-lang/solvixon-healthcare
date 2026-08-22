package controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.json.JSONObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import entity.Appointment;
import enums.AppointmentStatus;
import repository.AppointmentRepository;
import service.RazorpayService;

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

            // FIX: Pehle yahan status seedha bank par set/save ho raha tha, aur
            // Doctor.available kabhi sync nahi hota tha is path se — matlab webhook
            // se aayi KYC activation par doctor bookable hi nahi banta tha. Ab
            // BankDetailsService ka centralized method use ho raha hai (wahi jo
            // manual submit/refresh path use karta hai), taaki availability sync
            // yahan bhi ho.
            bankDetailsService.applyWebhookAccountStatus(accountId, status);

        }

        return ResponseEntity.ok("ok");
    }
}