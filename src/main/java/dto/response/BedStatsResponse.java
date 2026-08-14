package dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class BedStatsResponse {
    private Long clinicId;
    private int totalBeds;
    private int occupiedCount;      // patient currently on the bed
    private int availableCount;     // empty, ready to admit
    private int reservedCount;
    private int maintenanceCount;
    private int leavingSoonCount;   // occupied + expectedDischargeDate is today or tomorrow
    private double fillPercentage;  // occupiedCount / totalBeds * 100, 0 when totalBeds == 0
}