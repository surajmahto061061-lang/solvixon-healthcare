package dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LabTestResponse {
    private Long id;
    private Long patientId;
    private String patientName;
    private Long doctorId;
    private String doctorName;
    private Long clinicId;
    private String testName;
    private String status;
    private String resultSummary;
    private String reportUrl;
    private Double cost;
    private LocalDateTime orderedAt;
    private LocalDateTime completedAt;
}
