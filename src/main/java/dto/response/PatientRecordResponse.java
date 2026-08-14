package dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PatientRecordResponse {
    private Long id;
    private Long patientId;
    private String recordType;
    private String title;
    private String description;
    private String fileUrl;
    private LocalDate recordDate;
    private LocalDateTime createdAt;
}
