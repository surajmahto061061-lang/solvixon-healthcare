package controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import dto.request.InvoicePaymentRequest;
import dto.request.InvoiceRequest;
import dto.response.ApiResponse;
import dto.response.InvoiceResponse;
import service.InvoiceService;

import java.util.List;

@RestController
@RequestMapping("/api/invoices")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService invoiceService;

    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<InvoiceResponse>> createInvoice(@RequestBody InvoiceRequest request) {
        return ResponseEntity.ok(ApiResponse.success(invoiceService.createInvoice(request)));
    }

    @GetMapping("/patient/{patientId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> getPatientInvoices(@PathVariable Long patientId) {
        return ResponseEntity.ok(ApiResponse.success(invoiceService.getPatientInvoices(patientId)));
    }

    @GetMapping("/clinic/{clinicId}")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> getClinicInvoices(@PathVariable Long clinicId) {
        return ResponseEntity.ok(ApiResponse.success(invoiceService.getClinicInvoices(clinicId)));
    }

    @PostMapping("/{invoiceId}/pay")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<InvoiceResponse>> recordPayment(
            @PathVariable Long invoiceId, @RequestBody InvoicePaymentRequest request) {
        return ResponseEntity.ok(ApiResponse.success(invoiceService.recordPayment(invoiceId, request)));
    }
}
