package service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dto.request.BankDetailsRequest;
import dto.response.BankDetailsResponse;
import entity.BankDetails;
import entity.Doctor;
import enums.KycStatus;
import exception.ResourceNotFoundException;
import repository.BankDetailsRepository;
import repository.DoctorRepository;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class BankDetailsService {

    private final BankDetailsRepository bankDetailsRepository;
    private final DoctorRepository doctorRepository;
    private final RazorpayService razorpayService;

    // ─────────────────────────────────────────────────────────────────────────
    // Razorpay Route — Bank-only KYC flow (NO PAN / NO Stakeholder)
    //
    // Flow (3 steps only):
    //   Step 1 → Create linked account (email, phone, name)
    //   Step 2 → Request "route" product (tnc_accepted only)
    //   Step 3 → PATCH bank/settlement details → penny-drop → ACTIVATED
    // ─────────────────────────────────────────────────────────────────────────
    @Transactional
    public BankDetailsResponse submitBankDetails(Long userId, BankDetailsRequest request) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));

        BankDetails bank = bankDetailsRepository.findByDoctorId(doctor.getId())
                .orElseGet(() -> BankDetails.builder().doctor(doctor).build());

        bank.setAccountHolderName(request.getAccountHolderName());
        bank.setAccountNumber(request.getAccountNumber());
        bank.setIfscCode(request.getIfscCode());
        bank.setBankName(request.getBankName());
        bank.setBranchName(request.getBranchName());
        bank.setUpiId(request.getUpiId());
        bank.setKycStatus(KycStatus.PENDING);
        bank.setKycUpdatedAt(LocalDateTime.now());

        log.info("[Bank KYC] submitBankDetails START — doctorId={}, existingAccountId={}, routeProductRequested={}",
                doctor.getId(), bank.getRazorpayAccountId(), bank.getRouteProductRequested());

        try {

            // ── Step 1: Linked account create (ya reuse) ─────────────────────
            if (bank.getRazorpayAccountId() == null) {
                JSONObject account = razorpayService.createLinkedAccount(
                        buildRazorpayRouteEmail(doctor),
                        doctor.getUser().getPhone(),
                        request.getAccountHolderName(),
                        doctor.getUser().getName()
                );
                bank.setRazorpayAccountId(account.getString("id"));
                bank.setRouteProductRequested(false);
                bank.setRazorpayProductId(null);
            } else {
                log.info("[Bank KYC] Step 1 SKIPPED — account already exists: {}", bank.getRazorpayAccountId());
            }

            // ── Step 2: Route product request ────────────────────────────────
            if (!Boolean.TRUE.equals(bank.getRouteProductRequested())) {
                JSONObject product = razorpayService.requestRouteProduct(bank.getRazorpayAccountId());
                bank.setRazorpayProductId(product.getString("id"));
                bank.setRouteProductRequested(true);
                applyStatus(bank, product);
            } else if (bank.getRazorpayProductId() == null) {
                log.warn("[Bank KYC] routeProductRequested=true but productId is null — recovering");
                bank.setRazorpayProductId(recoverProductId(bank.getRazorpayAccountId()));
            } else {
                log.info("[Bank KYC] Step 2 SKIPPED — product already exists: {}", bank.getRazorpayProductId());
            }

            if (bank.getRazorpayProductId() == null) {
                throw new exception.BadRequestException(
                        "Razorpay product ID nahi mili — bank details dobara submit karein.");
            }

            // ── Step 3: Bank/settlement details PATCH ────────────────────────
            JSONObject updated = razorpayService.updateRouteProductConfiguration(
                    bank.getRazorpayAccountId(),
                    bank.getRazorpayProductId(),
                    request.getAccountNumber(),
                    request.getIfscCode(),
                    request.getAccountHolderName()
            );
            applyStatus(bank, updated);

            log.info("[Bank KYC] submitBankDetails SUCCESS — doctorId={}, finalStatus={}",
                    doctor.getId(), bank.getKycStatus());

        } catch (exception.BadRequestException e) {
            String msg = e.getMessage() != null ? e.getMessage() : "";
            log.error("[Bank KYC] submitBankDetails FAILED (BadRequestException) — doctorId={}, msg={}",
                    doctor.getId(), msg);

            if (msg.toLowerCase().contains("email already exists")) {
                bank.setRazorpayAccountId(null);
                bank.setRazorpayProductId(null);
                bank.setRouteProductRequested(false);
                bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
                bank.setKycMessage("Email conflict hua Razorpay mein ("
                        + buildRazorpayRouteEmail(doctor)
                        + "). Bank details dobara submit karein — naya account banega.");

            } else if (msg.toLowerCase().contains("does not exist")) {
                bank.setRazorpayAccountId(null);
                bank.setRazorpayProductId(null);
                bank.setRouteProductRequested(false);
                bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
                bank.setKycMessage("Pichli linked account ID invalid thi, clear kar di gayi. "
                        + "Bank details phir se submit karein.");

            } else if (msg.toLowerCase().contains("product id nahi mili")) {
                bank.setRouteProductRequested(false);
                bank.setRazorpayProductId(null);
                bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
                bank.setKycMessage("Razorpay product setup incomplete — bank details dobara submit karein.");

            } else {
                bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
                bank.setKycMessage("Razorpay KYC failed: " + msg);
            }
            syncDoctorAvailability(doctor, bank.getKycStatus());

        } catch (Exception e) {
            log.error("[Bank KYC] submitBankDetails FAILED (unexpected exception) — doctorId={}",
                    doctor.getId(), e);
            bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
            bank.setKycMessage("Razorpay KYC failed: " + e.getMessage());
            syncDoctorAvailability(doctor, bank.getKycStatus());
        }

        return toResponse(bankDetailsRepository.save(bank));
    }

    public BankDetailsResponse getMyBankDetails(Long userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        BankDetails bank = bankDetailsRepository.findByDoctorId(doctor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Bank details not submitted yet"));
        return toResponse(bank);
    }

    @Transactional
    public BankDetailsResponse refreshKycStatus(Long userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        BankDetails bank = bankDetailsRepository.findByDoctorId(doctor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Bank details not submitted yet"));

        if (bank.getRazorpayAccountId() != null) {
            try {
                if (bank.getRazorpayProductId() == null
                        && Boolean.TRUE.equals(bank.getRouteProductRequested())) {
                    try {
                        bank.setRazorpayProductId(recoverProductId(bank.getRazorpayAccountId()));
                        bankDetailsRepository.save(bank);
                    } catch (Exception ignored) {}
                }

                if (bank.getRazorpayProductId() != null) {
                    JSONObject product = razorpayService.fetchProductConfiguration(
                            bank.getRazorpayAccountId(), bank.getRazorpayProductId());
                    applyStatus(bank, product);
                } else {
                    JSONObject account = razorpayService.fetchAccountStatus(bank.getRazorpayAccountId());
                    applyStatus(bank, account);
                }

            } catch (exception.BadRequestException e) {
                String msg = e.getMessage() != null ? e.getMessage().toLowerCase() : "";
                log.error("[Bank KYC] refreshKycStatus FAILED — doctorId={}, msg={}", doctor.getId(), msg);
                if (msg.contains("does not exist")) {
                    bank.setRazorpayAccountId(null);
                    bank.setRazorpayProductId(null);
                    bank.setRouteProductRequested(false);
                    bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
                    bank.setKycMessage("Linked account ID invalid — clear kar di gayi. "
                            + "'Update Bank Details' dobara submit karein.");
                } else {
                    bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
                    bank.setKycMessage("Status refresh fail: " + e.getMessage());
                }
                syncDoctorAvailability(doctor, bank.getKycStatus());
            }
            bankDetailsRepository.save(bank);
        }
        return toResponse(bank);
    }

    private String recoverProductId(String accountId) {
        JSONObject resp = razorpayService.fetchAccountProducts(accountId);
        if (resp.has("items")) {
            JSONArray items = resp.getJSONArray("items");
            if (items.length() > 0) {
                return items.getJSONObject(0).getString("id");
            }
        }
        throw new exception.BadRequestException(
                "Razorpay product ID nahi mili — bank details dobara submit karein.");
    }

    private String buildRazorpayRouteEmail(Doctor doctor) {
        String email = doctor.getUser().getEmail();
        int at = email.indexOf('@');
        if (at <= 0) return email;
        String local = email.substring(0, at);
        String domain = email.substring(at);
        if (local.contains("+doc" + doctor.getId())) return email;
        return local + "+doc" + doctor.getId() + domain;
    }

    private void applyStatus(BankDetails bank, JSONObject razorpayResponse) {
        String status = razorpayResponse.optString("status",
                razorpayResponse.optString("activation_status", ""));
        bank.setKycStatus(mapStatus(status));
        bank.setKycMessage(status);
        bank.setKycUpdatedAt(LocalDateTime.now());
        syncDoctorAvailability(bank.getDoctor(), bank.getKycStatus());
    }

    // ─── Doctor availability KYC ke saath sync ───
    // Sirf KYC ACTIVATED hone par hi doctor "available" ho sakta hai — koi
    // bhi doctor bina bank-KYC complete kiye patient search/booking me nahi
    // dikhna/bookable nahi hona chahiye. Isi wajah se ye method har us jagah
    // se call hota hai jahan bhi kycStatus badalta hai (chahe success ho ya
    // failure/rollback — taaki koi bhi path stale/galat state na chhode):
    //   - submitBankDetails() ke Step 2/3 success (applyStatus se)
    //   - submitBankDetails() ke dono catch blocks (BadRequestException + generic)
    //   - refreshKycStatus() success (applyStatus se) aur uska catch block
    //   - Razorpay webhook (account.* events) — applyKycStatusFromWebhook() se
    public void syncDoctorAvailability(Doctor doctor, KycStatus status) {
        if (doctor == null) return;
        boolean shouldBeAvailable = (status == KycStatus.ACTIVATED);
        if (!Boolean.valueOf(shouldBeAvailable).equals(doctor.getAvailable())) {
            doctor.setAvailable(shouldBeAvailable);
            doctorRepository.save(doctor);
            log.info("[Bank KYC] Doctor {} availability -> {} (KYC status: {})",
                    doctor.getId(), shouldBeAvailable, status);
        }
    }

    // Razorpay webhook (account.activated / account.rejected / etc.) se call
    // hota hai — RazorpayWebhookController me ye same status-mapping logic
    // duplicate nahi hoti, aur availability-sync yahan se bhi guaranteed hota hai.
    @Transactional
    public void applyKycStatusFromWebhook(String razorpayAccountId, String rawStatus) {
        bankDetailsRepository.findByRazorpayAccountId(razorpayAccountId).ifPresent(bank -> {
            KycStatus mapped = mapStatus(rawStatus);
            bank.setKycStatus(mapped);
            bank.setKycMessage(rawStatus);
            bank.setKycUpdatedAt(LocalDateTime.now());
            bankDetailsRepository.save(bank);
            syncDoctorAvailability(bank.getDoctor(), mapped);
            log.info("[Bank KYC][Webhook] account {} -> status={}, mapped={}",
                    razorpayAccountId, rawStatus, mapped);
        });
    }

    private KycStatus mapStatus(String s) {
        if (s == null) return KycStatus.PENDING;
        return switch (s.toLowerCase()) {
            case "activated"            -> KycStatus.ACTIVATED;
            case "rejected"             -> KycStatus.REJECTED;
            case "needs_clarification"  -> KycStatus.NEEDS_CLARIFICATION;
            default                     -> KycStatus.PENDING;
        };
    }

    private BankDetailsResponse toResponse(BankDetails bank) {
        String acct = bank.getAccountNumber();
        String masked = acct != null && acct.length() > 4
                ? "••••" + acct.substring(acct.length() - 4) : "••••";
        return BankDetailsResponse.builder()
                .id(bank.getId())
                .accountHolderName(bank.getAccountHolderName())
                .maskedAccountNumber(masked)
                .ifscCode(bank.getIfscCode())
                .bankName(bank.getBankName())
                .upiId(bank.getUpiId())
                .kycStatus(bank.getKycStatus() != null
                        ? bank.getKycStatus().name() : KycStatus.NOT_STARTED.name())
                .kycMessage(bank.getKycMessage())
                .kycUpdatedAt(bank.getKycUpdatedAt())
                .build();
    }
}