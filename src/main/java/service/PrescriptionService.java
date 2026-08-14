package service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import dto.request.PrescriptionRequest;
import dto.response.PrescriptionResponse;
import entity.Appointment;
import entity.Doctor;
import entity.Prescription;
import entity.User;
import exception.ResourceNotFoundException;
import repository.AppointmentRepository;
import repository.DoctorRepository;
import repository.PrescriptionRepository;
import repository.UserRepository;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PrescriptionService {

    private final PrescriptionRepository prescriptionRepository;
    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;

    // Digital prescription create karo, with optional follow-up reminder date
    public PrescriptionResponse createPrescription(PrescriptionRequest request) {
        User patient = userRepository.findById(request.getPatientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        Doctor doctor = doctorRepository.findById(request.getDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        Appointment appointment = null;
        if (request.getAppointmentId() != null) {
            appointment = appointmentRepository.findById(request.getAppointmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        }

        Prescription prescription = Prescription.builder()
                .appointment(appointment)
                .patient(patient)
                .doctor(doctor)
                .diagnosis(request.getDiagnosis())
                .medicines(request.getMedicines())
                .instructions(request.getInstructions())
                .followUpDate(request.getFollowUpDate())
                .build();

        return toResponse(prescriptionRepository.save(prescription));
    }

    public List<PrescriptionResponse> getPatientPrescriptions(Long patientId) {
        return prescriptionRepository.findByPatientId(patientId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public List<PrescriptionResponse> getDoctorPrescriptions(Long doctorId) {
        return prescriptionRepository.findByDoctorId(doctorId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public PrescriptionResponse markFollowUpDone(Long prescriptionId) {
        Prescription prescription = prescriptionRepository.findById(prescriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Prescription not found"));
        prescription.setFollowUpDone(true);
        return toResponse(prescriptionRepository.save(prescription));
    }

    private PrescriptionResponse toResponse(Prescription prescription) {
        return PrescriptionResponse.builder()
                .id(prescription.getId())
                .appointmentId(prescription.getAppointment() != null ? prescription.getAppointment().getId() : null)
                .patientId(prescription.getPatient().getId())
                .patientName(prescription.getPatient().getName())
                .doctorId(prescription.getDoctor().getId())
                .doctorName(prescription.getDoctor().getUser().getName())
                .diagnosis(prescription.getDiagnosis())
                .medicines(prescription.getMedicines())
                .instructions(prescription.getInstructions())
                .followUpDate(prescription.getFollowUpDate())
                .followUpDone(prescription.getFollowUpDone())
                .createdAt(prescription.getCreatedAt())
                .build();
    }
}
