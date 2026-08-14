package service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dto.request.ApprovalRequest;
import dto.response.UserProfileResponse;
import entity.User;
import enums.ApprovalStatus;
import enums.Role;
import exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import repository.DoctorRepository;
import repository.UserRepository;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;

    public List<UserProfileResponse> getDoctors(String status) {
        List<User> users = userRepository.findByRole(Role.DOCTOR);
        if (status != null) {
            ApprovalStatus as = ApprovalStatus.valueOf(status.toUpperCase());
            users = users.stream()
                    .filter(u -> u.getApprovalStatus() == as)
                    .collect(Collectors.toList());
        }
        return users.stream().map(this::mapToProfile).collect(Collectors.toList());
    }

    @Transactional
    public void approveDoctor(Long userId, ApprovalRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setApprovalStatus(ApprovalStatus.valueOf(request.getStatus().toUpperCase()));
        userRepository.save(user);

        // Also update doctor profile if exists
        doctorRepository.findByUserId(userId).ifPresent(doctor -> {
            doctorRepository.save(doctor);
        });
    }

    public List<UserProfileResponse> getAmbulanceDrivers() {
        return userRepository.findByRole(Role.AMBULANCE)
                .stream().map(this::mapToProfile).collect(Collectors.toList());
    }

    private UserProfileResponse mapToProfile(User u) {
        return UserProfileResponse.builder()
                .id(u.getId())
                .name(u.getName())
                .email(u.getEmail())
                .phone(u.getPhone())
                .role(u.getRole().name())
                .approvalStatus(u.getApprovalStatus().name())
                .active(u.isActive())
                .build();
    }
}