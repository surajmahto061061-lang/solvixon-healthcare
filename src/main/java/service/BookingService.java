package service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.json.JSONObject;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import dto.request.AmbulanceBookingRequest;
import dto.request.AppointmentRequest;
import dto.request.GuestAppointmentRequest;
import dto.request.GuestAmbulanceBookingRequest;
import dto.request.RazorpayVerifyRequest;
import dto.response.AmbulanceBookingResponse;
import dto.response.AppointmentResponse;
import dto.response.DoctorStatsResponse;
import dto.response.GuestBookingResponse;
import dto.response.RazorpayOrderResponse;
import entity.Ambulance;
import entity.AmbulanceBooking;
import entity.Appointment;
import entity.Doctor;
import entity.DoctorSlot;
import entity.User;
import enums.AppointmentStatus;
import enums.ApprovalStatus;
import enums.BookingStatus;
import enums.Role;
import exception.BadRequestException;
import exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import repository.AmbulanceBookingRepository;
import repository.AmbulanceRepository;
import repository.AppointmentRepository;
import repository.DoctorRepository;
import repository.DoctorSlotRepository;
import repository.UserRepository;

@Service
@RequiredArgsConstructor
public class BookingService {

    private final AppointmentRepository appointmentRepository;
    private final DoctorSlotRepository slotRepository;
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final AmbulanceRepository ambulanceRepository;
    private final AmbulanceBookingRepository ambulanceBookingRepository;
    private final repository.BankDetailsRepository bankDetailsRepository;
    private final PasswordEncoder passwordEncoder;
    private final RazorpayService razorpayService;
    private final NotificationService notificationService;
    private final Sms8Service sms8Service;
    private final jakarta.persistence.EntityManager entityManager;

    @Transactional
    public AppointmentResponse bookAppointment(Long patientId, AppointmentRequest request) {
        DoctorSlot slot = slotRepository.findByIdForUpdate(request.getSlotId())
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        checkBookable(slot);

        Doctor doctor = slot.getDoctor();
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        // FIX: tokenNumber pehle yahan kabhi set hi nahi hota tha (sirf guest/QR flow
        // mein hota tha) — isliye logged-in patient ki booking mein SMS/email hamesha
        // "Token: #0" dikhata tha. Same sequential per-doctor-per-day counter jo guest
        // flow use karta hai, wahi yahan bhi laga diya.
        int tokenNumber = (int) appointmentRepository.countByDoctorIdAndDate(doctor.getId(), slot.getDate()) + 1;

        Appointment appointment = Appointment.builder()
                .patient(patient)
                .doctor(doctor)
                .slot(slot)
                .appointmentDate(slot.getDate())
                .startTime(slot.getStartTime())
                .endTime(slot.getEndTime())
                .status(AppointmentStatus.PENDING_PAYMENT)
                .doctorFee(doctor.getConsultationFee())
                .platformFee(razorpayService.calculatePlatformFee(doctor.getConsultationFee()))
                .fee(razorpayService.calculateTotalAmount(doctor.getConsultationFee()))
                .notes(request.getNotes())
                .tokenNumber(tokenNumber)
                .build();

        appointmentRepository.save(appointment);
        slot.setIsBooked(true);
        slotRepository.save(slot);

        return mapToAppointmentResponse(appointment);
    }

