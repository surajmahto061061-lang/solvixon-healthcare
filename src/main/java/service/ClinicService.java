package service;

import lombok.RequiredArgsConstructor;
import repository.ClinicRepository;
import repository.DoctorRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dto.request.ClinicRequest;
import dto.response.ClinicResponse;
import entity.Clinic;
import entity.Doctor;
import exception.ResourceNotFoundException;
import exception.UnauthorizedException;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
public class ClinicService {

    private final ClinicRepository clinicRepository;
    private final DoctorRepository doctorRepository;

    // ─── Doctor naya clinic add kare ───
    public ClinicResponse addClinic(Long userId, ClinicRequest request) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        // Auto Google Maps link generate karo agar nahi diya
        String mapsLink = request.getGoogleMapsLink();
        if (mapsLink == null && request.getLatitude() != null && request.getLongitude() != null) {
            mapsLink = "https://maps.google.com/?q="
                    + request.getLatitude() + "," + request.getLongitude();
        }

        Clinic clinic = Clinic.builder()
                .doctor(doctor)
                .name(request.getName())
                .address(request.getAddress())
                .city(request.getCity())
                .state(request.getState())
                .pincode(request.getPincode())
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .googleMapsLink(mapsLink)
                .phone(request.getPhone())
                .timings(request.getTimings())
                .build();

        clinicRepository.save(clinic);
        return mapToResponse(clinic);
    }

    // ─── Doctor apne saare clinics dekhe ───
    public List<ClinicResponse> getMyClinics(Long userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        return clinicRepository.findByDoctorId(doctor.getId())
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    // ─── Public — kisi doctor ke clinics dekho ───
    public List<ClinicResponse> getDoctorClinics(Long doctorId) {
        return clinicRepository.findByDoctorId(doctorId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    // ─── Clinic by ID ───
    public ClinicResponse getClinicById(Long clinicId) {
        Clinic clinic = clinicRepository.findById(clinicId)
                .orElseThrow(() -> new ResourceNotFoundException("Clinic not found"));
        return mapToResponse(clinic);
    }

    // ─── Sirf location update karo (lat/lng/mapsLink/address) ───
    public ClinicResponse updateClinicLocation(Long clinicId, Long userId, ClinicRequest request) {
        Clinic clinic = clinicRepository.findById(clinicId)
                .orElseThrow(() -> new ResourceNotFoundException("Clinic not found"));

        verifyOwnership(clinic, userId);

        clinic.setLatitude(request.getLatitude());
        clinic.setLongitude(request.getLongitude());
        clinic.setAddress(request.getAddress());

        // Auto update maps link bhi
        String mapsLink = request.getGoogleMapsLink();
        if (mapsLink == null && request.getLatitude() != null && request.getLongitude() != null) {
            mapsLink = "https://maps.google.com/?q="
                    + request.getLatitude() + "," + request.getLongitude();
        }
        clinic.setGoogleMapsLink(mapsLink);

        clinicRepository.save(clinic);
        return mapToResponse(clinic);
    }

    // ─── Poori clinic update karo ───
    public ClinicResponse updateClinic(Long clinicId, Long userId, ClinicRequest request) {
        Clinic clinic = clinicRepository.findById(clinicId)
                .orElseThrow(() -> new ResourceNotFoundException("Clinic not found"));

        verifyOwnership(clinic, userId);

        String mapsLink = request.getGoogleMapsLink();
        if (mapsLink == null && request.getLatitude() != null && request.getLongitude() != null) {
            mapsLink = "https://maps.google.com/?q="
                    + request.getLatitude() + "," + request.getLongitude();
        }

        clinic.setName(request.getName());
        clinic.setAddress(request.getAddress());
        clinic.setCity(request.getCity());
        clinic.setState(request.getState());
        clinic.setPincode(request.getPincode());
        clinic.setLatitude(request.getLatitude());
        clinic.setLongitude(request.getLongitude());
        clinic.setGoogleMapsLink(mapsLink);
        clinic.setPhone(request.getPhone());
        clinic.setTimings(request.getTimings());

        clinicRepository.save(clinic);
        return mapToResponse(clinic);
    }

    // ─── Clinic delete karo ───
    public void deleteClinic(Long clinicId, Long userId) {
        Clinic clinic = clinicRepository.findById(clinicId)
                .orElseThrow(() -> new ResourceNotFoundException("Clinic not found"));

        verifyOwnership(clinic, userId);
        clinicRepository.delete(clinic);
    }

    // ─── Ownership check — ye clinic is doctor ki hai? ───
    private void verifyOwnership(Clinic clinic, Long userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        if (!clinic.getDoctor().getId().equals(doctor.getId())) {
            throw new UnauthorizedException("Ye clinic tumhari nahi hai");
        }
    }

    // ─── Entity → Response DTO ───
    private ClinicResponse mapToResponse(Clinic c) {
        return ClinicResponse.builder()
                .id(c.getId())
                .name(c.getName())
                .address(c.getAddress())
                .city(c.getCity())
                .state(c.getState())
                .pincode(c.getPincode())
                .latitude(c.getLatitude())
                .longitude(c.getLongitude())
                .googleMapsLink(c.getGoogleMapsLink())
                .phone(c.getPhone())
                .timings(c.getTimings())
                .build();
    }
}