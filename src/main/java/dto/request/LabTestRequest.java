package dto.request;

import lombok.Data;

@Data
public class LabTestRequest {
    private Long patientId;
    private Long doctorId;
    private Long clinicId;
    private String testName;
    private Double cost;
}
