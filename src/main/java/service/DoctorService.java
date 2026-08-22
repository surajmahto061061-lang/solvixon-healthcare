package service;

import java.util.ArrayList;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dto.request.DoctorProfileRequest;
import dto.request.LocationUpdateRequest;
import dto.response.DoctorResponse;
import dto.response.DoctorSearchResponse;
import entity.Doctor;
import entity.User;
import enums.KycStatus;
import exception.BadRequestException;
import exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import repository.DoctorRepository;
import repository.UserRepository;

@Service
@RequiredArgsConstructor
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;

    public DoctorResponse createProfile(Long userId, DoctorProfileRequest request) {
        if (doctorRepository.findByUserId(userId).isPresent()) {
            throw new BadRequestException("Doctor profile already exists");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Doctor doctor = Doctor.builder()
                .user(user)
                .specialization(request.getSpecialization())
                .qualification(request.getQualification())
                .experienceYears(request.getExperienceYears())
                .bio(request.getBio())
                .consultationFee(request.getConsultationFee())
                // Yahan bhi false hi rahega — availability ab sirf KYC activation se control
                // hoti hai (dekho BankDetailsService.applyStatus()), yahan hardcode nahi karna.
                .available(false)
                .build();

        doctorRepository.save(doctor);
        return mapToResponse(doctor);
    }

    public DoctorResponse updateProfile(Long userId, DoctorProfileRequest request) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));

        doctor.setSpecialization(request.getSpecialization());
        doctor.setQualification(request.getQualification());
        doctor.setExperienceYears(request.getExperienceYears());
        doctor.setBio(request.getBio());
        doctor.setConsultationFee(request.getConsultationFee());

        doctorRepository.save(doctor);
        return mapToResponse(doctor);
    }

    public DoctorResponse getMyProfile(Long userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        return mapToResponse(doctor);
    }

    public DoctorResponse getDoctorById(Long id) {
        Doctor doctor = doctorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        return mapToResponse(doctor);
    }

    // Convenience overload — koi bhi caller jo pagination params nahi dena
    // chahta, default page 0, size 20 mil jaata hai.
    public Page<DoctorSearchResponse> searchDoctors(String specialization, String q,
                                                      Boolean available, String sortBy,
                                                      Double lat, Double lng) {
        return searchDoctors(specialization, q, available, sortBy, lat, lng, 0, 20);
    }

    // ─── lat/lng diye jaane par nearest doctor sabse upar aayega — app khulte hi auto-filter ke liye ───
    public Page<DoctorSearchResponse> searchDoctors(String specialization, String q,
                                                      Boolean available, String sortBy,
                                                      Double lat, Double lng,
                                                      int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<Doctor> doctorPage = doctorRepository.findApprovedDoctors(specialization, available, q, pageable);

        Page<DoctorSearchResponse> results = doctorPage.map(d -> mapToSearchResponse(d, lat, lng));

        // Note: distance-sort ab sirf current page ke andar hi accurate hai, kyunki
        // saara data ab DB-level pe hi paginate ho raha hai — poore dataset ko memory
        // mein laake globally sort nahi karte (wahi purana N+1/no-pagination problem
        // wapas aa jaata). Agar globally "sabse nearest pehle across all pages"
        // chahiye, DB-level lat/lng calculation (jaise PostGIS) alag se chahiye hoga.
        if (lat != null && lng != null
                && ("distance".equalsIgnoreCase(sortBy) || sortBy == null)) {
            List<DoctorSearchResponse> sorted = new ArrayList<>(results.getContent());
            sorted.sort((a, b) -> {
                if (a.getDistanceKm() == null) return 1;
                if (b.getDistanceKm() == null) return -1;
                return Double.compare(a.getDistanceKm(), b.getDistanceKm());
            });
            return new PageImpl<>(sorted, pageable, results.getTotalElements());
        }

        return results;
    }

    // ─── Haversine formula — do lat/lng points ke beech ki distance (km) ───
    private double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        final double R = 6371.0; // Earth radius in km
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }

    public List<String> getAllSpecializations() {
        return doctorRepository.findAllSpecializations();
    }

    @Transactional
    public void toggleAvailability(Long userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        Boolean current = doctor.getAvailable();
        if (current == null) current = false;
        Boolean newValue = !current;

        // KYC GATE: doctor sirf tabhi Available ho sakta hai jab bank KYC ACTIVATED
        // ho (Razorpay Route se payment split ke liye chahiye). Unavailable karne
        // (newValue=false) par koi restriction nahi — wo hamesha allowed hai.
        if (newValue) {
            KycStatus kycStatus = doctor.getBankDetails() != null ? doctor.getBankDetails().getKycStatus() : null;
            if (kycStatus != KycStatus.ACTIVATED) {
                throw new BadRequestException(
                        "Available hone se pehle Bank KYC complete aur ACTIVATED hona zaroori hai. "
                                + "Current status: " + (kycStatus != null ? kycStatus : "NOT_SUBMITTED"));
            }
        }

        // Direct JPQL UPDATE — bypasses Hibernate dirty checking issues
        int updated = doctorRepository.updateAvailabilityByUserId(userId, newValue);
        if (updated == 0) {
            throw new ResourceNotFoundException("Could not update doctor availability");
        }
    }

    public void addUnavailableDate(Long userId, LocalDate date) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        doctor.getUnavailableDates().add(date);
        doctorRepository.save(doctor);
    }

    public void updateLocation(Long userId, LocationUpdateRequest request) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        doctor.setLatitude(request.getLatitude());
        doctor.setLongitude(request.getLongitude());
        doctorRepository.save(doctor);
    }

    private DoctorResponse mapToResponse(Doctor doctor) {
        return DoctorResponse.builder()
                .id(doctor.getId())
                .userId(doctor.getUser().getId())
                .name(doctor.getUser().getName())
                .email(doctor.getUser().getEmail())
                .phone(doctor.getUser().getPhone())
                .specialization(doctor.getSpecialization())
                .qualification(doctor.getQualification())
                .experienceYears(doctor.getExperienceYears())
                .bio(doctor.getBio())
                .consultationFee(doctor.getConsultationFee())
                .available(doctor.getAvailable())
                // FIX: ye field pehle kabhi set hi nahi hoti thi (hamesha null jaata tha),
                // isliye frontend hamesha "KYC Pending" dikhata tha — chahe KYC ACTIVATED
                // ho ya doctor already available ho.
                .kycActivated(isKycActivated(doctor))
                .approvalStatus(doctor.getUser().getApprovalStatus().name())
                .latitude(doctor.getLatitude())
                .longitude(doctor.getLongitude())
                .profileImageUrl(doctor.getUser().getProfileImageUrl())
                .build();
    }

    private DoctorSearchResponse mapToSearchResponse(Doctor doctor) {
        return mapToSearchResponse(doctor, null, null);
    }

    private DoctorSearchResponse mapToSearchResponse(Doctor doctor, Double patientLat, Double patientLng) {
        Double distanceKm = null;
        if (patientLat != null && patientLng != null
                && doctor.getLatitude() != null && doctor.getLongitude() != null) {
            distanceKm = Math.round(haversineKm(patientLat, patientLng,
                    doctor.getLatitude(), doctor.getLongitude()) * 10.0) / 10.0;
        }

        return DoctorSearchResponse.builder()
                .id(doctor.getId())
                .name(doctor.getUser().getName())
                .specialization(doctor.getSpecialization())
                .qualification(doctor.getQualification())
                .experienceYears(doctor.getExperienceYears())
                .consultationFee(doctor.getConsultationFee())
                .available(doctor.getAvailable())
                // FIX: ye field pehle kabhi set hi nahi hoti thi (hamesha null jaata tha),
                // isliye public /doctors listing par har doctor hamesha "KYC Pending"
                // dikhta tha — chahe KYC ACTIVATED ho ya doctor already available ho.
                .kycActivated(isKycActivated(doctor))
                .latitude(doctor.getLatitude())
                .longitude(doctor.getLongitude())
                .distanceKm(distanceKm)
                .profileImageUrl(doctor.getUser().getProfileImageUrl())
                .build();
    }

    // Doctor.available already KYC ke saath sync hota hai (BankDetailsService),
    // lekin frontend ko explicit KYC-activated flag bhi chahiye (available=false
    // ka matlab "doctor ne khud OFF kiya" bhi ho sakta hai, sirf "KYC pending"
    // nahi) — isliye bankDetails.kycStatus se seedha nikal rahe hain.
    private boolean isKycActivated(Doctor doctor) {
        return doctor.getBankDetails() != null
                && doctor.getBankDetails().getKycStatus() == KycStatus.ACTIVATED;
    }

    public dto.response.DoctorLocationResponse getDoctorLocation(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        return dto.response.DoctorLocationResponse.builder()
                .doctorId(doctor.getId())
                .latitude(doctor.getLatitude())
                .longitude(doctor.getLongitude())
                .available(doctor.getAvailable())
                .build();
    }

}