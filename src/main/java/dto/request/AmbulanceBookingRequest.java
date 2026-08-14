package dto.request;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AmbulanceBookingRequest {

    @NotNull(message = "Ambulance ID is required")
    private Long ambulanceId;

    @NotBlank(message = "Pickup address is required")
    private String pickupAddress;

    @NotNull(message = "Pickup latitude is required")
    private Double pickupLat;

    @NotNull(message = "Pickup longitude is required")
    private Double pickupLng;

    // Optional destination
    private String destinationAddress;
    private Double destinationLat;
    private Double destinationLng;

    // Emergency notes
    private String notes;
}
