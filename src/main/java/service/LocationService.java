package service;


import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import repository.AmbulanceLocationRepository;
import repository.AmbulanceRepository;
import websocket.LocationMessage;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import dto.request.LocationUpdateRequest;
import dto.response.AmbulanceLocationResponse;
import entity.Ambulance;
import entity.AmbulanceLocation;
import exception.ResourceNotFoundException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class LocationService {

    private final AmbulanceLocationRepository locationRepository;
    private final AmbulanceRepository ambulanceRepository;
    private final SimpMessagingTemplate messagingTemplate;

    // WebSocket se broadcast karo — /topic/ambulance/all pe
    public void broadcastLocation(Long ambulanceId, LocationUpdateRequest request) {
        Ambulance ambulance = ambulanceRepository.findById(ambulanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Ambulance not found"));

        // DB mein save karo
        AmbulanceLocation location = AmbulanceLocation.builder()
                .ambulance(ambulance)
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .speed(request.getSpeed())
                .heading(request.getHeading())
                .recordedAt(LocalDateTime.now())
                .build();
        locationRepository.save(location);

        // Ambulance ki current location bhi update karo
        ambulance.setLatitude(request.getLatitude());
        ambulance.setLongitude(request.getLongitude());
        ambulanceRepository.save(ambulance);

        // WebSocket topic pe broadcast karo
        LocationMessage message = new LocationMessage();
        message.setAmbulanceId(ambulanceId);
        message.setLatitude(request.getLatitude());
        message.setLongitude(request.getLongitude());
        message.setTimestamp(LocalDateTime.now().toString());

        messagingTemplate.convertAndSend("/topic/ambulance/all", message);
        messagingTemplate.convertAndSend("/topic/ambulance/" + ambulanceId, message);

        log.info("Location broadcasted for ambulance {} -> lat:{} lng:{}",
                ambulanceId, request.getLatitude(), request.getLongitude());
    }

    // Last 10 location history
    public List<AmbulanceLocationResponse> getLocationHistory(Long ambulanceId) {
        return locationRepository
                .findTop10ByAmbulanceIdOrderByRecordedAtDesc(ambulanceId)
                .stream()
                .map(loc -> AmbulanceLocationResponse.builder()
                        .ambulanceId(ambulanceId)
                        .vehicleNumber(loc.getAmbulance().getVehicleNumber())
                        .latitude(loc.getLatitude())
                        .longitude(loc.getLongitude())
                        .updatedAt(loc.getRecordedAt())
                        .build())
                .collect(Collectors.toList());
    }

    // Latest single location
    public AmbulanceLocationResponse getLatestLocation(Long ambulanceId) {
        AmbulanceLocation loc = locationRepository
                .findTopByAmbulanceIdOrderByRecordedAtDesc(ambulanceId)
                .orElseThrow(() -> new ResourceNotFoundException("No location found"));

        return AmbulanceLocationResponse.builder()
                .ambulanceId(ambulanceId)
                .vehicleNumber(loc.getAmbulance().getVehicleNumber())
                .latitude(loc.getLatitude())
                .longitude(loc.getLongitude())
                .updatedAt(loc.getRecordedAt())
                .build();
    }
}
