package dto.request;

import lombok.Data;

import java.time.LocalDate;

@Data
public class PatientRecordRequest {
    private Long patientId;
    private String recordType;
    private String title;
    private String description;
    private String fileUrl;
    private LocalDate recordDate;
}
