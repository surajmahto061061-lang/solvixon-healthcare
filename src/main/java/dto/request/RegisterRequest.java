package dto.request;


import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {

    @NotBlank(message = "Name is required")
    private String name;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 6, message = "Password must be at least 6 characters")
    private String password;

    private String phone;

    @NotBlank(message = "Role is required")
    // PATIENT / DOCTOR / AMBULANCE
    private String role;

    // Doctor fields (optional — only used when role=DOCTOR)
    private String specialization;
    private Integer experienceYears;
    private Double consultationFee;
    private String qualification;
    private String bio;
    private String hospital;  // clinic/hospital name

    // Ambulance fields (optional — only used when role=AMBULANCE)
    private String vehicleNumber;
    private String vehicleType;
    private String driverPhone;
}