package service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import dto.request.PatientRecordRequest;
import dto.response.PatientRecordResponse;
import entity.PatientRecord;
import entity.User;
import exception.ResourceNotFoundException;
import repository.PatientRecordRepository;
import repository.UserRepository;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PatientRecordService {

    private final PatientRecordRepository patientRecordRepository;
    private final UserRepository userRepository;

    // Patient ki digital medical history me naya record add karo
    public PatientRecordResponse addRecord(PatientRecordRequest request) {
        User patient = userRepository.findById(request.getPatientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        PatientRecord record = PatientRecord.builder()
                .patient(patient)
                .recordType(request.getRecordType())
                .title(request.getTitle())
                .description(request.getDescription())
                .fileUrl(request.getFileUrl())
                .recordDate(request.getRecordDate())
                .build();

        return toResponse(patientRecordRepository.save(record));
    }

    public List<PatientRecordResponse> getPatientHistory(Long patientId) {
        return patientRecordRepository.findByPatientIdOrderByRecordDateDesc(patientId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public List<PatientRecordResponse> getPatientHistoryByType(Long patientId, String type) {
        return patientRecordRepository.findByPatientIdAndRecordType(patientId, type).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public void deleteRecord(Long recordId) {
        if (!patientRecordRepository.existsById(recordId)) {
            throw new ResourceNotFoundException("Record not found");
        }
        patientRecordRepository.deleteById(recordId);
    }

    private PatientRecordResponse toResponse(PatientRecord record) {
        return PatientRecordResponse.builder()
                .id(record.getId())
                .patientId(record.getPatient().getId())
                .recordType(record.getRecordType())
                .title(record.getTitle())
                .description(record.getDescription())
                .fileUrl(record.getFileUrl())
                .recordDate(record.getRecordDate())
                .createdAt(record.getCreatedAt())
                .build();
    }
}