    // ─── QR scan se bina login guest booking ───
    @Transactional
    public GuestBookingResponse bookGuestAppointment(GuestAppointmentRequest request) {
        DoctorSlot slot = slotRepository.findByIdForUpdate(request.getSlotId())
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        checkBookable(slot);


        Doctor doctor = slot.getDoctor();
        User patient = findOrCreateGuestPatient(request.getPatientName(), request.getPatientPhone(), request.getPatientEmail());

        if (appointmentRepository.countByPatientIdAndStatus(
                patient.getId(), AppointmentStatus.PENDING_PAYMENT) >= 2) {
            throw new BadRequestException("Pehle apni pending booking ka payment poora karein");
        }

        int tokenNumber = (int) appointmentRepository.countByDoctorIdAndDate(doctor.getId(), slot.getDate()) + 1;

        Appointment appointment = Appointment.builder()
                .patient(patient)
                .doctor(doctor)
                .slot(slot)
                .appointmentDate(slot.getDate())
                .startTime(slot.getStartTime())
                .endTime(slot.getEndTime())
                .status(AppointmentStatus.PENDING_PAYMENT)
                .doctorFee(doctor.getConsultationFee())
                .platformFee(razorpayService.calculatePlatformFee(doctor.getConsultationFee()))
                .fee(razorpayService.calculateTotalAmount(doctor.getConsultationFee()))
                .notes(request.getNotes())
                .tokenNumber(tokenNumber)
                .build();

        appointmentRepository.save(appointment);
        slot.setIsBooked(true);
        slotRepository.save(slot);

        long ahead = appointmentRepository.countAheadInQueue(
                doctor.getId(), appointment.getAppointmentDate(), appointment.getCreatedAt() != null
                        ? appointment.getCreatedAt() : java.time.LocalDateTime.now());

        return GuestBookingResponse.builder()
                .appointment(mapToAppointmentResponse(appointment))
                .patientsAheadInQueue(ahead)
                .trackingUrl("/api/public/bookings/appointment/" + appointment.getId()
                        + "/track?phone=" + patient.getPhone())
                .message("Appointment book ho gayi! Apna number aane par WhatsApp/SMS par reminder milega.")
                .build();
    }

    // ─── Guest patient apna live queue status (bina login) check kare ───
    public GuestBookingResponse trackGuestAppointment(Long appointmentId, String phone) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        if (phone == null || appointment.getPatient().getPhone() == null
                || !appointment.getPatient().getPhone().equals(phone)) {
            throw new BadRequestException("Phone number match nahi kar raha");
        }

        long ahead = appointmentRepository.countAheadInQueue(
                appointment.getDoctor().getId(), appointment.getAppointmentDate(), appointment.getCreatedAt());

