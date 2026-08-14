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
public class StaffResponse {
    private Long id;
    private Long userId;
    private String name;
    private String email;
    private String phone;
    private Long clinicId;
    private String clinicName;
    private String designation;
    private String department;
    private Double salary;
    private LocalDate joiningDate;
    private Boolean active;
    private LocalDateTime createdAt;
}
