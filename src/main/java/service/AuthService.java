package service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dto.request.LoginRequest;
import dto.request.PasswordChangeRequest;
import dto.request.RegisterRequest;
import dto.response.AuthResponse;
import dto.response.UserProfileResponse;
import entity.Doctor;
import entity.User;
import enums.ApprovalStatus;
import enums.Role;
import exception.BadRequestException;
import exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import repository.DoctorRepository;
import repository.UserRepository;
import security.JwtUtil;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final FileStorageService fileStorageService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BadRequestException("Email already registered");
        }

        User user = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .phone(request.getPhone())
                .role(Role.valueOf(request.getRole().toUpperCase()))
                .approvalStatus(request.getRole().equalsIgnoreCase("DOCTOR")
                        ? ApprovalStatus.PENDING : ApprovalStatus.APPROVED)
                .active(true)
                .build();

        userRepository.save(user);

        // Auto-create Doctor profile on register
        if (user.getRole() == Role.DOCTOR) {
            Doctor doctor = Doctor.builder()
                    .user(user)
                    .specialization(request.getSpecialization() != null ? request.getSpecialization() : "General")
                    .experienceYears(request.getExperienceYears())
                    .consultationFee(request.getConsultationFee())
                    .qualification(request.getQualification() != null ? request.getQualification() : request.getHospital())
                    .bio(request.getBio())
                    // Registration ke turant baad doctor UNAVAILABLE — jab tak bank
                    // KYC (Razorpay Route) ACTIVATE nahi ho jaata (dekho
                    // BankDetailsService.syncDoctorAvailability), doctor patient
                    // search/booking me nahi dikhna chahiye.
                    .available(false)
                    .build();
            doctorRepository.save(doctor);
        }

        String accessToken = jwtUtil.generateToken(user.getId(), user.getEmail(), user.getRole().name());
        String refreshToken = jwtUtil.generateRefreshToken(user.getEmail());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .userId(user.getId())
                .email(user.getEmail())
                .name(user.getName())
                .role(user.getRole().name())
                .approvalStatus(user.getApprovalStatus().name())
                .build();
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new BadRequestException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BadRequestException("Invalid email or password");
        }

        if (!user.isActive()) {
            throw new BadRequestException("Account is deactivated");
        }

        String accessToken = jwtUtil.generateToken(user.getId(), user.getEmail(), user.getRole().name());
        String refreshToken = jwtUtil.generateRefreshToken(user.getEmail());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .userId(user.getId())
                .email(user.getEmail())
                .name(user.getName())
                .role(user.getRole().name())
                .approvalStatus(user.getApprovalStatus().name())
                .build();
    }

    public UserProfileResponse getProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return UserProfileResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .role(user.getRole().name())
                .approvalStatus(user.getApprovalStatus().name())
                .active(user.isActive())
                .profileImageUrl(user.getProfileImageUrl())
                .build();
    }

    @Transactional
    public UserProfileResponse updateProfileImage(Long userId, org.springframework.web.multipart.MultipartFile file) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String oldPictureUrl = user.getProfileImageUrl();
        String newPictureUrl = fileStorageService.storeProfileImage(file);
        user.setProfileImageUrl(newPictureUrl);
        userRepository.save(user);

        // Naya save safal hone ke BAAD hi purani delete karo — taaki agar naya
        // upload beech mein fail ho jaaye, purani photo intact rahe
        fileStorageService.deleteIfExists(oldPictureUrl);

        return getProfile(userId);
    }

    @Transactional
    public UserProfileResponse removeProfileImage(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        fileStorageService.deleteIfExists(user.getProfileImageUrl());
        user.setProfileImageUrl(null);
        userRepository.save(user);

        return getProfile(userId);
    }

    @Transactional
    public void changePassword(Long userId, PasswordChangeRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BadRequestException("Current password is incorrect");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }
}