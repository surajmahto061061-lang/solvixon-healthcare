package dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class BedAssignRequest {
    // Required — the name to display for this bed's occupant.
    @NotBlank(message = "Patient name is required")
    private String patientName;

    // Optional — only set this if the patient is an actual registered app user
    // (e.g. admitted after an appointment booking). Most walk-in clinic patients
    // won't have one, and that's fine — walkInPatientName covers that case.
    private Long patientId;

    // Optional — doctor/staff's estimate of when this patient will be discharged.
    // Can be left blank at admission and set/updated later via the dedicated endpoint.
    private java.time.LocalDate expectedDischargeDate;
}