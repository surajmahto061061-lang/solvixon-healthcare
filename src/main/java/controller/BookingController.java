package controller;


import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import service.BookingService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import dto.request.AmbulanceBookingRequest;
import dto.request.AppointmentRequest;
import dto.request.RazorpayVerifyRequest;
import dto.response.AmbulanceBookingResponse;
import dto.response.ApiResponse;
import dto.response.AppointmentResponse;
import dto.response.DoctorStatsResponse;
import dto.response.RazorpayOrderResponse;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping("/appointments")
    public ResponseEntity<ApiResponse<AppointmentResponse>> book(
            HttpServletRequest request,
            @Valid @RequestBody AppointmentRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            throw new exception.UnauthorizedException("Login required — valid Bearer token nahi mila");
        }
        return ResponseEntity.ok(ApiResponse.success(bookingService.bookAppointment(userId, body)));
    }

    // NOTE: cash-confirmation endpoint removed — app is online-only. An appointment
    // becomes CONFIRMED only via /razorpay/verify below, after a real Razorpay payment.

    // ─── Dashboard/app se "Pay Now" click hote hi Razorpay order banega ───
    @PostMapping("/appointments/{id}/razorpay/order")
    public ResponseEntity<ApiResponse<RazorpayOrderResponse>> createRazorpayOrder(
            @PathVariable Long id,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bookingService.createRazorpayOrder(id, userId)));
    }

    // ─── Razorpay Checkout success ke baad frontend ye 3 values yahan verify karayega ───
    @PostMapping("/appointments/{id}/razorpay/verify")
    public ResponseEntity<ApiResponse<AppointmentResponse>> verifyRazorpayPayment(
            @PathVariable Long id,
            @jakarta.validation.Valid @RequestBody RazorpayVerifyRequest body) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.verifyRazorpayPayment(id, body)));
    }

    @GetMapping("/appointments/my")
    public ResponseEntity<ApiResponse<List<AppointmentResponse>>> myAppointments(
            HttpServletRequest request,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(
                bookingService.getMyAppointments(userId, page, size)));
    }

    @GetMapping("/appointments/doctor")
    public ResponseEntity<ApiResponse<List<AppointmentResponse>>> doctorAppointments(
            HttpServletRequest request,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(
                bookingService.getDoctorAppointments(userId, page, size)));
    }

    @GetMapping("/appointments/doctor/bydate")
    public ResponseEntity<ApiResponse<List<AppointmentResponse>>> appointmentsByDate(
            HttpServletRequest request,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate date) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bookingService.getAppointmentsByDate(userId, date)));
    }

    @GetMapping("/appointments/doctor/today")
    public ResponseEntity<ApiResponse<List<AppointmentResponse>>> todayAppointments(
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bookingService.getTodayAppointments(userId)));
    }

    @GetMapping("/appointments/doctor/stats")
    public ResponseEntity<ApiResponse<DoctorStatsResponse>> stats(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bookingService.getDoctorStats(userId)));
    }

    @PatchMapping("/appointments/{id}/cancel")
    public ResponseEntity<ApiResponse<AppointmentResponse>> cancel(
            @PathVariable Long id,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bookingService.cancelAppointment(id, userId)));
    }

    @PatchMapping("/appointments/{id}/complete")
    public ResponseEntity<ApiResponse<AppointmentResponse>> complete(
            @PathVariable Long id,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bookingService.completeAppointment(id, userId)));
    }

    @PostMapping("/ambulance")
    public ResponseEntity<ApiResponse<AmbulanceBookingResponse>> bookAmbulance(
            HttpServletRequest request,
            @RequestBody AmbulanceBookingRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        return ResponseEntity.ok(ApiResponse.success(bookingService.bookAmbulance(userId, body)));
    }
}