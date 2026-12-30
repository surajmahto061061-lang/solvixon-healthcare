package controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import dto.request.GuestAppointmentRequest;
import dto.request.GuestAmbulanceBookingRequest;
import dto.request.RazorpayVerifyRequest;
import dto.response.AmbulanceBookingResponse;
import dto.response.ApiResponse;
import dto.response.GuestBookingResponse;
import dto.response.RazorpayOrderResponse;
import entity.Doctor;
import exception.ResourceNotFoundException;
import repository.DoctorRepository;
import service.BookingService;
import service.QrCodeService;

import java.util.Map;

// Bina login (guest) patient booking + doctor QR code — sab public/permitAll hai
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicBookingController {

    private final BookingService bookingService;
    private final QrCodeService qrCodeService;
    private final DoctorRepository doctorRepository;

    // Frontend/guest-booking-page ka base URL — application.properties me override karein
    @Value("${app.public-booking-base-url:http://localhost:8080/book}")
    private String publicBookingBaseUrl;

    // ─── Guest patient QR scan karke yahan se seedha appointment book kare ───
    // (OLD flow — still supported for backward compat, creates appointment immediately
    // as PENDING_PAYMENT. Newer UI uses the pay-first flow below instead.)
    @PostMapping("/bookings/appointment")
    public ResponseEntity<ApiResponse<GuestBookingResponse>> bookGuest(
            @Valid @RequestBody GuestAppointmentRequest request) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.bookGuestAppointment(request)));
    }

    // ─── NEW pay-first flow — Step 1: create Razorpay order, NO DB row yet ───
    @PostMapping("/bookings/order")
    public ResponseEntity<ApiResponse<RazorpayOrderResponse>> createGuestOrder(
            @Valid @RequestBody dto.request.GuestOrderRequest request) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.createGuestOrderPrePay(request)));
    }

    // ─── NEW pay-first flow — Step 2: payment verified, Appointment created NOW ───
    @PostMapping("/bookings/verify")
    public ResponseEntity<ApiResponse<dto.response.AppointmentResponse>> verifyGuestOrder(
            @Valid @RequestBody dto.request.GuestVerifyRequest request) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.verifyGuestBookingAndCreate(request)));
    }

    // ─── Guest apna live queue/status naam+phone ke bina, sirf appointmentId + phone se check kare ───
    @GetMapping("/bookings/appointment/{id}/track")
    public ResponseEntity<ApiResponse<GuestBookingResponse>> track(
            @PathVariable Long id,
            @RequestParam String phone) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.trackGuestAppointment(id, phone)));
    }

    // ─── Guest patient QR-booking ke baad "Pay Now" — Razorpay order banega ───
    @PostMapping("/bookings/appointment/{id}/razorpay/order")
    public ResponseEntity<ApiResponse<RazorpayOrderResponse>> guestRazorpayOrder(
            @PathVariable Long id,
            @RequestParam String phone) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.createRazorpayOrderGuest(id, phone)));
    }

    // ─── Checkout success ke baad guest yahan payment verify karayega ───
    @PostMapping("/bookings/appointment/{id}/razorpay/verify")
    public ResponseEntity<ApiResponse<dto.response.AppointmentResponse>> guestRazorpayVerify(
            @PathVariable Long id,
            @Valid @RequestBody RazorpayVerifyRequest body) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.verifyRazorpayPayment(id, body)));
    }

    // ─── Bina login (guest) — patient seedha ambulance book kare, jaise QR se appointment book karta hai ───
    @PostMapping("/ambulance/book")
    public ResponseEntity<ApiResponse<AmbulanceBookingResponse>> bookGuestAmbulance(
            @Valid @RequestBody GuestAmbulanceBookingRequest request) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.bookGuestAmbulance(request)));
    }

    // ─── Guest apni ambulance booking status + location bina login, sirf id+phone se track kare ───
    @GetMapping("/ambulance/{id}/track")
    public ResponseEntity<ApiResponse<AmbulanceBookingResponse>> trackGuestAmbulance(
            @PathVariable Long id,
            @RequestParam String phone) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.trackGuestAmbulance(id, phone)));
    }

    // ─── Doctor/reception counter ke liye QR image (PNG) — patient isse scan karke booking page kholega ───
    @GetMapping(value = "/doctors/{doctorId}/qrcode", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> doctorQrImage(@PathVariable Long doctorId) {
        Doctor doctor = findApprovedDoctor(doctorId);

        String link = publicBookingBaseUrl + "?doctorId=" + doctor.getId();
        byte[] png = qrCodeService.generateQrPng(link, 350);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=doctor-" + doctorId + "-qr.png")
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }

    // ─── Wahi link JSON me chahiye ho (apps/print ke liye) to ye use karein ───
    @GetMapping("/doctors/{doctorId}/qrcode/link")
    public ResponseEntity<ApiResponse<Map<String, String>>> doctorQrLink(@PathVariable Long doctorId) {
        Doctor doctor = findApprovedDoctor(doctorId);

        String link = publicBookingBaseUrl + "?doctorId=" + doctor.getId();
        return ResponseEntity.ok(ApiResponse.success(Map.of(
                "doctorId", String.valueOf(doctor.getId()),
                "bookingLink", link,
                "qrImageUrl", "/api/public/doctors/" + doctorId + "/qrcode"
        )));
    }

    private Doctor findApprovedDoctor(Long doctorId) {
        return doctorRepository.findById(doctorId)
                .filter(d -> d.getUser().getRole() == enums.Role.DOCTOR
                        && d.getUser().getApprovalStatus() == enums.ApprovalStatus.APPROVED)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
    }
}