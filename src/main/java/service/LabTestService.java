package service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import dto.request.LabTestRequest;
import dto.request.LabTestResultRequest;
import dto.response.LabTestResponse;
import entity.Clinic;
import entity.Doctor;
import entity.LabTest;
import entity.User;
import enums.LabTestStatus;
import exception.ResourceNotFoundException;
import repository.ClinicRepository;
import repository.DoctorRepository;
import repository.LabTestRepository;
import repository.UserRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LabTestService {

    private final LabTestRepository labTestRepository;
    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final ClinicRepository clinicRepository;

    public LabTestResponse orderTest(LabTestRequest request) {
        User patient = userRepository.findById(request.getPatientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        Doctor doctor = request.getDoctorId() != null
                ? doctorRepository.findById(request.getDoctorId())
                        .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"))
                : null;

        Clinic clinic = request.getClinicId() != null
                ? clinicRepository.findById(request.getClinicId())
                        .orElseThrow(() -> new ResourceNotFoundException("Clinic not found"))
                : null;

        LabTest labTest = LabTest.builder()
                .patient(patient)
                .doctor(doctor)
                .clinic(clinic)
                .testName(request.getTestName())
                .cost(request.getCost())
                .status(LabTestStatus.ORDERED)
                .orderedAt(LocalDateTime.now())
                .build();

        return toResponse(labTestRepository.save(labTest));
    }

    public List<LabTestResponse> getPatientTests(Long patientId) {
        return labTestRepository.findByPatientId(patientId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public List<LabTestResponse> getClinicTests(Long clinicId) {
        return labTestRepository.findByClinicId(clinicId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public LabTestResponse updateStatus(Long testId, String status) {
        LabTest labTest = labTestRepository.findById(testId)
                .orElseThrow(() -> new ResourceNotFoundException("Lab test not found"));
        labTest.setStatus(LabTestStatus.valueOf(status));
        if (labTest.getStatus() == LabTestStatus.COMPLETED) {
            labTest.setCompletedAt(LocalDateTime.now());
        }
        return toResponse(labTestRepository.save(labTest));
    }

    public LabTestResponse addResult(Long testId, LabTestResultRequest request) {
        LabTest labTest = labTestRepository.findById(testId)
                .orElseThrow(() -> new ResourceNotFoundException("Lab test not found"));

        labTest.setResultSummary(request.getResultSummary());
        labTest.setReportUrl(request.getReportUrl());
        labTest.setStatus(LabTestStatus.COMPLETED);
        labTest.setCompletedAt(LocalDateTime.now());

        return toResponse(labTestRepository.save(labTest));
    }

    private LabTestResponse toResponse(LabTest labTest) {
        return LabTestResponse.builder()
                .id(labTest.getId())
                .patientId(labTest.getPatient().getId())
                .patientName(labTest.getPatient().getName())
                .doctorId(labTest.getDoctor() != null ? labTest.getDoctor().getId() : null)
                .doctorName(labTest.getDoctor() != null ? labTest.getDoctor().getUser().getName() : null)
                .clinicId(labTest.getClinic() != null ? labTest.getClinic().getId() : null)
                .testName(labTest.getTestName())
                .status(labTest.getStatus().name())
                .resultSummary(labTest.getResultSummary())
                .reportUrl(labTest.getReportUrl())
                .cost(labTest.getCost())
                .orderedAt(labTest.getOrderedAt())
                .completedAt(labTest.getCompletedAt())
                .build();
    }
}
