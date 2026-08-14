package service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import dto.request.InvoicePaymentRequest;
import dto.request.InvoiceRequest;
import dto.response.InvoiceResponse;
import entity.Appointment;
import entity.Clinic;
import entity.Invoice;
import entity.User;
import enums.InvoiceStatus;
import exception.BadRequestException;
import exception.ResourceNotFoundException;
import repository.AppointmentRepository;
import repository.ClinicRepository;
import repository.InvoiceRepository;
import repository.UserRepository;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final ClinicRepository clinicRepository;

    // Billing invoice generate karo with doctor/clinic/platform split settlement
    public InvoiceResponse createInvoice(InvoiceRequest request) {
        User patient = userRepository.findById(request.getPatientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        Appointment appointment = request.getAppointmentId() != null
                ? appointmentRepository.findById(request.getAppointmentId())
                        .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"))
                : null;

        Clinic clinic = request.getClinicId() != null
                ? clinicRepository.findById(request.getClinicId())
                        .orElseThrow(() -> new ResourceNotFoundException("Clinic not found"))
                : null;

        Invoice invoice = Invoice.builder()
                .patient(patient)
                .appointment(appointment)
                .clinic(clinic)
                .totalAmount(request.getTotalAmount())
                .doctorShare(request.getDoctorShare() != null ? request.getDoctorShare() : 0.0)
                .clinicShare(request.getClinicShare() != null ? request.getClinicShare() : 0.0)
                .platformFee(request.getPlatformFee() != null ? request.getPlatformFee() : 0.0)
                .status(InvoiceStatus.PENDING)
                .build();

        return toResponse(invoiceRepository.save(invoice));
    }

    public List<InvoiceResponse> getPatientInvoices(Long patientId) {
        return invoiceRepository.findByPatientId(patientId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public List<InvoiceResponse> getClinicInvoices(Long clinicId) {
        return invoiceRepository.findByClinicId(clinicId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    // Payment record karo, partial ya full — split settlement ke saath
    public InvoiceResponse recordPayment(Long invoiceId, InvoicePaymentRequest request) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new BadRequestException("Invoice already fully paid");
        }

        double newPaid = invoice.getPaidAmount() + request.getAmount();
        invoice.setPaidAmount(newPaid);
        invoice.setPaymentMethod(request.getPaymentMethod());

        if (newPaid >= invoice.getTotalAmount()) {
            invoice.setStatus(InvoiceStatus.PAID);
        } else if (newPaid > 0) {
            invoice.setStatus(InvoiceStatus.PARTIALLY_PAID);
        }

        return toResponse(invoiceRepository.save(invoice));
    }

    private InvoiceResponse toResponse(Invoice invoice) {
        return InvoiceResponse.builder()
                .id(invoice.getId())
                .patientId(invoice.getPatient().getId())
                .patientName(invoice.getPatient().getName())
                .appointmentId(invoice.getAppointment() != null ? invoice.getAppointment().getId() : null)
                .clinicId(invoice.getClinic() != null ? invoice.getClinic().getId() : null)
                .totalAmount(invoice.getTotalAmount())
                .doctorShare(invoice.getDoctorShare())
                .clinicShare(invoice.getClinicShare())
                .platformFee(invoice.getPlatformFee())
                .paidAmount(invoice.getPaidAmount())
                .dueAmount(invoice.getTotalAmount() - invoice.getPaidAmount())
                .paymentMethod(invoice.getPaymentMethod())
                .status(invoice.getStatus().name())
                .createdAt(invoice.getCreatedAt())
                .build();
    }
}
