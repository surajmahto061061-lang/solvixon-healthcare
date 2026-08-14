package service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import dto.response.ClinicDashboardResponse;
import entity.Clinic;
import enums.BedStatus;
import exception.ResourceNotFoundException;
import repository.AppointmentRepository;
import repository.BedRepository;
import repository.ClinicRepository;
import repository.InventoryItemRepository;
import repository.InvoiceRepository;
import repository.LabTestRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final ClinicRepository clinicRepository;
    private final AppointmentRepository appointmentRepository;
    private final BedRepository bedRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final LabTestRepository labTestRepository;
    private final InvoiceRepository invoiceRepository;

    public ClinicDashboardResponse getClinicDashboard(Long clinicId) {
        Clinic clinic = clinicRepository.findById(clinicId)
                .orElseThrow(() -> new ResourceNotFoundException("Clinic not found"));

        Long doctorId = clinic.getDoctor().getId();
        LocalDate today = LocalDate.now();
        LocalDateTime startOfDay = today.atStartOfDay();
        LocalDateTime endOfDay = today.atTime(LocalTime.MAX);

        // FIX #1 & #2 — all counts/sums now run as single SQL queries in DB
        long todaysAppointments = appointmentRepository.countByDoctorIdAndDate(doctorId, today);
        long liveQueue         = appointmentRepository.countLiveQueue(doctorId, today);
        long newPatients       = appointmentRepository.countPatientsByDoctorIdAndDateRange(doctorId, today, today);
        double todaysRevenue   = invoiceRepository.sumPaidAmountByClinicAndDateRange(clinicId, startOfDay, endOfDay);
        long availableBeds     = bedRepository.countByClinicIdAndStatus(clinicId, BedStatus.AVAILABLE);
        long occupiedBeds      = bedRepository.countByClinicIdAndStatus(clinicId, BedStatus.OCCUPIED);
        long lowStockItems     = inventoryItemRepository.countLowStockByClinicId(clinicId);
        long pendingLabTests   = labTestRepository.countPendingByClinicId(clinicId);

        return ClinicDashboardResponse.builder()
                .todaysAppointments(todaysAppointments)
                .liveQueue(liveQueue)
                .newPatients(newPatients)
                .todaysRevenue(todaysRevenue)
                .availableBeds(availableBeds)
                .occupiedBeds(occupiedBeds)
                .lowStockItems(lowStockItems)
                .pendingLabTests(pendingLabTests)
                .build();
    }
}