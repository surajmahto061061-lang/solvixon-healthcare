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
import exception.BadRequestException;
import exception.ResourceNotFoundException;
import repository.BankDetailsRepository;
import repository.DoctorRepository;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class BankDetailsService {

    private final BankDetailsRepository bankDetailsRepository;
    private final DoctorRepository doctorRepository;
    private final RazorpayService razorpayService;
    // Separate bean/transaction — see BankDetailsRecoveryPersister for why this is
    // needed instead of just calling bankDetailsRepository.save() directly on the
    // failure path here.
    private final BankDetailsRecoveryPersister recoveryPersister;

    private static final Pattern ACCOUNT_CONFLICT_PATTERN =
            Pattern.compile("account\\s*-\\s*([A-Za-z0-9_]+)");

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

            if (!Boolean.TRUE.equals(bank.getRouteProductRequested())) {
                JSONObject product = razorpayService.requestRouteProduct(bank.getRazorpayAccountId());
                bank.setRazorpayProductId(product.getString("id"));
                bank.setRouteProductRequested(true);
                applyStatus(bank, product);
            } else if (bank.getRazorpayProductId() == null) {
                bank.setRazorpayProductId(recoverProductId(bank.getRazorpayAccountId()));
            } else {
                log.info("[Bank KYC] Step 2 SKIPPED — product already exists: {}", bank.getRazorpayProductId());
            }

            if (bank.getRazorpayProductId() == null) {
                throw new BadRequestException("Razorpay product ID nahi mili — bank details dobara submit karein.");
            }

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

            bankDetailsRepository.save(bank);
            return toResponse(bank);

        } catch (BadRequestException e) {
            String msg = e.getMessage() != null ? e.getMessage() : "";
            log.error("[Bank KYC] submitBankDetails FAILED — doctorId={}, msg={}", doctor.getId(), msg);
            String userMessage = handleFailureAndBuildMessage(doctor, bank, msg);
            syncDoctorAvailability(doctor, bank.getKycStatus());
            // REQUIRES_NEW: commits immediately, in its own transaction, so this
            // survives the BadRequestException we're about to throw below (which would
            // otherwise roll back this whole @Transactional method — including any
            // save() called from inside it).
            recoveryPersister.persist(bank);
            throw new BadRequestException(userMessage);

        } catch (Exception e) {
            log.error("[Bank KYC] submitBankDetails FAILED (unexpected) — doctorId={}", doctor.getId(), e);
            bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
            bank.setKycMessage("Razorpay KYC failed: " + e.getMessage());
            syncDoctorAvailability(doctor, bank.getKycStatus());
            recoveryPersister.persist(bank);
            throw new BadRequestException("Bank KYC submit fail ho gaya: " + e.getMessage());
        }
    }

    /** Updates bank's local state for a failed step and returns the message to show the user. */
    private String handleFailureAndBuildMessage(Doctor doctor, BankDetails bank, String msg) {
        String lower = msg.toLowerCase();

        // Razorpay returns this shape for BOTH email and phone conflicts
        // ("Merchant email already exists..." / "Merchant phone already exists...")
        // — the message always ends with "for account - {id}", so we recover the
        // same way regardless of which field conflicted.
        if (lower.contains("already exists")) {
            String recoveredAccountId = extractAccountIdFromConflictMessage(msg);
            if (recoveredAccountId != null) {
                bank.setRazorpayAccountId(recoveredAccountId);
                bank.setRazorpayProductId(null);
                bank.setRouteProductRequested(false);
                bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
                bank.setKycMessage("Purana account link kar diya gaya hai — submit dobara try karein.");
                return "Aapka Razorpay account pehle se maujood tha, use link kar diya gaya hai. "
                        + "'Bank details update karo' ek baar aur dabayein.";
            }
            bank.setRazorpayAccountId(null);
            bank.setRazorpayProductId(null);
            bank.setRouteProductRequested(false);
            bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
            bank.setKycMessage("Razorpay conflict — support contact karein.");
            return "Razorpay account conflict — support ko contact karein.";
        }

        if (lower.contains("does not exist")) {
            bank.setRazorpayAccountId(null);
            bank.setRazorpayProductId(null);
            bank.setRouteProductRequested(false);
            bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
            bank.setKycMessage("Purani Razorpay linked account ab valid nahi hai — clear kar di gayi.");
            return "Purani Razorpay account ab valid nahi hai. Reset kar di gayi hai — "
                    + "'Bank details update karo' ek baar aur dabayein taaki naya account bane.";
        }

        if (lower.contains("product id nahi mili")) {
            bank.setRouteProductRequested(false);
            bank.setRazorpayProductId(null);
            bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
            bank.setKycMessage("Razorpay product setup incomplete.");
            return "Razorpay product setup incomplete — dobara submit karein.";
        }

        bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
        bank.setKycMessage("Razorpay KYC failed: " + msg);
        return "Razorpay KYC fail ho gaya: " + msg;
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
                if (bank.getRazorpayProductId() == null && Boolean.TRUE.equals(bank.getRouteProductRequested())) {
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

            } catch (BadRequestException e) {
                String msg = e.getMessage() != null ? e.getMessage().toLowerCase() : "";
                log.error("[Bank KYC] refreshKycStatus FAILED — doctorId={}, msg={}", doctor.getId(), msg);
                if (msg.contains("does not exist")) {
                    bank.setRazorpayAccountId(null);
                    bank.setRazorpayProductId(null);
                    bank.setRouteProductRequested(false);
                    bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
                    bank.setKycMessage("Linked account ID invalid — clear kar di gayi.");
                } else {
                    bank.setKycStatus(KycStatus.NEEDS_CLARIFICATION);
                    bank.setKycMessage("Status refresh fail: " + e.getMessage());
                }
                syncDoctorAvailability(doctor, bank.getKycStatus());
                recoveryPersister.persist(bank);
                throw e;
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
        throw new BadRequestException("Razorpay product ID nahi mili — bank details dobara submit karein.");
    }

    private String extractAccountIdFromConflictMessage(String msg) {
        Matcher m = ACCOUNT_CONFLICT_PATTERN.matcher(msg);
        return m.find() ? m.group(1) : null;
    }

    private String buildRazorpayRouteEmail(Doctor doctor) {
        String email = doctor.getUser().getEmail();
        int at = email.indexOf('@');
        if (at <= 0) return email;
        String local = email.substring(0, at);
        String domain = email.substring(at);
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return local + "+doc" + doctor.getId() + "-" + suffix + domain;
    }

    private void applyStatus(BankDetails bank, JSONObject razorpayResponse) {
        String status = razorpayResponse.optString("status",
                razorpayResponse.optString("activation_status", ""));
        bank.setKycStatus(mapStatus(status));
        bank.setKycMessage(status);
        bank.setKycUpdatedAt(LocalDateTime.now());
        syncDoctorAvailability(bank.getDoctor(), bank.getKycStatus());
    }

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

    @Transactional
    public void applyKycStatusFromWebhook(String razorpayAccountId, String rawStatus) {
        bankDetailsRepository.findByRazorpayAccountId(razorpayAccountId).ifPresent(bank -> {
            KycStatus mapped = mapStatus(rawStatus);
            bank.setKycStatus(mapped);
            bank.setKycMessage(rawStatus);
            bank.setKycUpdatedAt(LocalDateTime.now());
            bankDetailsRepository.save(bank);
            syncDoctorAvailability(bank.getDoctor(), mapped);
            log.info("[Bank KYC][Webhook] account {} -> status={}, mapped={}", razorpayAccountId, rawStatus, mapped);
        });
    }

    private KycStatus mapStatus(String s) {
        if (s == null) return KycStatus.PENDING;
        return switch (s.toLowerCase()) {
            case "activated" -> KycStatus.ACTIVATED;
            case "rejected" -> KycStatus.REJECTED;
            case "needs_clarification" -> KycStatus.NEEDS_CLARIFICATION;
            default -> KycStatus.PENDING;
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
                .kycStatus(bank.getKycStatus() != null ? bank.getKycStatus().name() : KycStatus.NOT_STARTED.name())
                .kycMessage(bank.getKycMessage())
                .kycUpdatedAt(bank.getKycUpdatedAt())
                .doctorAvailable(bank.getDoctor() != null ? bank.getDoctor().getAvailable() : null)
                .build();
    }
}