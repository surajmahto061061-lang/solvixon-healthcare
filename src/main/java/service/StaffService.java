package service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import dto.request.StaffRequest;
import dto.response.StaffResponse;
import entity.Clinic;
import entity.Doctor;
import entity.Staff;
import entity.User;
import enums.Role;
import enums.StaffRole;
import exception.ResourceNotFoundException;
import exception.UnauthorizedException;
import repository.ClinicRepository;
import repository.DoctorRepository;
import repository.StaffRepository;
import repository.UserRepository;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StaffService {

    private final StaffRepository staffRepository;
    private final UserRepository userRepository;
    private final ClinicRepository clinicRepository;
    private final DoctorRepository doctorRepository;

    // FIX: ownership check missing thi — koi bhi DOCTOR kisi bhi clinic mein
    // staff add/update/deactivate kar sakta tha, clinicId/staffId guess karke.
    private void verifyClinicOwnership(Clinic clinic, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.getRole() == Role.ADMIN) return;

        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new UnauthorizedException("Sirf clinic ka owner doctor ya admin ye kar sakta hai"));

        if (!clinic.getDoctor().getId().equals(doctor.getId())) {
            throw new UnauthorizedException("Ye clinic tumhari nahi hai");
        }
    }

    public StaffResponse addStaff(Long userId, StaffRequest request) {
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Clinic clinic = clinicRepository.findById(request.getClinicId())
                .orElseThrow(() -> new ResourceNotFoundException("Clinic not found"));

        verifyClinicOwnership(clinic, userId);

        Staff staff = Staff.builder()
                .user(user)
                .clinic(clinic)
                .designation(StaffRole.valueOf(request.getDesignation()))
                .department(request.getDepartment())
                .salary(request.getSalary())
                .joiningDate(request.getJoiningDate())
                .build();

        return toResponse(staffRepository.save(staff));
    }

    public List<StaffResponse> getClinicStaff(Long clinicId) {
        return staffRepository.findByClinicId(clinicId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public StaffResponse updateStaff(Long staffId, Long userId, StaffRequest request) {
        Staff staff = staffRepository.findById(staffId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found"));

        verifyClinicOwnership(staff.getClinic(), userId);

        if (request.getDesignation() != null) staff.setDesignation(StaffRole.valueOf(request.getDesignation()));
        if (request.getDepartment() != null) staff.setDepartment(request.getDepartment());
        if (request.getSalary() != null) staff.setSalary(request.getSalary());
        if (request.getJoiningDate() != null) staff.setJoiningDate(request.getJoiningDate());

        return toResponse(staffRepository.save(staff));
    }

    public void deactivateStaff(Long staffId, Long userId) {
        Staff staff = staffRepository.findById(staffId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found"));

        verifyClinicOwnership(staff.getClinic(), userId);

        staff.setActive(false);
        staffRepository.save(staff);
    }

    private StaffResponse toResponse(Staff staff) {
        return StaffResponse.builder()
                .id(staff.getId())
                .userId(staff.getUser().getId())
                .name(staff.getUser().getName())
                .email(staff.getUser().getEmail())
                .phone(staff.getUser().getPhone())
                .clinicId(staff.getClinic().getId())
                .clinicName(staff.getClinic().getName())
                .designation(staff.getDesignation().name())
                .department(staff.getDepartment())
                .salary(staff.getSalary())
                .joiningDate(staff.getJoiningDate())
                .active(staff.getActive())
                .createdAt(staff.getCreatedAt())
                .build();
    }
}