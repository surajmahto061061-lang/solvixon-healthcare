package service;


import lombok.RequiredArgsConstructor;
import repository.AmbulanceLocationRepository;
import repository.AmbulanceRepository;
import repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dto.request.AmbulanceRegisterRequest;
import dto.request.LocationUpdateRequest;
import dto.response.AmbulanceLocationResponse;
import dto.response.AmbulanceResponse;
import entity.Ambulance;
import entity.AmbulanceLocation;
import entity.User;
import enums.AmbulanceStatus;
import exception.ResourceNotFoundException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
public class AmbulanceService {

    private final AmbulanceRepository ambulanceRepository;
    private final AmbulanceLocationRepository locationRepository;
    private final UserRepository userRepository;

    public List<AmbulanceResponse> getAvailable() {
        return ambulanceRepository.findByStatus(AmbulanceStatus.AVAILABLE)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<AmbulanceResponse> getAll() {
        return ambulanceRepository.findAll()
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public AmbulanceResponse getById(Long id) {
        return mapToResponse(ambulanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ambulance not found")));
    }

    public AmbulanceResponse getMyAmbulance(Long userId) {
        return mapToResponse(ambulanceRepository.findByDriverId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Ambulance not found")));
    }

    public AmbulanceResponse register(AmbulanceRegisterRequest request) {
        User driver = userRepository.findById(request.getDriverId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));

        Ambulance ambulance = Ambulance.builder()
                .vehicleNumber(request.getVehicleNumber())
                .driver(driver)
                .status(AmbulanceStatus.AVAILABLE)
                .active(true)
                .build();

        ambulanceRepository.save(ambulance);
        return mapToResponse(ambulance);
    }

    public void updateLocation(Long userId, LocationUpdateRequest request) {
        Ambulance ambulance = ambulanceRepository.findByDriverId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Ambulance not found"));

        ambulance.setLatitude(request.getLatitude());
        ambulance.setLongitude(request.getLongitude());
        ambulanceRepository.save(ambulance);

        AmbulanceLocation loc = AmbulanceLocation.builder()
                .ambulance(ambulance)
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .recordedAt(LocalDateTime.now())
                .build();
        locationRepository.save(loc);
    }

    public void updateStatus(Long userId, String status) {
        Ambulance ambulance = ambulanceRepository.findByDriverId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Ambulance not found"));
        ambulance.setStatus(AmbulanceStatus.valueOf(status));
        ambulanceRepository.save(ambulance);
    }

    public AmbulanceLocationResponse getLastLocation(Long ambulanceId) {
        AmbulanceLocation loc = locationRepository.findTopByAmbulanceIdOrderByRecordedAtDesc(ambulanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Location not found"));
        return AmbulanceLocationResponse.builder()
                .ambulanceId(ambulanceId)
                .vehicleNumber(loc.getAmbulance().getVehicleNumber())
                .latitude(loc.getLatitude())
                .longitude(loc.getLongitude())
                .updatedAt(loc.getRecordedAt())
                .build();
    }

    public List<AmbulanceResponse> getNearest(Double lat, Double lng) {
        return ambulanceRepository.findByStatus(AmbulanceStatus.AVAILABLE)
                .stream()
                .filter(a -> a.getLatitude() != null && a.getLongitude() != null)
                .sorted((a, b) -> {
                    double distA = distance(lat, lng, a.getLatitude(), a.getLongitude());
                    double distB = distance(lat, lng, b.getLatitude(), b.getLongitude());
                    return Double.compare(distA, distB);
                })
                .limit(5)
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private double distance(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 6371 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private AmbulanceResponse mapToResponse(Ambulance a) {
        return AmbulanceResponse.builder()
                .id(a.getId())
                .vehicleNumber(a.getVehicleNumber())
                .driverName(a.getDriver() != null ? a.getDriver().getName() : null)
                .driverPhone(a.getDriver() != null ? a.getDriver().getPhone() : null)
                .status(a.getStatus().name())
                .latitude(a.getLatitude())
                .longitude(a.getLongitude())
                .build();
    }
}