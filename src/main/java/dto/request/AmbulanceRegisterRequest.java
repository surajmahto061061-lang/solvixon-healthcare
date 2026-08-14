package dto.request;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AmbulanceRegisterRequest {

    @NotBlank(message = "Vehicle number is required")
    private String vehicleNumber;

    @NotNull(message = "Driver ID is required")
    private Long driverId;

    // Optional extra info
    private String vehicleType;   // BASIC / ADVANCED / ICU
    private String model;
    private String color;
}