        return GuestBookingResponse.builder()
                .appointment(mapToAppointmentResponse(appointment))
                .patientsAheadInQueue(ahead)
                .message("Live queue status")
                .build();
    }

    private void checkBookable(DoctorSlot slot) {
        if (Boolean.TRUE.equals(slot.getIsBooked())) {
            throw new BadRequestException("Ye slot already book ho chuka hai, dusra slot chunein");
        }
        java.time.ZoneId ist = java.time.ZoneId.of("Asia/Kolkata");
        Doctor doctor = slot.getDoctor();
        if (Boolean.FALSE.equals(slot.getIsAvailable())
                || !Boolean.TRUE.equals(doctor.getAvailable())
                || doctor.getUser().getApprovalStatus() != ApprovalStatus.APPROVED
                || doctor.getUnavailableDates().contains(slot.getDate())
                || LocalDateTime.of(slot.getDate(), slot.getStartTime()).isBefore(LocalDateTime.now(ist))) {
            throw new BadRequestException("Ye slot abhi available nahi hai");
        }
    }

    private User findOrCreateGuestPatient(String name, String phone, String email) {
        // PHONE is the identity key for guest bookings — a new phone number means a new
        // person, and we should never merge a new person into someone else's account
        // just because they happened to type the same (or a stranger's) email.
        return userRepository.findFirstByPhoneAndRoleOrderByIdDesc(phone, Role.PATIENT)
                .filter(User::isGuest)
                .map(existing -> {
                    // FIX: pehle yahan existing user waise hi return ho jaata tha — agar
                    // wahi phone number kisi purani booking mein "Sunny" naam se save hua
                    // tha, to har naye naam se booking karne par bhi doctor dashboard par
                    // hamesha "Sunny" hi dikhta tha, kyunki naya typed naam kabhi save hi
                    // nahi hota. Ab agar ye ek GUEST record hai (registered/logged-in
                    // account nahi), to latest typed naam se update kar dete hain — taaki
                    // dashboard hamesha us booking ka sahi/latest naam dikhaye. Registered
                    // (non-guest) accounts ka naam yahan se kabhi overwrite nahi karte —
                    // wo unki apni profile hai, kisi guest-booking form se change nahi hona
                    // chahiye.
                    if (Boolean.TRUE.equals(existing.isGuest())
                            && name != null && !name.isBlank()
                            && !name.equals(existing.getName())) {
                        existing.setName(name);
                        userRepository.save(existing);
                    }
                    return existing;
                })
                .orElseGet(() -> {
                    // Only use the given email if it's not already taken by a DIFFERENT
                    // person — reusing an unrelated existing user's email here would be
                    // silently attributing this booking to a stranger's account, which is
                    // worse than just generating a placeholder. If it's free, use it (nice
                    // to have for receipts); if taken, fall back to a synthetic one so the
                    // INSERT can never crash on the unique constraint either way.
                    boolean emailGiven = email != null && !email.isBlank();
                    boolean emailFree = emailGiven && userRepository.findByEmail(email).isEmpty();

                    String safeEmail = emailFree
                            ? email
                            : "guest_" + phone.replaceAll("[^0-9]", "") + "_" + UUID.randomUUID().toString().substring(0, 6) + "@guest.solvixon.local";

                    User guest = User.builder()
                            .name(name)
                            .email(safeEmail)
                            .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                            .phone(phone)
                            .role(Role.PATIENT)
                            .approvalStatus(ApprovalStatus.APPROVED)
                            .active(true)
                            .isGuest(true)
                            .build();
                    try {
                        return userRepository.save(guest);
                    } catch (org.springframework.dao.DataIntegrityViolationException e) {
                        // Race-condition safety net: another concurrent request with the
                        // same phone slipped in between our check above and this insert.
                        return userRepository.findFirstByPhoneAndRoleOrderByIdDesc(phone, Role.PATIENT)
                                .orElseThrow(() -> e);
                    }
                });
    }

    // ═══════════════════════════════════════════════════════════════════════
    // "Pay-first" guest flow — used by the newer public-booking UI. No DB row
    // is created at order time; the Appointment is created ONLY after payment
    // is verified, atomically with slot booking + token number assignment.
    // ═══════════════════════════════════════════════════════════════════════

    // ─── Step 1: create a Razorpay order directly from the booking form ───
    public RazorpayOrderResponse createGuestOrderPrePay(dto.request.GuestOrderRequest request) {
        DoctorSlot slot = slotRepository.findById(request.getSlotId())
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        checkBookable(slot);


        Doctor doctor = slot.getDoctor();
        double fee = razorpayService.calculateTotalAmount(doctor.getConsultationFee());
        if (fee <= 0) {
            throw new BadRequestException("Doctor ki consultation fee set nahi hai");
        }

        String doctorAccountId = null;
        Double doctorShare = doctor.getConsultationFee();
        var bankDetails = bankDetailsRepository.findByDoctorId(doctor.getId()).orElse(null);
        if (bankDetails != null && bankDetails.getKycStatus() == enums.KycStatus.ACTIVATED
                && bankDetails.getRazorpayAccountId() != null) {
            doctorAccountId = bankDetails.getRazorpayAccountId();
        }

        // Slot + patient details go into Razorpay's own `notes` on the order — this is
        // what verify() reads back (never the client-submitted body) so the amount paid
        // always matches the slot actually being booked; a tampered slotId at verify
        // time can't get a cheaper doctor's slot for a more expensive one's payment.
        JSONObject notes = new JSONObject();
        notes.put("slotId", String.valueOf(slot.getId()));
        notes.put("doctorId", String.valueOf(doctor.getId()));
        notes.put("patientName", request.getPatientName());
        notes.put("patientPhone", request.getPatientPhone());
        notes.put("patientEmail", request.getPatientEmail() != null ? request.getPatientEmail() : "");
        notes.put("notes", request.getNotes() != null ? request.getNotes() : "");

        JSONObject order = razorpayService.createOrder(
                fee, "guest_slot_" + slot.getId() + "_" + System.currentTimeMillis(),
                doctorAccountId, doctorShare, notes);

        return RazorpayOrderResponse.builder()
                .appointmentId(null) // no appointment exists yet
                .razorpayOrderId(order.getString("id"))
                .razorpayKeyId(razorpayService.getKeyId())
                .amountInPaise(order.getLong("amount"))
                .currency(order.getString("currency"))
                .name("Solvixon Healthcare")
                .description("Dr. " + doctor.getUser().getName() + " ke saath appointment")
                .prefillName(request.getPatientName())
                .prefillContact(request.getPatientPhone())
                .prefillEmail(request.getPatientEmail())
                .build();
    }

    // ─── Step 2: payment verified → create the Appointment now (atomic) ───
    @Transactional
    public AppointmentResponse verifyGuestBookingAndCreate(dto.request.GuestVerifyRequest request) {
        boolean valid = razorpayService.verifyPaymentSignature(
                request.getRazorpayOrderId(), request.getRazorpayPaymentId(), request.getRazorpaySignature());
        if (!valid) {
            throw new BadRequestException("Payment signature verify nahi hui — payment fraud ya fail ho sakta hai");
        }

        // Never trust the client's slotId/patient fields for what was actually paid for —
        // re-read Razorpay's own copy of the order (set at creation, can't be tampered).

        return createPaidGuestAppointment(
                request.getRazorpayOrderId(), request.getRazorpayPaymentId(), request);
    }

    // Webhook: signature controller mein check ho chuka hai
    @Transactional
    public void createGuestAppointmentFromWebhook(String orderId, String paymentId) {
        createPaidGuestAppointment(orderId, paymentId, new dto.request.GuestVerifyRequest());
    }

    private AppointmentResponse createPaidGuestAppointment(
            String orderId, String paymentId, dto.request.GuestVerifyRequest request) {
        JSONObject order = razorpayService.fetchOrder(orderId);
        JSONObject notes = order.optJSONObject("notes");
        if (notes == null || !notes.has("slotId")) {
            throw new BadRequestException("Order details nahi mile — support se contact karein");
        }
        Long slotId = Long.valueOf(notes.getString("slotId"));
        String patientName = notes.optString("patientName", request.getPatientName());
        String patientPhone = notes.optString("patientPhone", request.getPatientPhone());
        String patientEmail = notes.optString("patientEmail", request.getPatientEmail());
        String apptNotes = notes.optString("notes", request.getNotes());

        DoctorSlot slot = slotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        var already = appointmentRepository.findByRazorpayOrderId(orderId);
        if (already.isPresent()) {
            return mapToAppointmentResponse(already.get());
        }

        if (Boolean.TRUE.equals(slot.getIsBooked())) {
            // Someone else grabbed this slot while this patient was paying. Refund them
            // in full immediately — they must not be charged for a slot they don't have.
            long amountInPaise = order.getLong("amount");
            razorpayService.refundPayment(paymentId, amountInPaise);
            throw new BadRequestException("Maaf kijiye, ye slot kisi aur ne book kar liya jab aap payment kar rahe the. "
                    + "Aapka paisa turant refund kar diya gaya hai — kripya dusra slot chunein.");
        }

        Doctor doctor = slot.getDoctor();
        User patient = findOrCreateGuestPatient(patientName, patientPhone, patientEmail);

        double doctorFee = doctor.getConsultationFee();
        double platformFee = razorpayService.calculatePlatformFee(doctorFee);
        double totalFee = doctorFee + platformFee;

        // Sequential per-doctor-per-day token number — simple counter, race-safe enough
        // for normal load since this whole method runs inside one @Transactional call.
        int tokenNumber = (int) appointmentRepository.countByDoctorIdAndDate(doctor.getId(), slot.getDate()) + 1;

        Appointment appointment = Appointment.builder()
                .patient(patient)
                .doctor(doctor)
                .slot(slot)
                .appointmentDate(slot.getDate())
                .startTime(slot.getStartTime())
                .endTime(slot.getEndTime())
                .status(AppointmentStatus.CONFIRMED)
                .doctorFee(doctorFee)
                .platformFee(platformFee)
                .fee(totalFee)
                .notes(apptNotes)
                .paymentId(paymentId)
                .razorpayOrderId(orderId)
                .tokenNumber(tokenNumber)
                .build();

        appointmentRepository.save(appointment);
        slot.setIsBooked(true);
        slotRepository.save(slot);

        // Payment confirm ho gaya — patient ko confirmation email bhejo (agar email di ho).
        notificationService.sendBookingConfirmation(
                patient.getId(), patient.getName(), patient.getEmail(),
                doctor.getUser().getName(), slot.getDate(), slot.getStartTime(),
                tokenNumber, totalFee);

        // Appointment CONFIRMED ho chuki hai (upar save ho chuka) — ab SMS bhejo.
        // Ye call save/appointment-status ke BAAD hai, isliye SMS fail hone ka
        // appointment par koi asar nahi padta (Sms8Service khud bhi exception
        // kabhi upar throw nahi karta, sirf log karta hai).
        sms8Service.sendAppointmentConfirmationSms(
                patient.getPhone(),
                buildConfirmationSmsText(doctor.getUser().getName(), slot.getDate(),
                        slot.getStartTime(), tokenNumber, totalFee));

        return mapToAppointmentResponse(appointment);
    }


    public RazorpayOrderResponse createRazorpayOrder(Long appointmentId, Long patientId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        if (!appointment.getPatient().getId().equals(patientId)) {
            throw new BadRequestException("Ye appointment aapka nahi hai");
        }
        return buildRazorpayOrder(appointment);
    }

    // ─── Guest (QR se booked) patient: bina login, phone verify karke Razorpay order banao ───
    public RazorpayOrderResponse createRazorpayOrderGuest(Long appointmentId, String phone) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        if (phone == null || !phone.equals(appointment.getPatient().getPhone())) {
            throw new BadRequestException("Phone number match nahi kar raha");
        }
        return buildRazorpayOrder(appointment);
    }

    private RazorpayOrderResponse buildRazorpayOrder(Appointment appointment) {
        if (appointment.getStatus() != AppointmentStatus.PENDING_PAYMENT) {
            throw new BadRequestException("Is appointment ke liye payment already ho chuki hai ya ye cancelled hai");
        }
        double fee = appointment.getFee() != null ? appointment.getFee() : 0.0;
        if (fee <= 0) {
            throw new BadRequestException("Doctor ki consultation fee set nahi hai");
        }

        // Auto-split via Razorpay Route: only if this doctor has completed bank KYC
        // (linked account ACTIVATED on Razorpay's side). Otherwise the full amount goes
        // to the platform's account as before, to be settled manually until KYC is done.
        String doctorAccountId = null;
        Double doctorShare = appointment.getDoctorFee();
        var bankDetails = bankDetailsRepository.findByDoctorId(appointment.getDoctor().getId()).orElse(null);
        if (bankDetails != null && bankDetails.getKycStatus() == enums.KycStatus.ACTIVATED
                && bankDetails.getRazorpayAccountId() != null) {
            doctorAccountId = bankDetails.getRazorpayAccountId();
        }

        JSONObject order = razorpayService.createOrder(fee, "appt_" + appointment.getId(), doctorAccountId, doctorShare);
        String orderId = order.getString("id");

        appointment.setRazorpayOrderId(orderId);
        appointmentRepository.save(appointment);

        return RazorpayOrderResponse.builder()
                .appointmentId(appointment.getId())
                .razorpayOrderId(orderId)
                .razorpayKeyId(razorpayService.getKeyId())
                .amountInPaise(order.getLong("amount"))
                .currency(order.getString("currency"))
                .name("Solvixon Healthcare")
                .description("Dr. " + appointment.getDoctor().getUser().getName() + " ke saath appointment")
                .prefillName(appointment.getPatient().getName())
                .prefillContact(appointment.getPatient().getPhone())
                .prefillEmail(appointment.getPatient().getEmail())
                .build();
    }

    // ─── Checkout success ke baad frontend jo 3 values bhejta hai unhe verify karo ───
    @Transactional(noRollbackFor = BadRequestException.class)
    public void confirmFromWebhook(Long appointmentId, String paymentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        settlePayment(appointment, paymentId);
    }

    // Verify aur webhook dono yahi se confirm karte hain
    private void settlePayment(Appointment appointment, String paymentId) {
        entityManager.refresh(appointment, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);

        if (appointment.getStatus() != AppointmentStatus.PENDING_PAYMENT
                && paymentId.equals(appointment.getPaymentId())) {
            return; // ye payment pehle hi lag chuka hai
        }

        if (appointment.getStatus() == AppointmentStatus.CANCELLED
                && Boolean.TRUE.equals(appointment.getExpired())) {
            reviveOrRefund(appointment, paymentId);
        } else if (appointment.getStatus() != AppointmentStatus.PENDING_PAYMENT) {
            org.slf4j.LoggerFactory.getLogger(BookingService.class)
                    .error("Payment {} ka manual refund check karein, appointment {}", paymentId, appointment.getId());
            throw new BadRequestException("Is appointment ko confirm nahi kar sakte. Support se contact karein");
        }

        appointment.setPaymentId(paymentId);
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        appointment.setExpired(false);
        appointmentRepository.save(appointment);
        sendConfirmation(appointment);
    }

    // Late payment: slot khali hai to wapas do, warna refund
    private void reviveOrRefund(Appointment appointment, String paymentId) {
        String refundMessage = "Payment late hua aur slot ab available nahi hai. Paisa refund kar diya gaya hai";
        if (paymentId.equals(appointment.getRefundedPaymentId())) {
            throw new BadRequestException(refundMessage);
        }

        DoctorSlot slot = appointment.getSlot();
        entityManager.refresh(slot, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        boolean upcoming = LocalDateTime.of(slot.getDate(), slot.getStartTime())
                .isAfter(LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata")));

        if (!Boolean.TRUE.equals(slot.getIsBooked()) && upcoming) {
            slot.setIsBooked(true);
            slotRepository.save(slot);
            return;
        }

        long amountInPaise = razorpayService.fetchOrder(appointment.getRazorpayOrderId()).getLong("amount");
        razorpayService.refundPayment(paymentId, amountInPaise);
        appointment.setRefundedPaymentId(paymentId);
        appointmentRepository.save(appointment);
        throw new BadRequestException(refundMessage);
    }

    @Transactional
    public void expireUnpaidAppointments(int minutes) {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(minutes);
        for (Long id : appointmentRepository.findUnpaidIds(cutoff)) {
            Appointment appointment = appointmentRepository.findById(id).orElse(null);
            if (appointment == null) continue;
            entityManager.refresh(appointment, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
            if (appointment.getStatus() != AppointmentStatus.PENDING_PAYMENT) continue;

            appointment.setStatus(AppointmentStatus.CANCELLED);
            appointment.setExpired(true);
            DoctorSlot slot = appointment.getSlot();
            slot.setIsBooked(false);
            slotRepository.save(slot);
            appointmentRepository.save(appointment);
        }
    }

    private void sendConfirmation(Appointment appointment) {
        int token = appointment.getTokenNumber() != null ? appointment.getTokenNumber() : 0;
        double fee = appointment.getFee() != null ? appointment.getFee() : 0.0;
        String doctorName = appointment.getDoctor().getUser().getName();
        notificationService.sendBookingConfirmation(
                appointment.getPatient().getId(), appointment.getPatient().getName(),
                appointment.getPatient().getEmail(), doctorName,
                appointment.getAppointmentDate(), appointment.getStartTime(), token, fee);
        sms8Service.sendAppointmentConfirmationSms(
                appointment.getPatient().getPhone(),
                buildConfirmationSmsText(doctorName, appointment.getAppointmentDate(),
                        appointment.getStartTime(), token, fee));
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public AppointmentResponse verifyRazorpayPayment(Long appointmentId, RazorpayVerifyRequest request) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        if (appointment.getRazorpayOrderId() == null
                || !appointment.getRazorpayOrderId().equals(request.getRazorpayOrderId())) {
            throw new BadRequestException("Order ID match nahi kar raha");
        }

        boolean valid = razorpayService.verifyPaymentSignature(
                request.getRazorpayOrderId(), request.getRazorpayPaymentId(), request.getRazorpaySignature());

        if (!valid) {
            throw new BadRequestException("Payment signature verify nahi hui — payment fraud ya fail ho sakta hai");
        }

        settlePayment(appointment, request.getRazorpayPaymentId());

        return mapToAppointmentResponse(appointment);
    }

    // NOTE: there used to be a separate confirmPayment() method for cash bookings.
    // This app is online-only now — verifyRazorpayPayment() above is the ONLY way an
    // appointment can become CONFIRMED, and it always checks a real signed payment.

    public List<AppointmentResponse> getMyAppointments(Long patientId, int page, int size) {
        return appointmentRepository.findByPatientId(patientId, PageRequest.of(page, size))
                .stream().map(this::mapToAppointmentResponse).collect(Collectors.toList());
    }

    public List<AppointmentResponse> getDoctorAppointments(Long userId, int page, int size) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        return appointmentRepository.findByDoctorId(doctor.getId(), PageRequest.of(page, size))
                .stream().map(this::mapToAppointmentResponse).collect(Collectors.toList());
    }

    public List<AppointmentResponse> getTodayAppointments(Long userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        return appointmentRepository.findByDoctorIdAndDate(doctor.getId(), LocalDate.now())
                .stream().map(this::mapToAppointmentResponse).collect(Collectors.toList());
    }

    // Same as getTodayAppointments but for a caller-supplied date (BookingController's
    // GET /api/bookings/appointments/doctor/bydate?date=... — was declared in the
    // controller but never implemented here, causing a compile error).
    public List<AppointmentResponse> getAppointmentsByDate(Long userId, LocalDate date) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        return appointmentRepository.findByDoctorIdAndDate(doctor.getId(), date)
                .stream().map(this::mapToAppointmentResponse).collect(Collectors.toList());
    }

    @Transactional
    public AppointmentResponse cancelAppointment(Long appointmentId, Long userId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        boolean isPatient = appointment.getPatient().getId().equals(userId);
        boolean isDoctor = appointment.getDoctor().getUser().getId().equals(userId);
        boolean isAdmin = user.getRole() == Role.ADMIN;

        if (!isPatient && !isDoctor && !isAdmin) {
            throw new exception.UnauthorizedException("You are not allowed to cancel this appointment");
        }

        if (appointment.getStatus() != AppointmentStatus.PENDING_PAYMENT
                && appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new BadRequestException("Ye appointment cancel nahi ho sakti");
        }

        appointment.setStatus(AppointmentStatus.CANCELLED);
        DoctorSlot slot = appointment.getSlot();
        slot.setIsBooked(false);
        slotRepository.save(slot);
        appointmentRepository.save(appointment);
        return mapToAppointmentResponse(appointment);
    }

    @Transactional
    public AppointmentResponse completeAppointment(Long appointmentId, Long userId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        boolean isDoctor = appointment.getDoctor().getUser().getId().equals(userId);
        boolean isAdmin = user.getRole() == Role.ADMIN;

        if (!isDoctor && !isAdmin) {
            throw new exception.UnauthorizedException("Only the treating doctor or admin can mark an appointment as completed");
        }

        if (appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new BadRequestException("Sirf confirmed appointment complete ho sakti hai");
        }

        appointment.setStatus(AppointmentStatus.COMPLETED);
        appointmentRepository.save(appointment);
        return mapToAppointmentResponse(appointment);
    }

    public DoctorStatsResponse getDoctorStats(Long userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        // FIX: "Total appointments" pehle sab statuses count karta tha, including
        // abandoned/unpaid PENDING_PAYMENT bookings — jinhe "All Appointments" tab
        // frontend par explicitly HIDE karta hai (kyunki wo real booking nahi hain,
        // payment kabhi complete hi nahi hua). Isi wajah se card pe 19 dikhta tha
        // jabki list mein sirf 3 (jo actually real hain) dikhte the.
        // Ab total mein se pending ko subtract karke sirf "real" appointments
        // count hote hain — jo list mein bhi dikhte hain, dono match karenge.
        long rawTotal = appointmentRepository.countByDoctorId(doctor.getId());
        long pending = appointmentRepository.countByDoctorIdAndStatus(doctor.getId(), AppointmentStatus.PENDING_PAYMENT);
        long total = rawTotal - pending;

        long today = appointmentRepository.countByDoctorIdAndDate(doctor.getId(), LocalDate.now());
        long completed = appointmentRepository.countByDoctorIdAndStatus(doctor.getId(), AppointmentStatus.COMPLETED);
        long cancelled = appointmentRepository.countByDoctorIdAndStatus(doctor.getId(), AppointmentStatus.CANCELLED);
        Double earnings = appointmentRepository.sumEarningsByDoctorId(doctor.getId());

        return DoctorStatsResponse.builder()
                .totalAppointments(total)
                .todayAppointments(today)
                .pendingAppointments(pending)
                .completedAppointments(completed)
                .cancelledAppointments(cancelled)
                .totalEarnings(earnings != null ? earnings : 0.0)
                .build();
    }

    public AmbulanceBookingResponse bookAmbulance(Long patientId, AmbulanceBookingRequest request) {
        Ambulance ambulance = ambulanceRepository.findById(request.getAmbulanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Ambulance not found"));

        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        AmbulanceBooking booking = AmbulanceBooking.builder()
                .patient(patient)
                .ambulance(ambulance)
                .pickupAddress(request.getPickupAddress())
                .pickupLat(request.getPickupLat())
                .pickupLng(request.getPickupLng())
                .status(BookingStatus.PENDING)
                .requestedAt(LocalDateTime.now())
                .build();

        ambulanceBookingRepository.save(booking);
        return mapToAmbulanceBookingResponse(booking);
    }

    // ─── Bina login (guest) — patient seedha ambulance book kare, koi register/login nahi chahiye ───
    public AmbulanceBookingResponse bookGuestAmbulance(GuestAmbulanceBookingRequest request) {
        Ambulance ambulance = ambulanceRepository.findById(request.getAmbulanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Ambulance not found"));

        User patient = findOrCreateGuestPatient(
                request.getPatientName(), request.getPatientPhone(), request.getPatientEmail());

        AmbulanceBooking booking = AmbulanceBooking.builder()
                .patient(patient)
                .ambulance(ambulance)
                .pickupAddress(request.getPickupAddress())
                .pickupLat(request.getPickupLat())
                .pickupLng(request.getPickupLng())
                .destinationAddress(request.getDestinationAddress())
                .destinationLat(request.getDestinationLat())
                .destinationLng(request.getDestinationLng())
                .status(BookingStatus.PENDING)
                .requestedAt(LocalDateTime.now())
                .build();

        ambulanceBookingRepository.save(booking);
        return mapToAmbulanceBookingResponse(booking);
    }

    // ─── Guest apni ambulance booking ka status/location bina login, sirf id+phone se track kare ───
    public AmbulanceBookingResponse trackGuestAmbulance(Long bookingId, String phone) {
        AmbulanceBooking booking = ambulanceBookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Ambulance booking not found"));

        if (phone == null || booking.getPatient().getPhone() == null
                || !booking.getPatient().getPhone().equals(phone)) {
            throw new BadRequestException("Phone number match nahi kar raha");
        }
        return mapToAmbulanceBookingResponse(booking);
    }

    private AppointmentResponse mapToAppointmentResponse(Appointment a) {
        return AppointmentResponse.builder()
                .id(a.getId())
                .patientId(a.getPatient().getId())
                .patientName(a.getPatient().getName())
                .patientPhone(a.getPatient().getPhone())
                .doctorId(a.getDoctor().getId())
                .doctorName(a.getDoctor().getUser().getName())
                .specialization(a.getDoctor().getSpecialization())
                .appointmentDate(a.getAppointmentDate())
                .startTime(a.getStartTime())
                .endTime(a.getEndTime())
                .status(a.getStatus().name())
                .fee(a.getFee())
                .doctorFee(a.getDoctorFee())
                .platformFee(a.getPlatformFee())
                .razorpayTransferId(a.getRazorpayTransferId())
                .tokenNumber(a.getTokenNumber())
                .notes(a.getNotes())
                .createdAt(a.getCreatedAt())
                .build();
    }

    private AmbulanceBookingResponse mapToAmbulanceBookingResponse(AmbulanceBooking b) {
        return AmbulanceBookingResponse.builder()
                .id(b.getId())
                .patientId(b.getPatient().getId())
                .patientName(b.getPatient().getName())
                .patientPhone(b.getPatient().getPhone())
                .ambulanceId(b.getAmbulance().getId())
                .vehicleNumber(b.getAmbulance().getVehicleNumber())
                .pickupAddress(b.getPickupAddress())
                .pickupLat(b.getPickupLat())
                .pickupLng(b.getPickupLng())
                .status(b.getStatus().name())
                .requestedAt(b.getRequestedAt())
                .build();
    }

    // ─── SMS8 confirmation SMS ka text banata hai — dono booking flows
    // (guest/QR aur logged-in) isi ek jagah se format lete hain, taaki
    // message hamesha consistent rahe. ───
    private String buildConfirmationSmsText(String doctorName, LocalDate appointmentDate,
                                             java.time.LocalTime startTime, int tokenNumber,
                                             double amountPaid) {
        String formattedDate = appointmentDate.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"));
        String formattedTime = startTime.format(java.time.format.DateTimeFormatter.ofPattern("hh:mm a"));
        return String.format(
                "Doctor-Desk.in%n" +
                "Appointment Confirmed%n" +
                "Doctor: Dr. %s%n" +
                "Date: %s%n" +
                "Time: %s%n" +
                "Token: #%d%n" +
                "Amount Paid: Rs. %.0f%n" +
                "Please arrive a few minutes before your appointment.",
                doctorName, formattedDate, formattedTime, tokenNumber, amountPaid);
    }
}