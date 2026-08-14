package service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import dto.request.BedAssignRequest;
import dto.request.BedRequest;
import dto.request.ExpectedDischargeRequest;
import dto.response.BedResponse;
import dto.response.BedStatsResponse;
import entity.Bed;
import entity.Clinic;
import entity.Doctor;
import entity.User;
import enums.BedStatus;
import exception.BadRequestException;
import exception.ResourceNotFoundException;
import exception.UnauthorizedException;
import repository.BedRepository;
import repository.ClinicRepository;
import repository.DoctorRepository;
import repository.UserRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BedService {

    private final BedRepository bedRepository;
    private final ClinicRepository clinicRepository;
    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;

    // userId = logged-in doctor's account id — only the clinic's own doctor can manage its beds.
    public BedResponse addBed(Long userId, BedRequest request) {
        Clinic clinic = clinicRepository.findById(request.getClinicId())
                .orElseThrow(() -> new ResourceNotFoundException("Clinic not found"));

        verifyOwnership(clinic, userId);

        Bed bed = Bed.builder()
                .clinic(clinic)
                .bedNumber(request.getBedNumber())
                .ward(request.getWard())
                .chargePerDay(request.getChargePerDay())
                .status(BedStatus.AVAILABLE)
                .build();

        return toResponse(bedRepository.save(bed));
    }

    // Read-only listing — any authenticated user can view a clinic's beds (e.g. patients
    // checking availability), so no ownership check here.
    public List<BedResponse> getClinicBeds(Long clinicId) {
        return bedRepository.findByClinicId(clinicId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public BedResponse admitPatient(Long userId, Long bedId, BedAssignRequest request) {
        Bed bed = bedRepository.findById(bedId)
                .orElseThrow(() -> new ResourceNotFoundException("Bed not found"));

        verifyOwnership(bed.getClinic(), userId);

        if (bed.getStatus() == BedStatus.OCCUPIED) {
            throw new BadRequestException("Bed is already occupied");
        }

        // Only look up a User if a real patientId was given (e.g. this patient already
        // has an app account from booking an appointment). Otherwise this is a walk-in
        // patient with no account — just record their name directly.
        if (request.getPatientId() != null) {
            User patient = userRepository.findById(request.getPatientId())
                    .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
            bed.setPatient(patient);
            bed.setWalkInPatientName(null);
        } else {
            bed.setPatient(null);
            bed.setWalkInPatientName(request.getPatientName());
        }

        bed.setStatus(BedStatus.OCCUPIED);
        bed.setAdmittedAt(LocalDateTime.now());
        bed.setDischargedAt(null);
        bed.setExpectedDischargeDate(request.getExpectedDischargeDate());

        return toResponse(bedRepository.save(bed));
    }

    // Set/update the expected discharge date for an already-admitted patient —
    // e.g. doctor decides on day 2 that the patient will go home in 3 more days.
    public BedResponse updateExpectedDischarge(Long userId, Long bedId, ExpectedDischargeRequest request) {
        Bed bed = bedRepository.findById(bedId)
                .orElseThrow(() -> new ResourceNotFoundException("Bed not found"));

        verifyOwnership(bed.getClinic(), userId);

        if (bed.getStatus() != BedStatus.OCCUPIED) {
            throw new BadRequestException("Bed is not currently occupied — nothing to schedule discharge for");
        }

        bed.setExpectedDischargeDate(request.getExpectedDischargeDate());
        return toResponse(bedRepository.save(bed));
    }

    public BedResponse dischargePatient(Long userId, Long bedId) {
        Bed bed = bedRepository.findById(bedId)
                .orElseThrow(() -> new ResourceNotFoundException("Bed not found"));

        verifyOwnership(bed.getClinic(), userId);

        bed.setStatus(BedStatus.AVAILABLE);
        bed.setDischargedAt(LocalDateTime.now());
        bed.setPatient(null);
        bed.setWalkInPatientName(null);
        bed.setExpectedDischargeDate(null);

        return toResponse(bedRepository.save(bed));
    }

    // Dashboard summary — kitne bed par patient hai, kitne khaali, kitne jaane wale hain, fill %.
    // Read-only — no ownership check, same as getClinicBeds.
    public BedStatsResponse getBedStats(Long clinicId) {
        List<Bed> allBeds = bedRepository.findByClinicId(clinicId);

        int total = allBeds.size();
        int occupied = 0, available = 0, reserved = 0, maintenance = 0, leavingSoon = 0;

        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);

        for (Bed bed : allBeds) {
            switch (bed.getStatus()) {
                case OCCUPIED -> {
                    occupied++;
                    LocalDate expected = bed.getExpectedDischargeDate();
                    if (expected != null && (expected.isEqual(today) || expected.isEqual(tomorrow))) {
                        leavingSoon++;
                    }
                }
                case AVAILABLE -> available++;
                case RESERVED -> reserved++;
                case MAINTENANCE -> maintenance++;
            }
        }

        double fillPercentage = total == 0 ? 0.0 : Math.round((occupied * 10000.0 / total)) / 100.0;

        return BedStatsResponse.builder()
                .clinicId(clinicId)
                .totalBeds(total)
                .occupiedCount(occupied)
                .availableCount(available)
                .reservedCount(reserved)
                .maintenanceCount(maintenance)
                .leavingSoonCount(leavingSoon)
                .fillPercentage(fillPercentage)
                .build();
    }

    // Ownership check — ye clinic is doctor ki hai? (same pattern as ClinicService)
    private void verifyOwnership(Clinic clinic, Long userId) {
        if (userId == null) {
            throw new UnauthorizedException(
                "userId missing from request — Authorization header (Bearer token) nahi mila ya token invalid hai");
        }

        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        if (!clinic.getDoctor().getId().equals(doctor.getId())) {
            throw new UnauthorizedException("Ye clinic tumhari nahi hai");
        }
    }

    private BedResponse toResponse(Bed bed) {
        String patientName = bed.getPatient() != null
                ? bed.getPatient().getName()
                : bed.getWalkInPatientName();
        return BedResponse.builder()
                .id(bed.getId())
                .clinicId(bed.getClinic().getId())
                .bedNumber(bed.getBedNumber())
                .ward(bed.getWard())
                .status(bed.getStatus().name())
                .patientId(bed.getPatient() != null ? bed.getPatient().getId() : null)
                .patientName(patientName)
                .admittedAt(bed.getAdmittedAt())
                .dischargedAt(bed.getDischargedAt())
                .expectedDischargeDate(bed.getExpectedDischargeDate())
                .chargePerDay(bed.getChargePerDay())
                .build();
    }
}