package service;


import lombok.RequiredArgsConstructor;
import repository.DoctorRepository;
import repository.DoctorSlotRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dto.response.SlotResponse;
import dto.response.SlotSummaryResponse;
import entity.Doctor;
import entity.DoctorSlot;
import exception.ResourceNotFoundException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
public class SlotService {

    private final DoctorSlotRepository slotRepository;
    private final DoctorRepository doctorRepository;

    // Generate 108 slots of 8 min each from 9AM to 6PM
    public List<SlotResponse> getAllSlots(Long doctorId, LocalDate date) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        if (date.isBefore(today) || date.isAfter(today.plusDays(60))
                || !Boolean.TRUE.equals(doctor.getAvailable())
                || doctor.getUser().getApprovalStatus() != enums.ApprovalStatus.APPROVED
                || doctor.getUnavailableDates().contains(date)) {
            return new ArrayList<>();
        }

        List<DoctorSlot> existing = slotRepository.findByDoctorIdAndDate(doctorId, date);

        if (existing.isEmpty()) {
            existing = generateSlots(doctor, date);
        }

        return existing.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<SlotResponse> getFreeSlots(Long doctorId, LocalDate date) {
        return getAllSlots(doctorId, date).stream()
                .filter(s -> !s.getIsBooked() && s.getIsAvailable())
                .filter(s -> java.time.LocalDateTime.of(s.getDate(), s.getStartTime())
                        .isAfter(java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))))
                .collect(Collectors.toList());
    }

    public List<SlotSummaryResponse> getSlotSummary(Long doctorId, LocalDate date) {
        List<SlotResponse> slots = getAllSlots(doctorId, date);
        Map<String, List<SlotResponse>> byHour = slots.stream()
                .collect(Collectors.groupingBy(s -> s.getStartTime().getHour() + ":00"));

        return byHour.entrySet().stream().map(entry -> {
            List<SlotResponse> hourSlots = entry.getValue();
            long booked = hourSlots.stream().filter(SlotResponse::getIsBooked).count();
            return SlotSummaryResponse.builder()
                    .hour(entry.getKey())
                    .totalSlots(hourSlots.size())
                    .bookedSlots((int) booked)
                    .availableSlots((int) (hourSlots.size() - booked))
                    .build();
        }).collect(Collectors.toList());
    }

    private List<DoctorSlot> generateSlots(Doctor doctor, LocalDate date) {
        List<DoctorSlot> slots = new ArrayList<>();
        LocalTime start = LocalTime.of(9, 0);
        LocalTime end = LocalTime.of(18, 0);
        int slotNum = 1;

        while (start.plusMinutes(8).isBefore(end) || start.plusMinutes(8).equals(end)) {
            DoctorSlot slot = DoctorSlot.builder()
                    .doctor(doctor)
                    .date(date)
                    .startTime(start)
                    .endTime(start.plusMinutes(8))
                    .isBooked(false)
                    .isAvailable(true)
                    .slotNumber(slotNum++)
                    .build();
            slots.add(slot);
            start = start.plusMinutes(8);
        }

        return slotRepository.saveAll(slots);
    }

    private SlotResponse mapToResponse(DoctorSlot slot) {
        return SlotResponse.builder()
                .id(slot.getId())
                .doctorId(slot.getDoctor().getId())
                .date(slot.getDate())
                .startTime(slot.getStartTime())
                .endTime(slot.getEndTime())
                .isBooked(slot.getIsBooked())
                .isAvailable(slot.getIsAvailable())
                .slotNumber(slot.getSlotNumber())
                .build();
    }
}