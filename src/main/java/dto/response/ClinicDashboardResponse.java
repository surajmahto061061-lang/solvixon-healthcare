package dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// Docrize style dashboard: today's appointments, live queue, new patients, today's revenue
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ClinicDashboardResponse {
    private Long todaysAppointments;
    private Long liveQueue;
    private Long newPatients;
    private Double todaysRevenue;
    private Long availableBeds;
    private Long occupiedBeds;
    private Long lowStockItems;
    private Long pendingLabTests;
}
