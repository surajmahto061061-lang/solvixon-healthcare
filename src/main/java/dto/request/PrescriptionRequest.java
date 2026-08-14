package dto.request;

import lombok.Data;

import java.time.LocalDate;

@Data
public class PrescriptionRequest {
    private Long appointmentId;
    private Long patientId;
    private Long doctorId;
    private String diagnosis;
    private String medicines;
    private String instructions;
    private LocalDate followUpDate;
}
