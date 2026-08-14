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
public class BedResponse {
    private Long id;
    private Long clinicId;
    private String bedNumber;
    private String ward;
    private String status;
    private Long patientId;
    private String patientName;
    private LocalDateTime admittedAt;
    private LocalDateTime dischargedAt;
    private java.time.LocalDate expectedDischargeDate;
    private Double chargePerDay;
}