package dto.request;

import lombok.Data;

import java.time.LocalDate;

@Data
public class StaffRequest {
    private Long userId;
    private Long clinicId;
    private String designation; // StaffRole enum name
    private String department;
    private Double salary;
    private LocalDate joiningDate;
}
